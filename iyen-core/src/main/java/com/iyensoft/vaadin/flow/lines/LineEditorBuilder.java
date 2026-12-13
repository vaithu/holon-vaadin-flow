package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;
import com.vaadin.flow.function.SerializablePredicate;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Fluent builder of a {@link LineEditor}; see {@link LineEditor#builder(LineSchemaProvider, TaxEngine)}.
 */
public final class LineEditorBuilder {

    private final LineEditor editor;
    private LineContext context;
    private List<PropertyBox> lines;
    private boolean readOnly;

    LineEditorBuilder(LineEditor editor) {
        this.editor = editor;
    }

    /**
     * @param context the initial document context (required)
     * @return this builder
     */
    public LineEditorBuilder context(LineContext context) {
        this.context = context;
        return this;
    }

    /**
     * @param title the section title
     * @return this builder
     */
    public LineEditorBuilder title(String title) {
        editor.getEditor().setTitle(title);
        return this;
    }

    /**
     * @param title       the title shown when there are no lines
     * @param description the description shown when there are no lines
     * @return this builder
     */
    public LineEditorBuilder emptyState(String title, String description) {
        editor.getEditor().setEmptyState(title, description);
        return this;
    }

    /**
     * @param text the "Add item" button text
     * @return this builder
     */
    public LineEditorBuilder addButtonText(String text) {
        editor.getEditor().setAddButtonText(text);
        return this;
    }

    /**
     * @param maxRows the maximum number of lines
     * @return this builder
     */
    public LineEditorBuilder maxRows(int maxRows) {
        editor.getEditor().setMaxRows(maxRows);
        return this;
    }

    /**
     * @param currency the ISO 4217 code used when the context has no {@link LineContext#CURRENCY}
     * @return this builder
     */
    public LineEditorBuilder currency(String currency) {
        editor.setDefaultCurrency(currency);
        return this;
    }

    /**
     * @param policy proposes the customer's agreed line and document discounts
     * @return this builder
     */
    public LineEditorBuilder discountPolicy(DiscountPolicy policy) {
        editor.setDiscountPolicy(policy);
        return this;
    }

    /**
     * Offers a list of values for a {@link LineField.Type#LOOKUP} field. Without it the field accepts any text.
     *
     * @param key   the field key
     * @param items the values of a context
     * @return this builder
     */
    public LineEditorBuilder lookup(String key, Function<LineContext, Collection<String>> items) {
        editor.addLookup(Objects.requireNonNull(key, "key"), Objects.requireNonNull(items, "items"));
        return this;
    }

    /**
     * Runs after the user changes a field, before pricing; it may set other inputs of the line, e.g. the rate of the
     * picked item.
     *
     * @param key      the field key
     * @param listener receives the schema and the line
     * @return this builder
     */
    public LineEditorBuilder onChange(String key, BiConsumer<LineSchema, PropertyBox> listener) {
        editor.addValueListener(Objects.requireNonNull(key, "key"), Objects.requireNonNull(listener, "listener"));
        return this;
    }

    /**
     * @param listener receives the totals after every change
     * @return this builder
     */
    public LineEditorBuilder onResult(Consumer<PricingResult> listener) {
        editor.addResultListener(listener);
        return this;
    }

    /**
     * A document needs at least one line: {@link LineEditor#validate()} reports an empty editor.
     *
     * @return this builder
     */
    public LineEditorBuilder requireLines() {
        editor.setLinesRequired(true);
        return this;
    }

    /**
     * Adds a row-count stepper and an "Add rows" button, to add several empty lines at once.
     *
     * @return this builder
     */
    public LineEditorBuilder bulkAdd() {
        editor.getEditor().setBulkAddEnabled(true);
        return this;
    }

    /**
     * Lets the user select lines and delete them together: a checkbox per line, "select all" in the header and a
     * "Delete selected" action; on a phone a long press on a line starts selecting.
     *
     * @return this builder
     */
    public LineEditorBuilder bulkDelete() {
        editor.getEditor().setSelectionEnabled(true);
        return this;
    }

    /**
     * Adds a catalog dialog to pick several items with quantities at once. Each picked item becomes a line exactly as
     * if its item had been entered: the agreed discount and the {@link LineKeys#ITEM} {@link #onChange} listeners
     * apply.
     *
     * @param <S>            the catalog entry type
     * @param buttonText     the toolbar button text
     * @param catalog        the entries to pick from
     * @param primaryLabel   the entry's main label
     * @param secondaryLabel the entry's secondary label, may be {@code null}
     * @param itemKey        the value of the {@link LineKeys#ITEM} field for an entry
     * @return this builder
     */
    public <S> LineEditorBuilder itemPicker(String buttonText, List<S> catalog, Function<S, String> primaryLabel,
            Function<S, String> secondaryLabel, Function<S, String> itemKey) {
        List<S> copy = List.copyOf(catalog);
        return itemPicker(buttonText, context -> copy, primaryLabel, secondaryLabel, itemKey);
    }

    /**
     * Like {@link #itemPicker(String, List, Function, Function, Function)}, with a catalog that depends on the
     * document context, e.g. the items sold in its country. The catalog is asked again whenever the context changes.
     *
     * @param <S>            the catalog entry type
     * @param buttonText     the toolbar button text
     * @param catalog        the entries of a context
     * @param primaryLabel   the entry's main label
     * @param secondaryLabel the entry's secondary label, may be {@code null}
     * @param itemKey        the value of the {@link LineKeys#ITEM} field for an entry
     * @return this builder
     */
    public <S> LineEditorBuilder itemPicker(String buttonText, Function<LineContext, List<S>> catalog,
            Function<S, String> primaryLabel, Function<S, String> secondaryLabel, Function<S, String> itemKey) {
        editor.setItemPicker(buttonText, catalog, primaryLabel, secondaryLabel, itemKey);
        return this;
    }

    /**
     * Shows the lines as values, without any way to add, remove or edit them: the detail view of a stored document.
     * The controls configured by {@link #bulkAdd()}, {@link #bulkDelete()} and {@link #itemPicker} are not shown.
     *
     * @return this builder
     */
    public LineEditorBuilder readOnly() {
        this.readOnly = true;
        return this;
    }

    /**
     * Shows each column only to the users its {@link LineField#visibleTo()} permissions allow, and lets only those
     * its {@link LineField#editableBy()} permissions allow change it. Hidden columns and their totals rows are never
     * sent to the browser. Without this, the application's
     * {@link com.iyensoft.vaadin.flow.components.AccessPolicy#current() policy} decides.
     *
     * @param permitted whether the current user holds a permission, e.g. {@code authContext::isPermitted}
     * @return this builder
     */
    public LineEditorBuilder permissions(java.util.function.Predicate<String> permitted) {
        editor.setPermissions(permitted == null ? p -> com.iyensoft.vaadin.flow.components.AccessPolicy.current().permits(p)
                : permitted::test);
        return this;
    }

    /**
     * @param lines the initial lines
     * @return this builder
     */
    public LineEditorBuilder lines(List<PropertyBox> lines) {
        this.lines = lines;
        return this;
    }

    /**
     * @return the editor
     */
    public LineEditor build() {
        if (context == null) {
            throw new IllegalStateException("A context(...) is required to build a LineEditor");
        }
        if (readOnly) {
            editor.setReadOnly(true);
        }
        editor.setContext(context);
        if (lines != null) {
            editor.setLines(lines);
        }
        return editor;
    }
}
