package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.DialogConfigurator;
import com.holonplatform.vaadin.flow.components.BeanListing;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ItemListing;
import com.holonplatform.vaadin.flow.components.ItemListingMatrix;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.AttachEvent;
import com.holonplatform.vaadin.flow.components.PropertyListing;
import com.holonplatform.vaadin.flow.components.Selectable;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasTheme;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.contextmenu.MenuItem;
import java.util.function.BooleanSupplier;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.holonplatform.vaadin.flow.internal.components.DefaultDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.shared.Registration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.vaadin.lineawesome.LineAwesomeIcon;

/**
 * Search, filter, selection, and bulk-action toolbar intended for use above a
 * grid. Selection and filtering remain owned by the grid view; this component
 * exposes the visual state and action callbacks.
 */
@StyleSheet("context://grid-toolbar.css")
public class GridToolbar extends Div implements HasTheme {

    /** A bulk action with the two components that show it, so that its enabled state can follow the selection. */
    private record BulkAction(String label, Runnable action, boolean destructive, BooleanSupplier enabledWhen,
            Button button, MenuItem menuItem) {
    }

    private final Div defaultRow;
    private final Div selectedRow;
    private Div filterSlot;
    private final Div bulkActionsSlot;
    private final Span selectedCount;
    private final Span selectedLabel;
    private Span filterBadge;
    private final Input<String> searchInput;
    private Button filterButton;
    private Div filterTrigger;
    private final Button clearButton;
    private final Button moreButton;
    private Dialog filterDialog;
    private final ContextMenu moreMenu = new ContextMenu();
    private final List<BulkAction> bulkActions = new ArrayList<>();
    private boolean filterEnabled;

    private ContextMenu optionsMenu;
    private Button optionsMenuButton;

    private boolean sortEnabled;
    private boolean refreshEnabled;
    private boolean resetColumnWidthsEnabled;
    private boolean showHideColumnsEnabled;
    private boolean viewModeToggleEnabled;

    private ItemListingMatrix<?, ?> matrixListing;
    private Button matrixButton;

    private Registration selectionRegistration;
    private com.holonplatform.core.Registration listingSelectionRegistration;
    private DynamicFilterPanel<?> boundFilterPanel;
    private com.holonplatform.core.Registration filterPanelApplyRegistration;
    private com.holonplatform.core.Registration filterPanelChangeRegistration;
    private Component primaryAction;
    private Div afterSearchSlot;
    private transient Runnable clearSelectionAction = () -> {};

    public GridToolbar(Component... components) {
        this(false, components);
    }

    public GridToolbar(boolean filterEnabled, Component... components) {
        addClassName(CssClasses.CLASS_GRID_TOOLBAR);
        getElement().setAttribute("role", "toolbar");
        getElement().setAttribute("aria-label", LocalizationProvider.localize("Grid toolbar", "grid_toolbar.aria_label"));

        // Configure Search Field
        searchInput = Components.input.string()
                .placeholder("Search", "grid_toolbar.search_placeholder")
                .ariaLabel("Search", "grid_toolbar.search_aria")
                .prefixComponent(LucideIcon.SEARCH.create())
                .valueChangeMode(ValueChangeMode.TIMEOUT)
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_SEARCH)
                .build();
        getSearchField().setValueChangeTimeout(300);

        defaultRow = Components.div()
                .styleNames(CssClasses.CLASS_GRID_TOOLBAR_ROW, CssClasses.CLASS_GRID_TOOLBAR_DEFAULT)
                .elementConfiguration(el -> {
                    el.setAttribute("role", "region");
                    el.setAttribute("aria-label", LocalizationProvider.localize("Default toolbar actions", "grid_toolbar.default_row_aria"));
                })
                .add(searchInput.getComponent())
                .build();

        // Selected Row components
        selectedCount = Components.Badge.badgePillPrimary().build();

        selectedLabel = Components.span()
                .text("selected", "grid_toolbar.selected_label")
                .build();

