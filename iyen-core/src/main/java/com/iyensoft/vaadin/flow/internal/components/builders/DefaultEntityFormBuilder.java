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

import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.AvatarPicker;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityFormPanel;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.lines.LineContext;
import com.iyensoft.vaadin.flow.lines.LineEditor;
import com.iyensoft.vaadin.flow.lines.LineEditorBuilder;
import com.iyensoft.vaadin.flow.timegrid.WeekGridEditor;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.time.LocalDate;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Default {@link EntityFormBuilder}.
 *
 * @param <T> the entity type
 */
public class DefaultEntityFormBuilder<T> implements EntityFormBuilder<T> {

    private final Class<T> type;
    private final Supplier<T> factory;
    private String label = "item";
    private String listTitle = com.iyensoft.vaadin.flow.components.utils.UIUtils.translate("Back", "entity_detail.back");
    private Class<? extends Component> listTarget;
    private String nameProperty;
    private String progressLabel = com.iyensoft.vaadin.flow.components.utils.UIUtils.translate("Profile", "entity_form.progress_default");
    private Consumer<T> defaults = t -> {
    };
    private Saver<T> saver = t -> null;
    private T existing;
    private final List<StepDef> steps = new ArrayList<>();

    public DefaultEntityFormBuilder(Class<T> type, Supplier<T> factory) {
        this.type = type;
        this.factory = factory;
    }

    @Override
    public EntityFormBuilder<T> label(String label) {
        this.label = label;
        return this;
    }

    @Override
    public EntityFormBuilder<T> list(EntityListBuilder<?> list) {
        return list(list.screenTitle(), list.listRoute());
    }

    @Override
    public EntityFormBuilder<T> list(String title, Class<? extends Component> target) {
        this.listTitle = title;
        this.listTarget = target;
        return this;
    }

    @Override
    public EntityFormBuilder<T> nameProperty(String property) {
        this.nameProperty = property;
        return this;
    }

    @Override
    public EntityFormBuilder<T> defaults(Consumer<T> defaults) {
        this.defaults = defaults;
        return this;
    }

    @Override
    public EntityFormBuilder<T> existing(T bean) {
        this.existing = bean;
        return this;
    }

    @Override
    public EntityFormBuilder<T> progressLabel(String label) {
        this.progressLabel = label;
        return this;
    }

    @Override
    public EntityFormBuilder<T> step(String title, String subtitle, Consumer<Step<T>> config) {
        StepDef def = new StepDef(title, subtitle);
        config.accept(def);
        steps.add(def);
        return this;
    }

    @Override
    public EntityFormBuilder<T> save(Saver<T> saver) {
        this.saver = saver;
        return this;
    }

    @Override
    public Form<T> build() {
        return new FormImpl();
    }

    // ------------------------------------------------------------------ definitions

    private final class StepDef implements Step<T> {

        private final String title;
        private final String subtitle;
        private boolean avatar;
        private final List<String> fields = new ArrayList<>();
        private final Map<String, Input<?>> inputs = new LinkedHashMap<>();
        private final Map<String, String> labels = new LinkedHashMap<>();
        private final List<String> readOnly = new ArrayList<>();
        private LinesDef lines;
        private GridDef grid;

        StepDef(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }

        @Override
        public Step<T> avatar() {
            this.avatar = true;
            return this;
        }

        @Override
        public Step<T> fields(String... properties) {
            fields.addAll(List.of(properties));
            appendReadOnlyFields();
            return this;
        }

        @Override
        public Step<T> readOnly(String property) {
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
        public Step<T> choices(String property, List<String> items) {
            inputs.put(property, Input.singleSelect(String.class).items(items).fullWidth().build());
            if (!fields.contains(property)) {
                fields.add(property);
            }
            appendReadOnlyFields();
            return this;
        }

        @Override
        public Step<T> toggle(String property, String label) {
            inputs.put(property, Input.switch_().label(label).build());
            if (!fields.contains(property)) {
                fields.add(property);
            }
            appendReadOnlyFields();
            return this;
        }

        @Override
        public Step<T> label(String property, String label) {
            labels.put(property, label);
            return this;
        }

        @Override
        public Step<T> lines(Supplier<LineEditorBuilder> editor, Function<T, LineContext> context,
                             BiConsumer<T, LineEditor> into) {
            this.lines = new LinesDef(Objects.requireNonNull(editor, "editor"),
                                      Objects.requireNonNull(context, "context"), Objects.requireNonNull(into, "into"));
            return this;
        }

        @Override
        public Step<T> weekGrid(Supplier<WeekGridEditor> editor, Function<T, LocalDate> weekOf,
                                BiConsumer<T, WeekGridEditor> into) {
            this.grid = new GridDef(Objects.requireNonNull(editor, "editor"), Objects.requireNonNull(weekOf, "weekOf"),
                                    Objects.requireNonNull(into, "into"));
            return this;
        }
    }

