/*
 * Copyright 2016-2026 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.Validator;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.components.HasComponent;
import com.iyensoft.vaadin.flow.components.builders.LineItemEditorBuilder;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasLabel;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasValidation;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.dataview.GridListDataView;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * A generic, domain-agnostic <strong>editable line-item list</strong>: a header with a live
 * item-count badge, a spreadsheet-style editable {@link Grid} (one row per item of an arbitrary
 * bean type {@code T}, one column per {@link Column} added via {@link #addColumn(Column)}), an
 * "Add item" action, per-row removal, an optional empty-state placeholder, and an optional
 * computed {@link TotalsCard} footer.
 *
 * <h3>Why this shape</h3>
 * <p>This mirrors the line-item editing pattern used by most invoicing / order / cart UIs
 * (e.g. QuickBooks and Xero invoice lines, Odoo's {@code one2many} editable list widget,
 * Shopify draft-order line items, spreadsheet-style grids such as AG Grid / Handsontable):
 * a set of always-editable rows, an explicit "add row" action that appends a blank item, an
 * inline per-row delete action, and a running total recomputed from the current rows. Rather
 * than hard-coding those fields (as a single invoice- or appraisal-specific component would),
 * this component is parameterized over the row bean type {@code T} and the column set, so the
 * very same component backs invoices, quotations, shopping carts, pawn-ticket appraisals, purchase
 * orders, etc. — only the {@link Column} definitions, the row factory and the totals function
 * differ per domain.</p>
 *
 * <h3>Usage</h3>
 * <p>Preferred usage is via the fluent {@link #builder(Class)} / {@link LineItemEditorBuilder}
 * (or the equivalent {@link Components#lineItemEditor(Class)} factory), consistently with every
 * other Holon Platform component:
 * <pre>{@code
 * LineItemEditor<InvoiceLine> editor = LineItemEditor.builder(InvoiceLine.class)
 *     .title("Invoice Items")
 *     .rowFactory(InvoiceLine::new)
 *     .addColumn(LineItemEditor.Column.of("description", "Description", line -> descriptionField(line))
 *         .flexGrow(2))
 *     .addColumn(LineItemEditor.Column.of("qty", "Qty", line -> qtyField(line)).width("90px"))
 *     .emptyState("No items added yet", "Add a line item to start the invoice.")
 *     .footer(lines -> TotalsCard.builder()
 *         .row("Total", format(total(lines)), TotalsRow.Variant.GRAND_TOTAL)
 *         .build())
 *     .onChange(lines -> save(lines))
 *     .build();
 * }</pre>
 *
 * <p>Each {@link Column} renderer receives the row instance and returns the editable component
 * for that cell (e.g. a bound {@code TextField}/{@code NumberField}/{@code ComboBox}, a
 * {@link StatusBadge}, or any other {@link Component}) — the caller is fully responsible for
 * reading/writing the bean's properties and calling {@link #notifyRowChanged(Object)} as needed.</p>
 *
 * @param <T> the row/item bean type
 * @since 10.0.0
 */
@StyleSheet("context://line-item-editor.css")
public class LineItemEditor<T> extends Composite<Div> implements HasComponent, HasSize, HasEnabled {

    /** Default cap on the number of rows, to keep server-side component counts bounded. */
    public static final int DEFAULT_MAX_ROWS = 200;

    // ── Column definition ─────────────────────────────────────────────────────

    /**
     * A single editable/rendered column of an {@link LineItemEditor}.
     *
     * <p>Created via {@link #of(String, String, Function)} and further configured fluently
     * ({@link #width(String)}, {@link #detail()}) before being passed
     * to {@link #addColumn(Column)}.
     *
     * @param <T> the row bean type
     */
    public static final class Column<T> {

        private final String key;
        private final String header;
        private final Function<T, Component> renderer;
        private String width;
        private int flexGrow = 1;
        private boolean detail;
        private LitRenderer<T> litRenderer;
        private final List<Validator<T>> validators = new ArrayList<>();

        private Column(String key, String header, Function<T, Component> renderer) {
            this.key = key;
            this.header = header;
            this.renderer = renderer;
        }

        /**
         * Creates a new column.
         *
         * @param key      unique column key
         * @param header   column header text
         * @param renderer receives the row instance and returns the component to render/edit
         *                 that cell (a bound text field, combo box, {@link StatusBadge}, plain
         *                 span, etc.)
         * @param <T> the row bean type
         * @return a new, further-configurable {@link Column}
         */
        public static <T> Column<T> of(String key, String header, Function<T, Component> renderer) {
            return new Column<>(key, header, renderer);
        }

        /** Sets a fixed column width (e.g. {@code "120px"}); disables flex-grow for this column. */
        public Column<T> width(String width) {
            this.width = width;
            this.flexGrow = 0;
            return this;
        }

        /** Sets the column's flex-grow ratio (default {@code 1}). */
        public Column<T> flexGrow(int flexGrow) {
            this.flexGrow = flexGrow;
            return this;
        }

        /**
         * Marks this column as part of the optional "details" group: hidden by default and
         * revealed only when the user toggles "Show details".
         * Only meaningful when at least one column is marked as detail.
         */
        public Column<T> detail() {
            this.detail = true;
            return this;
        }

        /**
         * Renders the grid cell in the browser from a template (build it with
         * {@code Components.litRenderer()} / {@code LitRendererBuilder}) instead of a server component per row. Use it
         * for display-only cells: the server sends just the row's values. The component renderer still renders the
         * cell in the phone card sheet and form, and validators are not run on a templated cell.
         *
         * @param renderer the template renderer of the grid cell
         * @return this column
         */
        public Column<T> lit(LitRenderer<T> renderer) {
            this.litRenderer = renderer;
            return this;
        }

        /** @return the template renderer of the grid cell, or {@code null} when it is a server component */
        public LitRenderer<T> getLitRenderer() {
            return litRenderer;
        }

        /**
         * Adds a Holon {@link Validator} evaluated against the <strong>whole row bean</strong> {@code T}
         * every time the user edits this column's cell (see {@link LineItemEditor#attachAutoNotify}).
         * When {@link Validator#validate(Object)} throws a {@link Validator.ValidationException}, its
         * message is shown on the rendered cell via {@link com.vaadin.flow.component.HasValidation}
         * (i.e. {@code setInvalid(true)} / {@code setErrorMessage(...)}) — supported out of the box by
         * every standard Vaadin field and every Holon {@code Input}-backed component. Multiple
         * validators may be added; they are evaluated in order and the first failure wins.
         */
        public Column<T> validator(Validator<T> validator) {
            ObjectUtils.argumentNotNull(validator, "Validator must be not null");
            this.validators.add(validator);
            return this;
        }

        /**
         * Convenience shortcut for {@link #validator(Validator)}: adds a "required" style validator
         * that fails (showing {@code message} on the cell) whenever {@code present} returns
         * {@code false} for the current row.
         */
        public Column<T> required(Predicate<T> present, String message) {
            return validator(Validator.create(present, message));
        }

        /** @return the column key */
        public String getKey() {
            return key;
        }

        /** @return the header text */
        public String getHeader() {
            return header;
        }

        /** @return the fixed width, or {@code null} */
        public String getWidth() {
            return width;
        }

        /** @return whether the column belongs to the "details" group */
        public boolean isDetail() {
            return detail;
        }

        /**
         * Renders the cell of a row, without the editor's decorations.
         *
         * @param row the row
         * @return the cell component
         */
        public Component render(T row) {
            return renderer.apply(row);
        }
    }

    // ── Internal state ────────────────────────────────────────────────────────

    private final Class<T> itemType;
    private final List<T> rows = new ArrayList<>();
    private final List<Column<T>> columns = new ArrayList<>();
    private final Map<String, Grid.Column<T>> gridColumnsByKey = new LinkedHashMap<>();

    /**
     * Rows added via {@link #addRow()} / {@link #addRows(int)} that have not yet been edited by
     * the user, tracked (by identity) so the grid row and mobile card can be rendered with a
     * "just added" highlight ({@code ile-row-new} / {@code ile-card-new}) until the row is edited
     * (see {@link #notifyRowChanged(Object)}), removed, or the row list is replaced wholesale via
     * {@link #setRows(List)}.
     */
    private final Set<T> newlyAddedRows = Collections.newSetFromMap(new IdentityHashMap<>());

    private Supplier<T> rowFactory;
    /** Copies a row for Ctrl+D; {@code null} turns duplication off. */
    private UnaryOperator<T> rowCopier;
    /** Each row's position, rebuilt once per {@link #refreshAll()} and written on its cells for the key handler. */
    private final Map<T, Integer> rowIndexes = new IdentityHashMap<>();
    private Span keysHint;
    private int maxRows = DEFAULT_MAX_ROWS;
    private Function<List<T>, TotalsCard> footerFunction;
    private Consumer<List<T>> changeListener;

    private final Grid<T> grid;
    private final Div gridWrapper;
    private final Empty emptyState;
    private final Span titleSpan;
    private final Span countBadge;
    private final Button addBtn;
    /** The add button's text for one row; with a count above one it reads "Add N items". */
    private String addText;
    private final Button emptyAddBtn;
    private final Div toolbarActions;
    private Div footerWrapper;
    private ClientButton toggleDetailsBtn;
    private boolean detailsToggleInstalled;
    private Grid.Column<T> deleteColumn;
    /** Shows the rows without any way to add, remove, select or edit them (see {@link #setReadOnly(boolean)}). */
    private boolean readOnly;
    private boolean addButtonVisible = true;

