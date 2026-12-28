package com.iyensoft.vaadin.flow.lines;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A discount agreed with a customer, typically one row of a {@code discount_agreement} table. A line agreement can
 * be limited to one item or one item group; without either it covers every item.
 *
 * @param customer  the customer identifier, matched against {@link LineContext#CUSTOMER}
 * @param scope     per line or on the whole document
 * @param item      the item it is limited to, or {@code null}
 * @param itemGroup the item group it is limited to, or {@code null}
 * @param percent   the discount percent
 * @param validFrom first valid day, or {@code null}
 * @param validTo   last valid day, or {@code null}
 */
public record DiscountAgreement(String customer, Scope scope, String item, String itemGroup, BigDecimal percent,
        LocalDate validFrom, LocalDate validTo) {

    /** Where the discount applies. */
    public enum Scope {
        LINE, DOCUMENT
    }

    public DiscountAgreement {
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(percent, "percent");
    }

    /**
     * @param customer the customer
     * @param percent  the percent
     * @return a line agreement covering every item
     */
    public static DiscountAgreement line(String customer, String percent) {
        return new DiscountAgreement(customer, Scope.LINE, null, null, new BigDecimal(percent), null, null);
    }

    /**
     * @param customer the customer
     * @param percent  the percent
     * @return a document agreement
     */
    public static DiscountAgreement document(String customer, String percent) {
        return new DiscountAgreement(customer, Scope.DOCUMENT, null, null, new BigDecimal(percent), null, null);
    }

    /**
     * @param item the item
     * @return a copy limited to the item
     */
    public DiscountAgreement forItem(String item) {
        return new DiscountAgreement(customer, scope, item, itemGroup, percent, validFrom, validTo);
    }

    /**
     * @param group the item group
     * @return a copy limited to the group
     */
    public DiscountAgreement forGroup(String group) {
        return new DiscountAgreement(customer, scope, item, group, percent, validFrom, validTo);
    }

    /**
     * @param from first valid day, or {@code null}
     * @param to   last valid day, or {@code null}
     * @return a copy with the validity period
     */
    public DiscountAgreement valid(LocalDate from, LocalDate to) {
        return new DiscountAgreement(customer, scope, item, itemGroup, percent, from, to);
    }

    /**
     * @param day a day
     * @return true when valid on that day
     */
    public boolean isValidOn(LocalDate day) {
        return (validFrom == null || !day.isBefore(validFrom)) && (validTo == null || !day.isAfter(validTo));
    }
}