    private final class GridDef {

        private final Supplier<WeekGridEditor> editor;
        private final Function<T, LocalDate> weekOf;
        private final BiConsumer<T, WeekGridEditor> into;

        GridDef(Supplier<WeekGridEditor> editor, Function<T, LocalDate> weekOf, BiConsumer<T, WeekGridEditor> into) {
            this.editor = editor;
            this.weekOf = weekOf;
            this.into = into;
        }
    }

    private final class LinesDef {

        private final Supplier<LineEditorBuilder> editor;
        private final Function<T, LineContext> context;
        private final BiConsumer<T, LineEditor> into;

        LinesDef(Supplier<LineEditorBuilder> editor, Function<T, LineContext> context,
                 BiConsumer<T, LineEditor> into) {
            this.editor = editor;
            this.context = context;
            this.into = into;
        }
    }

    // ------------------------------------------------------------------ built form

    private final class FormImpl implements Form<T> {

        private final T draft = existing != null ? existing : factory.get();
        private final Map<String, Input<?>> all = new LinkedHashMap<>();
        private final List<EntityFormPanel<T>> panels = new ArrayList<>();
        private final List<FormStepCard> cards = new ArrayList<>();
        private final Map<LineEditor, LinesDef> lineEditors = new LinkedHashMap<>();
        private final Map<WeekGridEditor, GridDef> weekGrids = new LinkedHashMap<>();

        FormImpl() {
            if (existing == null) {
                defaults.accept(draft);
            }
            if (steps.isEmpty()) {
                steps.add(new StepDef(Character.toUpperCase(label.charAt(0)) + label.substring(1) + " details", ""));
            }
            for (StepDef s : steps) {
                if (s.fields.isEmpty() && (s.lines != null || s.grid != null)) {
                    // a lines-only or grid-only step: no field panel (it would otherwise show every bean field)
                    panels.add(null);
                    continue;
                }
                EntityFormPanel.BeanBuilder<T> b = EntityFormPanel.bean(type).autoLabels(true)
                        .autoRequiredIndicators(true).responsiveSteps(r -> r.mobile(1).tablet(2).desktop(3))
                        .noFooter();
                // no declared fields: use the bean's editable fields in declaration order
                List<String> names = s.fields.isEmpty()
                                     ? BeanFields.editable(type).stream().map(java.lang.reflect.Field::getName).toList()
                                     : s.fields;
                b.properties(names.toArray(String[]::new));
                s.inputs.forEach(b::bind);
                EntityFormPanel<T> panel = b.build();
                panel.setBean(draft);
                panels.add(panel);
                panel.getForm().getBindings().forEach(binding -> {
                    String property = binding.getProperty().getName();
                    all.put(property, binding.getElement());
                    if (s.readOnly.contains(property)) {
                        binding.getElement().setReadOnly(true);
                    }
                    String custom = s.labels.get(property);
                    if (custom != null) {
                        binding.getElement().hasLabel().ifPresent(h -> h.setLabel(custom));
                    }
                });
            }
            if (nameProperty == null && all.containsKey("name")) {
                nameProperty = "name";
            }
            Input<?> name = nameProperty != null ? all.get(nameProperty) : null;
            int total = steps.size();
            int index = 1;
            for (int i = 0; i < steps.size(); i++) {
                StepDef s = steps.get(i);
                List<Component> content = new ArrayList<>();
                if (s.avatar && name != null) {
                    content.add(avatar(name));
                }
                if (panels.get(i) != null) {
                    content.add(panels.get(i));
                }
                if (s.lines != null) {
                    LineEditor lineEditor = s.lines.editor.get().context(s.lines.context.apply(draft)).build();
                    lineEditor.setWidthFull();
                    lineEditors.put(lineEditor, s.lines);
                    content.add(lineEditor);
                }
                if (s.grid != null) {
                    WeekGridEditor weekGrid = s.grid.editor.get();
                    weekGrid.setWidthFull();
                    LocalDate week = s.grid.weekOf.apply(draft);
                    if (week != null) {
                        weekGrid.weekStart(week);
                    }
                    weekGrids.put(weekGrid, s.grid);
                    content.add(weekGrid);
                }
                cards.add(Components.formStepCard().stepNumber(index++).totalSteps(total).title(s.title)
                                  .subtitle(s.subtitle).content(content.toArray(Component[]::new)).build());
            }
            if (!lineEditors.isEmpty() || !weekGrids.isEmpty()) {
                all.values().forEach(input -> input.addValueChangeListener(e -> updateLineContexts()));
            }
        }