    // ── Row selection for bulk delete (opt-in) ───────────────────────────────
    private boolean selectionEnabled;
    private final Set<T> selectedRows = Collections.newSetFromMap(new IdentityHashMap<>());
    private Grid.Column<T> selectColumn;
    private Checkbox selectAllBox;
    private Button deleteSelectedBtn;
    /** Phone: a long press on a card starts selecting; taps then toggle instead of opening the editor. */
    private boolean mobileSelecting;

    private GridListDataView<T> dataView;

    // ── Responsive mobile card + edit Sheet (opt-in, generic) ────────────────
    private Function<T, String> mobileCardTitle;
    private Function<T, String> mobileCardSubtitle;
    private Function<T, String> mobileCardValue;
    private Div cardsContainer;
    /** The row the phone edit sheet is open for, and its form, so a row change refreshes the open sheet. */
    private T sheetRow;
    private FormLayout sheetForm;
    private Sheet sheet;

    // ── Responsive mobile FormLayout fallback (always on, used when no
    // mobileCard(...) card/sheet view has been configured) ───────────────────
    private final Div mobileFormsContainer;
    private final Map<T, Div> mobileFormsByRow = new IdentityHashMap<>();

    /**
     * Whether the client has ever reported being below the {@code 640px} mobile breakpoint (see
     * {@code line-item-editor.css}). Both {@link #mobileFormsContainer} and (if configured)
     * {@link #cardsContainer} are left empty and skip their per-row rebuild in {@link #refreshAll()}
     * until this flips {@code true} — set once, lazily, by {@link #installMobileActivationListener()}
     * — so a desktop-only session never pays the cost of rendering a duplicate, hidden mobile
     * representation of every row (grid cell components are otherwise mirrored 1:1 into a second,
     * always-built component tree, roughly doubling server-side component/listener count per row).
     */
    private boolean mobileEverActive = false;

    // ── Bulk "Add rows" toolbar stepper (opt-in, generic) ────────────────────
    private IntegerField bulkAddCountField;

