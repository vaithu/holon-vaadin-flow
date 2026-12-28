package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.vaadin.flow.components.HasComponent;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.LineItemEditor;
import com.iyensoft.vaadin.flow.components.TotalsCard;
import com.iyensoft.vaadin.flow.components.TotalsRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.LitRenderer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Editable document lines whose columns, taxes and discounts come from a {@link LineSchema}: the same component edits
 * quotation, invoice or order lines of any country. The application declares the fields once (usually in a table);
 * changing the {@link LineContext} (country, document type, place of supply, customer…) swaps the columns and keeps
 * the entered values.
 *
 * <p>Input fields become editable cells chosen by {@link LineField.Type}; computed fields become read-only amounts
 * that a {@link PricingProcedure} refreshes in place after every edit. The footer shows the document totals.
 *
 * <pre>{@code
 * LineEditor lines = LineEditor.builder(LineSchemaProvider.of(fields, taxes), taxes)
 *     .context(LineContext.of(COUNTRY, "IN", CURRENCY, "INR"))
 *     .discountPolicy(agreements)
 *     .lookup(LineKeys.ITEM, ctx -> itemCodes())
 *     .onChange(LineKeys.ITEM, (schema, line) -> schema.set(line, LineKeys.RATE, priceOf(line)))
 *     .build();
 * }</pre>
 */
public class LineEditor extends Composite<Div> implements HasComponent, HasSize {

    private final LineItemEditor<PropertyBox> editor = new LineItemEditor<>(PropertyBox.class);
    private final LineSchemaProvider schemaProvider;
    private final PricingProcedure pricing;
    private final Map<String, Function<LineContext, Collection<String>>> lookups = new HashMap<>();
    /** Offers the picker the catalog of the current context; set by the builder. */
    private Runnable pickerRefresh;
    private final Map<String, List<BiConsumer<LineSchema, PropertyBox>>> valueListeners = new HashMap<>();
    private final Map<PropertyBox, List<Runnable>> cellUpdaters = new IdentityHashMap<>();
    private final Map<PropertyBox, BigDecimal> agreedPercents = new IdentityHashMap<>();
    private final List<Consumer<PricingResult>> resultListeners = new ArrayList<>();
    /** The one footer card, updated in place, and its rows by id. */
    private TotalsCard totalsCard;
    private final Map<String, TotalsRow> totalsRows = new HashMap<>();

    private DiscountPolicy discountPolicy = DiscountPolicy.none();
    private String defaultCurrency;
    private LineSchema schema;
    private DocumentDiscount documentDiscount = DocumentDiscount.none();
    private boolean documentDiscountChanged;
    private boolean linesRequired;
    private boolean readOnly;
    /** Whether the current user holds a permission; every column is shown and editable by default. */
    private SerializablePredicate<String> permissions = p -> AccessPolicy.current().permits(p);
    private PricingResult result;

    /**
     * @param schemaProvider resolves the schema of a context
     * @param pricing        computes amounts and taxes
     */
    public LineEditor(LineSchemaProvider schemaProvider, PricingProcedure pricing) {
        this.schemaProvider = Objects.requireNonNull(schemaProvider, "schemaProvider");
        this.pricing = Objects.requireNonNull(pricing, "pricing");
        getContent().addClassName(CssClasses.CLASS_LINE_EDITOR);
        getContent().add(editor);
        editor.setFooter(this::footer);
        editor.setOnChangeListener(lines -> resultListeners.forEach(l -> l.accept(result)));
        editor.setMobileCard(
                line -> visible(LineKeys.ITEM) ? text(line, LineKeys.ITEM) : "",
                line -> {
                    String quantity = visible(LineKeys.QUANTITY)
                            ? UIUtils.formatDecimal(schema.decimal(line, LineKeys.QUANTITY)) : "";
                    String rate = visible(LineKeys.RATE) ? money(schema.decimal(line, LineKeys.RATE)) : "";
                    return quantity.isEmpty() || rate.isEmpty() ? quantity + rate : quantity + " × " + rate;
                },
                line -> visible(LineKeys.TOTAL) ? money(schema.decimal(line, LineKeys.TOTAL)) : "");
    }

