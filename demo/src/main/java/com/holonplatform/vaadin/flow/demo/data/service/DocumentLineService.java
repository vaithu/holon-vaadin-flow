package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.vaadin.flow.demo.data.entity.CatalogItem;
import com.holonplatform.vaadin.flow.demo.data.entity.DiscountAgreementConfig;
import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.LineFieldConfig;
import com.holonplatform.vaadin.flow.demo.data.entity.TaxRuleConfig;
import com.holonplatform.core.property.PropertyBox;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.lines.AgreementDiscountPolicy;
import com.iyensoft.vaadin.flow.lines.DiscountAgreement;
import com.iyensoft.vaadin.flow.lines.LineContext;
import com.iyensoft.vaadin.flow.lines.LineEditor;
import com.iyensoft.vaadin.flow.lines.LineEditorBuilder;
import com.iyensoft.vaadin.flow.lines.LineField;
import com.iyensoft.vaadin.flow.lines.LineKeys;
import com.iyensoft.vaadin.flow.lines.LineSchema;
import com.iyensoft.vaadin.flow.lines.LineSchemaProvider;
import com.iyensoft.vaadin.flow.lines.PricingResult;
import com.iyensoft.vaadin.flow.lines.RuleTaxEngine;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * The line items of quotations and sales invoices. The columns, the tax rules, the customer discounts and the item
 * catalog are rows in the configuration tables ({@code line_field}, {@code tax_rule}, {@code discount_agreement},
 * {@code catalog_item}); {@link #editor()} turns them into a line editor, so a new column, tax or discount is new data,
 * not new code. The entered lines are stored as {@link DocumentLine}s.
 */
@Service
@Transactional(readOnly = true)
public class DocumentLineService {

    /** The document values that are columns of {@code document_line}; any other entered value is an attribute. */
    private static final Set<String> COLUMNS = Set.of(LineKeys.ITEM, LineKeys.QUANTITY, LineKeys.RATE,
            LineKeys.DISCOUNT_PCT, LineKeys.TAX_RATE);

    private static final StringProperty TYPE = StringProperty.create("documentType");
    private static final StringProperty NUMBER = StringProperty.create("documentNumber");
    private static final PathProperty<Integer> POSITION = PathProperty.create("position", Integer.class);
    private static final StringProperty COUNTRY = StringProperty.create("country");
    private static final StringProperty NAME = StringProperty.create("name");

    private final Datastore datastore;

    @PersistenceContext
    private EntityManager entityManager;

    public DocumentLineService(Datastore datastore) {
        this.datastore = Objects.requireNonNull(datastore, "datastore");
    }

    /** The currency a country's documents and catalog prices are in. */
    public static String currencyOf(String country) {
        return switch (country == null ? "" : country) {
            case "IN" -> "INR";
            case "US" -> "USD";
            default -> "EUR";
        };
    }

    /**
     * The context a document's lines are configured and priced for.
     *
     * @param documentType  {@link DocumentLine#QUOTATION} or {@link DocumentLine#INVOICE}
     * @param country       ISO country, decides the columns, the taxes, the catalog and the currency
     * @param placeOfSupply {@code INTRA} or {@code INTER} (India), may be {@code null}
     * @param customer      the customer, decides the agreed discounts
     * @param date          the document date, may be {@code null}
     * @return the context
     */
    public static LineContext context(String documentType, String country, String placeOfSupply, String customer,
            java.time.LocalDate date) {
        return LineContext.of(LineContext.DOCUMENT_TYPE, documentType, LineContext.COUNTRY, country,
                LineContext.PLACE_OF_SUPPLY, placeOfSupply, LineContext.CUSTOMER, customer, LineContext.DATE,
                date == null ? null : date.toString(), LineContext.CURRENCY, currencyOf(country));
    }

    /**
     * A line editor configured from the tables: columns, taxes and customer discounts by context, the catalog of the
     * context's country as item list and picker, and the catalog price, tax rate and other item values filled in when
     * an item is picked.
     *
     * @return the builder; the form supplies the context
     */
    /** The configuration tables the line editor reads; they change rarely, so they are kept for a short while. */
    private record Reference(List<LineField> fields, List<com.iyensoft.vaadin.flow.lines.TaxRule> rules,
            List<CatalogItem> catalog, List<DiscountAgreement> agreements) {
    }

    private static final long REFERENCE_TTL_NANOS = 60_000_000_000L;
    private Reference reference;
    private long referenceAt;

    private synchronized Reference reference() {
        long now = System.nanoTime();
        if (reference == null || now - referenceAt > REFERENCE_TTL_NANOS) {
            reference = new Reference(
                    datastore.query(DataTarget.named("linefield")).sort(POSITION.asc())
                            .stream(BeanProjection.of(LineFieldConfig.class)).map(LineFieldConfig::toField).toList(),
                    datastore.query(DataTarget.named("taxrule")).sort(POSITION.asc())
                            .stream(BeanProjection.of(TaxRuleConfig.class)).map(TaxRuleConfig::toRule).toList(),
                    datastore.query(DataTarget.named("catalogitem")).sort(NAME.asc())
                            .stream(BeanProjection.of(CatalogItem.class)).toList(),
                    datastore.query(DataTarget.named("discountagreement"))
                            .stream(BeanProjection.of(DiscountAgreementConfig.class))
                            .map(DiscountAgreementConfig::toAgreement).toList());
            referenceAt = now;
        }
        return reference;
    }

    public LineEditorBuilder editor() {
        Reference ref = reference();
        List<LineField> fields = ref.fields();
        RuleTaxEngine taxes = new RuleTaxEngine(ref.rules());
        List<CatalogItem> catalog = ref.catalog();
        Map<String, String> groups = new LinkedHashMap<>();
        catalog.forEach(item -> groups.put(item.getName(), item.getItemGroup()));
        AgreementDiscountPolicy discounts = new AgreementDiscountPolicy(ref.agreements(), groups::get);

        return LineEditor.builder(LineSchemaProvider.of(fields, taxes), taxes)
                .title("Line items")
                .emptyState("No lines yet", "Add an item, or pick several from the catalog")
                .discountPolicy(discounts)
                .lookup(LineKeys.ITEM, context -> itemsOf(catalog, context).stream().map(CatalogItem::getName).toList())
                .onChange(LineKeys.ITEM, (schema, line) -> fillFromCatalog(catalog, schema, line))
                .itemPicker("Pick items", context -> itemsOf(catalog, context), CatalogItem::getName,
                        item -> UIUtils.formatMoney(item.getRate(), currencyOf(item.getCountry())),
                        CatalogItem::getName)
                .bulkAdd()
                .bulkDelete()
                .requireLines();
    }

    private static List<CatalogItem> itemsOf(List<CatalogItem> catalog, LineContext context) {
        String country = context.get(LineContext.COUNTRY).orElse(null);
        return catalog.stream().filter(item -> item.getCountry().equals(country)).toList();
    }

    private static void fillFromCatalog(List<CatalogItem> catalog, LineSchema schema, PropertyBox line) {
        Object name = schema.get(line, LineKeys.ITEM);
        itemsOf(catalog, schema.context()).stream().filter(item -> item.getName().equals(name)).findFirst()
                .ifPresent(item -> {
                    setIfPresent(schema, line, LineKeys.RATE, item.getRate());
                    setIfPresent(schema, line, LineKeys.TAX_RATE, item.getTaxRate());
                    setIfPresent(schema, line, "hsn", item.getHsn());
                    setIfPresent(schema, line, "unit", item.getUnit());
                    if (schema.get(line, LineKeys.QUANTITY) == null) {
                        setIfPresent(schema, line, LineKeys.QUANTITY, BigDecimal.ONE);
                    }
                });
    }

    private static void setIfPresent(LineSchema schema, PropertyBox line, String key, Object value) {
        if (value != null && schema.field(key).isPresent()) {
            schema.set(line, key, value);
        }
    }

    /**
     * The editor's lines as entities, ready to be saved with their document.
     *
     * @param editor the editor
     * @return one entity per line, with its computed amounts
     */
    public List<DocumentLine> toLines(LineEditor editor) {
        LineSchema schema = editor.getSchema();
        List<DocumentLine> result = new ArrayList<>();
        for (PropertyBox line : editor.getLines()) {
            DocumentLine stored = new DocumentLine();
            Object item = schema.get(line, LineKeys.ITEM);
            stored.setItem(item == null ? "" : item.toString());
            stored.setQuantity(schema.decimal(line, LineKeys.QUANTITY));
            stored.setRate(schema.decimal(line, LineKeys.RATE));
            stored.setDiscountPct((BigDecimal) schema.get(line, LineKeys.DISCOUNT_PCT));
            stored.setTaxRate((BigDecimal) schema.get(line, LineKeys.TAX_RATE));
            stored.setTaxable(schema.decimal(line, LineKeys.TAXABLE));
            stored.setTax(schema.decimal(line, LineKeys.TAX));
            stored.setTotal(schema.decimal(line, LineKeys.TOTAL));
            stored.setAttributes(attributes(schema, line));
            result.add(stored);
        }
        return result;
    }

    private static String attributes(LineSchema schema, PropertyBox line) {
        StringBuilder text = new StringBuilder();
        for (LineField field : schema.columns(true)) {
            Object value = schema.get(line, field.key());
            if (field.isComputed() || COLUMNS.contains(field.key()) || value == null
                    || value.toString().isBlank()) {
                continue;
            }
            text.append(field.key()).append('=').append(value.toString().replace('\n', ' ')).append('\n');
        }
        return text.isEmpty() ? null : text.toString();
    }

    /**
     * @param attributes the stored attributes
     * @return the values by key, in stored order
     */
    public static Map<String, String> attributes(String attributes) {
        Map<String, String> map = new LinkedHashMap<>();
        if (attributes != null) {
            for (String entry : attributes.split("\n")) {
                int eq = entry.indexOf('=');
                if (eq > 0) {
                    map.put(entry.substring(0, eq), entry.substring(eq + 1));
                }
            }
        }
        return map;
    }

    /**
     * @param result the totals
     * @return the line and document discounts as one percent of the gross, zero without a gross
     */
    public static BigDecimal discountPercent(PricingResult result) {
        return percentOf(result.lineDiscount().add(result.documentDiscount()), result.gross());
    }

    /**
     * @param result the totals
     * @return the tax as a percent of the taxable value, zero without one
     */
    public static BigDecimal taxPercent(PricingResult result) {
        return percentOf(result.tax(), result.taxable());
    }

    private static BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? BigDecimal.ZERO
                : part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP);
    }

    /**
     * The stored lines of a document in a read-only line editor: the columns, taxes and totals of the document's
     * context, as when it was entered.
     *
     * @param context the document context, see {@link #context}
     * @param stored  the stored lines, see {@link #lines(String, String)}
     * @return the editor
     */
    public LineEditor viewer(LineContext context, List<DocumentLine> stored) {
        LineEditor editor = editor().readOnly().context(context)
                .emptyState("No lines", "This document has no line items").build();
        LineSchema schema = editor.getSchema();
        editor.setLines(stored.stream().map(line -> toLine(schema, line)).toList());
        return editor;
    }

    /**
     * Fills a line editor with the stored lines of a document, so the document can be edited again.
     *
     * @param editor the editor of the document's form
     * @param stored the stored lines, see {@link #lines(String, String)}
     */
    public void load(LineEditor editor, List<DocumentLine> stored) {
        LineSchema schema = editor.getSchema();
        editor.setLines(stored.stream().map(line -> toLine(schema, line)).toList());
    }

    private static PropertyBox toLine(LineSchema schema, DocumentLine stored) {
        PropertyBox line = schema.newLine();
        schema.setText(line, LineKeys.ITEM, stored.getItem());
        schema.setText(line, LineKeys.QUANTITY, plain(stored.getQuantity()));
        schema.setText(line, LineKeys.RATE, plain(stored.getRate()));
        schema.setText(line, LineKeys.DISCOUNT_PCT, plain(stored.getDiscountPct()));
        schema.setText(line, LineKeys.TAX_RATE, plain(stored.getTaxRate()));
        attributes(stored.getAttributes()).forEach((key, value) -> schema.setText(line, key, value));
        return line;
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    /**
     * @param documentType {@link DocumentLine#QUOTATION} or {@link DocumentLine#INVOICE}
     * @param number       the document number
     * @return the stored lines in order
     */
    public List<DocumentLine> lines(String documentType, String number) {
        return datastore.query(DataTarget.named("documentline")).filter(TYPE.eq(documentType).and(NUMBER.eq(number)))
                .sort(POSITION.asc()).stream(BeanProjection.of(DocumentLine.class)).toList();
    }

    /**
     * Replaces the stored lines of a document; runs in the caller's transaction.
     *
     * @param documentType the document type
     * @param number       the document number
     * @param lines        the new lines
     */
    @Transactional
    public void replace(String documentType, String number, List<DocumentLine> lines) {
        entityManager.createQuery("delete from documentline l where l.documentType = :type and l.documentNumber = :number")
                .setParameter("type", documentType).setParameter("number", number).executeUpdate();
        int position = 1;
        for (DocumentLine line : lines) {
            line.setId(null);
            line.setDocumentType(documentType);
            line.setDocumentNumber(number);
            line.setPosition(position++);
            entityManager.persist(line);
        }
    }

    /**
     * @param country an ISO country
     * @return the catalog of the country
     */
    public List<CatalogItem> catalog(String country) {
        return datastore.query(DataTarget.named("catalogitem")).filter(COUNTRY.eq(country)).sort(NAME.asc())
                .stream(BeanProjection.of(CatalogItem.class)).toList();
    }
}