    // ── Generic catalog/bulk-content picker dialog (opt-in) ──────────────────
    private String pickerButtonText = LocalizationProvider.localize("Pick Items", "line_item_editor.picker_btn");
    @SuppressWarnings("rawtypes")
    private List pickerCatalog;
    @SuppressWarnings("rawtypes")
    private Function pickerPrimaryLabel;
    @SuppressWarnings("rawtypes")
    private Function pickerSecondaryLabel;
    @SuppressWarnings("rawtypes")
    private BiFunction pickerRowMapper;
    private Button pickerBtn;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Creates a new, empty {@link LineItemEditor} for the given row bean type. Prefer
     * {@link #builder(Class)} (or {@link Components#lineItemEditor(Class)}) over this
     * constructor for fluent configuration.
     *
     * @param itemType the row bean class (used to build the underlying {@link Grid}) (not null)
     */
    public LineItemEditor(Class<T> itemType) {
        super();
        ObjectUtils.argumentNotNull(itemType, "Item type must be not null");
        this.itemType = itemType;

        getContent().addClassName(CssClasses.CLASS_LINE_ITEM_EDITOR);

        this.countBadge = Components.span().styleName(CssClasses.CLASS_ILE_COUNT_BADGE).build();
        // aria-live region: screen readers announce item count changes without needing focus
        countBadge.getElement().setAttribute("aria-live", "polite");
        this.titleSpan = Components.span()
                .text(resolveText(LocalizationProvider.localize("Items", "line_item_editor.title")))
                .styleName(CssClasses.CLASS_ILE_TITLE).build();
        Div titleGroup = Components.div().add(titleSpan, countBadge).styleName(CssClasses.CLASS_ILE_TITLE_GROUP).build();

        String addItemText = LocalizationProvider.localize("Add item", "line_item_editor.add_item_btn");
        this.addText = addItemText;
        this.addBtn = Components.button().text(addItemText).icon(LucideIcon.PLUS).tertiary()
                .withClickListener(e -> addRows(requestedRows())).build();
        addBtn.addThemeVariants(ButtonVariant.SMALL);
        this.toolbarActions = Components.div().add(addBtn).styleName(CssClasses.CLASS_ILE_TOOLBAR_ACTIONS).build();

        Div toolbar = Components.div().add(titleGroup, toolbarActions).styleName(CssClasses.CLASS_ILE_TOOLBAR).build();

        this.grid = buildGrid();
        this.keysHint = Components.span().styleName(CssClasses.CLASS_ILE_KEYS_HINT).build();
        this.gridWrapper = Components.div().add(grid, keysHint).styleName(CssClasses.CLASS_ILE_TABLE).build();

        this.emptyAddBtn = Components.button().text(addItemText).icon(LucideIcon.PLUS).primary()
                .withClickListener(e -> addRow()).build();
        this.emptyState = Empty.builder()
                .icon(LucideIcon.FORKLIFT.create())
                .title(LocalizationProvider.localize("No items added yet", "line_item_editor.empty_title"))
                .description(LocalizationProvider.localize("Add an item to get started.",
                        "line_item_editor.empty_description"))
                .action(emptyAddBtn)
                .hidden()
                .build();

        // Responsive mobile FormLayout fallback: shown below the 640px breakpoint whenever no
        // setMobileCard(...) summary/edit-sheet view has been configured (see line-item-editor.css),
        // so the editor is always usable on small screens without requiring extra per-domain wiring.
        this.mobileFormsContainer = Components.div().styleName(CssClasses.CLASS_ILE_MOBILE_FORMS).build();

        getContent().add(toolbar, gridWrapper, mobileFormsContainer, emptyState);

        updateGridAriaLabel();
        updateKeysHint();
        getContent().addAttachListener(e -> installKeyboardNav());
        installMobileActivationListener();
        refreshAll();
    }

    // ── Configuration mutators ───────────────────────────────────────────────

    /** Sets the section title shown in the toolbar. */
    public void setTitle(String title) {
        titleSpan.setText(resolveText(title));
        updateGridAriaLabel();
    }

    /** Sets the section title from a {@link Localizable} descriptor. */
    public void setTitle(Localizable title) {
        setTitle(resolve(title));
    }

    /**
     * Sets the factory used to create a new, empty row instance whenever the user clicks
     * "Add item" (required before {@link #addRow()} / {@link #addRows(int)} can be used).
     */
    public void setRowFactory(Supplier<T> rowFactory) {
        this.rowFactory = rowFactory;
        updateKeyState();
    }

    /**
     * Adds a column. The renderer receives the row instance and must return the component to
     * render/edit that cell (a text field, combo box, {@link StatusBadge}, plain span, etc.).
     * Columns are appended in call order; the automatic per-row delete action always stays last.
     *
     * <p><strong>PERFORMANCE NOTE:</strong> This component uses {@code ComponentRenderer}
     * for inline editing grids, where each cell must be a real interactive component
     * (TextField, ComboBox, etc.) with event handlers and validation logic. This is
     * <em>not</em> a performance antipattern in this context because:
     * <ul>
     *   <li>Editing requires component state and real event listeners per cell</li>
     *   <li>LitRenderer cannot handle complex editing logic or dynamic validation</li>
     *   <li>Rows are typically small (10-50) and in user's focus</li>
     * </ul>
     * For display-only grids with hundreds of rows, use {@code LitRenderer} instead.</p>
     */
    public void addColumn(Column<T> column) {
        ObjectUtils.argumentNotNull(column, "Column must be not null");
        // Keep the delete column last: remove and re-append it if already present.
        if (deleteColumn != null) {
            grid.removeColumn(deleteColumn);
        }
        addGridColumn(column);
        addDeleteColumn();
    }

    private void addGridColumn(Column<T> column) {
        columns.add(column);
        var gridColumn = column.litRenderer != null ? grid.addColumn(column.litRenderer)
                .setHeader(column.header).setKey(column.key).setFlexGrow(column.flexGrow)
                : grid.addColumn(new ComponentRenderer<>(row -> {
            Component cell = column.renderer.apply(row);
            cell.getElement().getClassList().add(CssClasses.CLASS_ILE_CELL);
            if (newlyAddedRows.contains(row)) {
                cell.getElement().getClassList().add(CssClasses.CLASS_ILE_CELL_NEW);
            }
            cell.getElement().setAttribute("data-ile-col", column.key);
            cell.getElement().setAttribute("data-ile-row", String.valueOf(rowIndexes.getOrDefault(row, -1)));
            attachAutoNotify(cell, row, column);
            validateCell(column, row, cell);
            return cell;
        })).setHeader(column.header).setKey(column.key).setFlexGrow(column.flexGrow);
        if (column.width != null) {
            gridColumn.setWidth(column.width);
        }
        if (column.detail) {
            gridColumn.getElement().setAttribute("data-ile-detail", true);
            gridColumn.getElement().setProperty("hidden", true);
        }
        gridColumnsByKey.put(column.key, gridColumn);

        if (column.detail && toggleDetailsBtn == null) {
            addDetailsToggleButton();
        }
    }

    private void addDeleteColumn() {
        if (readOnly) {
            return;
        }
        // A template button: one renderer for every row instead of a server Button per row.
        deleteColumn = grid.addColumn(Components.<T>litRenderer()
                .vaadinButton(b -> b.className(CssClasses.CLASS_ILE_DELETE_BTN).theme("tertiary error small icon")
                        .attribute("aria-label", "${item.removeLabel}").onClick("remove")
                        .icon(i -> i.src(LucideIcon.X.path())))
                .withProperty("removeLabel", row -> LocalizationProvider.localize("Remove item",
                        "line_item_editor.delete_row_aria"))
                .withFunction("remove", (row, ignored) -> removeRow(row))
                .build()).setWidth("var(--app-line-item-control-column-width)").setFlexGrow(0).setKey("__delete");
    }

    /**
     * Convenience shortcut for {@code addColumn(Column.of(key, header, renderer))} — a simple,
     * full-flex-grow, always-visible column with no width customisation.
     */
    public void addColumn(String key, String header, Function<T, Component> renderer) {
        addColumn(Column.of(key, header, renderer));
    }

    /**
     * Replaces every column, e.g. when the columns depend on a context the user changes. The rows are kept.
     *
     * @param newColumns the new columns, in display order
     */
    public void setColumns(List<Column<T>> newColumns) {
        grid.removeAllColumns();
        columns.clear();
        gridColumnsByKey.clear();
        deleteColumn = null;
        selectColumn = null;
        if (selecting()) {
            addSelectColumn();
        }
        if (toggleDetailsBtn != null) {
            toolbarActions.remove(toggleDetailsBtn);
            toggleDetailsBtn = null;
        }
        if (newColumns != null && !newColumns.isEmpty()) {
            newColumns.forEach(this::addGridColumn);
            addDeleteColumn();
        }
        refreshAll();
    }

    /** @return the current columns, in display order */
    public List<Column<T>> getColumns() {
        return Collections.unmodifiableList(columns);
    }

    // ── Bulk delete ──────────────────────────────────────────────────────────

    /**
     * Enables selecting rows to delete them together: a checkbox column with "select all" in its header and a
     * "Delete selected" toolbar action shown while rows are selected. On a phone a long press on a card starts
     * selecting, as in native list editing; taps then toggle cards until nothing is selected.
     *
     * @param enabled whether rows can be selected
     */
    public void setSelectionEnabled(boolean enabled) {
        if (enabled == selectionEnabled) {
            return;
        }
        selectionEnabled = enabled;
        if (enabled) {
            if (deleteSelectedBtn == null) {
                deleteSelectedBtn = Components.button().icon(LucideIcon.TRASH).error().tertiary()
                        .withClickListener(e -> deleteSelected()).build();
                deleteSelectedBtn.addThemeVariants(ButtonVariant.SMALL);
                deleteSelectedBtn.addClassName(CssClasses.CLASS_ILE_DELETE_SELECTED_BTN);
                toolbarActions.addComponentAsFirst(deleteSelectedBtn);
            }
            if (readOnly) {
                updateSelectionState();
                return;
            }
            addSelectColumn();
            if (!columns.isEmpty()) {
                List<Grid.Column<T>> order = new ArrayList<>();
                order.add(selectColumn);
                order.addAll(gridColumnsByKey.values());
                if (deleteColumn != null) {
                    order.add(deleteColumn);
                }
                grid.setColumnOrder(order);
            }
        } else {
            if (selectColumn != null) {
                grid.removeColumn(selectColumn);
                selectColumn = null;
            }
            clearSelection();
        }
        updateSelectionState();
    }

    /** @return the selected rows, in row order */
    public List<T> getSelectedRows() {
        return rows.stream().filter(selectedRows::contains).toList();
    }

    /**
     * Selects or deselects a row.
     *
     * @param row      a current row
     * @param selected whether it is selected
     */
    public void select(T row, boolean selected) {
        if (selected && rows.stream().anyMatch(r -> r == row)) {
            selectedRows.add(row);
        } else {
            selectedRows.remove(row);
        }
        updateSelectionState();
        if (dataView != null) {
            dataView.refreshItem(row);
        }
        if (mobileEverActive) {
            refreshCards();
        }
    }

    /** Deselects every row. */
    public void clearSelection() {
        if (!selectedRows.isEmpty()) {
            selectedRows.clear();
            mobileSelecting = false;
            if (dataView != null) {
                dataView.refreshAll();
            }
            if (mobileEverActive) {
                refreshCards();
            }
        }
        updateSelectionState();
    }

    /** Removes every selected row. */
    public void deleteSelected() {
        if (selectedRows.isEmpty()) {
            return;
        }
        rows.removeIf(selectedRows::contains);
        newlyAddedRows.removeIf(selectedRows::contains);
        selectedRows.clear();
        mobileSelecting = false;
        refreshAll();
    }

    /** @return the "Delete selected" toolbar button, or {@code null} when selection is not enabled */
    public Button getDeleteSelectedButton() {
        return deleteSelectedBtn;
    }

    private void addSelectColumn() {
        selectAllBox = new Checkbox();
        selectAllBox.setAriaLabel(LocalizationProvider.localize("Select all items", "line_item_editor.select_all_aria"));
        selectAllBox.addValueChangeListener(e -> {
            if (!e.isFromClient()) {
                return;
            }
            if (Boolean.TRUE.equals(e.getValue())) {
                selectedRows.addAll(rows);
            } else {
                selectedRows.clear();
            }
            dataView.refreshAll();
            if (mobileEverActive) {
                refreshCards();
            }
            updateSelectionState();
        });
        selectColumn = grid.addColumn(new ComponentRenderer<>(row -> {
            Checkbox box = new Checkbox(selectedRows.contains(row));
            box.addClassName(CssClasses.CLASS_ILE_SELECT);
            box.setAriaLabel(LocalizationProvider.localize("Select item", "line_item_editor.select_aria"));
            box.addValueChangeListener(e -> {
                if (e.isFromClient()) {
                    if (Boolean.TRUE.equals(e.getValue())) {
                        selectedRows.add(row);
                    } else {
                        selectedRows.remove(row);
                    }
                    updateSelectionState();
                }
            });
            return box;
        })).setHeader(selectAllBox).setWidth("var(--app-line-item-control-column-width)").setFlexGrow(0).setKey("__select");
    }

    private void updateSelectionState() {
        if (!selectedRows.isEmpty()) {
            Set<T> live = Collections.newSetFromMap(new IdentityHashMap<>());
            live.addAll(rows);
            selectedRows.retainAll(live);
        }
        int count = selectedRows.size();
        if (count == 0) {
            mobileSelecting = false;
        }
        getContent().getClassNames().set("ile-selecting", mobileSelecting);
        if (deleteSelectedBtn != null) {
            deleteSelectedBtn.setVisible(selecting() && count > 0);
            deleteSelectedBtn.setText(LocalizationProvider.localize("Delete selected ({0})",
                    "line_item_editor.delete_selected_btn", count).replace("{0}", String.valueOf(count)));
        }
        if (selectAllBox != null) {
            selectAllBox.setValue(count > 0 && count == rows.size());
            selectAllBox.setIndeterminate(count > 0 && count < rows.size());
        }
    }

    /** Caps the maximum number of rows. Default {@value #DEFAULT_MAX_ROWS}. */
    public void setMaxRows(int maxRows) {
        this.maxRows = Math.max(1, maxRows);
        updateKeyState();
    }

    /**
     * Sets a function that (re)builds the footer {@link TotalsCard} from the current row list,
     * called after every add/remove/replace and every {@link #notifyRowChanged(Object)} call.
     * Passing {@code null} removes the footer.
     */
    public void setFooter(Function<List<T>, TotalsCard> footer) {
        this.footerFunction = footer;
        if (footer != null && footerWrapper == null) {
            footerWrapper = Components.div().styleName(CssClasses.CLASS_ILE_FOOTER_WRAPPER).build();
            getContent().add(footerWrapper);
        }
        updateFooter();
    }

    /** Sets the empty-state title and description shown when there are no rows. */
    public void setEmptyState(String title, String description) {
        emptyState.setTitle(resolveText(title));
        emptyState.setDescription(resolveText(description));
    }

    /** Sets the empty-state icon. Default {@link LucideIcon#FORKLIFT}. */
    public void setEmptyIcon(LucideIcon icon) {
        emptyState.setIcon((icon != null ? icon : LucideIcon.FORKLIFT).create());
    }

    /** Sets the "Add item" button text (both the toolbar action and the empty-state action). */
    public void setAddButtonText(String text) {
        String resolved = resolveText(text);
        addText = resolved;
        emptyAddBtn.setText(resolved);
        updateAddButtonText();
    }

    /** The rows the add button adds: the bulk count when it is on, otherwise one. */
    private int requestedRows() {
        Integer count = bulkAddCountField != null ? bulkAddCountField.getValue() : null;
        return count == null || count < 1 ? 1 : count;
    }

    private void updateAddButtonText() {
        int count = requestedRows();
        addBtn.setText(count == 1 ? addText
                : LocalizationProvider.localize("Add {0} items", "line_item_editor.add_items_btn", count)
                        .replace("{0}", String.valueOf(count)));
    }

    /** Registers a listener invoked whenever rows are added, removed, replaced or edited. */
    public void setOnChangeListener(Consumer<List<T>> listener) {
        this.changeListener = listener;
    }

    // ── Public row API ───────────────────────���───────────────────────────────

    /** Appends a new row created via the configured row factory, then refreshes the view. */
    public void addRow() {
        addRows(1);
    }

    /**
     * Appends {@code count} new rows created via the configured row factory (clamped to
     * {@link #setMaxRows}), highlighting them as "just added" (see {@link #notifyRowChanged(Object)}).
     */
    public void addRows(int count) {
        addRows(count, true);
    }

    /**
     * Appends {@code count} new rows created via the configured row factory (clamped to
     * {@link #setMaxRows}) <strong>without</strong> the "just added" highlight — intended for
     * initial, pre-populated rows (e.g. {@code LineItemEditorBuilder#initialRows(int)}) rather
     * than rows the user explicitly adds, which should not look permanently "new" on first paint.
     */
    public void addInitialRows(int count) {
        addRows(count, false);
    }

    private void addRows(int count, boolean markAsNew) {
        if (rowFactory == null) {
            throw new IllegalStateException("A rowFactory must be set (see setRowFactory(...)) before adding rows");
        }
        int available = maxRows - rows.size();
        int n = Math.max(0, Math.min(count, available));
        for (int i = 0; i < n; i++) {
            T row = rowFactory.get();
            rows.add(row);
            if (markAsNew) {
                newlyAddedRows.add(row);
            }
        }
        refreshAll();
    }

    /** Removes the given row (if present) and refreshes the view. */
    public void removeRow(T row) {
        // By identity: two lines with equal values are still different lines.
        if (rows.removeIf(r -> r == row)) {
            newlyAddedRows.remove(row);
            selectedRows.remove(row);
            refreshAll();
        }
    }

    /** Returns an unmodifiable snapshot of the current rows. */
    public List<T> getRows() {
        return Collections.unmodifiableList(rows);
    }

    /**
     * Runs every column's validators on every row and re-renders the rows, so invalid cells show their message.
     *
     * @return the first message of each invalid cell, empty when every row is valid
     */
    public List<String> validateRows() {
        List<String> errors = new ArrayList<>();
        for (T row : rows) {
            for (Column<T> column : columns) {
                for (Validator<T> validator : column.validators) {
                    try {
                        validator.validate(row);
                    } catch (Validator.ValidationException e) {
                        errors.add(e.getMessage());
                        break;
                    }
                }
            }
        }
        if (!errors.isEmpty()) {
            if (dataView != null) {
                dataView.refreshAll();
            }
            if (mobileEverActive) {
                refreshCards();
                refreshMobileForms();
            }
        }
        return errors;
    }

    // -----------------------------------------------------------------------
    // Action buttons access (e.g. for per-user visibility/authorization control)
    // -----------------------------------------------------------------------

    /** Returns the toolbar "Add" {@link Button}. */
    public Button getAddButton() {
        return addBtn;
    }

    /** Returns the empty-state "Add" {@link Button}, shown when there are no rows. */
    public Button getEmptyAddButton() {
        return emptyAddBtn;
    }

    /** Returns the "Show Details" toggle, if any column is a detail column. The browser handles its clicks. */
    public Component getToggleDetailsButton() {
        return toggleDetailsBtn;
    }

    /** Returns the item picker trigger {@link Button}, if the picker feature is enabled. */
    public Button getPickerButton() {
        return pickerBtn;
    }

    /** Replaces all current rows with the given list and refreshes the view. */
    public void setRows(List<T> newRows) {
        rows.clear();
        newlyAddedRows.clear();
        selectedRows.clear();
        if (newRows != null) {
            rows.addAll(newRows);
        }
        refreshAll();
    }

    /**
     * Notifies the editor that a single row's data changed (e.g. from a cell value-change
     * listener installed by a {@link Column} renderer), triggering a targeted single-row grid
     * refresh, a footer recompute and the change listener — without a full row-list refresh.
     * Also clears the row's "just added" highlight, if any: editing a row is what marks it as no
     * longer new.
     */
    public void notifyRowChanged(T row) {
        newlyAddedRows.remove(row);
        if (dataView != null) {
            dataView.refreshItem(row);
            // The refresh replaces the row's cells, focused one included: give the focus back.
            getContent().getElement().executeJs("this.__ileRestore && this.__ileRestore($0)",
                    rowIndexes.getOrDefault(row, -1));
        }
        refreshMobileFormRow(row);
        if (sheetForm != null && sheetRow == row) {
            fillSheetForm(sheetForm, row, false);
            if (mobileCardTitle != null) {
                sheet.setTitle(cardTitle(row));
            }
        }
        updateFooter();
        fireChange();
    }

    /**
     * Recomputes the footer and fires the change listener without re-rendering any row, so the
     * focused cell keeps its focus. Use it when a cell updates other cells in place.
     */
    public void refreshSummary() {
        updateFooter();
        fireChange();
    }

    // ── Responsive mobile card + edit Sheet (generic, opt-in) ────────────────

    /**
     * Enables a responsive mobile card list — shown in place of the {@link Grid} below the
     * {@code 640px} breakpoint (see {@code line-item-editor.css}) — with a bottom {@link Sheet}
     * edit form opened on tap. The edit form is built automatically by re-invoking each
     * {@link Column}'s renderer against the same row and labelling the resulting field (when it
     * implements {@link HasLabel}) with the column header — no extra per-domain wiring required.
     *
     * @param title    extracts the card's primary (bold) text from a row
     * @param subtitle extracts the card's secondary (muted) text from a row
     * @param value    extracts the card's trailing value text from a row
     */
    public void setMobileCard(Function<T, String> title, Function<T, String> subtitle, Function<T, String> value) {
        this.mobileCardTitle = title;
        this.mobileCardSubtitle = subtitle;
        this.mobileCardValue = value;
        if (cardsContainer == null) {
            cardsContainer = Components.div().styleName(CssClasses.CLASS_ILE_CARDS).build();
            // Directly after the table, so the cards sit where the rows do (above any footer).
            getContent().addComponentAtIndex(getContent().indexOf(gridWrapper) + 1, cardsContainer);
            // Only switch the mobile breakpoint from "scrollable table" to "card list" (see
            // line-item-editor.css) once a card fallback actually exists — otherwise consumers
            // that never call setMobileCard(...) would end up with nothing visible on mobile.
            getContent().addClassName(CssClasses.CLASS_ILE_HAS_MOBILE_CARDS);
        }
        if (mobileEverActive) {
            refreshCards();
        }
    }

    // ── Bulk "Add rows" toolbar stepper (generic, opt-in) ────────────────────

    /**
     * Adds a row-count stepper (1-50) in front of the toolbar's add button, so one click appends several rows in a
     * single refresh. The button then reads "Add N items".
     *
     * @param enabled {@code true} to show the row-count stepper
     */
    public void setBulkAddEnabled(boolean enabled) {
        if (enabled && bulkAddCountField == null) {
            addBulkAddControls();
        }
    }

    /** Sets whether the toolbar's single "Add item" button is visible. Default {@code true}. */
    public void setAddButtonVisible(boolean visible) {
        addButtonVisible = visible;
        updateEditControls();
    }

    /**
     * Shows the rows without any way to change them, e.g. the lines of a stored document in its detail view: the add,
     * bulk add, picker and delete controls, the delete and select columns and the phone edit sheet are gone. The
     * cells are whatever the column renderers return, so read-only columns should render values, not inputs. The
     * footer and the "Show Details" toggle stay.
     *
     * @param readOnly whether the rows can't be changed
     */
    public void setReadOnly(boolean readOnly) {
        if (readOnly == this.readOnly) {
            return;
        }
        this.readOnly = readOnly;
        getContent().getClassNames().set("ile-read-only", readOnly);
        if (readOnly) {
            selectedRows.clear();
            mobileSelecting = false;
        }
        updateEditControls();
        setColumns(new ArrayList<>(columns));
    }

    /** @return whether the rows can't be changed */
    public boolean isReadOnly() {
        return readOnly;
    }

    private boolean selecting() {
        return selectionEnabled && !readOnly;
    }

    /** Hides every toolbar control that changes the rows while read-only; "Show Details" only changes the view. */
    private void updateEditControls() {
        toolbarActions.getChildren().filter(c -> c != toggleDetailsBtn && c != deleteSelectedBtn)
                .forEach(c -> c.setVisible(!readOnly
                        && ((c != addBtn && c != bulkAddCountField) || addButtonVisible)));
        emptyAddBtn.setVisible(!readOnly);
        updateKeyState();
        updateKeysHint();
        updateSelectionState();
    }

    // ── Generic catalog / bulk-content picker dialog (opt-in) ────────────────

    /**
     * Configures a generic two-panel "picker" dialog — a searchable catalog on the left, the
     * current selection with per-item quantity steppers on the right — opened from a toolbar
     * button, letting the user create several rows at once from an arbitrary catalog/suggestion
     * type {@code S} (unrelated to the row bean type {@code T}).
     *
     * @param <S>             the catalog/suggestion item type
     * @param buttonText      the toolbar button text (e.g. {@code "Pick Items"})
     * @param catalog         the catalog to search/select from
     * @param primaryLabel    extracts the catalog entry's primary (bold) label
     * @param secondaryLabel  extracts the catalog entry's secondary (muted) label (may be null)
     * @param rowMapper       builds a new row from a selected catalog entry and its chosen quantity
     */
    public <S> void setItemPicker(String buttonText, List<S> catalog, Function<S, String> primaryLabel,
            Function<S, String> secondaryLabel, BiFunction<S, Integer, T> rowMapper) {
        this.pickerButtonText = (buttonText != null) ? buttonText
                : LocalizationProvider.localize("Pick Items", "line_item_editor.picker_btn");
        this.pickerCatalog = catalog;
        this.pickerPrimaryLabel = primaryLabel;
        this.pickerSecondaryLabel = secondaryLabel;
        this.pickerRowMapper = rowMapper;
        if (pickerBtn == null && catalog != null) {
            addItemPickerButton();
        }
    }

    // ── Static factory ────────────────────────────────────────────────────────

    /**
     * Creates a new {@link LineItemEditorBuilder} for the given item type — the preferred,
     * fluent entry point (equivalent to {@link Components#lineItemEditor(Class)}).
     *
     * @param <T> the row bean type
     * @param itemType the row bean class (not null)
     * @return a new {@link LineItemEditorBuilder}
     */
    public static <T> LineItemEditorBuilder<T> builder(Class<T> itemType) {
        return LineItemEditorBuilder.create(itemType);
    }

    // ── Internal validation (invoked by the builder) ─────────────────────────

    /**
     * Validates that this instance is minimally usable, throwing {@link IllegalStateException}
     * otherwise. Invoked by {@link LineItemEditorBuilder#build()}.
     */
    public void validateConfiguration() {
        if (rowFactory == null) {
            throw new IllegalStateException("A rowFactory(...) is required to build an LineItemEditor");
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException("At least one addColumn(...) is required to build an LineItemEditor");
        }
    }

    // ── Grid ──────────────────────────────────────────────────────────────────

    private Grid<T> buildGrid() {
        var g = new Grid<>(itemType, false);
        g.setAllRowsVisible(true);
        g.addThemeVariants(GridVariant.NO_BORDER, GridVariant.NO_ROW_BORDERS);
        g.addClassName(CssClasses.CLASS_ILE_GRID);
        // Row highlighting for newly added rows is applied directly on each rendered cell
        // component (see addColumn(...)'s ComponentRenderer, class "ile-cell-new") rather than
        // via Grid#setPartNameGenerator(...): the generator only marks the shadow-DOM cell parts,
        // which produced a segmented per-cell border instead of a single clean row highlight.
        dataView = g.setItems(rows);
        return g;
    }

    /** Keeps the grid's {@code aria-label} in sync with the current title (A11Y). */
    private void updateGridAriaLabel() {
        String title = titleSpan != null ? titleSpan.getText() : "";
        grid.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("{0} grid", "line_item_editor.grid_aria_label", title));
    }

