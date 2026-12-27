package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.holonplatform.vaadin.flow.HasUnsavedChanges;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Sheet host of an {@link EntityFormDefinition}: the form body in a {@link Sheet} titled "New x" or "Edit x", with
 * Save and Cancel in the sheet footer.
 *
 * <ul>
 *   <li>Save validates every panel, focuses the first invalid field, and saves through the definition. On success
 *       the sheet closes and the {@linkplain #onSaved(Runnable) callback} runs, so the caller can refresh.</li>
 *   <li>Closing (Cancel, the close button, the backdrop, a swipe) with unsaved changes asks first, with the same
 *       "Discard changes?" dialog as the page host. Nothing typed means no question.</li>
 *   <li>On a phone the sheet covers the whole viewport.</li>
 * </ul>
 *
 * <pre>{@code
 * EntityFormSheet.edit(definition, customer).onSaved(this::refresh).open();
 * EntityFormSheet.create(definition).onSaved(this::refresh).open();
 * }</pre>
 *
 * @param <T> the entity type
 * @since 12.0.1
 */
public final class EntityFormSheet<T> implements HasUnsavedChanges {

    private final EntityFormBuilder.Form<T> form;
    private final EntityFormDefinition<T> definition;
    private final boolean editing;
    private final Sheet sheet;
    private final List<EntityFormPanel<?>> panels = new ArrayList<>();
    private Runnable onSaved = () -> {
    };
    private boolean dirty;
    private boolean confirmed;

    private EntityFormSheet(EntityFormDefinition<T> definition, EntityFormBuilder.Form<T> form, boolean editing) {
        this.definition = definition;
        this.form = form;
        this.editing = editing;
        form.steps().forEach(step -> panels.addAll(step.findContentPanels()));
        panels.forEach(panel -> panel.getForm().getElements().forEach(input -> input.addValueChangeListener(e -> {
            if (e.isUserOriginated()) {
                dirty = true;
            }
        })));
        this.sheet = buildSheet();
    }

    /**
     * A sheet that creates a new entity.
     * @param <T>        the entity type
     * @param definition the form body
     * @return the sheet, not yet open
     */
    public static <T> EntityFormSheet<T> create(EntityFormDefinition<T> definition) {
        return new EntityFormSheet<>(definition, definition.createForm(), false);
    }

    /**
     * A sheet that edits an existing entity.
     * @param <T>        the entity type
     * @param definition the form body
     * @param entity     the entity to edit
     * @return the sheet, not yet open
     */
    public static <T> EntityFormSheet<T> edit(EntityFormDefinition<T> definition, T entity) {
        return new EntityFormSheet<>(definition, definition.editForm(entity), true);
    }

    /**
     * Runs after the entity has been saved and the sheet has closed, typically to refresh the detail or the list.
     * @param onSaved the callback
     * @return this
     */
    public EntityFormSheet<T> onSaved(Runnable onSaved) {
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved must not be null");
        return this;
    }

    /** Opens the sheet. */
    public void open() {
        if (!permitted()) {
            return;
        }
        confirmed = false;
        sheet.open();
    }

    private boolean permitted() {
        return editing ? definition.mayEdit() : definition.mayCreate();
    }

    /**
     * Closes the sheet, asking first when there are unsaved changes.
     */
    public void close() {
        sheet.close();
    }

    /** @return the underlying sheet */
    public Sheet sheet() {
        return sheet;
    }

    /** @return whether the user has changed a field since the sheet was created */
    public boolean isDirty() {
        return dirty;
    }

    /**
     * Reports unsaved changes only while the sheet is open. Route owners can expose this sheet through the shared
     * contract to guard navigation independently of the sheet's close guard.
     * @return whether closing or navigating away would lose user edits
     */
    @Override
    public boolean hasUnsavedChanges() {
        return sheet.isOpen() && dirty;
    }

    /** Lets tests mark the sheet dirty without a browser round trip. */
    void markDirty() {
        dirty = true;
    }

    /**
     * Validates, saves and closes the sheet. Invalid input keeps the sheet open and focuses the first invalid field.
     * @return true when saved
     */
    public boolean save() {
        boolean focused = false;
        boolean valid = true;
        for (EntityFormPanel<?> panel : panels) {
            if (!panel.validate(!focused)) {
                focused = true;
                valid = false;
            }
        }
        if (!valid || !permitted() || !form.save()) {
            return false;
        }
        closeWithoutAsking();
        onSaved.run();
        return true;
    }

    /**
     * The Cancel action: closes the sheet, asking first when there are unsaved changes.
     */
    public void cancel() {
        sheet.close();
    }

    private void closeWithoutAsking() {
        confirmed = true;
        sheet.close();
        dirty = false;
    }

    /** The close guard: lets the sheet close when nothing would be lost, otherwise asks. */
    private boolean mayClose() {
        if (confirmed || !hasUnsavedChanges()) {
            return true;
        }
        AlertDialog.builder()
                .title(t("Discard changes?", "entity_form.discard_title"))
                .description(t("All unsaved changes will be lost. This cannot be undone.",
                               "entity_form.discard_description"))
                .headerIcon(LucideIcon.TRASH.create(), Alert.Variant.DESTRUCTIVE)
                .cancelText(t("Keep editing", "entity_form.keep_editing"))
                .confirmText(t("Discard", "entity_form.discard"))
                .variant(Alert.Variant.DESTRUCTIVE)
                .onConfirm(this::closeWithoutAsking)
                .build()
                .open();
        return false;
    }

    private Sheet buildSheet() {
        String label = form.label();
        var save = Components.button().text(t("Save {0}", "entity_form.save", label)).primary()
                .withClickListener(e -> save()).build();
        var cancel = Components.button().text(t("Cancel", "entity_form.cancel"))
                .withClickListener(e -> cancel()).build();
        Footer footer = Components.footer().actions(cancel, save).bordered(true).build();

        // Same classes as the entity creation page, so the sheet inherits its sectioned look unchanged.
        Div steps = Components.div().styleName(CssClasses.CLASS_D_BODY).build();
        form.steps().forEach(steps::add);
        Div body = Components.div().styleName(CssClasses.CLASS_ECF).styleName(CssClasses.CLASS_ECF_SECTIONED).build();
        body.add(steps);

        Sheet built = Sheet.builder(Sheet.Side.RIGHT)
                .title(editing ? t("Edit {0}", "entity_form.edit", label) : t("New {0}", "entity_form.new", label))
                .mode(Sheet.Mode.MODAL)
                .resizable(true)
                .maxResizeWidth(720)
                .fullscreenOnMobile(true)
                .closeOnBackdropClick(true)
                .historyEnabled(false)
                .content(new Component[] { body })
                .footer(footer)
                .build();
        built.setCloseGuard(this::mayClose);
        return built;
    }

    private static String t(String fallback, String code, Object... arguments) {
        return UIUtils.translate(fallback, code, arguments);
    }
}