        /**
         * The entered values may change the line context (country, customer…) or the week: follow them.
         */
        private void updateLineContexts() {
            collect();
            weekGrids.forEach((grid, def) -> {
                LocalDate week = def.weekOf.apply(draft);
                if (week != null && !week.equals(grid.weekStart())) {
                    grid.weekStart(week);
                }
            });
            lineEditors.forEach((editor, def) -> {
                LineContext context = def.context.apply(draft);
                if (context != null && !context.equals(editor.getContext())) {
                    editor.setContext(context);
                }
            });
        }

        @SuppressWarnings("unchecked")
        private AvatarPicker avatar(Input<?> name) {
            return Components.avatarPicker(com.iyensoft.vaadin.flow.components.utils.UIUtils.translate("New {0}", "entity_form.new", label)).bindNameSource((Input<String>) name);
        }

        @Override
        public int inputFieldCount() {
            return (int) panels.stream().filter(Objects::nonNull)
                    .flatMap(panel -> panel.getForm().getBindings())
                    .filter(binding -> !binding.getElement().isReadOnly()).count();
        }

        @Override
        public int customContentCount() {
            return (int) steps.stream().filter(s -> s.lines != null || s.grid != null).count();
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public String progressLabel() {
            return progressLabel;
        }

        @Override
        public BreadcrumbsItem listCrumb() {
            return new BreadcrumbsItem(listTitle, listTarget);
        }

        @Override
        public List<FormStepCard> steps() {
            return cards;
        }

        @Override
        @SuppressWarnings("unchecked")
        public String displayName() {
            Input<?> name = nameProperty != null ? all.get(nameProperty) : null;
            return name != null ? (String) ((Input<Object>) name).getValue() : null;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void onNameChange(Runnable callback) {
            Input<?> name = nameProperty != null ? all.get(nameProperty) : null;
            if (name != null) {
                ((Input<Object>) name).addValueChangeListener(e -> callback.run());
            }
        }

        @Override
        public boolean save() {
            collect();
            for (LineEditor lineEditor : lineEditors.keySet()) {
                List<String> problems = lineEditor.validate();
                if (!problems.isEmpty()) {
                    Components.notification().error().autoClose(false).topEnd().text(problems.getFirst()).open();
                    return false;
                }
            }
            lineEditors.forEach((lineEditor, def) -> def.into.accept(draft, lineEditor));
            for (WeekGridEditor grid : weekGrids.keySet()) {
                List<String> problems = grid.validate();
                if (!problems.isEmpty()) {
                    Components.notification().error().autoClose(false).topEnd().text(problems.getFirst()).open();
                    return false;
                }
            }
            weekGrids.forEach((grid, def) -> def.into.accept(draft, grid));
            String error;
            try {
                error = saver.save(draft);
            } catch (SecurityException refused) {
                error = refused.getMessage();
            }
            if (error != null) {
                Components.notification().error().autoClose(false).topEnd().text(error).open();
            }
            return error == null;
        }

        @SuppressWarnings("unchecked")
        private void collect() {
            try {
                Map<String, PropertyDescriptor> setters = new LinkedHashMap<>();
                for (PropertyDescriptor pd : Introspector.getBeanInfo(type).getPropertyDescriptors()) {
                    setters.put(pd.getName(), pd);
                }
                for (Map.Entry<String, Input<?>> e : all.entrySet()) {
                    PropertyDescriptor pd = setters.get(e.getKey());
                    if (pd != null && pd.getWriteMethod() != null) {
                        pd.getWriteMethod().invoke(draft, ((Input<Object>) e.getValue()).getValue());
                    }
                }
            } catch (IntrospectionException | ReflectiveOperationException ex) {
                throw new IllegalStateException("Cannot copy form values into " + type.getName(), ex);
            }
        }
    }
}