    private void addDetailsToggleButton() {
        // Shown and hidden in the browser: both labels are in the DOM and the script hides the inactive one. The detail
        // columns stay visible to Flow (it sends no cell data for an invisible column) and are hidden by the
        // column's own "hidden" property.
        Span show = new Span(LocalizationProvider.localize("Show Details", "line_item_editor.show_details"));
        show.addClassName(CssClasses.CLASS_ILE_DETAILS_TOGGLE_SHOW);
        Span hide = new Span(LocalizationProvider.localize("Hide Details", "line_item_editor.hide_details"));
        hide.addClassName(CssClasses.CLASS_ILE_DETAILS_TOGGLE_HIDE);
        hide.getElement().setAttribute("hidden", true);
        // No server click listener (see ClientButton): the click costs no round trip.
        toggleDetailsBtn = new ClientButton(show, hide);
        toggleDetailsBtn.addClassName(CssClasses.CLASS_ILE_DETAILS_TOGGLE);
        toggleDetailsBtn.getThemeNames().addAll(List.of("tertiary", "small"));
        toggleDetailsBtn.getElement().setAttribute("aria-pressed", "false");
        toolbarActions.add(toggleDetailsBtn);
        installDetailsToggle();
    }

    /**
     * Installs the browser-side handler once per editor element and applies the state the user last chose, so the
     * choice survives {@link #setColumns(List)}.
     */
    private void installDetailsToggle() {
        if (!detailsToggleInstalled) {
            detailsToggleInstalled = true;
            getContent().addAttachListener(e -> runDetailsToggleScript());
        }
        getContent().getUI().ifPresent(ui -> runDetailsToggleScript());
    }

