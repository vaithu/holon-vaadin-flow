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
package com.iyensoft.vaadin.flow.internal.components.builders;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityFormConfigurator;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.lines.LineContext;
import com.iyensoft.vaadin.flow.lines.LineEditor;
import com.iyensoft.vaadin.flow.lines.LineEditorBuilder;
import com.iyensoft.vaadin.flow.timegrid.WeekGridEditor;
import com.vaadin.flow.component.Component;

/**
 * Base {@link EntityFormConfigurator} implementation: it records the declaration of the form, which a concrete
 * builder turns into a form on every {@code build()}.
 *
 * @param <T> the entity type
 * @param <C> the concrete configurator type
 */
public abstract class AbstractEntityFormConfigurator<T, C extends EntityFormConfigurator<T, C>>
        implements EntityFormConfigurator<T, C> {

    protected final Class<T> type;
    protected final Supplier<T> factory;
    protected String label = "item";
    protected String listTitle = UIUtils.translate("Back", "entity_detail.back");
    protected Class<? extends Component> listTarget;
    protected Class<? extends Component> detailTarget;
    protected Function<Object, Object> identity;
    protected String nameProperty;
    protected String progressLabel = UIUtils.translate("Profile", "entity_form.progress_default");
    protected Consumer<T> defaults = t -> {
    };
    protected EntityFormBuilder.Saver<T> saver = t -> null;
    protected T existing;
    protected final List<StepDef> steps = new ArrayList<>();

    protected AbstractEntityFormConfigurator(Class<T> type, Supplier<T> factory) {
        this.type = type;
        this.factory = factory;
    }

    /**
     * @return this, as the concrete configurator type
     */
    protected abstract C getConfigurator();

    @Override
    public C entityLabel(String label) {
        this.label = label;
        return getConfigurator();
    }

    @Override
    @SuppressWarnings("unchecked")
    public C returnToList(EntityListBuilder<?> list) {
        this.detailTarget = list.detailViewRoute();
        this.identity = (Function<Object, Object>) list.identityExtractor();
        return returnToList(list.title(), list.listViewRoute());
    }

    @Override
    @SuppressWarnings("unchecked")
    public C navigateToDetail(Class<? extends Component> target, Function<T, ?> identity) {
        this.detailTarget = target;
        this.identity = (Function<Object, Object>) (Function<?, ?>) identity;
        return getConfigurator();
    }

    @Override
    public C returnToList(String title, Class<? extends Component> target) {
        this.listTitle = title;
        this.listTarget = target;
        return getConfigurator();
    }

    @Override
    public C entityNameProperty(String property) {
        this.nameProperty = property;
        return getConfigurator();
    }

    @Override
    public C initialValues(Consumer<T> defaults) {
        this.defaults = defaults;
        return getConfigurator();
    }

    @Override
    public C entityToEdit(T bean) {
        this.existing = bean;
        return getConfigurator();
    }

    @Override
    public C stepProgressLabel(String label) {
        this.progressLabel = label;
        return getConfigurator();
    }

    @Override
    public C formStep(String title, String subtitle, Consumer<EntityFormBuilder.Step<T>> config) {
        StepDef def = new StepDef(title, subtitle);
        config.accept(def);
        steps.add(def);
        return getConfigurator();
    }

    @Override
    public C saveEntity(EntityFormBuilder.Saver<T> saver) {
        this.saver = saver;
        return getConfigurator();
    }

    /** One declared step: its fields, inputs, labels and custom content. */
    protected final class StepDef implements EntityFormBuilder.Step<T> {

        protected final String title;
        protected final String subtitle;
        protected boolean avatar;
        protected final List<String> fields = new ArrayList<>();
        protected final Map<String, Input<?>> inputs = new LinkedHashMap<>();
        protected final Map<String, String> labels = new LinkedHashMap<>();
        protected final List<String> readOnly = new ArrayList<>();
        protected LinesDef lines;
        protected GridDef grid;

        StepDef(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }

        @Override
        public EntityFormBuilder.Step<T> avatar() {
            this.avatar = true;
            return this;
        }

        @Override
        public EntityFormBuilder.Step<T> fields(String... properties) {
            fields.addAll(List.of(properties));
            appendReadOnlyFields();
            return this;
        }

        @Override
        public EntityFormBuilder.Step<T> readOnly(String property) {
            if (!fields.isEmpty() && !fields.contains(property)) {
                fields.add(property);
            }
            if (!readOnly.contains(property)) {
                readOnly.add(property);
            }
            appendReadOnlyFields();
            return this;
        }

        private void appendReadOnlyFields() {
            if (!fields.isEmpty()) {
                readOnly.stream().filter(property -> !fields.contains(property)).forEach(fields::add);
            }
        }

        @Override
        public EntityFormBuilder.Step<T> choices(String property, List<String> items) {
            inputs.put(property, Input.singleSelect(String.class).items(items).fullWidth().build());
            if (!fields.contains(property)) {
                fields.add(property);
            }
            appendReadOnlyFields();
            return this;
        }

        @Override
        public EntityFormBuilder.Step<T> toggle(String property, String label) {
            inputs.put(property, Input.switch_().label(label).build());
            if (!fields.contains(property)) {
                fields.add(property);
            }
            appendReadOnlyFields();
            return this;
        }

        @Override
        public EntityFormBuilder.Step<T> label(String property, String label) {
            labels.put(property, label);
            return this;
        }

        @Override
        public EntityFormBuilder.Step<T> lines(Supplier<LineEditorBuilder> editor, Function<T, LineContext> context,
                BiConsumer<T, LineEditor> into) {
            return lines(editor, context, into, null);
        }

        @Override
        public EntityFormBuilder.Step<T> lines(Supplier<LineEditorBuilder> editor, Function<T, LineContext> context,
                BiConsumer<T, LineEditor> into, BiConsumer<T, LineEditor> from) {
            this.lines = new LinesDef(Objects.requireNonNull(editor, "editor"),
                    Objects.requireNonNull(context, "context"), Objects.requireNonNull(into, "into"), from);
            return this;
        }

        @Override
        public EntityFormBuilder.Step<T> weekGrid(Supplier<WeekGridEditor> editor, Function<T, LocalDate> weekOf,
                BiConsumer<T, WeekGridEditor> into) {
            this.grid = new GridDef(Objects.requireNonNull(editor, "editor"), Objects.requireNonNull(weekOf, "weekOf"),
                    Objects.requireNonNull(into, "into"));
            return this;
        }
    }

    /** The weekly hours grid of a step. */
    protected final class GridDef {

        protected final Supplier<WeekGridEditor> editor;
        protected final Function<T, LocalDate> weekOf;
        protected final BiConsumer<T, WeekGridEditor> into;

        GridDef(Supplier<WeekGridEditor> editor, Function<T, LocalDate> weekOf, BiConsumer<T, WeekGridEditor> into) {
            this.editor = editor;
            this.weekOf = weekOf;
            this.into = into;
        }
    }

    /** The document lines of a step. */
    protected final class LinesDef {

        protected final Supplier<LineEditorBuilder> editor;
        protected final Function<T, LineContext> context;
        protected final BiConsumer<T, LineEditor> into;
        protected final BiConsumer<T, LineEditor> from;

        LinesDef(Supplier<LineEditorBuilder> editor, Function<T, LineContext> context,
                BiConsumer<T, LineEditor> into, BiConsumer<T, LineEditor> from) {
            this.editor = editor;
            this.context = context;
            this.into = into;
            this.from = from;
        }
    }

}
