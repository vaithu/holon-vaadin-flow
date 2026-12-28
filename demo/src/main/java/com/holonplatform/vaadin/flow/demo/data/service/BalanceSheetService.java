package com.holonplatform.vaadin.flow.demo.data.service;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.BalanceSheetLine;

/**
 * Database access for {@link BalanceSheetLine}: lazy chunked reads, counts and the statement figures. Standalone
 * Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class BalanceSheetService {

    public static final StringProperty REPORT_GROUP = StringProperty.create("reportGroup");
    public static final StringProperty ACCOUNT = StringProperty.create("account");
    public static final StringProperty CODE = StringProperty.create("code");
    public static final StringProperty FORMULA = StringProperty.create("formula");
    public static final PathProperty<Integer> POSITION = PathProperty.create("position", Integer.class);

    public static final String ASSETS = "ASSETS";
    public static final String LIABILITIES_EQUITY = "LIABILITIES_EQUITY";
    public static final String RATIOS = "RATIOS";

    private final BeanDatastoreHelper<BalanceSheetLine> lines;

    public BalanceSheetService(Datastore datastore) {
        this.lines = BeanDatastoreHelper.of(datastore, BalanceSheetLine.class);
    }

    /** One chunk of rows in the order the list asks for (statement position by default); never counts. */
    public Stream<BalanceSheetLine> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        QueryFilter combined = filter;
        if (text != null && !text.isBlank()) {
            QueryFilter match = ACCOUNT.containsIgnoreCase(text).or(CODE.containsIgnoreCase(text))
                    .or(FORMULA.containsIgnoreCase(text));
            combined = combined == null ? match : match.and(combined);
        }
        return lines.findStableSlice(limit, offset, combined, sort == null ? POSITION.asc() : sort).toList()
                .stream();
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? lines.count() : lines.count(filter);
    }

    public Optional<BalanceSheetLine> findLine(String reportGroup, String account) {
        return lines.findFirst(REPORT_GROUP.eq(reportGroup).and(ACCOUNT.eq(account)));
    }

    public QueryFilter statementBodyFilter(String reportGroup) {
        return REPORT_GROUP.eq(reportGroup).and(ACCOUNT.neq(statementTotalAccount(reportGroup)));
    }

    public Map<String, String> statementSummary(String reportGroup) {
        return findLine(reportGroup, statementTotalAccount(reportGroup))
                .map(total -> Map.of("account", total.getAccount(), "currentValue", total.getCurrentValue(),
                        "priorValue", total.getPriorValue(), "varianceOrBenchmark",
                        total.getVarianceOrBenchmark()))
                .orElseGet(Map::of);
    }

    private static String statementTotalAccount(String reportGroup) {
        return switch (reportGroup) {
            case ASSETS -> "TOTAL ASSETS";
            case LIABILITIES_EQUITY -> "TOTAL LIAB + EQUITY";
            default -> throw new IllegalArgumentException("Not a balance-sheet statement group: " + reportGroup);
        };
    }
}