    private void runDetailsToggleScript() {
        getContent().getElement().executeJs("""
                const root = this;
                const apply = () => {
                  const on = !!root.__ileDetails;
                  root.querySelectorAll('vaadin-grid-column[data-ile-detail]').forEach(c => c.hidden = !on);
                  root.querySelectorAll('.ile-details-toggle').forEach(b => {
                    b.setAttribute('aria-pressed', String(on));
                    b.querySelector('.ile-details-toggle__show').hidden = on;
                    b.querySelector('.ile-details-toggle__hide').hidden = !on;
                  });
                };
                apply();
                if (root.__ileDetailsBound) return;
                root.__ileDetailsBound = true;
                root.addEventListener('click', ev => {
                  if (!ev.target.closest('.ile-details-toggle')) return;
                  root.__ileDetails = !root.__ileDetails;
                  apply();
                });""");
    }

    // ── Refresh helpers ──────────────────────────────────────────────────────

    private void refreshAll() {
        rowIndexes.clear();
        for (int i = 0; i < rows.size(); i++) {
            rowIndexes.put(rows.get(i), i);
        }
        updateKeyState();
        updateSelectionState();
        if (dataView != null) {
            dataView.refreshAll();
        }
        boolean empty = rows.isEmpty();
        // Hidden by attribute, not setVisible: an invisible node holds back the grid's queued column updates, which
        // then fail on the client when the columns were replaced in the meantime.
        gridWrapper.getElement().setAttribute("hidden", empty);
        // Skip rebuilding the mobile representations entirely until the client has actually
        // reported crossing into the mobile breakpoint at least once (see #mobileEverActive) —
        // avoids maintaining a second, always-hidden copy of every row's components for
        // desktop-only sessions.
        if (mobileEverActive) {
            if (cardsContainer != null) {
                cardsContainer.setVisible(!empty);
                refreshCards();
            }
            mobileFormsContainer.setVisible(!empty);
            refreshMobileForms();
        }
        emptyState.setVisible(empty);
        countBadge.setText(rows.size() + (rows.size() == 1 ? " item" : " items"));
        countBadge.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("{0} items in the list", "line_item_editor.count_aria", rows.size()));
        updateFooter();
        fireChange();
    }

    private void updateFooter() {
        if (footerFunction == null || footerWrapper == null) {
            return;
        }
        TotalsCard card = footerFunction.apply(getRows());
        Component current = footerWrapper.getChildren().findFirst().orElse(null);
        // Re-adding the same card would recreate its browser element and lose state the user changed there.
        if (card == current) {
            return;
        }
        footerWrapper.removeAll();
        if (card != null) {
            footerWrapper.add(card);
        }
    }

    private void fireChange() {
        if (changeListener != null) {
            changeListener.accept(getRows());
        }
    }

    // ── Keyboard: spreadsheet-style navigation and row shortcuts ─────────────

    /**
     * Installs one delegated {@code keydown} listener on the editor's root (once per client element)
     * that handles, for grid cells (every cell carries {@code data-ile-row} and {@code data-ile-col}):
     * <ul>
     * <li>Enter / Shift+Enter: same column, next / previous row, entirely in the browser; Enter on the
     * last row adds a row;</li>
     * <li>Tab on the last editable cell of the last row: adds a row and focuses its first cell;</li>
     * <li>Ctrl/⌘+D: duplicates the row (only with a {@link #setRowCopier(UnaryOperator) row copier});</li>
     * <li>Alt+Shift+↑/↓: moves the row.</li>
     * </ul>
     * Navigation needs no server round trip: the row count and the allowed actions are attributes on
     * the root ({@link #updateKeyState()}). Structural shortcuts make one call each, like a button
     * click. Queries are scoped to this editor, so two editors on one page don't interfere.
     */
    private void installKeyboardNav() {
        getContent().getElement().executeJs("""
                const root = this;
                if (root.__ileKeys) return;
                root.__ileKeys = true;
                const grid = root.querySelector('vaadin-grid');
                const editable = el => el && el.focusElement !== undefined && !el.disabled && !el.readonly
                        && el.offsetParent !== null;
                const cellAt = (r, c) => root.querySelector('[data-ile-row="' + r + '"][data-ile-col="' + c + '"]');
                const rowCells = r => Array.from(root.querySelectorAll('[data-ile-row="' + r + '"][data-ile-col]'))
                        .filter(editable)
                        .sort((a, b) => a.getBoundingClientRect().left - b.getBoundingClientRect().left);
                const focusCell = el => {
                    el.focus();
                    if (el.inputElement && el.inputElement.select) el.inputElement.select();
                };
                // Focuses a cell after a server round trip: the grid renders asynchronously and may
                // need to scroll the row into its virtual window first.
                root.__ileFocus = (r, c) => {
                    let tries = 0;
                    const attempt = () => {
                        const el = cellAt(r, c);
                        if (el && editable(el)) { focusCell(el); return; }
                        if (tries === 0 && grid && grid.scrollToIndex) grid.scrollToIndex(r);
                        if (++tries < 20) requestAnimationFrame(attempt);
                    };
                    requestAnimationFrame(attempt);
                };
                // Like a spreadsheet, the cell being edited keeps the focus. Changing one value can
                // re-render the whole row on the server (picking an item fills its rate, tax...),
                // which replaces the focused field; the server then calls __ileRestore for that row.
                root.addEventListener('focusin', e => {
                    for (const n of e.composedPath()) {
                        if (n === root) break;
                        if (n.hasAttribute && n.hasAttribute('data-ile-row')) {
                            root.__ileLast = { r: n.getAttribute('data-ile-row'), c: n.getAttribute('data-ile-col'), el: n };
                            return;
                        }
                    }
                });
                root.__ileRestore = r => {
                    const last = root.__ileLast;
                    if (!last || last.r !== String(r)) return;
                    let tries = 0;
                    const attempt = () => {
                        const a = document.activeElement;
                        const onOld = a && a !== document.body && a.isConnected && root.contains(a)
                                && a.closest && a.closest('[data-ile-row]') === last.el && last.el.isConnected;
                        if (a && a !== document.body && !onOld) return; // the user moved on
                        const el = cellAt(last.r, last.c);
                        if (!onOld && el && editable(el)) { el.focus(); return; }
                        if (++tries < 20) requestAnimationFrame(attempt);
                    };
                    requestAnimationFrame(attempt);
                };
                root.addEventListener('keydown', e => {
                    let cell = null;
                    for (const n of e.composedPath()) {
                        if (n === root) break;
                        if (n.hasAttribute && n.hasAttribute('data-ile-row')) { cell = n; break; }
                    }
                    if (!cell) return;
                    if (cell.opened || document.querySelector('vaadin-combo-box-overlay[opened]')) return;
                    const r = parseInt(cell.getAttribute('data-ile-row'), 10);
                    const c = cell.getAttribute('data-ile-col');
                    // A field syncs its value on 'change' (blur); commit it first so the server
                    // never acts on, or re-renders over, a value still being typed.
                    const commit = () => cell.dispatchEvent(new CustomEvent('change'));
                    const last = parseInt(root.getAttribute('data-ile-rows') || '0', 10) - 1;
                    const canAdd = root.hasAttribute('data-ile-add');
                    const mod = e.ctrlKey || e.metaKey;
                    if (r < 0) return;
                    if (e.key === 'Enter' && !mod && !e.altKey) {
                        e.preventDefault();
                        e.stopPropagation();
                        const target = r + (e.shiftKey ? -1 : 1);
                        if (target > last) {
                            if (canAdd) { commit(); root.$server.keyAppend(c); }
                            return;
                        }
                        const el = cellAt(target, c);
                        if (el && editable(el)) focusCell(el); else if (target >= 0) root.__ileFocus(target, c);
                        return;
                    }
                    if (e.key === 'Tab' && !e.shiftKey && !mod && !e.altKey && r === last && canAdd) {
                        const cells = rowCells(r);
                        if (cells.length && cells[cells.length - 1] === cell) {
                            e.preventDefault();
                            commit();
                            root.$server.keyAppend(cells[0].getAttribute('data-ile-col'));
                        }
                        return;
                    }
                    if (mod && !e.altKey && !e.shiftKey && (e.key === 'd' || e.key === 'D')
                            && root.hasAttribute('data-ile-copy')) {
                        e.preventDefault();
                        commit();
                        root.$server.keyDuplicate(r, c);
                        return;
                    }
                    if (e.altKey && e.shiftKey && !mod && (e.key === 'ArrowUp' || e.key === 'ArrowDown')
                            && root.hasAttribute('data-ile-move')) {
                        e.preventDefault();
                        const d = e.key === 'ArrowUp' ? -1 : 1;
                        if (r + d >= 0 && r + d <= last) { commit(); root.$server.keyMove(r, d, c); }
                    }
                });
                """);
    }

    /**
     * Writes the facts the key handler needs on the root element, so navigation never has to ask
     * the server: the row count, and whether adding, duplicating and moving rows are allowed.
     */
    private void updateKeyState() {
        com.vaadin.flow.dom.Element root = getContent().getElement();
        root.setAttribute("data-ile-rows", String.valueOf(rows.size()));
        root.setAttribute("data-ile-add", canKeyAdd());
        root.setAttribute("data-ile-copy", !readOnly && rowCopier != null);
        root.setAttribute("data-ile-move", !readOnly);
    }

    private boolean canKeyAdd() {
        return !readOnly && addButtonVisible && rowFactory != null && rows.size() < maxRows;
    }

    private void updateKeysHint() {
        if (keysHint == null) {
            return;
        }
        String copy = rowCopier == null ? ""
                : LocalizationProvider.localize(" · Ctrl/⌘+D: duplicate", "line_item_editor.keys_hint_copy");
        keysHint.setText(LocalizationProvider.localize(
                "Enter: next line · Tab on the last cell: new line · Alt+Shift+↑/↓: move",
                "line_item_editor.keys_hint") + copy);
        keysHint.setVisible(!readOnly);
    }

    @ClientCallable
    private void keyAppend(String column) {
        if (!canKeyAdd()) {
            return;
        }
        addRows(1);
        focusCell(rows.size() - 1, column);
    }

    @ClientCallable
    private void keyDuplicate(int index, String column) {
        if (readOnly || rowCopier == null || index < 0 || index >= rows.size()) {
            return;
        }
        if (duplicateRow(rows.get(index)) != null) {
            focusCell(index + 1, column);
        }
    }

    @ClientCallable
    private void keyMove(int index, int delta, String column) {
        if (readOnly || index < 0 || index >= rows.size()) {
            return;
        }
        if (moveRow(rows.get(index), delta)) {
            focusCell(index + delta, column);
        }
    }

    private void focusCell(int index, String column) {
        getContent().getElement().executeJs("this.__ileFocus && this.__ileFocus($0, $1)", index, column);
    }

    /**
     * Sets how a row is copied, which turns on Ctrl/⌘+D (duplicate the row below itself). The copy
     * must be a new object; {@code null} turns duplication off.
     *
     * @param rowCopier the row copier
     */
    public void setRowCopier(UnaryOperator<T> rowCopier) {
        this.rowCopier = rowCopier;
        updateKeyState();
        updateKeysHint();
    }

    /**
     * Inserts a copy of {@code row} directly below it, using the {@link #setRowCopier(UnaryOperator)
     * row copier}.
     *
     * @param row the row to copy
     * @return the copy, or {@code null} if there is no copier, the row is not in the editor or the
     *         editor is full
     */
    public T duplicateRow(T row) {
        int index = indexOf(row);
        if (rowCopier == null || index < 0 || rows.size() >= maxRows) {
            return null;
        }
        T copy = rowCopier.apply(row);
        if (copy == null || copy == row) {
            return null;
        }
        rows.add(index + 1, copy);
        newlyAddedRows.add(copy);
        refreshAll();
        return copy;
    }

    /**
     * Moves {@code row} up ({@code delta < 0}) or down ({@code delta > 0}) by {@code |delta|} places.
     *
     * @param row the row to move
     * @param delta how many places to move it
     * @return whether the row moved
     */
    public boolean moveRow(T row, int delta) {
        int index = indexOf(row);
        int target = index + delta;
        if (index < 0 || delta == 0 || target < 0 || target >= rows.size()) {
            return false;
        }
        rows.add(target, rows.remove(index));
        refreshAll();
        return true;
    }

    private int indexOf(T row) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i) == row) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Lazily activates the mobile representations ({@link #mobileFormsContainer}, and
     * {@link #cardsContainer} if configured) the first time — and only the first time — the client
     * reports matching the {@code (max-width: 640px)} media query used by {@code line-item-editor.css}
     * (a single {@code matchMedia} listener installed once here, re-dispatched as a lightweight custom
     * DOM event so the server can react without polling). Until that happens, {@link #refreshAll()}
     * skips building the mobile fallback entirely for this instance — see {@link #mobileEverActive}.
     */
    private void installMobileActivationListener() {
        getContent().getElement().addEventListener("ile-mobile-change", event -> {
            boolean mobile = event.getEventData().get("event.detail.mobile").asBoolean();
            if (mobile && !mobileEverActive) {
                mobileEverActive = true;
                refreshMobileForms();
                mobileFormsContainer.setVisible(!rows.isEmpty());
                if (cardsContainer != null) {
                    refreshCards();
                    cardsContainer.setVisible(!rows.isEmpty());
                }
            }
        }).addEventData("event.detail.mobile");

        getContent().getElement().executeJs("""
                const root = this;
                const mq = window.matchMedia('(max-width: 640px)');
                const notify = () => root.dispatchEvent(
                        new CustomEvent('ile-mobile-change', { detail: { mobile: mq.matches } }));
                mq.addEventListener('change', notify);
                notify();
                """);
    }

    /**
     * Automatically clears a row's "just added" highlight ({@code ile-row-new} / {@code ile-cell-new} /
     * {@code ile-card-new}) the first time the user actually edits one of its cells, without requiring
     * every {@link Column} renderer to remember to call {@link #notifyRowChanged(Object)} itself; also
     * (re)runs the column's Holon {@link Validator}s (see {@link Column#validator(Validator)}) against
     * the row on every such edit (see {@link #validateCell(Column, Object, Component)}).
     *
     * <p>When the rendered {@code cell} implements {@link HasValue}, a value-change listener is
     * attached that reacts as soon as a <em>client-originated</em> change is observed. Only
     * client-originated changes ({@link HasValue.ValueChangeEvent#isFromClient()}) are considered:
     * renderers commonly set the field's initial value programmatically when binding it to the row
     * bean, and such programmatic sets must not immediately clear the "new" highlight or run validation.
     */
    private void attachAutoNotify(Component cell, T row, Column<T> column) {
        if (cell instanceof HasValue<?, ?> hasValue) {
            hasValue.addValueChangeListener(event -> {
                if (event.isFromClient()) {
                    if (newlyAddedRows.contains(row)) {
                        notifyRowChanged(row);
                    }
                    validateCell(column, row, cell);
                }
            });
        }
    }

    /**
     * Runs {@code column}'s Holon {@link Validator}s (if any) against {@code row} and reflects the
     * outcome directly on the rendered {@code cell}, provided it implements {@link HasValidation} —
     * as every standard Vaadin field and every Holon {@code Input}-backed component does — via
     * {@code setInvalid(true)} / {@code setErrorMessage(...)}. Validators are evaluated in order; the
     * first {@link Validator.ValidationException} wins and its message is shown. A cell with no
     * configured validators, or one that does not implement {@link HasValidation}, is left untouched.
     */
    private void validateCell(Column<T> column, T row, Component cell) {
        if (column.validators.isEmpty() || !(cell instanceof HasValidation hasValidation)) {
            return;
        }
        String errorMessage = null;
        for (Validator<T> validator : column.validators) {
            try {
                validator.validate(row);
            } catch (Validator.ValidationException e) {
                errorMessage = e.getMessage();
                break;
            }
        }
        hasValidation.setInvalid(errorMessage != null);
        hasValidation.setErrorMessage(errorMessage != null ? errorMessage : "");
    }

    /**
     * A11Y helper: makes a plain, non-focusable {@link Div}/{@code Span} click target behave like
     * a native button for assistive technology and keyboard users — sets {@code role="button"},
     * {@code tabindex="0"}, an optional {@code aria-label}, and translates {@code Enter}/{@code Space}
     * keydowns into a click.
     */
    private static void makeAccessibleClickTarget(Component target, String ariaLabel) {
        target.getElement().setAttribute("role", "button");
        target.getElement().setAttribute("tabindex", "0");
        if (ariaLabel != null) {
            target.getElement().setAttribute("aria-label", ariaLabel);
        }
        target.getElement().executeJs("""
                const el = this;
                el.addEventListener('keydown', function(e) {
                    if (e.key === 'Enter' || e.key === ' ' || e.key === 'Spacebar') {
                        e.preventDefault();
                        el.click();
                    }
                });
                """);
    }

    // ── Responsive mobile cards ───────────────────────────────────────────────

    private void refreshCards() {
        if (cardsContainer == null) {
            return;
        }
        cardsContainer.removeAll();
        rows.forEach(row -> cardsContainer.add(buildCard(row)));
    }

    private Div buildCard(T row) {
        String titleText = cardTitle(row);
        Span titleSpan = Components.span().text(titleText).styleName(CssClasses.CLASS_ILE_CARD_TITLE).build();
        Span subtitleSpan = Components.span()
                .text(mobileCardSubtitle != null ? mobileCardSubtitle.apply(row) : "")
                .styleName(CssClasses.CLASS_ILE_CARD_SUBTITLE).build();
        Span valueSpan = Components.span()
                .text(mobileCardValue != null ? mobileCardValue.apply(row) : "")
                .styleName(CssClasses.CLASS_ILE_CARD_VALUE).build();

        Div left = Components.div().add(titleSpan, subtitleSpan).styleName(CssClasses.CLASS_ILE_CARD_LEFT).build();
        // valueSpan is a direct flex child of .ile-card: the old ".ile-card-right"
        // wrapper only contributed "flex-shrink: 0", which now lives on
        // .ile-card-value itself. buildCard() runs once per row, so that wrapper cost
        // one Component, one state node and one DOM node on every card.
        Div card = Components.div().add(left, valueSpan).styleName(CssClasses.CLASS_ILE_CARD).build();
        if (newlyAddedRows.contains(row)) {
            card.addClassName(CssClasses.CLASS_ILE_CARD_NEW);
        }
        if (selectedRows.contains(row)) {
            card.addClassName(CssClasses.CLASS_ILE_CARD_SELECTED);
        }
        if (readOnly) {
            return card;
        }
        card.addClickListener(e -> {
            if (selecting() && mobileSelecting) {
                select(row, !selectedRows.contains(row));
            } else {
                openMobileEditSheet(row);
            }
        });
        if (selecting()) {
            card.getElement().setAttribute("aria-pressed", String.valueOf(selectedRows.contains(row)));
            // Long press (500 ms without moving) starts selecting, like a native list.
            card.getElement().executeJs("""
                    const el = this; let t;
                    const cancel = () => clearTimeout(t);
                    el.addEventListener('pointerdown', () => { t = setTimeout(() => {
                        el.__ileLong = true; el.dispatchEvent(new CustomEvent('ile-long-press')); }, 500); });
                    ['pointerup', 'pointerleave', 'pointercancel', 'pointermove'].forEach(n => el.addEventListener(n, cancel));
                    el.addEventListener('click', e => { if (el.__ileLong) { el.__ileLong = false;
                        e.stopImmediatePropagation(); e.preventDefault(); } }, true);
                    """);
            card.getElement().addEventListener("ile-long-press", e -> {
                mobileSelecting = true;
                select(row, true);
            });
        }
        makeAccessibleClickTarget(card,
                LocalizationProvider.localize("Edit {0}", "line_item_editor.mobile_card_aria", titleText));
        return card;
    }

    private void openMobileEditSheet(T row) {
        var form = new FormLayout();
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        // A row the user has just added is not validated yet, as in the grid: no red fields before any input.
        fillSheetForm(form, row, newlyAddedRows.contains(row));

        Button deleteBtn = Components.button()
                .text(LocalizationProvider.localize("Delete Row", "line_item_editor.mobile_delete_btn"))
                .error().tertiary()
                .withClickListener(e -> {
                    removeRow(row);
                    sheet.close();
                }).build();

        Div body = Components.div().add(form, deleteBtn).styleName(CssClasses.CLASS_ILE_SHEET_BODY).build();
        sheetRow = row;
        sheetForm = form;
        sheet = Sheet.builder(Sheet.Side.BOTTOM)
                .title(mobileCardTitle != null ? cardTitle(row)
                        : LocalizationProvider.localize("Edit Item", "line_item_editor.mobile_edit_default_title"))
                .content(body)
                .fullscreenOnMobile(true)
                .onClose(() -> {
                    sheetRow = null;
                    sheetForm = null;
                    sheet = null;
                    refreshAll();
                })
                .build();
        sheet.open();
    }

    private void fillSheetForm(FormLayout form, T row, boolean untouched) {
        form.removeAll();
        for (Column<T> column : columns) {
            Component field = column.renderer.apply(row);
            attachAutoNotify(field, row, column);
            if (field instanceof HasLabel hasLabel) {
                hasLabel.setLabel(column.header);
                if (!untouched) {
                    validateCell(column, row, field);
                }
                form.add(field);
            } else {
                // A computed (read-only) cell: show it as a labelled value row.
                form.add(Components.div()
                        .add(Components.span().text(column.header).styleName(CssClasses.CLASS_ILE_SHEET_VALUE_LABEL).build(), field)
                        .styleName(CssClasses.CLASS_ILE_SHEET_VALUE).build());
            }
        }
    }

    /** The card / sheet title of a row; a row with no title yet (no item picked) reads "New item". */
    private String cardTitle(T row) {
        String title = mobileCardTitle != null ? mobileCardTitle.apply(row) : null;
        return title == null || title.isBlank()
                ? LocalizationProvider.localize("New item", "line_item_editor.mobile_card_untitled")
                : title;
    }

    // ── Responsive mobile FormLayout fallback (always on, used when no
    // setMobileCard(...) card/sheet view is configured) ──────────────────────

    private void refreshMobileForms() {
        mobileFormsByRow.clear();
        mobileFormsContainer.removeAll();
        rows.forEach(row -> {
            Div form = buildMobileForm(row);
            mobileFormsByRow.put(row, form);
            mobileFormsContainer.add(form);
        });
    }

    /** Rebuilds and swaps in place the single row's mobile form (targeted refresh, mirroring
     * the grid's {@code dataView.refreshItem(row)}), avoiding a full container rebuild — and thus
     * avoiding disrupting focus/scroll on every other row — whenever a single field changes. */
    private void refreshMobileFormRow(T row) {
        Div oldForm = mobileFormsByRow.get(row);
        if (oldForm == null) {
            return;
        }
        Div newForm = buildMobileForm(row);
        mobileFormsContainer.replace(oldForm, newForm);
        mobileFormsByRow.put(row, newForm);
    }

    private Div buildMobileForm(T row) {
        List<Component> fields = new ArrayList<>();
        for (Column<T> column : columns) {
            Component field = column.renderer.apply(row);
            if (field instanceof HasLabel hasLabel) {
                hasLabel.setLabel(column.header);
            }
            attachAutoNotify(field, row, column);
            validateCell(column, row, field);
            fields.add(field);
        }
        var form = new FormLayout(fields.toArray(new Component[0]));
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        form.addClassName(CssClasses.CLASS_ILE_MOBILE_FORM_FIELDS);

        Button deleteBtn = Components.button()
                .text(LocalizationProvider.localize("Remove", "line_item_editor.mobile_form_remove_btn"))
                .icon(LucideIcon.TRASH).error().tertiary()
                .withClickListener(e -> removeRow(row)).build();
        deleteBtn.addThemeVariants(ButtonVariant.SMALL);

        deleteBtn.setVisible(!readOnly);
        Div rowForm = Components.div().add(form, deleteBtn).styleName(CssClasses.CLASS_ILE_MOBILE_FORM_ROW).build();
        if (selecting()) {
            Checkbox box = new Checkbox(LocalizationProvider.localize("Select", "line_item_editor.select_label"),
                    selectedRows.contains(row));
            box.addClassName(CssClasses.CLASS_ILE_SELECT);
            box.addValueChangeListener(e -> {
                if (e.isFromClient()) {
                    select(row, Boolean.TRUE.equals(e.getValue()));
                }
            });
            rowForm.addComponentAsFirst(box);
        }
        if (newlyAddedRows.contains(row)) {
            rowForm.addClassName(CssClasses.CLASS_ILE_MOBILE_FORM_ROW_NEW);
        }
        return rowForm;
    }

    // ── Bulk "Add rows" toolbar controls ──────────────────────────────────────

    private void addBulkAddControls() {
        bulkAddCountField = new IntegerField();
        bulkAddCountField.addClassName(CssClasses.CLASS_ILE_ROW_COUNT_FIELD);
        bulkAddCountField.setValue(1);
        bulkAddCountField.setMin(1);
        bulkAddCountField.setMax(50);
        bulkAddCountField.setStepButtonsVisible(true);
        String rowsCountLabel = LocalizationProvider.localize("Number of rows to add", "line_item_editor.rows_count_aria");
        bulkAddCountField.setTitle(rowsCountLabel);
        bulkAddCountField.setAriaLabel(rowsCountLabel);

        bulkAddCountField.addValueChangeListener(e -> updateAddButtonText());

        toolbarActions.addComponentAtIndex(toolbarActions.indexOf(addBtn), bulkAddCountField);
        updateEditControls();
    }

    // ── Generic catalog / bulk-content picker dialog ─────────────────────────

    private void addItemPickerButton() {
        pickerBtn = Components.button().text(pickerButtonText).icon(LucideIcon.SEARCH).tertiary()
                .withClickListener(e -> openItemPickerDialog()).build();
        pickerBtn.addThemeVariants(ButtonVariant.SMALL);
        toolbarActions.add(pickerBtn);
        updateEditControls();
    }

    @SuppressWarnings("unchecked")
    private void openItemPickerDialog() {
        var dialog = new Dialog();
        dialog.setHeaderTitle(pickerButtonText);
        dialog.addClassName(CssClasses.CLASS_LINE_ITEM_EDITOR_DIALOG);
        dialog.setCloseOnOutsideClick(true);

        var selection = new LinkedHashMap<Object, Integer>();
        var searchHolder = new String[]{""};
        var renderRef = new Runnable[1];

        var searchField = new TextField();
        com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport.require(searchField, "utilities.css");
        searchField.addClassName(CssClasses.CLASS_UI_WIDTH_FULL);
        searchField.setPlaceholder(
                LocalizationProvider.localize("Type to search…", "line_item_editor.picker_search_placeholder"));
        searchField.setAriaLabel(LocalizationProvider.localize("Search catalog", "line_item_editor.picker_search_aria"));
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.setValueChangeTimeout(300);

        Div searchWrapper = Components.div().add(searchField).styleName(CssClasses.CLASS_ILE_BULK_SEARCH_WRAPPER).build();
        Div itemList = Components.div().styleName(CssClasses.CLASS_ILE_BULK_ITEM_LIST).build();
        itemList.getElement().setAttribute("role", "listbox");
        Div leftPanel = Components.div().add(searchWrapper, itemList).styleName(CssClasses.CLASS_ILE_BULK_LEFT).build();

        Span selectedTitle = Components.span()
                .text(LocalizationProvider.localize("Selected Items", "line_item_editor.picker_selected_title"))
                .styleName(CssClasses.CLASS_ILE_BULK_SELECTED_TITLE).build();
        Span countBadge = Components.span().text("0").styleName(CssClasses.CLASS_ILE_BULK_COUNT_BADGE).build();
        Span totalQtyLabel = Components.span()
                .text(LocalizationProvider.localize("Total Quantity: {0}", "line_item_editor.picker_total_qty", 0)
                        .replace("{0}", "0"))
                .styleName(CssClasses.CLASS_ILE_BULK_TOTAL_QTY).build();
        totalQtyLabel.getElement().setAttribute("aria-live", "polite");

        Div rightHeader = Components.div().add(selectedTitle, countBadge, totalQtyLabel)
                .styleName(CssClasses.CLASS_ILE_BULK_RIGHT_HEADER).build();
        Div selectedList = Components.div().styleName(CssClasses.CLASS_ILE_BULK_SELECTED_LIST).build();
        Div rightPanel = Components.div().add(rightHeader, selectedList).styleName(CssClasses.CLASS_ILE_BULK_RIGHT).build();

        Div split = Components.div().add(leftPanel, rightPanel).styleName(CssClasses.CLASS_ILE_BULK_SPLIT).build();
        dialog.add(split);

        renderRef[0] = () -> {
            itemList.removeAll();
            String filter = searchHolder[0].toLowerCase(Locale.ROOT);
            ((List<Object>) pickerCatalog).stream()
                    .filter(s -> filter.isEmpty()
                            || String.valueOf(pickerPrimaryLabel.apply(s)).toLowerCase(Locale.ROOT).contains(filter)
                            || (pickerSecondaryLabel != null && String.valueOf(pickerSecondaryLabel.apply(s))
                                    .toLowerCase(Locale.ROOT).contains(filter)))
                    .forEach(s -> {
                        boolean sel = selection.containsKey(s);
                        String primary = String.valueOf(pickerPrimaryLabel.apply(s));

                        Span nameSpan = Components.span().text(primary)
                                .styleName(CssClasses.CLASS_ILE_BULK_ITEM_NAME).build();
                        Div textCol = Components.div().add(nameSpan).styleName(CssClasses.CLASS_ILE_BULK_ITEM_TEXT).build();
                        if (pickerSecondaryLabel != null) {
                            textCol.add(Components.span().text(String.valueOf(pickerSecondaryLabel.apply(s)))
                                    .styleName(CssClasses.CLASS_ILE_BULK_ITEM_META).build());
                        }
                        Div itemRow = Components.div().add(textCol).styleName(CssClasses.CLASS_ILE_BULK_ITEM_ROW).build();
                        if (sel) {
                            itemRow.addClassName(CssClasses.CLASS_ILE_BULK_ITEM_ROW_SELECTED);
                            var check = LucideIcon.CHECK_CIRCLE.create();
                            check.addClassName(CssClasses.CLASS_ILE_BULK_ITEM_CHECK);
                            check.getElement().setAttribute("aria-hidden", "true");
                            itemRow.add(check);
                        }
                        itemRow.getElement().setAttribute("role", "option");
                        itemRow.getElement().setAttribute("aria-selected", String.valueOf(sel));
                        makeAccessibleClickTarget(itemRow, LocalizationProvider.localize(
                                "{0}, press Enter to toggle selection", "line_item_editor.picker_item_aria", primary));
                        itemRow.addClickListener(e -> {
                            if (selection.remove(s) == null) {
                                selection.put(s, 1);
                            }
                            renderRef[0].run();
                        });
                        itemList.add(itemRow);
                    });

            selectedList.removeAll();
            selection.forEach((s, qty) -> {
                int[] qHolder = {qty};
                Span nameLabel = Components.span().text(String.valueOf(pickerPrimaryLabel.apply(s)))
                        .styleName(CssClasses.CLASS_ILE_BULK_SELECTED_NAME).build();

                Button minusBtn = Components.button().icon(LucideIcon.MINUS).tertiary()
                        .styleName(CssClasses.CLASS_ILE_BULK_QTY_BTN)
                        .ariaLabel("Decrease quantity", "line_item_editor.picker_decrease_qty_aria")
                        .build();
                minusBtn.addThemeVariants(ButtonVariant.SMALL);
                Span qtySpan = Components.span().text(String.valueOf(qHolder[0])).styleName(CssClasses.CLASS_ILE_BULK_QTY_VALUE)
                        .build();
                Button plusBtn = Components.button().icon(LucideIcon.PLUS).tertiary()
                        .styleName(CssClasses.CLASS_ILE_BULK_QTY_BTN)
                        .ariaLabel("Increase quantity", "line_item_editor.picker_increase_qty_aria")
                        .build();
                plusBtn.addThemeVariants(ButtonVariant.SMALL);

                minusBtn.addClickListener(e -> {
                    if (qHolder[0] <= 1) {
                        selection.remove(s);
                        renderRef[0].run();
                        return;
                    }
                    qHolder[0]--;
                    selection.put(s, qHolder[0]);
                    qtySpan.setText(String.valueOf(qHolder[0]));
                    syncPickerTotals(selection, countBadge, totalQtyLabel);
                });
                plusBtn.addClickListener(e -> {
                    qHolder[0]++;
                    selection.put(s, qHolder[0]);
                    qtySpan.setText(String.valueOf(qHolder[0]));
                    syncPickerTotals(selection, countBadge, totalQtyLabel);
                });

                Div stepper = Components.div().add(minusBtn, qtySpan, plusBtn).styleName(CssClasses.CLASS_ILE_BULK_QTY_STEPPER)
                        .build();
                Div selectedRow = Components.div().add(nameLabel, stepper).styleName(CssClasses.CLASS_ILE_BULK_SELECTED_ROW).build();
                selectedList.add(selectedRow);
            });

            syncPickerTotals(selection, countBadge, totalQtyLabel);
        };

        renderRef[0].run();

        searchField.addValueChangeListener(e -> {
            searchHolder[0] = e.getValue() != null ? e.getValue() : "";
            renderRef[0].run();
        });

        var cancelBtn = Components.button()
                .text(LocalizationProvider.localize("Cancel", "line_item_editor.picker_cancel_btn"))
                .tertiary().withClickListener(e -> dialog.close()).build();
        var confirmBtn = Components.button()
                .text(LocalizationProvider.localize("Add Items", "line_item_editor.picker_add_btn"))
                .icon(LucideIcon.PLUS).primary().onClick(e -> {
            if (selection.isEmpty()) {
                return;
            }
            selection.forEach((s, qty) -> {
                if (rows.size() < maxRows) {
                    T newRow = (T) pickerRowMapper.apply(s, qty);
                    rows.add(newRow);
                    newlyAddedRows.add(newRow);
                }
            });
            refreshAll();
            dialog.close();
        }).build();

        dialog.getFooter().add(cancelBtn, confirmBtn);
        dialog.open();
    }

    private void syncPickerTotals(Map<Object, Integer> selection, Span countBadge, Span totalQtyLabel) {
        int total = selection.values().stream().mapToInt(Integer::intValue).sum();
        countBadge.setText(String.valueOf(selection.size()));
        totalQtyLabel.setText(LocalizationProvider.localize("Total Quantity: {0}", "line_item_editor.picker_total_qty", total)
                .replace("{0}", String.valueOf(total)));
    }

    // ── Localization helpers ─────────────────────────────────────────────────

    private static String resolveText(String text) {
        return text != null ? text : "";
    }

    private static String resolve(Localizable localizable) {
        return LocalizationProvider.localize(localizable)
                .orElseGet(() -> localizable != null && localizable.getMessage() != null ? localizable.getMessage() : "");
    }

    // ── HasComponent ──────────────────────────────────────────────────────────

    @Override
    public Component getComponent() {
        return getContent();

    }
}



