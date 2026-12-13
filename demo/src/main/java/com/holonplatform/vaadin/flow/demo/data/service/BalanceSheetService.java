package com.holonplatform.vaadin.flow.demo.data.service;

import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.BalanceSheetLine;

@Service
public class BalanceSheetService extends EntityService<BalanceSheetLine> {

    public static final StringProperty REPORT_GROUP = StringProperty.create("reportGroup");
    public static final StringProperty ACCOUNT = StringProperty.create("account");
    public static final StringProperty CODE = StringProperty.create("code");
    public static final StringProperty FORMULA = StringProperty.create("formula");
    public static final PathProperty<Integer> POSITION = PathProperty.create("position", Integer.class);

    public static final String ASSETS = "ASSETS";
    public static final String LIABILITIES_EQUITY = "LIABILITIES_EQUITY";
    public static final String RATIOS = "RATIOS";

    private static final DataTarget<?> TARGET = DataTarget.named("crmbalancesheetline");

    public BalanceSheetService(Datastore datastore) {
        super(datastore, BalanceSheetLine.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return POSITION.asc();
    }

    @Override
    protected QueryFilter search(String text) {
        return ACCOUNT.containsIgnoreCase(text).or(CODE.containsIgnoreCase(text))
                .or(FORMULA.containsIgnoreCase(text));
    }

    public Optional<BalanceSheetLine> findLine(String reportGroup, String account) {
        try (var rows = datastore.query(TARGET)
                .filter(REPORT_GROUP.eq(reportGroup).and(ACCOUNT.eq(account)))
                .restrict(1, 0)
                .stream(BeanProjection.of(BalanceSheetLine.class))) {
            return rows.findFirst();
        }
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
