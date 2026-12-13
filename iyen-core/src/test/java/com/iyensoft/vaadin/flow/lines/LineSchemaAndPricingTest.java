package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.iyensoft.vaadin.flow.lines.LineField.Type.DECIMAL;
import static com.iyensoft.vaadin.flow.lines.LineField.Type.LOOKUP;
import static com.iyensoft.vaadin.flow.lines.LineField.Type.MONEY;
import static com.iyensoft.vaadin.flow.lines.LineField.Type.PERCENT;
import static com.iyensoft.vaadin.flow.lines.LineField.Type.TEXT;
import static org.assertj.core.api.Assertions.assertThat;

class LineSchemaAndPricingTest {

    static final List<LineField> FIELDS = List.of(
            LineField.input(LineKeys.ITEM, "Item", LOOKUP).order(10).asRequired(),
            LineField.input("hsn", "HSN/SAC", TEXT).order(20).when(LineContext.COUNTRY, "IN"),
            LineField.input(LineKeys.TAX_RATE, "Tax rate", PERCENT).order(30),
            LineField.input(LineKeys.TAX_RATE, "GST Rate", PERCENT).order(30).when(LineContext.COUNTRY, "IN"),
            LineField.input(LineKeys.TAX_RATE, "VAT Rate", PERCENT).order(30).when(LineContext.COUNTRY, "DE"),
            LineField.input(LineKeys.QUANTITY, "Quantity", DECIMAL).order(40),
            LineField.input("unit", "Unit", TEXT).order(45).when(LineContext.COUNTRY, "DE"),
            LineField.input(LineKeys.RATE, "Rate", MONEY).order(50),
            LineField.input(LineKeys.DISCOUNT_PCT, "Disc. %", PERCENT).order(55),
            LineField.computed(LineKeys.NET, "Amount", MONEY).order(70),
            LineField.computed(LineKeys.TAXABLE, "Taxable", MONEY).order(75),
            LineField.computed(LineKeys.TAX, "Tax", MONEY).order(80),
            LineField.computed(LineKeys.TOTAL, "Total", MONEY).order(90),
            LineField.input("description", "Description", TEXT).order(100).asDetail(),
            LineField.input("poRef", "PO line ref", TEXT).order(110).asDetail()
                    .when(LineContext.DOCUMENT_TYPE, "INVOICE"));

    static final RuleTaxEngine TAXES = new RuleTaxEngine(List.of(
            TaxRule.of("CGST", "CGST", "0.5").when(LineContext.COUNTRY, "IN")
                    .when(LineContext.PLACE_OF_SUPPLY, "INTRA"),
            TaxRule.of("SGST", "SGST", "0.5").when(LineContext.COUNTRY, "IN")
                    .when(LineContext.PLACE_OF_SUPPLY, "INTRA"),
            TaxRule.of("IGST", "IGST", "1").when(LineContext.COUNTRY, "IN")
                    .when(LineContext.PLACE_OF_SUPPLY, "INTER"),
            TaxRule.of("VAT", "VAT", "1").when(LineContext.COUNTRY, "DE")));

    static final LineSchemaProvider PROVIDER = LineSchemaProvider.of(FIELDS, TAXES);

    static final LineContext INDIA = LineContext.of(LineContext.COUNTRY, "IN",
            LineContext.DOCUMENT_TYPE, "QUOTATION", LineContext.PLACE_OF_SUPPLY, "INTRA",
            LineContext.CUSTOMER, "kumar", LineContext.DATE, "2026-11-26");

    private static List<String> keys(List<LineField> fields) {
        return fields.stream().map(LineField::key).toList();
    }

    static PropertyBox line(LineSchema schema, String item, String qty, String rate, String disc,
            String taxRate) {
        PropertyBox line = schema.newLine();
        schema.set(line, LineKeys.ITEM, item);
        schema.set(line, LineKeys.QUANTITY, new BigDecimal(qty));
        schema.set(line, LineKeys.RATE, new BigDecimal(rate));
        schema.set(line, LineKeys.DISCOUNT_PCT, disc == null ? null : new BigDecimal(disc));
        schema.set(line, LineKeys.TAX_RATE, new BigDecimal(taxRate));
        return line;
    }