    /**
     * @param schemaProvider resolves the schema of a context
     * @param taxEngine      computes the taxes
     * @return a new builder
     */
    public static LineEditorBuilder builder(LineSchemaProvider schemaProvider, TaxEngine taxEngine) {
        return new LineEditorBuilder(new LineEditor(schemaProvider, new PricingProcedure(taxEngine)));
    }

    // ── Context and schema ───────────────────────────────────────────────────

    /**
     * Resolves the schema of the context and shows its columns. Entered values whose field still exists are kept.
     *
     * @param context the document context
     */
    public void setContext(LineContext context) {
        setSchema(schemaProvider.resolve(Objects.requireNonNull(context, "context")));
    }

    /** @return the current context */
    public LineContext getContext() {
        return schema == null ? null : schema.context();
    }

    /**
     * Shows the columns of the schema and converts the current lines to it.
     *
     * @param newSchema the schema
     */
    public void setSchema(LineSchema newSchema) {
        Objects.requireNonNull(newSchema, "schema");
        List<PropertyBox> adopted = editor.getRows().stream().map(newSchema::adopt).toList();
        boolean customerChanged = schema == null || !Objects.equals(
                schema.context().get(LineContext.CUSTOMER), newSchema.context().get(LineContext.CUSTOMER));
        boolean sameColumns = schema != null && schema.columns(true).equals(newSchema.columns(true));
        this.schema = newSchema;
        cellUpdaters.clear();
        agreedPercents.clear();
        if (!documentDiscountChanged || customerChanged) {
            documentDiscount = discountPolicy.document(newSchema.context()).orElse(DocumentDiscount.none());
            documentDiscountChanged = false;
        }
        editor.setRows(List.of());
        editor.setRowFactory(newSchema::newLine);
        editor.setRowCopier(this::copyLine);
        if (!sameColumns) {
            editor.setColumns(columns(newSchema));
        }
        if (pickerRefresh != null) {
            pickerRefresh.run();
        }
        adopted.forEach(line -> agreedPercents.put(line, discountPolicy.linePercent(newSchema, line).orElse(null)));
        editor.setRows(adopted);
    }

    /** @return the current schema */
    public LineSchema getSchema() {
        return schema;
    }

    /** Copies a line for Ctrl/⌘+D, keeping its agreed discount. */
    private PropertyBox copyLine(PropertyBox line) {
        PropertyBox copy = schema.adopt(line);
        agreedPercents.put(copy, agreedPercents.get(line));
        return copy;
    }

    // ── Lines and totals ─────────────────────────────────────────────────────

    /** @return the current lines, with every computed value up to date */
    public List<PropertyBox> getLines() {
        return editor.getRows();
    }

    /**
     * Replaces the lines, e.g. when a stored document is opened.
     *
     * @param lines the lines, of any property set: values are copied by key
     */
    public void setLines(List<PropertyBox> lines) {
        requireSchema();
        cellUpdaters.clear();
        agreedPercents.clear();
        List<PropertyBox> adopted = lines == null ? List.of() : lines.stream().map(schema::adopt).toList();
        adopted.forEach(line -> agreedPercents.put(line, discountPolicy.linePercent(schema, line).orElse(null)));
        editor.setRows(adopted);
    }

    /** @return the totals of the current lines */
    public PricingResult getResult() {
        return result;
    }

    /** @return the discount on the whole document */
    public DocumentDiscount getDocumentDiscount() {
        return documentDiscount;
    }

    /**
     * Sets the discount on the whole document, replacing the one agreed with the customer.
     *
     * @param discount the discount, {@code null} for none
     */
    public void setDocumentDiscount(DocumentDiscount discount) {
        this.documentDiscount = discount == null ? DocumentDiscount.none() : discount;
        this.documentDiscountChanged = true;
        editor.refreshSummary();
    }

