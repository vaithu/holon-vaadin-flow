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
package com.iyensoft.vaadin.flow.internal.components.entity;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.List;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.components.utils.CoreUIUtils;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.AlertDialog;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityCreationForm;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.FormViewUtils;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveObserver;

/**
 * Reusable base for "create an entity" pages, built over {@link EntityCreationForm}.
 *
 * <p>The base owns the page behaviour that is the same for every entity: the draft badge and progress bar,
 * the mirrored header and bar actions (Discard, Save and Save &amp; add another), validation of every step
 * before saving, the discard confirmation and a leave guard for unsaved changes. Subclasses provide the
 * steps and the persistence ({@link #save()}), and call {@link #configureCreation()} from their
 * constructor.</p>
 *
 * <p>One set of steps serves both layouts: the form is built for {@link ViewModeContext#getCurrent()}, so on a
 * phone the same steps render stacked with a sticky action bar.</p>
 *
 * @since 12.0.1
 */
@StyleSheet("context://h-dialog.css")
public abstract class EntityCreationView extends Div implements BeforeLeaveObserver {

    private boolean finished;
    /** Set once the user has typed into any field; the leave guard only asks when there is something to lose. */
    private boolean dirty;
    private EntityCreationForm form;

    protected EntityCreationView() {
        super();
    }

    /** Goes to the list breadcrumb when it has a path, otherwise back in the browser history. */
    private Component closeButton() {
        String path = listCrumb().getPath();
        var close = CoreUIUtils.createCloseButton();
        close.addClassName(CssClasses.CLASS_H_DIALOG_CLOSE_BTN_ALIGN_END);
        close.addClickListener(event -> getUI().ifPresent(ui -> {
            if (path != null && !path.isEmpty()) {
                ui.navigate(path);
            } else {
                ui.getPage().getHistory().back();
            }
        }));
        return close;
    }