    @Test
    void resolve_india_quotation_picksCountryFieldsAndExpandsTaxComponents() {
        LineSchema schema = PROVIDER.resolve(INDIA);

        assertThat(keys(schema.columns(false))).containsExactly("item", "hsn", "taxRate", "quantity", "rate",
                "discountPct", "net", "taxable", "tax_CGST", "tax_SGST", "total");
        assertThat(keys(schema.columns(true))).endsWith("total", "description");
        assertThat(schema.field("taxRate")).get().extracting(LineField::label).isEqualTo("GST Rate");
        assertThat(schema.field("tax_CGST")).get().extracting(LineField::label).isEqualTo("CGST");
        assertThat(schema.property("taxRate")).get()
                .satisfies(p -> assertThat(p.getConfiguration().getParameter(LineField.CONFIG)).isPresent());
    }

    @Test
    void resolve_germany_invoice_usesVatAndInvoiceOnlyField() {
        LineSchema schema = PROVIDER.resolve(LineContext.of(LineContext.COUNTRY, "DE",
                LineContext.DOCUMENT_TYPE, "INVOICE"));

        assertThat(keys(schema.columns(false))).containsExactly("item", "taxRate", "quantity", "unit", "rate",
                "discountPct", "net", "taxable", "tax_VAT", "total");
        assertThat(keys(schema.columns(true))).endsWith("description", "poRef");
        assertThat(schema.field("taxRate")).get().extracting(LineField::label).isEqualTo("VAT Rate");
    }

    @Test
    void resolve_unknownCountry_fallsBackToGenericFieldsWithoutTax() {
        LineSchema schema = PROVIDER.resolve(LineContext.of(LineContext.COUNTRY, "US"));

        assertThat(schema.field("taxRate")).get().extracting(LineField::label).isEqualTo("Tax rate");
        assertThat(schema.taxComponents()).isEmpty();
        assertThat(keys(schema.columns(false))).doesNotContain("hsn", "tax_VAT");
    }

    @Test
    void schema_alwaysContainsStandardKeys_evenWhenNotConfigured() {
        LineSchema schema = LineSchema.resolve(List.of(), LineContext.of(), List.of());

        assertThat(schema.columns()).isEmpty();
        assertThat(schema.property(LineKeys.GROSS)).isPresent();
        assertThat(schema.property(LineKeys.QUANTITY, BigDecimal.class)).isNotNull();
    }

    @Test
    void adopt_keepsMatchingValuesWhenContextChanges() {
        LineSchema india = PROVIDER.resolve(INDIA);
        PropertyBox line = line(india, "laptop", "2", "68000", "5", "18");
        india.set(line, "hsn", "8471");

        LineSchema germany = PROVIDER.resolve(LineContext.of(LineContext.COUNTRY, "DE"));
        PropertyBox moved = germany.adopt(line);

        assertThat(germany.get(moved, LineKeys.ITEM)).isEqualTo("laptop");
        assertThat(germany.decimal(moved, LineKeys.QUANTITY)).isEqualByComparingTo("2");
        assertThat(germany.property("hsn")).isEmpty();
    }

    @Test
    void price_spreadsDocumentDiscountBeforeTax_matchesMockup() {
        LineSchema schema = PROVIDER.resolve(INDIA);
        List<PropertyBox> lines = List.of(
                line(schema, "web", "1", "45000", "10", "18"),
                line(schema, "laptop", "2", "68000", "5", "18"),
                line(schema, "manual", "10", "400", "2", "5"));

        PricingResult result = new PricingProcedure(TAXES).price(schema, lines,
                DocumentDiscount.percent(new BigDecimal("5")));

        assertThat(result.gross()).isEqualByComparingTo("185000");
        assertThat(result.lineDiscount()).isEqualByComparingTo("11380");
        assertThat(result.net()).isEqualByComparingTo("173620");
        assertThat(result.documentDiscount()).isEqualByComparingTo("8681");
        assertThat(result.taxable()).isEqualByComparingTo("164939");
        assertThat(result.taxes()).containsExactly(
                Map.entry(new TaxComponent("CGST", "CGST"), new BigDecimal("14602.45")),
                Map.entry(new TaxComponent("SGST", "SGST"), new BigDecimal("14602.45")));
        assertThat(result.total()).isEqualByComparingTo("194143.90");

        assertThat(schema.decimal(lines.get(0), LineKeys.DOCUMENT_DISCOUNT)).isEqualByComparingTo("2025");
        assertThat(schema.decimal(lines.get(0), LineKeys.TAXABLE)).isEqualByComparingTo("38475");
        assertThat(schema.decimal(lines.get(0), LineKeys.tax("CGST"))).isEqualByComparingTo("3462.75");
        assertThat(schema.decimal(lines.get(2), LineKeys.tax("SGST"))).isEqualByComparingTo("93.10");
        assertThat(schema.decimal(lines.get(0), LineKeys.TOTAL)).isEqualByComparingTo("45400.50");
    }

