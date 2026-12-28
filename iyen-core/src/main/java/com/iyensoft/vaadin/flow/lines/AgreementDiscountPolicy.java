package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * A {@link DiscountPolicy} over {@link DiscountAgreement}s. For a line the most specific valid agreement of the
 * customer wins: item, then item group, then all items; on a tie, the first listed.
 */
public class AgreementDiscountPolicy implements DiscountPolicy {

    private final List<DiscountAgreement> agreements;
    private final Function<String, String> groupOfItem;

    /**
     * @param agreements  the agreements
     * @param groupOfItem returns the group of an item identifier, or {@code null}
     */
    public AgreementDiscountPolicy(List<DiscountAgreement> agreements, Function<String, String> groupOfItem) {
        this.agreements = List.copyOf(agreements);
        this.groupOfItem = groupOfItem == null ? item -> null : groupOfItem;
    }

    @Override
    public Optional<BigDecimal> linePercent(LineSchema schema, PropertyBox line) {
        Optional<String> customer = schema.context().get(LineContext.CUSTOMER);
        if (customer.isEmpty()) {
            return Optional.empty();
        }
        LocalDate day = schema.context().date();
        Object itemValue = schema.get(line, LineKeys.ITEM);
        String item = itemValue == null ? null : itemValue.toString();
        String group = item == null ? null : groupOfItem.apply(item);

        DiscountAgreement best = null;
        int bestRank = 0;
        for (DiscountAgreement agreement : agreements) {
            if (agreement.scope() != DiscountAgreement.Scope.LINE || !agreement.customer().equals(customer.get())
                    || !agreement.isValidOn(day)) {
                continue;
            }
            int rank = rank(agreement, item, group);
            if (rank > bestRank) {
                best = agreement;
                bestRank = rank;
            }
        }
        return Optional.ofNullable(best).map(DiscountAgreement::percent);
    }

    private static int rank(DiscountAgreement agreement, String item, String group) {
        if (agreement.item() != null) {
            return Objects.equals(agreement.item(), item) ? 3 : 0;
        }
        if (agreement.itemGroup() != null) {
            return Objects.equals(agreement.itemGroup(), group) ? 2 : 0;
        }
        return 1;
    }

    @Override
    public Optional<DocumentDiscount> document(LineContext context) {
        Optional<String> customer = context.get(LineContext.CUSTOMER);
        LocalDate day = context.date();
        return customer.flatMap(c -> agreements.stream()
                .filter(a -> a.scope() == DiscountAgreement.Scope.DOCUMENT && a.customer().equals(c)
                        && a.isValidOn(day))
                .findFirst()
                .map(a -> DocumentDiscount.percent(a.percent())));
    }
}