    /**
     * Builds and installs the form.
     */
    protected final void configureCreation() {
        if (form != null) {
            throw new IllegalStateException("Creation form is already configured");
        }
        ViewMode mode = ViewModeContext.getCurrent();

        var save = FormViewUtils.mirroredButton(t("Save {0}", "entity_form.save", entityLabel()), true);
        var discard = FormViewUtils.mirroredButton(t("Discard", "entity_form.discard"), false);
        var saveAnother = FormViewUtils.mirroredButton(t("Save & add another", "entity_form.save_and_add_another"), false);

        var crumb = new BreadcrumbsItem(heading());
        String progressLabel = progressLabel();

        // a phone has no breadcrumb: back goes to the list, and "Save & add another" is left to the desktop
        boolean phone = mode.isMobile();
        FormViewUtils.MirroredButton[] barActions = phone
                ? new FormViewUtils.MirroredButton[] { discard, save }
                : new FormViewUtils.MirroredButton[] { discard, saveAnother, save };

        FormViewUtils.MirroredButton[] headerActions = editing()
                ? new FormViewUtils.MirroredButton[] { discard, save }
                : new FormViewUtils.MirroredButton[] { discard, saveAnother, save };
        if (editing() && !phone) {
            barActions = headerActions;
        }

        form = Components.entityCreationForm()
                .viewMode(mode)
                .breadcrumb(listCrumb(), crumb)
                .onBack(listCrumb().getText(), () -> getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1)))
                .sticky(true)
                .title(heading())
                .subtitle(FormViewUtils.requiredFieldsHint())
                .badge(editing() ? t("Editing", "entity_form.editing") : t("Unsaved draft", "entity_form.unsaved_draft"))
                .headerAction((Object[]) headerActions)
                .headerAction(phone ? new Component[0] : new Component[] { closeButton() })
                .steps(steps().toArray(FormStepCard[]::new))
                .status(t("Draft — not saved yet", "entity_form.draft_status"), StickyActionBar.Variant.WARNING)
                .progress(progressLabel, 0)
                .barAction(barActions)
                .withBuildPostProcessor(f -> {
                    Runnable syncHeader = () -> {
                        String name = displayName();
                        String text = name != null && !name.isBlank() ? name : heading();
                        f.setHeader(text);
                        crumb.setText(text);
                    };
                    syncHeader.run();
                    onNameChange(syncHeader);

                    FormViewUtils.wireProgressTracking(f, progressLabel, t("Unsaved changes", "entity_form.unsaved_changes"));
                    f.getSteps().forEach(step -> step.findContentPanels().forEach(panel ->
                            panel.getForm().getElements().forEach(input ->
                                    input.addValueChangeListener(e -> {
                                        if (e.isUserOriginated()) {
                                            dirty = true;
                                        }
                                    }))));
                    var transitions = FormViewUtils.autoWireStepTransitions(f);
                    FormViewUtils.updateProgress(f, progressLabel);

                    save.onClick(() -> submit(f, transitions.validateAll(), false));
                    saveAnother.onClick(() -> submit(f, transitions.validateAll(), true));
                    discard.onClick(this::confirmDiscard);
                    save.shortcut(Key.KEY_S, KeyModifier.CONTROL);
                    saveAnother.shortcut(Key.KEY_S, KeyModifier.CONTROL, KeyModifier.SHIFT);
                    discard.shortcut(Key.KEY_D, KeyModifier.ALT);
                })
                .build();

        add(form);
    }

    /**
     * Lower-case singular name used in titles and button texts, e.g. {@code "customer"}.
     */
    protected abstract String entityLabel();

    /**
     * Whether an existing entity is edited rather than a new one created. Edit mode titles the page "Edit x" and
     * leaves out "Save &amp; add another". Defaults to {@code false}.
     * @return true when editing
     */
    protected boolean editing() {
        return false;
    }

    private String heading() {
        return editing() ? t("Edit {0}", "entity_form.edit", entityLabel())
                : t("New {0}", "entity_form.new", entityLabel());
    }

    /**
     * Breadcrumb entry that leads back to the list screen.
     */
    protected abstract BreadcrumbsItem listCrumb();

    /**
     * Steps of the form.
     */
    protected abstract List<FormStepCard> steps();

    /**
     * Persists the entered data.
     *
     * @return {@code true} if saved
     */
    protected abstract boolean save();

    /**
     * Text shown in the progress bar.
     */
    protected String progressLabel() {
        return t("Profile", "entity_form.progress_default");
    }

    /**
     * Name displayed in the page header while typing, {@code null} to keep the generic title.
     */
    protected String displayName() {
        return null;
    }

    /**
     * Registers the callback to run when the value behind {@link #displayName()} changes.
     */
    protected void onNameChange(Runnable callback) {
    }

    /**
     * Resets the form for the next entry after "Save &amp; add another". The default reloads the page; subclasses
     * should rebuild their steps and call {@link #rebuildCreation()} to start over in place.
     */
    protected void reset() {
        getUI().ifPresent(ui -> ui.getPage().reload());
    }

    /**
     * Replaces the current form with a fresh one built from {@link #steps()}, without leaving the page. Subclasses
     * must have prepared new steps before calling it.
     */
    protected final void rebuildCreation() {
        if (form != null) {
            remove(form);
            form = null;
        }
        dirty = false;
        finished = false;
        configureCreation();
    }

    /**
     * Invoked after a successful save without "add another". The default goes back in history.
     */
    protected void onSaved() {
        getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
    }

    /**
     * Tells the view that leaving is intended, so the leave guard does not ask about unsaved changes. Call it before
     * navigating away on the user's explicit choice, for example when a dialog already offered to open another record.
     */
    protected final void leaveWithoutAsking() {
        finished = true;
    }

    private void submit(EntityCreationForm f, boolean valid, boolean another) {
        if (!valid) {
            f.setDraftBadge(t("Save failed", "entity_form.save_failed"), EntityCreationForm.DraftBadgeVariant.ERROR);
            f.setStatus(t("Please fix validation errors before saving", "entity_form.fix_errors"), StickyActionBar.Variant.ERROR);
            return;
        }
        if (!save()) {
            f.setDraftBadge(t("Save failed", "entity_form.save_failed"), EntityCreationForm.DraftBadgeVariant.ERROR);
            f.setStatus(t("The {0} could not be saved", "entity_form.could_not_save", entityLabel()), StickyActionBar.Variant.ERROR);
            return;
        }
        finished = true;
        f.setDraftBadge(t("Saved", "entity_form.saved"), EntityCreationForm.DraftBadgeVariant.SUCCESS);
        f.setStatus(t("Saved · just now", "entity_form.saved_now"), StickyActionBar.Variant.SUCCESS);
        Components.notification()
                .success()
                .duration(3000)
                .topEnd()
                .closeButton(true)
                .text(t("{0} saved", "entity_form.entity_saved",
                        Character.toUpperCase(entityLabel().charAt(0)) + entityLabel().substring(1)))
                .open();
        if (another) {
            reset();
        } else {
            onSaved();
        }
    }

    private void confirmDiscard() {
        if (!dirty) {
            // nothing typed, nothing to lose: leave without asking
            finished = true;
            getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
            return;
        }
        AlertDialog.builder()
                .title(t("Discard changes?", "entity_form.discard_title"))
                .description(t("All unsaved changes will be lost. This cannot be undone.", "entity_form.discard_description"))
                .headerIcon(LucideIcon.TRASH.create(), Alert.Variant.DESTRUCTIVE)
                .cancelText(t("Keep editing", "entity_form.keep_editing"))
                .confirmText(t("Discard", "entity_form.discard"))
                .variant(Alert.Variant.DESTRUCTIVE)
                .onConfirm(() -> {
                    finished = true;
                    getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
                })
                .build()
                .open();
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        if (!finished && dirty) {
            BeforeLeaveEvent.ContinueNavigationAction action = event.postpone();
            AlertDialog.builder()
                    .title(t("Leave without saving?", "entity_form.leave_title"))
                    .description(t("You have unsaved changes. If you leave now, all changes will be lost.", "entity_form.leave_description"))
                    .headerIcon(LucideIcon.TRIANGLE_ALERT.create(), Alert.Variant.WARNING)
                    .cancelText(t("Keep editing", "entity_form.keep_editing"))
                    .confirmText(t("Leave anyway", "entity_form.leave_anyway"))
                    .variant(Alert.Variant.DESTRUCTIVE)
                    .onConfirm(action::proceed)
                    .build()
                    .open();
        }
    }

    private static String t(String fallback, String code, Object... arguments) {
        return UIUtils.translate(fallback, code, arguments);
    }
}