    /**
     * @param listener called with the new totals after every change
     */
    public void addResultListener(Consumer<PricingResult> listener) {
        resultListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /** @return the underlying generic editor, e.g. to set its title, empty state or row cap */
    public LineItemEditor<PropertyBox> getEditor() {
        return editor;
    }

    /**
     * Checks the lines before the document is saved: required cells, and at least one line when
     * {@linkplain LineEditorBuilder#requireLines() required}. Invalid cells show their message.
     *
     * @return the problems, empty when the lines can be saved
     */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (linesRequired && editor.getRows().isEmpty()) {
            errors.add(label("Add at least one line", "line_editor.no_lines"));
        }
        errors.addAll(editor.validateRows());
        return errors;
    }

    void setLinesRequired(boolean required) {
        this.linesRequired = required;
    }

    /**
     * Shows the lines as values, e.g. a stored document in its detail view: every field is a formatted value, and the
     * lines can't be added, removed or edited. The totals are still computed and shown.
     *
     * @param readOnly whether the lines can't be changed
     */
    public void setReadOnly(boolean readOnly) {
        if (readOnly == this.readOnly) {
            return;
        }
        this.readOnly = readOnly;
        getContent().getClassNames().set("line-editor-read-only", readOnly);
        cellUpdaters.clear();
        if (schema != null) {
            editor.setColumns(columns(schema));
        }
        editor.setReadOnly(readOnly);
    }

    /** @return whether the lines can't be changed */
    public boolean isReadOnly() {
        return readOnly;
    }

    /**
     * Sets who may see and change each column, from the fields' {@link LineField#visibleTo() visibleTo} and
     * {@link LineField#editableBy() editableBy} permissions. A hidden column is never sent to the browser, and so are
     * its totals rows; a column the user may see but not change shows its value without an input. Hidden values are
     * still priced, e.g. an agreed discount the user can't see is still deducted.
     *
     * @param permissions answers whether the current user holds a permission, e.g. {@code authContext::isPermitted};
     *                    {@code null} to show and allow everything
     */
    public void setPermissions(SerializablePredicate<String> permissions) {
        this.permissions = permissions == null ? permission -> true : permissions;
        cellUpdaters.clear();
        if (schema != null) {
            editor.setColumns(columns(schema));
            editor.refreshSummary();
        }
    }

    /** @return whether the current user may see the value of the key; keys without a field are visible */
    private boolean visible(String key) {
        return schema == null || schema.field(key).map(f -> f.isVisibleTo(permissions)).orElse(true);
    }

    /** @return whether the user may see the line discount: both its percentage and its amount */
    private boolean lineDiscountVisible() {
        return visible(LineKeys.DISCOUNT_PCT) && visible(LineKeys.LINE_DISCOUNT);
    }

    @Override
    public Component getComponent() {
        return this;
    }

    // ── Configuration used by the builder ────────────────────────────────────

    void setDiscountPolicy(DiscountPolicy policy) {
        this.discountPolicy = policy == null ? DiscountPolicy.none() : policy;
    }

    void setDefaultCurrency(String currency) {
        this.defaultCurrency = currency;
    }

    void addLookup(String key, Function<LineContext, Collection<String>> items) {
        lookups.put(key, items);
    }

    void addValueListener(String key, BiConsumer<LineSchema, PropertyBox> listener) {
        valueListeners.computeIfAbsent(key, k -> new ArrayList<>()).add(listener);
    }

    // ── Columns ──────────────────────────────────────────────────────────────

