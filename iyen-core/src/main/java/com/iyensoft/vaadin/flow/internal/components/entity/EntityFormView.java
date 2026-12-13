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
import java.util.Objects;
import java.util.function.Supplier;

import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;

/**
 * Route base for a declaratively built "create" screen: desktop uses the step-card form of
 * {@link EntityCreationView}, a phone gets the stacked screen with a sticky Discard / Save bar. A subclass only
 * passes its {@link EntityFormBuilder} declaration to the constructor.
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
@StyleSheet("context://form-utils.css")
public abstract class EntityFormView<T> extends EntityCreationView
        implements com.vaadin.flow.router.BeforeEnterObserver {


    private final EntityFormDefinition<T> definition;
    private final Supplier<EntityFormBuilder.Form<T>> factory;
    private EntityFormBuilder.Form<T> form;
    private boolean editing;

    /**
     * Create-only page of a {@link EntityFormBuilder} declaration.
     * @param definition the declaration of the screen, created with {@code Components.entityForm(...)}
     */
    protected EntityFormView(EntityFormBuilder<T> definition) {
        this.definition = null;
        this.factory = definition::build;
        this.form = factory.get();
        configureCreation();
    }

    /**
     * Page host of both "New x" and "Edit x" for a shared {@link EntityFormDefinition}, whose body also serves the
     * sheet host. Declare the route with an optional id, {@code "customers/form/:id?"}: without it the page creates,
     * with it the page edits the entity found for that id. The permission of each mode is checked on entry
     * ({@link EntityFormDefinition#mayCreate()}, {@link EntityFormDefinition#mayEdit()}); a user without it, or an
     * unknown id, is sent to the root. A route that carries no id parameter (the {@code id} query parameter is also
     * read) simply stays in create mode.
     * @param definition the shared form body
     */
    protected EntityFormView(EntityFormDefinition<T> definition) {
        this.definition = Objects.requireNonNull(definition, "definition must not be null");
        this.factory = definition::createForm;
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
     * Opens the edit page declared with {@link EntityFormDefinition#pages}. A route with an {@code :id} parameter
     * gets the id as route parameter, any other route gets it as the {@code id} query parameter.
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
        String template = RouteConfiguration.forSessionScope().getTemplate(page).orElse("");
        if (template.contains(":id")) {
            ui.navigate(page, new RouteParameters("id", id));
        } else {
            ui.navigate(page, QueryParameters.simple(Map.of("id", id)));
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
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
        getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
    }

}
