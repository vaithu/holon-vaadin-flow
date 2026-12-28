package com.iyensoft.vaadin.flow.lines;

/**
 * Keys of the line values the pricing procedure reads and writes. Every {@link LineSchema} contains them, shown or
 * not, so pricing always works and the computed values are stored with the line.
 */
public final class LineKeys {

    /** Item reference (input). */
    public static final String ITEM = "item";
    /** Quantity (input). */
    public static final String QUANTITY = "quantity";
    /** Unit price (input). */
    public static final String RATE = "rate";
    /** Line discount in percent (input). */
    public static final String DISCOUNT_PCT = "discountPct";
    /** Tax rate in percent (input), read by {@link RuleTaxEngine}. */
    public static final String TAX_RATE = "taxRate";

    /** Quantity × rate. */
    public static final String GROSS = "gross";
    /** Line discount amount. */
    public static final String LINE_DISCOUNT = "lineDiscount";
    /** Gross − line discount. */
    public static final String NET = "net";
    /** This line's share of the document discount. */
    public static final String DOCUMENT_DISCOUNT = "documentDiscount";
    /** Net − document discount share: the tax base. */
    public static final String TAXABLE = "taxable";
    /**
     * Sum of the line's taxes. A configured field with this key is expanded into one column per active tax component.
     */
    public static final String TAX = "tax";
    /** Taxable + tax. */
    public static final String TOTAL = "total";

    /** Prefix of the per-component tax keys, e.g. {@code tax_CGST}. */
    public static final String TAX_PREFIX = "tax_";

    private LineKeys() {
    }

    /**
     * @param componentCode a tax component code
     * @return the line key holding that component's amount
     */
    public static String tax(String componentCode) {
        return TAX_PREFIX + componentCode;
    }
}