    private List<LineItemEditor.Column<PropertyBox>> columns(LineSchema forSchema) {
        List<LineItemEditor.Column<PropertyBox>> list = new ArrayList<>();
        for (LineField field : forSchema.columns(true)) {
            if (!field.isVisibleTo(permissions)) {
                continue;
            }
            boolean editable = !readOnly && field.isEditableBy(permissions);
            LineItemEditor.Column<PropertyBox> column = LineItemEditor.Column.of(field.key(), field.label(),
                    line -> editable ? inputCell(field, line) : computedCell(field, line));
            if (field.width() != null) {
                column.width(field.width());
            } else if (field.type() == LineField.Type.TEXT || field.type() == LineField.Type.LOOKUP) {
                column.flexGrow(2);
            }
            if (field.detail()) {
                column.detail();
            }
            if (readOnly) {
                column.lit(litCell(field));
            }
            if (field.required() && editable) {
                String message = message("{0} is required", "line_editor.required",
                        field.label());
                column.required(line -> schema.get(line, field.key()) != null, message);
            }
            list.add(column);
        }
        return list;
    }

    private Component inputCell(LineField field, PropertyBox line) {
        Object value = schema.get(line, field.key());
        HasValue<?, ?> input = switch (field.type()) {
            case LOOKUP -> {
                ComboBox<String> combo = new ComboBox<>();
                Function<LineContext, Collection<String>> items = lookups.get(field.key());
                combo.setItems(items == null ? List.of() : items.apply(schema.context()));
                combo.setAllowCustomValue(items == null);
                if (items == null) {
                    combo.addCustomValueSetListener(e -> combo.setValue(e.getDetail()));
                }
                combo.setValue((String) value);
                yield combo;
            }
            case INTEGER -> {
                IntegerField f = new IntegerField();
                f.setValue((Integer) value);
                yield f;
            }
            case DECIMAL, MONEY, PERCENT -> {
                BigDecimalField f = new BigDecimalField();
                f.setValue((BigDecimal) value);
                yield f;
            }
            case DATE -> {
                DatePicker f = new DatePicker();
                f.setValue((java.time.LocalDate) value);
                yield f;
            }
            case BOOLEAN -> {
                Checkbox f = new Checkbox();
                f.setValue(Boolean.TRUE.equals(value));
                yield f;
            }
            case TEXT -> {
                TextField f = new TextField();
                f.setValue(value == null ? "" : value.toString());
                yield f;
            }
        };
        Component cell = (Component) input;
        cell.getElement().setAttribute("aria-label", field.label());
        cell.getElement().getClassList().add(CssClasses.CLASS_LINE_EDITOR_2 + field.type().name().toLowerCase(java.util.Locale.ROOT));
        if (cell instanceof HasSize sized) {
            com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport.require(cell, "utilities.css");
            cell.addClassName(CssClasses.CLASS_UI_WIDTH_FULL);
        }
        if (input instanceof IntegerField || input instanceof BigDecimalField) {
            cell.getElement().getThemeList().add("align-right");
        }
        input.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                onInput(field, line, e.getValue());
            }
        });
        if (LineKeys.DISCOUNT_PCT.equals(field.key()) && cell instanceof BigDecimalField discountField) {
            Runnable note = () -> discountField.setHelperText(discountNote(line));
            note.run();
            track(line, cell, note);
        }
        return cell;
    }

    private Component computedCell(LineField field, PropertyBox line) {
        Span value = new Span();
        value.addClassName(CssClasses.CLASS_LINE_EDITOR_VALUE);
        Span[] note = {null};
        Div cell = new Div(value);
        cell.addClassName(CssClasses.CLASS_LINE_EDITOR_COMPUTED);
        if (field.type() == LineField.Type.TEXT || field.type() == LineField.Type.LOOKUP) {
            cell.addClassName(CssClasses.CLASS_LINE_EDITOR_TEXT);
        }
        Runnable update = () -> {
            value.setText(format(field, schema.get(line, field.key())));
            String text = computedNote(field, line);
            if (text != null && !text.isBlank()) {
                if (note[0] == null) {
                    note[0] = new Span();
                    note[0].addClassName(CssClasses.CLASS_LINE_EDITOR_NOTE);
                    cell.add(note[0]);
                }
                note[0].setText(text);
            } else if (note[0] != null) {
                cell.remove(note[0]);
                note[0] = null;
            }
        };
        update.run();
        track(line, cell, update);
        return cell;
    }

    /**
     * The read-only grid cell as a browser template: the same markup as {@link #computedCell}, but the server sends
     * only the formatted value and note of each row.
     */
    private LitRenderer<PropertyBox> litCell(LineField field) {
        String classes = CssClasses.CLASS_ILE_CELL + " " + CssClasses.CLASS_LINE_EDITOR_COMPUTED
                + (field.type() == LineField.Type.TEXT || field.type() == LineField.Type.LOOKUP
                        ? " " + CssClasses.CLASS_LINE_EDITOR_TEXT : "");
        return Components.<PropertyBox>litRenderer()
                .div(d -> d.className(classes).attribute("data-ile-col", field.key())
                        .span(s -> s.className(CssClasses.CLASS_LINE_EDITOR_VALUE).text("${item.value}"))
                        .html("${item.note ? html`<span class=\"" + CssClasses.CLASS_LINE_EDITOR_NOTE
                                + "\">${item.note}</span>` : ''}"))
                .withProperty("value", line -> format(field, schema.get(line, field.key())))
                .withProperty("note", line -> {
                    String note = computedNote(field, line);
                    return note == null ? "" : note;
                })
                .build();
    }

    private void track(PropertyBox line, Component cell, Runnable update) {
        List<Runnable> updaters = cellUpdaters.computeIfAbsent(line, l -> new ArrayList<>());
        updaters.add(update);
        cell.addDetachListener(e -> updaters.remove(update));
    }

    // ── Editing and pricing ──────────────────────────────────────────────────

    private void onInput(LineField field, PropertyBox line, Object value) {
        schema.set(line, field.key(), value instanceof String s && s.isBlank() ? null : value);
        boolean otherCellsChanged = false;
        if (LineKeys.ITEM.equals(field.key())) {
            applyItem(line);
            otherCellsChanged = true;
        } else {
            for (BiConsumer<LineSchema, PropertyBox> listener : valueListeners.getOrDefault(field.key(), List.of())) {
                listener.accept(schema, line);
                otherCellsChanged = true;
            }
        }
        if (otherCellsChanged) {
            editor.notifyRowChanged(line);
        } else {
            editor.refreshSummary();
        }
    }

    /** What picking an item does, typed or from the catalog: agreed discount, then the item listeners. */
    private void applyItem(PropertyBox line) {
        agreedPercents.put(line, discountPolicy.applyTo(schema, line));
        valueListeners.getOrDefault(LineKeys.ITEM, List.of()).forEach(listener -> listener.accept(schema, line));
    }

    <S> void setItemPicker(String buttonText, Function<LineContext, List<S>> catalog, Function<S, String> primaryLabel,
            Function<S, String> secondaryLabel, Function<S, String> itemKey) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(itemKey, "itemKey");
        pickerRefresh = () -> editor.setItemPicker(buttonText, List.copyOf(catalog.apply(schema.context())),
                primaryLabel, secondaryLabel, (entry, quantity) -> {
            PropertyBox line = schema.newLine();
            schema.set(line, LineKeys.ITEM, itemKey.apply(entry));
            int count = quantity == null ? 1 : quantity;
            boolean integer = schema.field(LineKeys.QUANTITY).map(f -> f.type() == LineField.Type.INTEGER)
                    .orElse(false);
            schema.set(line, LineKeys.QUANTITY, integer ? (Object) count : BigDecimal.valueOf(count));
            applyItem(line);
            return line;
        });
        if (schema != null) {
            pickerRefresh.run();
        }
    }

    private TotalsCard footer(List<PropertyBox> lines) {
        if (schema == null) {
            return null;
        }
        result = pricing.price(schema, lines, documentDiscount);
        Set<PropertyBox> live = Collections.newSetFromMap(new IdentityHashMap<>());
        live.addAll(lines);
        cellUpdaters.keySet().retainAll(live);
        agreedPercents.keySet().retainAll(live);
        cellUpdaters.values().forEach(updaters -> List.copyOf(updaters).forEach(Runnable::run));
        if (lines.isEmpty()) {
            return null;
        }

        // A discount the user may not see has no rows, and neither has the gross it is deducted from, so the
        // discount can't be worked out by subtraction.
        List<Total> totals = new ArrayList<>();
        boolean lineDiscounted = result.lineDiscount().signum() != 0 && lineDiscountVisible();
        boolean lineDiscountHidden = result.lineDiscount().signum() != 0 && !lineDiscountVisible();
        boolean documentDiscounted = result.documentDiscount().signum() != 0 && visible(LineKeys.DOCUMENT_DISCOUNT);
        if (lineDiscounted) {
            totals.add(new Total("gross", label("Gross", "line_editor.gross"), money(result.gross()),
                    TotalsRow.Variant.DEFAULT, null));
            totals.add(new Total("line-discounts", label("Line discounts", "line_editor.line_discounts"),
                    "−" + money(result.lineDiscount()), TotalsRow.Variant.DISCOUNT, LineKeys.LINE_DISCOUNT));
        } else if (documentDiscounted && !lineDiscountHidden) {
            totals.add(new Total("gross", label("Gross", "line_editor.gross"), money(result.gross()),
                    TotalsRow.Variant.DEFAULT, null));
        }
        if (documentDiscounted && (lineDiscounted || lineDiscountHidden)) {
            totals.add(new Total("amount", label("Amount", "line_editor.amount"),
                    money(result.gross().subtract(result.lineDiscount())), TotalsRow.Variant.DEFAULT, null));
        }
        if (documentDiscounted) {
            totals.add(new Total("document-discount", documentDiscountLabel(),
                    "−" + money(result.documentDiscount()), TotalsRow.Variant.DISCOUNT, LineKeys.DOCUMENT_DISCOUNT));
        }
        totals.add(new Total("taxable", label("Taxable value", "line_editor.taxable"), money(result.taxable()),
                TotalsRow.Variant.DEFAULT, null));
        result.taxes().forEach((component, amount) -> {
            if (visible(LineKeys.tax(component.code()))) {
                totals.add(new Total("tax-" + component.label(), component.label(), money(amount),
                        TotalsRow.Variant.TAX, null));
            }
        });
        totals.add(new Total("total", label("Total", "line_editor.total"), money(result.total()),
                TotalsRow.Variant.GRAND_TOTAL, null));
        updateTotals(totals, lines);
        return totalsCard;
    }

    /** One footer row: {@code breakdownKey} names the per-line amount it splits into, or is {@code null}. */
    private record Total(String id, String label, String value, TotalsRow.Variant variant, String breakdownKey) {
    }

    /**
     * Updates the one footer card in place: existing rows keep their elements, so a breakdown the user opened in the
     * browser stays open, and only rows that appear or disappear are added or removed.
     */
    private void updateTotals(List<Total> totals, List<PropertyBox> lines) {
        if (totalsCard == null) {
            totalsCard = new TotalsCard();
        }
        Set<String> ids = new java.util.HashSet<>();
        totals.forEach(t -> ids.add(t.id()));
        totalsRows.entrySet().removeIf(e -> {
            if (ids.contains(e.getKey())) {
                return false;
            }
            totalsCard.removeRow(e.getValue());
            return true;
        });
        boolean inOrder = true;
        for (int i = 0; i < totals.size(); i++) {
            Total total = totals.get(i);
            TotalsRow row = totalsRows.get(total.id());
            if (row == null) {
                row = new TotalsRow(total.label(), total.value(), total.variant());
                row.setId("line-editor-" + total.id());
                totalsRows.put(total.id(), row);
                totalsCard.addRow(i, row);
            } else {
                row.getLabel().setText(total.label());
                row.getValue().setText(total.value());
                row.setVariant(total.variant());
                inOrder &= totalsCard.getRows().get(i) == row;
            }
            if (total.breakdownKey() != null) {
                perLine(row, lines, total.breakdownKey());
            }
        }
        if (!inOrder) {
            totalsCard.clearRows();
            totals.forEach(t -> totalsCard.addRow(totalsRows.get(t.id())));
        }
    }

    /** Splits a discount row per line. */
    private void perLine(TotalsRow row, List<PropertyBox> lines, String key) {
        List<TotalsRow> details = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            BigDecimal amount = schema.decimal(lines.get(i), key);
            if (amount.signum() != 0) {
                String item = text(lines.get(i), LineKeys.ITEM);
                details.add(new TotalsRow((i + 1) + ". " + (item.isEmpty() ? "—" : item), "−" + money(amount),
                        TotalsRow.Variant.DEFAULT).setAccent(Highlight.AccentColor.SUCCESS));
            }
        }
        row.setBreakdownToggleText(label("per line", "line_editor.per_line"), label("hide", "line_editor.hide"));
        row.setBreakdown(details);
    }

    // ── Notes and formatting ─────────────────────────────────────────────────

    private String discountNote(PropertyBox line) {
        BigDecimal agreed = agreedPercents.get(line);
        if (agreed == null) {
            return null;
        }
        BigDecimal entered = (BigDecimal) schema.get(line, LineKeys.DISCOUNT_PCT);
        String agreedText = message("Agreed {0}", "line_editor.agreed",
                UIUtils.formatPercent(agreed));
        return entered != null && entered.compareTo(agreed) == 0 ? agreedText
                : agreedText + " · " + label("changed", "line_editor.changed");
    }

    private String computedNote(LineField field, PropertyBox line) {
        BigDecimal deducted = switch (field.key()) {
            case LineKeys.NET -> lineDiscountVisible() ? schema.decimal(line, LineKeys.LINE_DISCOUNT)
                    : BigDecimal.ZERO;
            case LineKeys.TAXABLE -> visible(LineKeys.DOCUMENT_DISCOUNT)
                    ? schema.decimal(line, LineKeys.DOCUMENT_DISCOUNT) : BigDecimal.ZERO;
            default -> BigDecimal.ZERO;
        };
        return deducted.signum() == 0 ? null : "−" + money(deducted);
    }

    private String documentDiscountLabel() {
        String base = label("Document discount", "line_editor.document_discount");
        return documentDiscount.mode() == DocumentDiscount.Mode.PERCENT
                ? base + " (" + UIUtils.formatPercent(documentDiscount.value()) + ")"
                : base;
    }

    private String format(LineField field, Object value) {
        if (value == null) {
            return "";
        }
        return switch (field.type()) {
            case MONEY -> money((BigDecimal) value);
            case PERCENT -> UIUtils.formatPercent((BigDecimal) value);
            case DECIMAL -> UIUtils.formatDecimal((BigDecimal) value);
            case DATE -> UIUtils.formatDate((java.time.LocalDate) value);
            case BOOLEAN -> Boolean.TRUE.equals(value) ? label("Yes", "line_editor.yes") : label("No", "line_editor.no");
            default -> value.toString();
        };
    }

    private String money(BigDecimal amount) {
        String currency = schema == null ? defaultCurrency
                : schema.context().get(LineContext.CURRENCY).orElse(defaultCurrency);
        return currency == null ? UIUtils.formatDecimal(amount == null ? BigDecimal.ZERO : amount)
                : UIUtils.formatMoney(amount, currency);
    }

    private String text(PropertyBox line, String key) {
        Object value = schema.get(line, key);
        return value == null ? "" : value.toString();
    }

    private static String label(String text, String code) {
        return LocalizationProvider.localize(text, code);
    }

    private static String message(String template, String code, Object... arguments) {
        return java.text.MessageFormat.format(label(template, code), arguments);
    }

    private void requireSchema() {
        if (schema == null) {
            throw new IllegalStateException("Set a context or schema first");
        }
    }

    /**
     * @param line a current line
     * @return the line discount agreed with the customer, if any
     */
    public Optional<BigDecimal> agreedPercent(PropertyBox line) {
        return Optional.ofNullable(agreedPercents.get(line));
    }
}
