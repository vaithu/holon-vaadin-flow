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
import java.util.Map;
import java.util.function.Supplier;

import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;

/**
 * Route base for a declaratively built "create" screen: desktop uses the step-card form of
 * {@link EntityCreationView}, a phone gets the stacked screen with a sticky Discard / Save bar. A subclass
 * overrides exactly one of {@link #define()} and {@link #defineShared()}.
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
@StyleSheet("context://form-utils.css")
public abstract class EntityFormView<T> extends EntityCreationView
        implements BeforeEnterObserver {

    private EntityFormDefinition<T> definition;
    private Supplier<EntityFormBuilder.Form<T>> factory;
    private EntityFormBuilder.Form<T> form;
    private boolean editing;

    /**
     * Create-only page whose declaration comes from {@link #define()}, or from {@link #defineShared()} for a page
     * that also edits. The hook runs once, on the first navigation, so it can use the fields the subclass
     * constructor assigned (the injected service).
     */
    protected EntityFormView() {
        super();
    }

    /**
     * The declaration of a create-only page, created with {@code Components.entityForm(...)}.
     * @return the declaration
     */
    protected EntityFormBuilder<T> define() {
        throw new IllegalStateException(getClass().getName() + " must override define() or defineShared()");
    }

    private void ensureForm() {
        if (factory != null) {
            return;
        }
        EntityFormDefinition<T> shared = defineShared();
        if (shared != null) {
            this.definition = shared;
            this.factory = shared::createForm;
            return;
        }
        this.factory = define()::build;
        this.form = factory.get();
        configureCreation();
    }

    /**
     * Page host of both "New x" and "Edit x" for a shared {@link EntityFormDefinition}, whose body also serves the
     * sheet host. Override it instead of {@link #define()} and declare the route with an optional id,
     * {@code "customers/form/:id?"}: without it the page creates, with it the page edits the entity found for that
     * id. The permission of each mode is checked on entry ({@link EntityFormDefinition#mayCreate()},
     * {@link EntityFormDefinition#mayEdit()}); a user without it, or an unknown id, is sent to the root. A route
     * that carries no id parameter (the {@code id} query parameter is also read) simply stays in create mode.
     * @return the shared definition, or {@code null} when the page only creates through {@link #define()}
     */
    protected EntityFormDefinition<T> defineShared() {
        return null;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        ensureForm();
    }

    /**
     * Opens the create page declared with {@link EntityFormDefinition#pages}.
     * @param definition the shared form body
     * @throws IllegalStateException when no create page was declared
     */
    public static void navigateToCreate(EntityFormDefinition<?> definition) {
        if (definition.createPage() == null) {
            throw new IllegalStateException("No create page declared: call pages(createView, editView)");
        }
        UI.getCurrent().navigate(definition.createPage());
    }

    /**
     * Opens the edit page declared with {@link EntityFormDefinition#pages}: the declared
     * {@link EntityFormDefinition#editPath edit path} when there is one, else the view's route with the id as route
     * parameter when it declares {@code :id}, else with the id as the {@code id} query parameter.
     * @param definition the shared form body
     * @param id         the entity id
     * @throws IllegalStateException when no edit page was declared
     */
    public static void navigateToEdit(EntityFormDefinition<?> definition, String id) {
        Class<? extends Component> page = definition.editPage();
        if (page == null) {
            throw new IllegalStateException("No edit page declared: call pages(createView, editView)");
        }
        UI ui = UI.getCurrent();
        if (definition.editPath() != null) {
            ui.navigate(definition.editPath().replace(":id", id));
        } else if (RouteConfiguration.forSessionScope().getTemplate(page).orElse("").contains(":id")) {
            ui.navigate(page, new RouteParameters("id", id));
        } else {
            ui.navigate(page, QueryParameters.simple(Map.of("id", id)));
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        ensureForm();
        if (definition == null) {
            return;
        }
        String id = event.getRouteParameters().get("id")
                .or(() -> event.getLocation().getQueryParameters().getSingleParameter("id")).orElse(null);
        boolean edit = id != null;
        if (!(edit ? definition.mayEdit() : definition.mayCreate())) {
            event.forwardTo("");
            return;
        }
        EntityFormBuilder.Form<T> next;
        if (edit) {
            T entity = definition.find(id).orElse(null);
            if (entity == null) {
                event.forwardTo("");
                return;
            }
            next = definition.editForm(entity);
        } else {
            next = definition.createForm();
        }
        this.form = next;
        this.editing = edit;
        if (getComponentCount() == 0) {
            configureCreation();
        } else {
            rebuildCreation();
        }
    }

    @Override
    protected boolean editing() {
        return editing;
    }

    @Override
    protected void reset() {
        this.form = factory.get();
        rebuildCreation();
    }

    @Override
    protected String entityLabel() {
        return form != null ? form.label() : definition.label();
    }

    @Override
    protected BreadcrumbsItem listCrumb() {
        return form.listCrumb();
    }

    @Override
    protected List<FormStepCard> steps() {
        return form.steps();
    }

    @Override
    protected String progressLabel() {
        return form.progressLabel();
    }

    @Override
    protected String displayName() {
        return form.displayName();
    }

    @Override
    protected void onNameChange(Runnable callback) {
        form.onNameChange(callback);
    }

    @Override
    protected boolean save() {
        return form.save();
    }

    @Override
    protected void onSaved() {
        Class<? extends Component> detail = form.detailRoute();
        Object id = form.savedId();
        if (detail != null && id != null) {
            EntityDetailView.navigateTo(detail, id);
        } else {
            getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
        }
    }

}