        Div selectionInfo = Components.div()
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_SELECTION_INFO)
                .add(selectedCount, selectedLabel)
                .build();

        clearButton = UIUtils.Buttons.createCloseButton();
        clearButton.addClickListener(event -> {
            if (clearSelectionAction != null) {
                clearSelectionAction.run();
            }
        });

        bulkActionsSlot = Components.div().styleName(CssClasses.CLASS_GRID_TOOLBAR_BULK_ACTIONS)
                .visible(false)
                .build();

        moreButton = Components.button()
                .icon(LineAwesomeIcon.ELLIPSIS_H_SOLID.create())
                .ariaLabel("More bulk actions", "grid_toolbar.more_actions_aria")
                .tooltip("More bulk actions", "grid_toolbar.more_actions_tooltip")
                .tertiary()
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_MORE)
                .visible(false)
                .build();

        moreMenu.setTarget(moreButton);
        moreMenu.setOpenOnClick(true);

        selectedRow = Components.div()
                .styleNames(CssClasses.CLASS_GRID_TOOLBAR_ROW, CssClasses.CLASS_GRID_TOOLBAR_SELECTED)
                .elementConfiguration(el -> {
                    el.setAttribute("role", "region");
                    el.setAttribute("aria-live", "polite");
                    el.setAttribute("aria-label", LocalizationProvider.localize("Bulk actions", "grid_toolbar.selected_row_aria"));
                })
                .add(selectionInfo, clearButton, bulkActionsSlot, moreButton, moreMenu)
                .build();

        if (components != null && components.length > 0) {
            bulkActionsSlot.add(components);
        }
        updateBulkActionsSlotVisibility();
        add(defaultRow, selectedRow);
        setSelectedCount(0);

        this.filterEnabled = false;
        if (filterEnabled) {
            enableFilterUi();
        }
    }

    public void setSearchPlaceholder(Localizable placeholder) {
        Objects.requireNonNull(placeholder, "placeholder must not be null");
        getSearchField().setPlaceholder(LocalizationProvider.localize(placeholder).orElse(""));
    }

    public void setSearchPlaceholder(String placeholder) {
        setSearchPlaceholder(Localizable.builder().message(placeholder).build());
    }

    public void setSearchPlaceholder(String defaultPlaceholder, String messageCode, Object... arguments) {
        setSearchPlaceholder(Localizable.builder().message(defaultPlaceholder).messageCode(messageCode).messageArguments(arguments).build());
    }

    public TextField getSearchField() {return (TextField) searchInput.getComponent();}

    public Input<String> getSearchInput() {return searchInput;}

    public boolean isFilterEnabled() {
        return filterEnabled;
    }

    public void setFilterEnabled(boolean enabled) {
        if (this.filterEnabled == enabled) {
            return;
        }
        if (enabled) {
            enableFilterUi();
        } else {
            disableFilterUi();
        }
    }

    private void ensureFilterUi() {
        if (!filterEnabled) {
            enableFilterUi();
        }
    }

    private void enableFilterUi() {
        if (filterEnabled) {
            return;
        }

        filterButton = Components.button()
                .icon(LucideIcon.FILTER.create())
                .icon()
                .tertiary()
                .ariaLabel("Open filters", "grid_toolbar.filter_aria")
                .tooltip("Open filters", "grid_toolbar.filter_tooltip")
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_FILTER)
                .onClick(event -> {
                    if (boundFilterPanel != null && boundFilterPanel.isAnyActive()) {
                        boundFilterPanel.resetAll();
                    } else {
                        openFilterDialog();
                    }
                })
                .build();

        filterBadge = Components.span()
                .text("0")
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_BADGE)
                .elementConfiguration(el -> {
                    el.setAttribute("data-testid", "grid-toolbar-filter-badge");
                    el.setAttribute("aria-label", LocalizationProvider.localize("0 active filters", "grid_toolbar.active_filters_aria", 0));
                })
                .build();

        filterTrigger = Components.div()
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_FILTER_TRIGGER)
                .add(filterButton)
                .build();

        filterSlot = Components.div()
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_FILTER_CONTENT)
                .styleName(CssClasses.CLASS_LISTING_FILTER_DIALOG_BODY)
                .build();

        defaultRow.add(filterTrigger);
        filterEnabled = true;
    }

    /** Creates the filter dialog on first use. */
    private void ensureFilterDialog() {
        if (filterDialog != null) {
            return;
        }
        filterDialog = Components.dialog.create()
                .withTitle(Localizable.builder().message("Filter").messageCode("grid_toolbar.filter_dialog_title").build())
                .withSize(DialogConfigurator.DialogSize.XL)
                .withOpenedChangeListener(event -> {
                    if (event.isOpened()) {
                        attachFilterSlot();
                    }
                })
                .elementConfiguration(element -> element.setAttribute("aria-label", LocalizationProvider.localize("Filter options", "grid_toolbar.filter_dialog_aria")))
                .build();
        defaultRow.add(filterDialog);
    }

    private void disableFilterUi() {
        if (!filterEnabled) {
            return;
        }
        // The filter UI these listeners drive is about to be discarded, so the
        // registrations on the (externally owned, potentially longer-lived) panel
        // must go with it.
        removeFilterPanelBindings();
        if (defaultRow != null && filterTrigger != null) {
            defaultRow.remove(filterTrigger);
            if (filterDialog != null) {
                defaultRow.remove(filterDialog);
            }
        }
        filterTrigger = null;
        filterButton = null;
        filterBadge = null;
        filterSlot = null;
        filterDialog = null;
        filterEnabled = false;
    }

    public void setFilterContent(Component content) {
        ensureFilterUi();
        filterSlot.removeAll();
        if (content != null) {
            filterSlot.add(content);
        }
    }

    public Div getFilterSlot() {
        ensureFilterUi();
        return filterSlot;
    }

    /**
     * Returns the filter trigger {@link Button} that opens the filter dialog
     * (e.g. for per-user visibility/authorization control).
     */
    public Button getFilterButton() {
        ensureFilterUi();
        return filterButton;
    }

    /** Opens the advanced filter dialog, if the filter UI is enabled. */
    public void openFilterDialog() {
        if (!filterEnabled) {
            return;
        }
        ensureFilterUi();
        ensureFilterDialog();
        attachFilterSlot();
        filterDialog.open();
    }

    private void attachFilterSlot() {
        if (filterSlot != null && filterSlot.getParent().isEmpty()) {
            if (filterDialog instanceof DefaultDialog dialog) {
                dialog.addContentComponent(filterSlot);
            } else {
                filterDialog.add(filterSlot);
            }
        }
    }

    private void closeFilterDialog() {
        if (filterDialog != null) {
            filterDialog.close();
        }
    }

    /**
     * Uses DynamicFilterPanel's built-in Apply filter and Reset controls.
     *
     * <p>Calling this method again replaces any previously bound panel: the
     * listeners registered on the previous panel are removed first. Without that,
     * a stale panel would keep this toolbar alive and would keep overwriting the
     * filter badge with <em>its</em> active count, hiding the current panel's
     * state.</p>
     */
    public void setFilterPanel(DynamicFilterPanel<?> panel) {
        Objects.requireNonNull(panel, "panel must not be null");
        ensureFilterUi();
        removeFilterPanelBindings();
        boundFilterPanel = panel;
        setFilterContent(panel);
        filterPanelApplyRegistration = panel.addApplyListener(this::closeFilterDialog);
        filterPanelChangeRegistration = panel
                .addFilterChangeListener(event -> setFilterActiveCount(panel.isAnyActive() ? 1 : 0));
        setFilterActiveCount(panel.isAnyActive() ? 1 : 0);
    }

    private void removeFilterPanelBindings() {
        boundFilterPanel = null;
        if (filterPanelApplyRegistration != null) {
            filterPanelApplyRegistration.remove();
            filterPanelApplyRegistration = null;
        }
        if (filterPanelChangeRegistration != null) {
            filterPanelChangeRegistration.remove();
            filterPanelChangeRegistration = null;
        }
    }

    public Dialog getFilterDialog() {
        ensureFilterUi();
        ensureFilterDialog();
        return filterDialog;
    }

    public void setFilterActiveCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative");
        }
        if (!filterEnabled || filterBadge == null) {
            return;
        }
        filterBadge.setText(String.valueOf(count));
        if (count > 0) {
            if (filterBadge.getParent().isEmpty()) {
                filterTrigger.add(filterBadge);
            }
        } else {
            filterBadge.removeFromParent();
        }
        if (filterButton != null) {
            filterButton.getElement().setAttribute("title", count > 0
                    ? LocalizationProvider.localize("Clear filters", "grid_toolbar.clear_filters_tooltip")
                    : LocalizationProvider.localize("Open filters", "grid_toolbar.filter_tooltip"));
        }
        filterBadge.getElement().setAttribute("aria-label",
                                              LocalizationProvider.localize(count + " active filters", "grid_toolbar.active_filters_aria", count));
    }

    /**
     * Puts components on the default row, right after the search field (for example a chip group that filters the
     * listing). Calling it again replaces what was put there before; with no components the slot is emptied.
     *
     * @param components the components to show after the search field
     */
    public void setAfterSearch(Component... components) {
        if (afterSearchSlot == null) {
            afterSearchSlot = Components.div().styleName(CssClasses.CLASS_GRID_TOOLBAR_AFTER_SEARCH).build();
            defaultRow.getElement().insertChild(
                    defaultRow.getElement().indexOfChild(searchInput.getComponent().getElement()) + 1,
                    afterSearchSlot.getElement());
        }
        afterSearchSlot.removeAll();
        if (components != null && components.length > 0) {
            afterSearchSlot.add(components);
        }
    }

    public void setPrimaryAction(Component action) {
        if (primaryAction != null) {
            primaryAction.removeClassName(CssClasses.CLASS_GRID_TOOLBAR_PRIMARY_ACTION);
            defaultRow.remove(primaryAction);
        }
        primaryAction = action;
        if (action != null) {
            action.addClassName(CssClasses.CLASS_GRID_TOOLBAR_PRIMARY_ACTION);
            defaultRow.add(action);
        }
    }

    /**
     * Binds selection mode to a grid. The toolbar then owns the selected count
     * and Clear behavior; changing the selection does not replace grid items.
     */
    public void setSelectionGrid(Grid<?> grid) {
        removeSelectionBindings();
        Objects.requireNonNull(grid, "grid must not be null");
        // Only a multi-select checkbox selection counts; a single-select highlight (row opens a detail) is not "selected"
        selectionRegistration = grid.addSelectionListener(event -> setSelectedCount(
                grid.getSelectionModel() instanceof com.vaadin.flow.component.grid.GridMultiSelectionModel
                        ? event.getAllSelectedItems().size() : 0));
        clearSelectionAction = grid::deselectAll;
        setSelectedCount(grid.getSelectionModel() instanceof com.vaadin.flow.component.grid.GridMultiSelectionModel
                ? grid.getSelectedItems().size() : 0);
    }

    /**
     * Lets a toolbar button switch the listing between its Grid and the record (DBeaver-style) matrix. Desktop
     * only: the button is added on attach when the current view mode is not mobile, and the matrix's own switch is
     * removed. The listing must be built with {@code matrixView(...)}.
     */
    public void setMatrixListing(ItemListing<?, ?> listing) {
        matrixListing = Objects.requireNonNull(listing, "listing must not be null")
                .getMatrixView().orElseThrow(() -> new IllegalArgumentException(
                        "The listing has no matrix view: configure matrixView() on its builder"));
        if (isAttached()) {
            addMatrixButton();
        }
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        addMatrixButton();
    }

    private void addMatrixButton() {
        if (matrixListing == null || matrixButton != null || ViewModeContext.getCurrent().isMobile()) {
            return;
        }
        matrixListing.removeModeSwitch();
        matrixButton = Components.button()
                .icon(LucideIcon.TABLE.create())
                .icon()
                .tertiary()
                .ariaLabel("Record view", "grid_toolbar.matrix_aria")
                .tooltip("Record view", "grid_toolbar.matrix_tooltip")
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_MATRIX)
                .elementConfiguration(element ->
                        element.setAttribute("aria-pressed", String.valueOf(matrixListing.isActive())))
                .onClick(event -> {
            boolean active = !matrixListing.isActive();
            matrixListing.setActive(active);
            matrixButton.getElement().setAttribute("aria-pressed", String.valueOf(active));
            matrixButton.setClassName(CssClasses.CLASS_GRID_TOOLBAR_MATRIX_ACTIVE, active);
        }).build();
        defaultRow.add(matrixButton);
    }

    public void setSelectionListing(BeanListing<?> listing) {
        setSelectionListingInternal(listing);
    }

    public void setSelectionListing(PropertyListing listing) {
        setSelectionListingInternal(listing);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void setSelectionListingInternal(ItemListing<?, ?> listing) {
        removeSelectionBindings();
        Objects.requireNonNull(listing, "listing must not be null");
        listingSelectionRegistration = ((Selectable) listing).addSelectionListener(event -> setSelectedCount(
                listing.getSelectionMode() == Selectable.SelectionMode.MULTI ? event.getAllSelectedItems().size() : 0));
        clearSelectionAction = listing::deselectAll;
        setSelectedCount(listing.getSelectionMode() == Selectable.SelectionMode.MULTI
                ? listing.getSelectedItems().size() : 0);
    }

    private void removeSelectionBindings() {
        if (selectionRegistration != null) {
            selectionRegistration.remove();
            selectionRegistration = null;
        }
        if (listingSelectionRegistration != null) {
            listingSelectionRegistration.remove();
            listingSelectionRegistration = null;
        }
    }

    public void setSelectedCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative");
        }
        selectedCount.setText(String.valueOf(count));
        selectedLabel.setText(LocalizationProvider.localize("selected", "grid_toolbar.selected_label"));
        selectedRow.getElement().setAttribute("aria-label",
                                              LocalizationProvider.localize("{0} items selected",
                                                      "grid_toolbar.selected_row_count_aria", count));

        boolean selected = count > 0;
        defaultRow.setVisible(!selected);
        selectedRow.setVisible(selected);
        if (selected) {
            addClassName(CssClasses.CLASS_GRID_TOOLBAR_SELECTED_2);
        } else {
            removeClassName(CssClasses.CLASS_GRID_TOOLBAR_SELECTED_2);
        }
        refreshBulkActionStates();
    }

    public int getSelectedCount() {return Integer.parseInt(selectedCount.getText());}

    public void setClearSelectionAction(Runnable action) {clearSelectionAction = Objects.requireNonNull(action);}

    public void addBulkAction(Localizable label, Runnable action) {
        addBulkAction(null, label, action, false);
    }

    public void addBulkAction(String label, Runnable action) {
        addBulkAction(null, (label == null) ? null : Localizable.builder().message(label).build(), action, false);
    }

    public void addBulkAction(String defaultLabel, String messageCode, Runnable action) {
        addBulkAction(null, Localizable.builder().message(defaultLabel).messageCode(messageCode).build(), action, false);
    }

    /**
     * Adds a bulk action with an icon, shown both as an inline button (in {@link #getBulkActionsSlot()})
     * and as an item in the overflow "more" menu.
     * @param icon icon shown next to the label (not null)
     */
    public void addBulkAction(LucideIcon icon, Localizable label, Runnable action) {
        addBulkAction(Objects.requireNonNull(icon, "icon must not be null"), label, action, false);
    }

    public void addBulkAction(LucideIcon icon, String label, Runnable action) {
        addBulkAction(icon, (label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    public void addBulkAction(LucideIcon icon, String defaultLabel, String messageCode, Runnable action) {
        addBulkAction(icon, Localizable.builder().message(defaultLabel).messageCode(messageCode).build(), action);
    }

    public void addDestructiveBulkAction(Localizable label, Runnable action) {
        addBulkAction(null, label, action, true);
    }

    public void addDestructiveBulkAction(String label, Runnable action) {
        addBulkAction(null, (label == null) ? null : Localizable.builder().message(label).build(), action, true);
    }

    public void addDestructiveBulkAction(String defaultLabel, String messageCode, Runnable action) {
        addBulkAction(null, Localizable.builder().message(defaultLabel).messageCode(messageCode).build(), action, true);
    }

    /**
     * Adds a destructive bulk action with an icon, shown both as an inline button (in {@link #getBulkActionsSlot()})
     * and as an item in the overflow "more" menu.
     * @param icon icon shown next to the label (not null)
     */
    public void addDestructiveBulkAction(LucideIcon icon, Localizable label, Runnable action) {
        addBulkAction(Objects.requireNonNull(icon, "icon must not be null"), label, action, true);
    }

    public void addDestructiveBulkAction(LucideIcon icon, String label, Runnable action) {
        addDestructiveBulkAction(icon, (label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    public void addDestructiveBulkAction(LucideIcon icon, String defaultLabel, String messageCode, Runnable action) {
        addDestructiveBulkAction(icon, Localizable.builder().message(defaultLabel).messageCode(messageCode).build(), action);
    }

    /**
     * Adds a bulk action that is enabled only while a condition on the selection holds. The toolbar asks the condition
     * each time the selection changes, so it must be cheap and must not query: it reads the selected items it already
     * has. Both the inline button and the entry in the overflow menu follow it.
     *
     * @param icon        icon shown next to the label (not null)
     * @param enabledWhen the condition on the current selection; null means always enabled
     */
    public void addBulkAction(LucideIcon icon, Localizable label, BooleanSupplier enabledWhen, Runnable action) {
        addBulkAction(Objects.requireNonNull(icon, "icon must not be null"), label, action, false, enabledWhen);
    }

    /** Like {@link #addBulkAction(LucideIcon, Localizable, BooleanSupplier, Runnable)}, for a destructive action. */
    public void addDestructiveBulkAction(LucideIcon icon, Localizable label, BooleanSupplier enabledWhen,
            Runnable action) {
        addBulkAction(Objects.requireNonNull(icon, "icon must not be null"), label, action, true, enabledWhen);
    }

    private void addBulkAction(LucideIcon icon, Localizable localizableLabel, Runnable action, boolean destructive) {
        addBulkAction(icon, localizableLabel, action, destructive, null);
    }

    private void addBulkAction(LucideIcon icon, Localizable localizableLabel, Runnable action, boolean destructive,
            BooleanSupplier enabledWhen) {
        Objects.requireNonNull(localizableLabel, "label must not be null");
        Objects.requireNonNull(action, "action must not be null");
        String resolvedLabel = LocalizationProvider.localize(localizableLabel).orElseGet(localizableLabel::getMessage);

        ButtonBuilder buttonBuilder = Components.button()
                .text(localizableLabel)
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_BULK_ACTION)
                .onClick(event -> action.run());
        if (icon != null) {
            buttonBuilder.icon(icon);
        }
        if (destructive) {
            buttonBuilder.styleName(CssClasses.CLASS_GRID_TOOLBAR_BULK_ACTION_DESTRUCTIVE);
        }
        Button button = buttonBuilder.build();

        bulkActionsSlot.add(button);
        updateBulkActionsSlotVisibility();

        MenuItem menuItem;
        if (icon != null) {
            Div content = Components.div()
                    .styleName(CssClasses.CLASS_GRID_TOOLBAR_OPTIONS_MENU_ITEM)
                    .add(icon.create(), new Span(resolvedLabel))
                    .build();
            menuItem = moreMenu.addItem(content);
            menuItem.addClickListener(event -> action.run());
        } else {
            menuItem = moreMenu.addItem(resolvedLabel, event -> action.run());
        }
        updateMoreButtonVisibility();

        bulkActions.add(new BulkAction(resolvedLabel, action, destructive, enabledWhen, button, menuItem));
        refreshBulkActionStates();
    }

    /**
     * Enables each bulk action while its condition holds for the current selection. An action with no condition is
     * always enabled. Called when the selection changes and when an action is added.
     */
    private void refreshBulkActionStates() {
        for (BulkAction action : bulkActions) {
            boolean enabled = action.enabledWhen() == null || action.enabledWhen().getAsBoolean();
            action.button().setEnabled(enabled);
            action.menuItem().setEnabled(enabled);
        }
    }

    private void updateBulkActionsSlotVisibility() {
        bulkActionsSlot.setVisible(bulkActionsSlot.getComponentCount() > 0);
    }

    private void updateMoreButtonVisibility() {
        moreButton.setVisible(!moreMenu.getItems().isEmpty());
    }

    public Div getBulkActionsSlot() {return bulkActionsSlot;}

    /**
     * Returns the "Clear selection" {@link Button} shown in the selection row.
     */
    public Button getClearButton() {
        return clearButton;
    }

    /**
     * Returns the bulk-actions overflow ("⋯") {@link Button}, visible once at least one bulk
     * action has been registered via {@code addBulkAction(...)} (e.g. for per-user
     * visibility/authorization control).
     */
    public Button getMoreButton() {
        return moreButton;
    }

    /**
     * Returns the {@link ContextMenu} attached to the bulk-actions overflow button.
     */
    public ContextMenu getMoreMenu() {
        return moreMenu;
    }

    public List<String> getBulkActionLabels() {
        return bulkActions.stream().map(action -> action.label()).toList();
    }

    /**
     * Enables the options menu (cog button) and returns the trigger component.
     * Add menu items via {@link #addOptionsMenuAction(String, Runnable)}.
     */
    public Component enableOptionsMenu() {
        if (optionsMenuButton != null) {
            return optionsMenuButton;
        }

        optionsMenuButton = Components.button()
                .icon(LucideIcon.COG.create())
                .icon()
                .tertiary()
                .ariaLabel("Grid options", "grid_toolbar.options_menu_aria")
                .tooltip("Grid options", "grid_toolbar.options_menu_tooltip")
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_OPTIONS)
                .build();

        optionsMenu = Components.contextMenu().build(optionsMenuButton);
        optionsMenu.setOpenOnClick(true);

        defaultRow.add(optionsMenuButton, optionsMenu);
        return optionsMenuButton;
    }

    /**
     * Disables and removes the options menu.
     */
    public void disableOptionsMenu() {
        if (optionsMenuButton != null && defaultRow != null) {
            defaultRow.remove(optionsMenuButton, optionsMenu);
        }
        optionsMenuButton = null;
        optionsMenu = null;
    }

    /**
     * Adds an action item to the options menu.
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     */
    public void addOptionsMenuAction(Localizable label, Runnable action) {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(action, "action must not be null");

        if (optionsMenu == null) {
            enableOptionsMenu();
        }

        optionsMenu.addItem(LocalizationProvider.localize(label).orElseGet(label::getMessage),
                            event -> action.run());
    }

    /**
     * Adds an action item to the options menu.
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     */
    public void addOptionsMenuAction(String label, Runnable action) {
        addOptionsMenuAction((label == null) ? Localizable.builder().message("").build() :
                             Localizable.builder().message(label).build(), action);
    }

    /**
     * Adds an action item to the options menu with i18n support.
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     */
    public void addOptionsMenuAction(String defaultLabel, String messageCode, Runnable action) {
        addOptionsMenuAction(Localizable.builder().message(defaultLabel).messageCode(messageCode).build(), action);
    }

    /**
     * Adds an action item with an icon to the options menu.
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     * The icon may be any icon component, e.g. a {@link com.vaadin.flow.component.icon.Icon} (from
     * {@link LucideIcon}) or a {@link com.vaadin.flow.component.icon.SvgIcon}
     * (e.g. from {@link org.vaadin.lineawesome.LineAwesomeIcon}).
     */
    public void addOptionsMenuAction(Component icon, Localizable label, Runnable action) {
        Objects.requireNonNull(icon, "icon must not be null");
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(action, "action must not be null");

        String resolvedLabel = LocalizationProvider.localize(label).orElseGet(label::getMessage);
        Div content = Components.div()
                .styleName(CssClasses.CLASS_GRID_TOOLBAR_OPTIONS_MENU_ITEM)
                .add(icon, new Span(resolvedLabel))
                .build();

        addOptionsMenuActionWithContent(content, action);
    }

    /**
     * Adds an action item with an icon to the options menu.
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     */
    public void addOptionsMenuAction(Component icon, String label, Runnable action) {
        addOptionsMenuAction(icon, (label == null) ? Localizable.builder().message("").build() :
                             Localizable.builder().message(label).build(), action);
    }

    /**
     * Adds an action item with an icon to the options menu, with i18n support.
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     */
    public void addOptionsMenuAction(Component icon, String defaultLabel, String messageCode, Runnable action) {
        addOptionsMenuAction(icon, Localizable.builder().message(defaultLabel).messageCode(messageCode).build(),
                              action);
    }

    /**
     * Adds a menu item with custom content (icon + label).
     * Call {@link #enableOptionsMenu()} first if not already enabled.
     */
    public void addOptionsMenuActionWithContent(Component content, Runnable action) {
        Objects.requireNonNull(content, "content must not be null");
        Objects.requireNonNull(action, "action must not be null");

        if (optionsMenu == null) {
            enableOptionsMenu();
        }

        optionsMenu.addItem(content).addClickListener(event -> action.run());
    }

    /**
     * Returns the options menu if enabled, otherwise null.
     */
    public ContextMenu getOptionsMenu() {
        return optionsMenu;
    }

    /**
     * Returns the options menu trigger {@link Button}, if the options menu has been enabled
     * (e.g. for per-user visibility/authorization control).
     *
     * @return the options menu button, or {@code null} if not enabled
     */
    public Button getOptionsMenuButton() {
        return optionsMenuButton;
    }

    /**
     * Enable/disable Sort in options menu.
     */
    public void sort(boolean enabled) {
        this.sortEnabled = enabled;
    }

    /**
     * Enable/disable Refresh in options menu.
     */
    public void refresh(boolean enabled) {
        this.refreshEnabled = enabled;
    }

    /**
     * Enable/disable Reset Column Widths in options menu.
     */
    public void resetColumnWidths(boolean enabled) {
        this.resetColumnWidthsEnabled = enabled;
    }

    /**
     * Enable/disable Show/Hide Columns in options menu.
     */
    public void showHideColumns(boolean enabled) {
        this.showHideColumnsEnabled = enabled;
    }

    /**
     * Enable/disable View Mode Toggle in options menu.
     */
    public void viewModeToggle(boolean enabled) {
        this.viewModeToggleEnabled = enabled;
    }

    /**
     * Check if sort is enabled in options menu.
     */
    public boolean isSortEnabled() {
        return sortEnabled;
    }

    /**
     * Check if refresh is enabled in options menu.
     */
    public boolean isRefreshEnabled() {
        return refreshEnabled;
    }

    /**
     * Check if reset column widths is enabled in options menu.
     */
    public boolean isResetColumnWidthsEnabled() {
        return resetColumnWidthsEnabled;
    }

    /**
     * Check if show/hide columns is enabled in options menu.
     */
    public boolean isShowHideColumnsEnabled() {
        return showHideColumnsEnabled;
    }

    /**
     * Check if view mode toggle is enabled in options menu.
     */
    public boolean isViewModeToggleEnabled() {
        return viewModeToggleEnabled;
    }
}