    @Test
    void price_roundingRemainderGoesToLargestLine() {
        LineSchema schema = PROVIDER.resolve(LineContext.of(LineContext.COUNTRY, "US"));
        List<PropertyBox> lines = List.of(
                line(schema, "a", "1", "100", null, "0"),
                line(schema, "b", "1", "100", null, "0"),
                line(schema, "c", "1", "100", null, "0"));

        PricingResult result = new PricingProcedure(TaxEngine.none()).price(schema, lines,
                DocumentDiscount.amount(new BigDecimal("50")));

        BigDecimal sum = lines.stream().map(l -> schema.decimal(l, LineKeys.DOCUMENT_DISCOUNT))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo("50");
        assertThat(result.documentDiscount()).isEqualByComparingTo("50");
        // 3 × 16.67 = 50.01, so the largest line (the first on a tie) gives back the cent
        assertThat(schema.decimal(lines.get(0), LineKeys.DOCUMENT_DISCOUNT)).isEqualByComparingTo("16.66");
        assertThat(schema.decimal(lines.get(1), LineKeys.DOCUMENT_DISCOUNT)).isEqualByComparingTo("16.67");
        assertThat(result.total()).isEqualByComparingTo("250");
    }

    @Test
    void price_documentDiscountNeverExceedsNet_andInterStateUsesIgst() {
        LineSchema schema = PROVIDER.resolve(INDIA.with(LineContext.PLACE_OF_SUPPLY, "INTER"));
        List<PropertyBox> lines = List.of(line(schema, "a", "1", "50", null, "18"));

        PricingResult result = new PricingProcedure(TAXES).price(schema, lines,
                DocumentDiscount.amount(new BigDecimal("80")));

        assertThat(keys(schema.columns(false))).contains("tax_IGST").doesNotContain("tax_CGST");
        assertThat(result.documentDiscount()).isEqualByComparingTo("50");
        assertThat(result.total()).isEqualByComparingTo("0");
    }

    @Test
    void agreements_mostSpecificLineAgreementWins_andDocumentAgreementApplies() {
        AgreementDiscountPolicy policy = new AgreementDiscountPolicy(List.of(
                DiscountAgreement.line("kumar", "10").forItem("web"),
                DiscountAgreement.line("kumar", "5").forGroup("Hardware"),
                DiscountAgreement.line("kumar", "2"),
                DiscountAgreement.line("kumar", "50").valid(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 12, 31)),
                DiscountAgreement.document("kumar", "5"),
                DiscountAgreement.document("tremblay", "3")),
                item -> "laptop".equals(item) ? "Hardware" : null);
        LineSchema schema = PROVIDER.resolve(INDIA);

        assertThat(policy.applyTo(schema, line(schema, "web", "1", "1", null, "0"))).isEqualByComparingTo("10");
        assertThat(policy.applyTo(schema, line(schema, "laptop", "1", "1", null, "0"))).isEqualByComparingTo("5");
        PropertyBox manual = line(schema, "manual", "1", "1", "7", "0");
        assertThat(policy.applyTo(schema, manual)).isEqualByComparingTo("2");
        assertThat(schema.decimal(manual, LineKeys.DISCOUNT_PCT)).isEqualByComparingTo("2");
        assertThat(policy.document(INDIA)).contains(DocumentDiscount.percent(new BigDecimal("5")));

        LineSchema walkIn = PROVIDER.resolve(INDIA.with(LineContext.CUSTOMER, null));
        assertThat(policy.linePercent(walkIn, line(walkIn, "web", "1", "1", null, "0"))).isEmpty();
        assertThat(policy.document(walkIn.context())).isEmpty();
    }

    @Test
    void conditionsAreParsedFromConfigurationText() {
        Map<String, java.util.Set<String>> when = LineContext.conditions(" country = IN, DE ; placeOfSupply=INTRA ");

        assertThat(when).containsOnlyKeys("country", "placeOfSupply");
        assertThat(when.get("country")).containsExactlyInAnyOrder("IN", "DE");
        assertThat(LineContext.of(LineContext.COUNTRY, "DE", LineContext.PLACE_OF_SUPPLY, "INTRA").matches(when))
                .isTrue();
        assertThat(LineContext.of(LineContext.COUNTRY, "US").matches(when)).isFalse();
        assertThat(LineContext.conditions("  ")).isEmpty();
        assertThat(LineContext.conditions(null)).isEmpty();
        org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
                .isThrownBy(() -> LineContext.conditions("country"));
    }
}
