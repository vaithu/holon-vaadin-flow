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

import java.util.List;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.components.utils.NotificationUtil;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.AlertDialog;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityCreationForm;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.FormViewUtils;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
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
public abstract class EntityCreationView extends Div implements BeforeLeaveObserver {

    private boolean finished;
    private EntityCreationForm form;

    protected EntityCreationView() {
        super();
    }

    /**
     * Builds and installs the form.
     */
    protected final void configureCreation() {
        if (form != null) {
            throw new IllegalStateException("Creation form is already configured");
        }
        ViewMode mode = ViewModeContext.getCurrent();

        var save = FormViewUtils.mirroredButton("Save " + entityLabel(), true);
        var discard = FormViewUtils.mirroredButton("Discard", false);
        var saveAnother = FormViewUtils.mirroredButton("Save & add another", false);

        var crumb = new BreadcrumbsItem("New " + entityLabel());
        String progressLabel = progressLabel();

        form = Components.entityCreationForm()
                .viewMode(mode)
                .breadcrumb(listCrumb(), crumb)
                .sticky(true)
                .title("New " + entityLabel())
                .subtitle(FormViewUtils.requiredFieldsHint())
                .badge("Unsaved draft")
                .headerAction(discard, saveAnother, save)
                .steps(steps().toArray(FormStepCard[]::new))
                .status("Draft — not saved yet", StickyActionBar.Variant.WARNING)
                .progress(progressLabel, 0)
                .barAction(discard, saveAnother, save)
                .withBuildPostProcessor(f -> {
                    Runnable syncHeader = () -> {
                        String name = displayName();
                        String text = name != null && !name.isBlank() ? name : "New " + entityLabel();
                        f.setHeader(text);
                        crumb.setText(text);
                    };
                    syncHeader.run();
                    onNameChange(syncHeader);

                    FormViewUtils.wireProgressTracking(f, progressLabel, "Unsaved changes");
                    var transitions = FormViewUtils.autoWireStepTransitions(f);
                    FormViewUtils.updateProgress(f, progressLabel);

                    save.onClick(() -> submit(f, transitions.validateAll(), false));
                    saveAnother.onClick(() -> submit(f, transitions.validateAll(), true));
                    discard.onClick(this::confirmDiscard);
                })
                .build();

        add(form);
    }

    /**
     * Lower-case singular name used in titles and button texts, e.g. {@code "customer"}.
     */
    protected abstract String entityLabel();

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
        return "Profile";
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
     * Resets the form for the next entry after "Save &amp; add another". The default reloads the page.
     */
    protected void reset() {
        getUI().ifPresent(ui -> ui.getPage().reload());
    }

    /**
     * Invoked after a successful save without "add another". The default goes back in history.
     */
    protected void onSaved() {
        getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
    }

    private void submit(EntityCreationForm f, boolean valid, boolean another) {
        if (!valid) {
            f.setDraftBadge("Save failed", EntityCreationForm.DraftBadgeVariant.ERROR);
            f.setStatus("Please fix validation errors before saving", StickyActionBar.Variant.ERROR);
            return;
        }
        if (!save()) {
            f.setDraftBadge("Save failed", EntityCreationForm.DraftBadgeVariant.ERROR);
            f.setStatus("The " + entityLabel() + " could not be saved", StickyActionBar.Variant.ERROR);
            return;
        }
        finished = true;
        f.setDraftBadge("Saved", EntityCreationForm.DraftBadgeVariant.SUCCESS);
        f.setStatus("Saved · just now", StickyActionBar.Variant.SUCCESS);
        NotificationUtil.notificationSuccess(Character.toUpperCase(entityLabel().charAt(0)) + entityLabel().substring(1) + " saved");
        if (another) {
            reset();
        } else {
            onSaved();
        }
    }

    private void confirmDiscard() {
        AlertDialog.builder()
                .title("Discard changes?")
                .description("All unsaved changes will be lost. This cannot be undone.")
                .headerIcon(VaadinIcon.TRASH.create(), Alert.Variant.DESTRUCTIVE)
                .cancelText("Keep editing")
                .confirmText("Discard")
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
        if (!finished) {
            BeforeLeaveEvent.ContinueNavigationAction action = event.postpone();
            AlertDialog.builder()
                    .title("Leave without saving?")
                    .description("You have unsaved changes. If you leave now, all changes will be lost.")
                    .headerIcon(VaadinIcon.WARNING.create(), Alert.Variant.WARNING)
                    .cancelText("Keep editing")
                    .confirmText("Leave anyway")
                    .variant(Alert.Variant.DESTRUCTIVE)
                    .onConfirm(action::proceed)
                    .build()
                    .open();
        }
    }
}
