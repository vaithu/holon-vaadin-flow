/*
 * Copyright 2016-2024 Axioma srl.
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

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.Validator;
import com.holonplatform.core.operation.TriConsumer;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.Property;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.PropertySet;
import com.holonplatform.vaadin.flow.components.BeanPropertyInputForm;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.PropertyInputForm;
import com.holonplatform.vaadin.flow.components.builders.BeanPropertyInputFormBuilder;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.builders.FormResponsiveStepBuilder;
import com.holonplatform.vaadin.flow.components.builders.PropertyInputFormBuilder;
import com.iyensoft.vaadin.flow.internal.components.EntityFormBindingSupport;
import com.iyensoft.vaadin.flow.internal.components.EntityFormLayoutSupport;
import com.iyensoft.vaadin.flow.internal.components.EntityFormRequiredFieldSupport;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A full-featured form panel that wraps a {@link BeanPropertyInputForm} or a
 * {@link PropertyInputForm} and provides a standard button footer.
 *
 * <p>
 * The footer always shows two mandatory buttons:
 * <ol>
 *   <li><strong>Save</strong> – validates the form and calls the supplied save action.</li>
 *   <li><strong>Clear</strong> – clears all form inputs without validation.</li>
 * </ol>
 * Two optional buttons are rendered only when explicitly configured:
 * <ol>
 *   <li><strong>Save &amp; New</strong> – validates, calls the supplied action, then clears the form.</li>
 *   <li><strong>Cancel</strong> – calls the supplied runnable without validation.</li>
 * </ol>
 *
 * <p>Button layout (footer):
 * <pre>
 * ┌──────────────────────────────────────────┐
 * │  [Clear]  [Cancel?]   [Save&amp;New?]  [Save] │
 * └──────────────────────────────────────────┘
 * </pre>
 *
 * <p>By default the form enables ENTER-key navigation between inputs
 * ({@code enterMovesFocusToNext=true}, {@code validateOnEnterFocusMove=true}).
 * Override these defaults via {@link BeanBuilder#configure} /
 * {@link PropertyBuilder#configure}.
 *
 * <h3>Bean-mode usage</h3>
 * <pre>{@code
 * EntityFormPanel<Customer> panel = EntityFormPanel.<Customer>bean(Customer.class)
 *     .configure(fb -> fb.excludeFields("id", "createdAt"))
 *     .properties("firstName", "lastName", "email")  // optional custom order / subset
 *     .saveButton(
 *         btn -> btn.primary().withText("Save"),
 *         customer -> service.save(customer))
 *     .clearButton(btn -> btn.withText("Reset"))          // no theme needed — styled by panel
 *     .saveAndNewButton(
 *         btn -> btn.withText("Save & New"),
 *         customer -> service.save(customer))             // optional
 *     .cancelButton(
 *         btn -> btn.withText("Cancel"),
 *         () -> dialog.close())                          // optional
 *     .build();
 * }</pre>
 *
 * <h3>PropertySet-mode usage</h3>
 * <pre>{@code
 * EntityFormPanel<PropertyBox> panel = EntityFormPanel
 *     .properties(NAME, EMAIL, PHONE)
 *     .saveButton(btn -> btn.primary().withText("Save"), pb -> service.save(pb))
 *     .clearButton(btn -> btn.withText("Reset"))
 *     .build();
 * }</pre>
 *
 * <p><strong>Note on Clear / Cancel styling:</strong> the panel automatically strips the
 * {@code theme} attribute from the Clear and Cancel buttons so they always render as
 * neutral outlined buttons (the Holon shell "default outlined" style).  Pass only the
 * button label, icon, or disabled state via the config consumer; do not call
 * {@code .tertiary()}, {@code .primary()}, or similar theme methods on these two buttons.</p>
 *
 * <p>All styling is handled by {@code entity-form-panel.css}; no inline styles
 * or theme tokens are used in Java code.
 *
 * <h3>Layout-aware example</h3>
 * <pre>{@code
 * EntityFormPanel<Customer> panel = EntityFormPanel.<Customer>bean(Customer.class)
 *     .properties("firstName", "lastName", "email", "notes")
 *     .initializer(layout -> layout.setResponsiveSteps(
 *         new FormLayout.ResponsiveStep("0", 1),
 *         new FormLayout.ResponsiveStep("480px", 2)))
 *     .responsiveSteps(steps -> steps
 *         .mobile(1)
 *         .tablet(2)
 *         .desktop(3))
 *     .withPostProcessor((layout, property, input) -> {
 *         if ("email".equals(property.relativeName())) {
 *             layout.setColspan(input.getComponent(), 2);
 *         }
 *     })
 *     .saveButton(btn -> btn.save("Save"), customer -> service.save(customer))
 *     .clearButton(btn -> btn.withText("Clear"))
 *     .build();
 * }</pre>
 *
 * <p>This keeps layout configuration and per-field adjustments close together
 * without needing any external state holder.</p>
 *
 * @param <T> The value type: the bean class for bean-mode, {@link PropertyBox} for PropertySet-mode.
 * @see BeanPropertyInputForm
 * @see PropertyInputForm
 * @see BeanBuilder
 * @see PropertyBuilder
 */
@StyleSheet("context://entity-form-panel.css")
@StyleSheet("context://layout.css")
public class EntityFormPanel<T> extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // -----------------------------------------------------------------------
    // Internal state
    // -----------------------------------------------------------------------

    private final PropertyInputForm form;
    private final Button saveButton;
    private final Button saveAndNewButton;
    private final Button clearButton;
    private final Button cancelButton;
    private final List<TriConsumer<Component, Property<?>, Input<?>>> postProcessors;
    /**
     * Stored so that {@link #setReadOnly} can toggle its visibility at runtime.
     */
    private final Div footer;
    /**
     * Bean class for {@link EntityFormLayoutSupport.FieldWidthTier} resolution; {@code null} in PropertySet-mode.
     */
    private final Class<?> beanClass;

    // -----------------------------------------------------------------------
    // Private constructor — use factory methods to create instances
    // -----------------------------------------------------------------------

    private EntityFormPanel(
            PropertyInputForm form,
            FormValueSupplier<T> valueSupplier,
            Button saveBtn, Consumer<T> saveAction,
            Button saveAndNewBtn, Consumer<T> saveAndNewAction,
            Button clearBtn,
            Button cancelBtn, Runnable cancelAction,
            LayoutMode layoutMode,
            boolean stretchLastRow,
            List<FormLayout.ResponsiveStep> responsiveSteps,
            List<TriConsumer<Component, Property<?>, Input<?>>> postProcessors,
            String title,
            boolean bordered,
            boolean showFooter,
            Class<?> beanClass,
            boolean autoLabels) {

        this.form = form;
        this.saveButton = saveBtn;
        this.saveAndNewButton = saveAndNewBtn;
        this.clearButton = clearBtn;
        this.cancelButton = cancelBtn;
        this.postProcessors = postProcessors;
        this.beanClass = beanClass;

        addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL);
        if (bordered) {
            addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_BORDERED);
        }

        if (title != null && !title.isBlank()) {
            // The title Div carries the text directly: .entity-form-panel__title already
            // styles it (font-size/weight/colour/line-height), so an inner Span would be
            // an unstyled, class-less extra Component, state node and DOM node.
            Div titleDiv = new Div(title);
            titleDiv.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_TITLE);
            add(titleDiv);
        }

        Div body = Components.div().add(form.getComponent()).styleName(CssClasses.CLASS_ENTITY_FORM_PANEL_BODY).build();

        this.footer = Components.div().styleName(CssClasses.CLASS_ENTITY_FORM_PANEL_FOOTER).build();

        if (showFooter && saveBtn != null) {
            saveBtn.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_BTN_SAVE);
            saveBtn.addClickListener(e -> {
                try {
                    T value = valueSupplier.get();
                    saveAction.accept(value);
                } catch (Validator.ValidationException ignored) {
                    focusFirstInvalidField();
                }
            });
            footer.add(saveBtn);

            if (saveAndNewBtn != null) {
                saveAndNewBtn.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_BTN_SAVE_NEW);
                saveAndNewBtn.addClickListener(e -> {
                    try {
                        T value = valueSupplier.get();
                        saveAndNewAction.accept(value);
                        form.clear();
                    } catch (Validator.ValidationException ignored) {
                        focusFirstInvalidField();
                    }
                });
                footer.add(saveAndNewBtn);
            }

            clearBtn.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_BTN_CLEAR);
            clearBtn.getElement().removeAttribute("theme");
            clearBtn.addClickListener(e -> form.clear());
            footer.add(clearBtn);

            if (cancelBtn != null) {
                cancelBtn.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_BTN_CANCEL);
                cancelBtn.getElement().removeAttribute("theme");
                cancelBtn.addClickListener(e -> cancelAction.run());
                footer.add(cancelBtn);
            }
        } else if (!showFooter && saveAndNewBtn != null) {
            saveAndNewBtn.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_BTN_SAVE_NEW);
        }

        if (showFooter) {
            add(body, footer);
        } else {
            add(body);
        }

        form.compose();
        if (autoLabels) {
            EntityFormLayoutSupport.applyDefaultLabels(form);
        }

        if (this.postProcessors != null && !this.postProcessors.isEmpty()) {
            form.getBindings().forEach(binding ->
                                               this.postProcessors.forEach(postProcessor ->
                                                                                   postProcessor.accept(form.getComponent(), binding.getProperty(), binding.getElement())));
        }

        // ── Width-tier column-span (bean-mode only) ───────────────────────
        // When columnLengthAwareWidth is on (beanClass != null), each field is
        // assigned a proportional column span so the input still fills 100% of
        // its (tier-sized) cell — no max-width gaps.
        //
        //   FORM mode → setColspan() on the FormLayout
        //   GRID mode → tier-based col-span-N CSS classes via applyGridDivLayout
        if (layoutMode == LayoutMode.GRID) {
            // Build tier map once; empty when columnLengthAwareWidth is off (beanClass == null).
            Map<Component, EntityFormLayoutSupport.FieldWidthTier> tierMap =
                    EntityFormLayoutSupport.buildTierMap(form, beanClass);
            EntityFormLayoutSupport.applyGridDivLayout((Div) form.getComponent(), form, responsiveSteps, stretchLastRow, tierMap);
        } else {
            // FORM mode
            if (this.beanClass != null) {
                // Build component → tier map and apply FormLayout column spans.
                Map<Component, EntityFormLayoutSupport.FieldWidthTier> tierMap =
                        EntityFormLayoutSupport.buildTierMap(form, beanClass);
                FormLayout fl = (FormLayout) form.getComponent();
                int maxColumns = fl.getResponsiveSteps().stream()
                        .mapToInt(s -> {
                            var j = s.toJson();
                            return j != null && j.has("columns") ? Math.max(1, j.get("columns").asInt(1)) : 1;
                        })
                        .max().orElse(1);

                if (maxColumns > 1) {
                    tierMap.forEach((component, tier) -> {
                        int span = tier.formColspan(maxColumns);
                        if (span > 1) fl.setColspan(component, span);
                    });
                }
            }

            if (stretchLastRow) {
                EntityFormLayoutSupport.applyStretchLastRow((FormLayout) form.getComponent(), form);
            }
        }
    }

    private static <L extends Component> TriConsumer<Component, Property<?>, Input<?>> adaptPostProcessor(
            TriConsumer<L, Property<?>, Input<?>> postProcessor) {
        return (layout, property, input) -> postProcessor.accept((L) layout, property, input);
    }

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Returns the underlying {@link PropertyInputForm}.
     * <p>
     * In bean mode, cast to {@link BeanPropertyInputForm} to use bean-specific API
     * (e.g. {@code setBean()}, {@code getBean()}).
     *
     * @return the form (never null)
     */
    public PropertyInputForm getForm() {
        return form;
    }

    /**
     * Returns the Save button.
     *
     * @return the Save {@link Button} (never null)
     */
    public Button getSaveButton() {
        return saveButton;
    }

    /**
     * Returns the Save &amp; New button if one was configured.
     *
     * @return the Save &amp; New {@link Button} wrapped in an {@link Optional}
     */
    public Optional<Button> getSaveAndNewButton() {
        return Optional.ofNullable(saveAndNewButton);
    }

    /**
     * Returns the Clear button.
     *
     * @return the Clear {@link Button} (never null)
     */
    public Button getClearButton() {
        return clearButton;
    }

    /**
     * Returns the Cancel button if one was configured.
     *
     * @return the Cancel {@link Button} wrapped in an {@link Optional}
     */
    public Optional<Button> getCancelButton() {
        return Optional.ofNullable(cancelButton);
    }

    /**
     * Enable or disable automatic required indicators for the wrapped form.
     * <p>
     * When enabled, bean-backed fields annotated with required validation
     * constraints are marked required automatically, while explicit required
     * settings are preserved.
     * </p>
     *
     * @param autoRequiredIndicators whether automatic required indicators are enabled
     */
    public void setAutoRequiredIndicators(boolean autoRequiredIndicators) {
        form.setAutoRequiredIndicators(autoRequiredIndicators);
    }

    /**
     * Get whether automatic required indicators are enabled.
     *
     * @return whether automatic required indicators are enabled
     */
    public boolean isAutoRequiredIndicators() {
        return form.isAutoRequiredIndicators();
    }

    /**
     * Populates the underlying form from the given bean instance.
     * <p>
     * When this panel wraps a {@link BeanPropertyInputForm}, a {@code null}
     * value clears all inputs. When the panel is backed by a plain
     * {@link PropertyInputForm}, a {@code null} value clears the current
     * property box and a non-null value must be a {@link PropertyBox}.
     * </p>
     *
     * @param bean bean instance to load, or {@code null} to clear the form
     */
    @SuppressWarnings("unchecked")
    public void setBean(T bean) {
        if (form instanceof BeanPropertyInputForm<?>) {
            ((BeanPropertyInputForm<T>) form).setBean(bean);
            return;
        }
        if (bean == null) {
            form.setValue(null);
            return;
        }
        if (bean instanceof PropertyBox propertyBox) {
            form.setValue(propertyBox);
            return;
        }
        throw new IllegalStateException(
                "EntityFormPanel#setBean is only supported when the underlying form is bean-based");
    }

    /**
     * Triggers form validation and returns {@code true} if the form is valid.
     * <p>
     * Use this in wizard / multi-step contexts when the wizard's Next button
     * drives navigation instead of the form's own Save button.
     * Validation errors are shown inline — the same behaviour as pressing Save.
     * </p>
     *
     * @return {@code true} if the form passed validation, {@code false} otherwise
     */
    public boolean validate() {
        return validate(true);
    }

    /**
     * Like {@link #validate()}, choosing whether a failure scrolls to and focuses the first
     * invalid field (callers validating several panels focus only the first failing one).
     */
    public boolean validate(boolean focusFirstInvalid) {
        try {
            form.getValue();
            return true;
        } catch (Validator.ValidationException e) {
            if (focusFirstInvalid) {
                focusFirstInvalidField();
            }
            return false;
        }
    }

    /**
     * Scrolls to and focuses the first field (in DOM order) flagged invalid, so a failed
     * Save brings the user straight to the problem.
     */
    private void focusFirstInvalidField() {
        getElement().executeJs(
                "const root = this;"
                        + "requestAnimationFrame(() => {"
                        + "  const f = root.querySelector('[invalid]');"
                        + "  if (!f) return;"
                        + "  f.scrollIntoView({behavior: 'smooth', block: 'center'});"
                        + "  if (typeof f.focus === 'function') f.focus({preventScroll: true});"
                        + "});");
    }

    /**
     * Returns the current form values as a new bean instance, running validation.
     * <p>
     * Use in wizard / multi-step contexts to read values from a {@code noFooter()}
     * panel (which has no Save button to trigger the write-back). Builds a fresh
     * instance of the bean class and writes all field values into it.
     * </p>
     *
     * @return current bean value
     * @throws com.holonplatform.core.Validator.ValidationException if the form is invalid
     * @throws IllegalStateException                                if the underlying form is not bean-based
     */
    @SuppressWarnings("unchecked")
    public T getBean() {
        return getBean(true);
    }

    /**
     * Returns the current form values as a new bean instance.
     * <p>
     * Set {@code validate = false} to skip validation (e.g. on a review/summary step
     * where showing partial data is acceptable).
     * </p>
     *
     * @param validate {@code true} to run validation, {@code false} to skip it
     * @return current bean value
     * @throws com.holonplatform.core.Validator.ValidationException if {@code validate} is
     *                                                              {@code true} and the form is invalid
     * @throws IllegalStateException                                if the underlying form is not bean-based
     */
    @SuppressWarnings("unchecked")
    public T getBean(boolean validate) {
        if (form instanceof BeanPropertyInputForm<?> bpif) {
            return ((BeanPropertyInputForm<T>) bpif).getBean(validate);
        }
        throw new IllegalStateException(
                "EntityFormPanel#getBean is only supported when the underlying form is bean-based");
    }

    /**
     * Switch the panel into or out of <em>read-only</em> mode.
     *
     * <p>When {@code true}:
     * <ul>
     *   <li>Every input bound to the form is set read-only.</li>
     *   <li>The button footer (Save / Clear / …) is hidden.</li>
     *   <li>The CSS modifier class {@code entity-form-panel--readonly} is applied to the
     *       root element so the host page can tune the visual appearance.</li>
     * </ul>
     *
     * <p>When {@code false} all three effects are reversed.  Note that if the panel was
     * originally built with {@link BeanBuilder#readOnly()} / {@link BeanBuilder#noFooter()},
     * the footer was never added to the DOM; toggling back to {@code false} will make the
     * inputs editable but the footer will remain absent.</p>
     *
     * @param readOnly {@code true} to enter read-only mode, {@code false} to leave it
     */
    public void setReadOnly(boolean readOnly) {
        if (readOnly) {
            addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_READONLY);
        } else {
            removeClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_READONLY);
        }
        form.getElements().forEach(input -> input.setReadOnly(readOnly));
        footer.setVisible(!readOnly);
    }

    /**
     * Returns {@code true} when the panel is currently in read-only mode.
     *
     * @return whether read-only mode is active
     * @see #setReadOnly(boolean)
     */
    public boolean isReadOnly() {
        return hasClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_READONLY);
    }

    // -----------------------------------------------------------------------
    // Factory methods
    // -----------------------------------------------------------------------

    /**
     * Entry point for building an {@link EntityFormPanel} in <em>bean mode</em>.
     * <p>
     * The form's property set is derived automatically from the bean class via
     * {@code BeanPropertySet}. Fields annotated with {@code @Identifier} or
     * {@code @Version} are hidden by default.
     *
     * @param <T>       bean type
     * @param beanClass the bean class to introspect (not null)
     * @return a new {@link BeanBuilder}
     */
    public static <T> BeanBuilder<T> bean(Class<T> beanClass) {
        return new DefaultBeanBuilder<>(beanClass);
    }

    /**
     * Entry point for building an {@link EntityFormPanel} in <em>PropertySet mode</em>.
     *
     * @param propertySet the property set that defines the form fields (not null)
     * @return a new {@link PropertyBuilder}
     */
    public static PropertyBuilder properties(PropertySet<?> propertySet) {
        return new DefaultPropertyBuilder(propertySet);
    }

    /**
     * Entry point for building an {@link EntityFormPanel} in <em>PropertySet mode</em>
     * using a varargs property list.
     *
     * @param properties the properties that define the form fields (not null)
     * @return a new {@link PropertyBuilder}
     */
    public static PropertyBuilder properties(Property<?>... properties) {
        return new DefaultPropertyBuilder(PropertySet.of(properties));
    }

    /**
     * Available form layout modes.
     */
    public enum LayoutMode {
        FORM,
        GRID
    }

    // -----------------------------------------------------------------------
    // Builder interfaces
    // -----------------------------------------------------------------------

    /**
     * Fluent builder for an {@link EntityFormPanel} in <em>bean mode</em>.
     *
     * @param <T> bean type
     */
    public interface BeanBuilder<T> {

        /**
         * Apply additional configuration to the underlying
         * {@link BeanPropertyInputFormBuilder}.
         * <p>
         * Use this to exclude/read-only specific fields, register custom renderers,
         * validators, or override the default ENTER-navigation flags.
         *
         * <pre>{@code
         * .configure(fb -> {
         *     fb.excludeFields("id", "createdAt");
         *     fb.configure(inner -> inner.validateOnValueChange(true));
         * })
         * }</pre>
         *
         * @param config consumer that receives the form builder (not null)
         * @return this
         */
        <C extends Component> BeanBuilder<T> configure(Consumer<BeanPropertyInputFormBuilder<C, T>> config);

        /**
         * Configure the underlying {@link FormLayout} used by the form.
         * <p>
         * The layout is provided automatically by the form builder, so this is the
         * direct EntityFormPanel equivalent of {@code BeanPropertyInputForm}'s
         * initializer hook.
         * </p>
         *
         * @param initializer callback receiving the generated {@link FormLayout} (not null)
         * @return this
         */
        <C extends Component> BeanBuilder<T> initializer(Consumer<C> initializer);

        /**
         * Select the form layout mode.
         *
         * @param layoutMode the layout mode to use (not null)
         * @return this
         */
        BeanBuilder<T> layout(LayoutMode layoutMode);

        /**
         * Configure the form columns using responsive step shortcuts.
         * <p>
         * Use the provided builder to define the number of columns for each
         * view mode (mobile, tablet, desktop, ...).
         * </p>
         *
         * @param config responsive step configurator (not null)
         * @return this
         */
        BeanBuilder<T> responsiveSteps(Consumer<FormResponsiveStepBuilder> config);

        /**
         * Stretch the final incomplete row to fill the available width.
         * <p>
         * When enabled, the remaining fields in the last row are distributed across
         * the full responsive-step column count instead of leaving empty space on the
         * right.
         * </p>
         *
         * @param stretchLastRow whether to stretch the last row
         * @return this
         */
        BeanBuilder<T> stretchLastRow(boolean stretchLastRow);

        /**
         * Enable or disable automatic required indicators for the generated form.
         *
         * @param autoRequiredIndicators whether automatic required indicators are enabled
         * @return this
         */
        BeanBuilder<T> autoRequiredIndicators(boolean autoRequiredIndicators);

        /**
         * Select the bean fields to render and define their order.
         * <p>
         * Only the named fields are rendered, in the exact order provided.
         * Fields not listed here are omitted from the form.
         * </p>
         *
         * @param fieldNames bean field names to render, in order (not null)
         * @return this
         */
        BeanBuilder<T> properties(String... fieldNames);


        /**
         * Select the bean fields to render and define their order.
         * <p>
         * Only the named fields are rendered, in the exact order provided.
         * Fields not listed here are omitted from the form.
         * </p>
         *
         * @param properties bean field names to render, in order (not null)
         * @return this
         */
        BeanBuilder<T> properties(Property<?>... properties);

        /**
         * Add a post-processor that runs after each input is created.
         * <p>
         * The current {@link FormLayout} is provided automatically, so this is the
         * right place to adjust component-specific details such as colspan for
         * individual properties.
         * </p>
         *
         * @param postProcessor post-processor receiving the layout, property and its input (not null)
         * @return this
         */
        <C extends Component> BeanBuilder<T> withPostProcessor(TriConsumer<C, Property<?>, Input<?>> postProcessor);

        /**
         * Mark a specific bean field as required with a <strong>literal</strong> validation
         * error message, bypassing Holon's generic {@code holon.common.validation.message.required}
         * message-key lookup.
         *
         * <p>Use this instead of {@code autoRequiredIndicators(true)} whenever you need
         * per-field required messages. The field gains the required asterisk indicator
         * and the supplied message is shown verbatim when the field is left empty.</p>
         *
         * <pre>{@code
         * EntityFormPanel.bean(ContactBean.class)
         *     .required("firstName", "First name is required")
         *     .required("lastName",  "Last name is required")
         *     .required("email",     "Email is required")
         *     .noFooter()
         *     .build();
         * }</pre>
         *
         * @param fieldName bean field name (not null)
         * @param message   literal error message shown when the field is empty (not null)
         * @return this
         */
        BeanBuilder<T> required(String fieldName, String message);

        /**
         * Mark a specific bean field as required with a <strong>literal</strong> validation
         * error message, using a typed Holon {@link Property} reference instead of a field name.
         *
         * <p>Equivalent to {@link #required(String, String)}, resolving the field name from
         * the property (via {@link PathProperty#relativeName()} when applicable).</p>
         *
         * @param property the property identifying the field (not null)
         * @param message  literal error message shown when the field is empty (not null)
         * @return this
         */
        BeanBuilder<T> required(Property<?> property, String message);

        /**
         * Bind a specific bean field to a pre-built {@link Input}, replacing the default
         * auto-generated input for that field.
         *
         * <p>This is the short form of the nested
         * {@code configure(fb -> fb.configure(f -> { fb.property(fieldName).ifPresent(...) }))}
         * pattern. If {@code fieldName} does not match any field in the bean class the call
         * is silently ignored.</p>
         *
         * <pre>{@code
         * EntityFormPanel.<CompanyBean>bean(CompanyBean.class)
         *     .bind("industry",  Input.singleSelect(String.class).items("Technology", "Finance").build())
         *     .bind("companySize", Input.singleSelect(String.class).items("1–10", "11–50", "51+").build())
         *     .noFooter()
         *     .build();
         * }</pre>
         *
         * @param fieldName bean field name (not null)
         * @param input     the input to use for that field (not null)
         * @return this
         */
        BeanBuilder<T> bind(String fieldName, Input<?> input);

        /**
         * Bind a specific bean field to a pre-built {@link Input} using a typed
         * {@link PathProperty} reference, replacing the default auto-generated input.
         *
         * <p>Use this overload when you have a static property constant (e.g.
         * {@code Customer.NAME}, {@code CompanyBean.INDUSTRY}) and want compile-time
         * type safety:</p>
         *
         * <pre>{@code
         * EntityFormPanel.<CompanyBean>bean(CompanyBean.class)
         *     .bind(CompanyBean.INDUSTRY,
         *           Input.singleSelect(String.class).items("Technology", "Finance").build())
         *     .noFooter()
         *     .build();
         * }</pre>
         *
         * @param <V>      property value type
         * @param property the typed {@link PathProperty} (not null)
         * @param input    the input to use for that property (not null)
         * @return this
         */
        <V> BeanBuilder<T> bind(PathProperty<V> property, Input<V> input);

        /**
         * Configure the <strong>mandatory</strong> Save button and its action.
         * <p>
         * The action receives the validated bean after the form passes validation.
         * If validation fails, inline errors are shown and the action is not called.
         *
         * @param config button appearance configurator (not null)
         * @param onSave callback invoked with the validated bean on successful validation
         *               (not null)
         * @return this
         */
        BeanBuilder<T> saveButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config,
                                  Consumer<T> onSave);

        /**
         * Configure the optional Save &amp; New button and its action.
         * <p>
         * After calling the action the form is automatically cleared, ready for a
         * new entry. The action is only called when validation succeeds.
         *
         * @param config       button appearance configurator (not null)
         * @param onSaveAndNew callback invoked with the validated bean (not null)
         * @return this
         */
        BeanBuilder<T> saveAndNewButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config,
                                        Consumer<T> onSaveAndNew);

        /**
         * Configure the <strong>mandatory</strong> Clear button.
         * <p>
         * The button click handler clears all form inputs without validation.
         *
         * @param config button appearance configurator (not null)
         * @return this
         */
        BeanBuilder<T> clearButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config);

        /**
         * Configure the optional Cancel button and its action.
         * <p>
         * No validation is performed when Cancel is clicked.
         *
         * @param config   button appearance configurator (not null)
         * @param onCancel runnable invoked when the button is clicked (not null)
         * @return this
         */
        BeanBuilder<T> cancelButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config,
                                    Runnable onCancel);

        /**
         * Suppress the button footer entirely.
         * <p>
         * Use this in wizard / multi-step contexts where navigation is driven by
         * an external component (e.g. {@code WizardFrame}). Validation is still
         * triggered externally via {@code getForm().getValue()}.
         * When this is set, {@code saveButton()} and {@code clearButton()} become
         * optional and calling them has no effect.
         *
         * @return this
         */
        BeanBuilder<T> noFooter();

        /**
         * Set an optional title displayed above the form body.
         *
         * @param title the title text (null or blank = no title)
         * @return this
         */
        BeanBuilder<T> title(String title);

        /**
         * Wrap the panel in a card-like border with padding and rounded corners.
         *
         * @param bordered whether to show the border
         * @return this
         */
        BeanBuilder<T> bordered(boolean bordered);

        /**
         * Enable annotation-driven input-width sizing ({@code @Column(length)}, {@code @Size(max)},
         * {@code @Min}/{@code @Max}).
         *
         * <p>When {@code true}, each input receives a CSS modifier class ({@code --xs}/{@code --sm}/{@code --md})
         * that constrains its {@code max-width} proportionally to the declared column length.
         *
         * <p>Default is {@code false} — all inputs fill their full form-cell width, producing a
         * consistent grid layout. Set to {@code true} only when you intentionally want narrow inputs
         * for short fields (e.g. a 2-char country code next to a long address in a compact form).</p>
         *
         * @param enable {@code true} to activate annotation-driven width tiers
         * @return this
         */
        BeanBuilder<T> columnLengthAwareWidth(boolean enable);

        /**
         * Automatically derive sentence-case labels from field names for inputs
         * that have no explicit label set.
         * <p>Default: {@code false} — labels are left exactly as provided.</p>
         *
         * @param autoLabels {@code true} to enable automatic label generation
         * @return this
         */
        BeanBuilder<T> autoLabels(boolean autoLabels);

        /**
         * Build the panel in <em>read-only</em> mode.
         *
         * <p>Calling this method is equivalent to calling {@link #noFooter()} and then
         * invoking {@link EntityFormPanel#setReadOnly(boolean) setReadOnly(true)} on the
         * resulting panel.  The mandatory {@code saveButton} / {@code clearButton} calls
         * are therefore not required when this flag is set.</p>
         *
         * <pre>{@code
         * EntityFormPanel<Customer> detail = EntityFormPanel.<Customer>bean(Customer.class)
         *     .autoLabels(true)
         *     .readOnly()
         *     .build();
         * detail.setBean(customer);   // populate fields for display
         * }</pre>
         *
         * @return this
         */
        BeanBuilder<T> readOnly();

        /**
         * Pre-populate the form with an initial bean value immediately after build.
         *
         * <p>Equivalent to calling {@link EntityFormPanel#setBean(Object)} right after
         * {@link #build()}, but keeps the intent in the builder chain:</p>
         *
         * <pre>{@code
         * EntityFormPanel<Product> form = EntityFormPanel.<Product>bean(Product.class)
         *     .autoLabels(true)
         *     .withBean(product)          // pre-populate on creation
         *     .saveButton(b -> b.text("Save"), this::onSave)
         *     .clearButton(b -> b.text("Clear"))
         *     .build();
         * }</pre>
         *
         * @param bean the bean instance to load into the form (may be {@code null} — no-op)
         * @return this
         */
        BeanBuilder<T> withBean(T bean);

        /**
         * Build the {@link EntityFormPanel}.
         *
         * @return a fully configured {@link EntityFormPanel}
         * @throws IllegalStateException if the mandatory Save or Clear button has not
         *                               been configured (and {@link #noFooter()} was not called)
         */
        EntityFormPanel<T> build();
    }

    /**
     * Fluent builder for an {@link EntityFormPanel} in <em>PropertySet mode</em>.
     */
    public interface PropertyBuilder {

        /**
         * Apply additional configuration to the underlying
         * {@link PropertyInputFormBuilder}.
         *
         * @param config consumer that receives the form builder (not null)
         * @return this
         */
        <C extends Component> PropertyBuilder configure(Consumer<PropertyInputFormBuilder<C>> config);

        /**
         * Configure the underlying {@link FormLayout} used by the form.
         *
         * @param initializer callback receiving the generated {@link FormLayout} (not null)
         * @return this
         */
        <C extends Component> PropertyBuilder initializer(Consumer<C> initializer);

        /**
         * Select the form layout mode.
         *
         * @param layoutMode the layout mode to use (not null)
         * @return this
         */
        PropertyBuilder layout(LayoutMode layoutMode);

        /**
         * Configure the form columns using responsive step shortcuts.
         *
         * @param config responsive step configurator (not null)
         * @return this
         */
        PropertyBuilder responsiveSteps(Consumer<FormResponsiveStepBuilder> config);

        /**
         * Stretch the final incomplete row to fill the available width.
         *
         * @param stretchLastRow whether to stretch the last row
         * @return this
         */
        PropertyBuilder stretchLastRow(boolean stretchLastRow);

        /**
         * Enable or disable automatic required indicators for the generated form.
         *
         * @param autoRequiredIndicators whether automatic required indicators are enabled
         * @return this
         */
        PropertyBuilder autoRequiredIndicators(boolean autoRequiredIndicators);

        /**
         * Add a post-processor that runs after each input is created.
         * <p>
         * The current {@link FormLayout} is provided automatically, so this is the
         * right place to adjust component-specific details such as colspan for
         * individual properties.
         * </p>
         *
         * @param postProcessor post-processor receiving the layout, property and its input (not null)
         * @return this
         */
        <C extends Component> PropertyBuilder withPostProcessor(TriConsumer<C, Property<?>, Input<?>> postProcessor);

        /**
         * Configure the <strong>mandatory</strong> Save button and its action.
         *
         * @param config button appearance configurator (not null)
         * @param onSave callback invoked with the validated {@link PropertyBox} (not null)
         * @return this
         */
        PropertyBuilder saveButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config,
                                   Consumer<PropertyBox> onSave);

        /**
         * Configure the optional Save &amp; New button and its action.
         *
         * @param config       button appearance configurator (not null)
         * @param onSaveAndNew callback invoked with the validated {@link PropertyBox} (not null)
         * @return this
         */
        PropertyBuilder saveAndNewButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config,
                                         Consumer<PropertyBox> onSaveAndNew);

        /**
         * Configure the <strong>mandatory</strong> Clear button.
         *
         * @param config button appearance configurator (not null)
         * @return this
         */
        PropertyBuilder clearButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config);

        /**
         * Configure the optional Cancel button and its action.
         *
         * @param config   button appearance configurator (not null)
         * @param onCancel runnable invoked when the button is clicked (not null)
         * @return this
         */
        PropertyBuilder cancelButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config,
                                     Runnable onCancel);

        /**
         * Suppress the button footer entirely.
         *
         * @return this
         * @see BeanBuilder#noFooter()
         */
        PropertyBuilder noFooter();

        /**
         * @see BeanBuilder#title(String)
         */
        PropertyBuilder title(String title);

        /**
         * @see BeanBuilder#bordered(boolean)
         */
        PropertyBuilder bordered(boolean bordered);

        /**
         * Automatically derive sentence-case labels from property names for inputs
         * that have no explicit label set.
         * <p>Default: {@code false} — labels are left exactly as provided.</p>
         *
         * @param autoLabels {@code true} to enable automatic label generation
         * @return this
         */
        PropertyBuilder autoLabels(boolean autoLabels);

        /**
         * @see BeanBuilder#readOnly()
         */
        PropertyBuilder readOnly();

        /**
         * Build the {@link EntityFormPanel}.
         *
         * @return a fully configured {@link EntityFormPanel}
         * @throws IllegalStateException if the mandatory Save or Clear button has not
         *                               been configured (and {@link #noFooter()} was not called)
         */
        EntityFormPanel<PropertyBox> build();
    }

    // -----------------------------------------------------------------------

    /**
     * Internal strategy for retrieving the validated form value.
     * ValidationException (RuntimeException in Holon) propagates to the click handler.
     */
    @FunctionalInterface
    private interface FormValueSupplier<T> {
        T get();
    }

    // -----------------------------------------------------------------------
    // Internal: button factory helper
    // -----------------------------------------------------------------------

    private static Button makeButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config) {
        Button btn = Components.button()
                .build();
        config.accept(ButtonConfigurator.configure(btn));
        return btn;
    }

    // -----------------------------------------------------------------------
    // Internal: AbstractFormPanelBuilder — shared by all 4 builder variants
    // -----------------------------------------------------------------------

    /**
     * Abstract base holding every builder field and fluent method that is identical across
     * all four {@code EntityFormPanel} builder variants (bean/PropertySet × FormLayout/Div):
     * footer buttons, title/bordered/autoLabels cosmetics, post-processors, responsive steps,
     * mandatory-button validation and the final {@link EntityFormPanel} assembly.
     * <p>
     * Concrete builders only add what is genuinely specific to them: the form-builder
     * configuration type ({@code BeanPropertyInputFormBuilder} vs {@code PropertyInputFormBuilder}),
     * the container type ({@code FormLayout} vs {@code Div}), and — in bean-mode — the
     * field-binding / required-field machinery (see {@link AbstractBeanFormPanelBuilder}).
     * </p>
     *
     * @param <T>    the panel's value type (bean type, or {@link PropertyBox} in PropertySet-mode)
     * @param <SELF> the concrete builder's own interface type, for fluent method chaining
     */
    private abstract static class AbstractFormPanelBuilder<T, SELF> {

        final List<TriConsumer<Component, Property<?>, Input<?>>> postProcessors = new ArrayList<>();
        Consumer<FormResponsiveStepBuilder> responsiveStepsConfig;
        boolean stretchLastRow;
        boolean autoRequiredIndicators;

        Consumer<ButtonConfigurator.BaseButtonConfigurator> saveBtnConfig;
        Consumer<T> saveAction;
        Consumer<ButtonConfigurator.BaseButtonConfigurator> saveAndNewBtnConfig;
        Consumer<T> saveAndNewAction;
        Consumer<ButtonConfigurator.BaseButtonConfigurator> clearBtnConfig;
        Consumer<ButtonConfigurator.BaseButtonConfigurator> cancelBtnConfig;
        Runnable cancelAction;

        boolean noFooter;
        boolean readOnly;
        String title;
        boolean bordered;
        boolean autoLabels;

        /**
         * @return {@code this}, typed as the concrete builder's own interface — the self-type hook
         * that lets the shared fluent methods below return the right type for each variant.
         */
        protected abstract SELF self();

        public SELF responsiveSteps(Consumer<FormResponsiveStepBuilder> config) {
            this.responsiveStepsConfig = config;
            return self();
        }

        public SELF stretchLastRow(boolean stretchLastRow) {
            this.stretchLastRow = stretchLastRow;
            return self();
        }

        public SELF autoRequiredIndicators(boolean autoRequiredIndicators) {
            this.autoRequiredIndicators = autoRequiredIndicators;
            return self();
        }

        public SELF saveButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config, Consumer<T> onSave) {
            this.saveBtnConfig = config;
            this.saveAction = onSave;
            return self();
        }

        public SELF saveAndNewButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config, Consumer<T> onSaveAndNew) {
            this.saveAndNewBtnConfig = config;
            this.saveAndNewAction = onSaveAndNew;
            return self();
        }

        public SELF clearButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config) {
            this.clearBtnConfig = config;
            return self();
        }

        public SELF cancelButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> config, Runnable onCancel) {
            this.cancelBtnConfig = config;
            this.cancelAction = onCancel;
            return self();
        }

        public SELF noFooter() {
            this.noFooter = true;
            return self();
        }

        public SELF title(String title) {
            this.title = title;
            return self();
        }

        public SELF bordered(boolean bordered) {
            this.bordered = bordered;
            return self();
        }

        public SELF autoLabels(boolean autoLabels) {
            this.autoLabels = autoLabels;
            return self();
        }

        public SELF readOnly() {
            this.readOnly = true;
            this.noFooter = true;
            return self();
        }

        /**
         * Validates that the mandatory Save / Clear buttons are configured, unless
         * {@link #noFooter()} was called. Call at the top of every {@code build()}.
         */
        final void validateFooterConfig() {
            if (!noFooter) {
                if (saveBtnConfig == null || saveAction == null) {
                    throw new IllegalStateException(
                            "EntityFormPanel: saveButton(config, action) is mandatory — call saveButton(...) or noFooter()");
                }
                if (clearBtnConfig == null) {
                    throw new IllegalStateException(
                            "EntityFormPanel: clearButton(config) is mandatory — call clearButton(...) or noFooter()");
                }
            }
        }

        /**
         * Assembles the final {@link EntityFormPanel}, wiring every field shared across builder
         * variants. Concrete builders call this once their form is built, supplying only what
         * genuinely differs: the composed form, its value supplier, the effective layout mode,
         * the resolved responsive steps, and — in bean-mode with width-tier sizing on — the bean
         * class to resolve column widths from.
         */
        final EntityFormPanel<T> assemblePanel(
                PropertyInputForm form,
                FormValueSupplier<T> valueSupplier,
                LayoutMode effectiveLayoutMode,
                List<FormLayout.ResponsiveStep> responsiveSteps,
                Class<?> widthTierBeanClass) {
            return new EntityFormPanel<>(
                    form,
                    valueSupplier,
                    noFooter ? null : makeButton(saveBtnConfig), noFooter ? null : saveAction,
                    saveAndNewBtnConfig != null ? makeButton(saveAndNewBtnConfig) : null, saveAndNewAction,
                    noFooter ? null : makeButton(clearBtnConfig),
                    cancelBtnConfig != null ? makeButton(cancelBtnConfig) : null, cancelAction,
                    effectiveLayoutMode,
                    stretchLastRow,
                    responsiveSteps,
                    postProcessors,
                    title,
                    bordered,
                    !noFooter,
                    widthTierBeanClass,
                    autoLabels
            );
        }
    }

    // -----------------------------------------------------------------------
    // Internal: AbstractBeanFormPanelBuilder — shared by BeanBuilder
    // -----------------------------------------------------------------------

    /**
     * Adds bean-mode-only state to {@link AbstractFormPanelBuilder}: the bean class, field
     * selection, field/path-property/required binding overrides, width-tier sizing and the
     * optional initial bean value — shared by {@link DefaultBeanBuilder}.
     */
    private abstract static class AbstractBeanFormPanelBuilder<T, SELF> extends AbstractFormPanelBuilder<T, SELF> {

        final Class<T> beanClass;
        String[] propertyNames;
        /**
         * Field name → Input overrides registered via {@code bind(String, Input)}.
         */
        final List<EntityFormBindingSupport.FieldBinding> fieldBindings = new ArrayList<>();
        /**
         * PathProperty → Input overrides registered via {@code bind(PathProperty, Input)}.
         */
        final List<EntityFormBindingSupport.PathPropertyBinding<?>> pathPropertyBindings = new ArrayList<>();
        /**
         * Field name → required message overrides registered via {@code required(String, String)}.
         */
        final List<EntityFormRequiredFieldSupport.RequiredBinding> requiredBindings = new ArrayList<>();
        /**
         * Default false — inputs fill their full cell width for a consistent grid layout.
         */
        boolean columnLengthAwareWidth = false;
        T initialBean;

        AbstractBeanFormPanelBuilder(Class<T> beanClass) {
            this.beanClass = beanClass;
        }

        public SELF properties(String... fieldNames) {
            this.propertyNames = fieldNames;
            return self();
        }

        public SELF properties(Property<?>... properties) {
            final String[] fieldNames = new String[properties.length];
            for (int i = 0; i < properties.length; i++) {
                fieldNames[i] = EntityFormBindingSupport.fieldNameOf(properties[i]);
            }
            return properties(fieldNames);
        }

        public SELF bind(String fieldName, Input<?> input) {
            this.fieldBindings.add(new EntityFormBindingSupport.FieldBinding(fieldName, input));
            return self();
        }

        public <V> SELF bind(PathProperty<V> property, Input<V> input) {
            this.pathPropertyBindings.add(new EntityFormBindingSupport.PathPropertyBinding<>(property, input));
            return self();
        }

        public SELF required(String fieldName, String message) {
            this.requiredBindings.add(new EntityFormRequiredFieldSupport.RequiredBinding(fieldName, message));
            return self();
        }

        public SELF required(Property<?> property, String message) {
            return required(EntityFormBindingSupport.fieldNameOf(property), message);
        }

        public SELF columnLengthAwareWidth(boolean enable) {
            this.columnLengthAwareWidth = enable;
            return self();
        }

        public SELF withBean(T bean) {
            this.initialBean = bean;
            return self();
        }

        /**
         * Applies the field/path-property/required bindings and, when enabled, the
         * annotation-derived required indicators, to the given bean form builder. Shared by
         * every bean-mode {@code build()} branch (FORM and GRID alike).
         */
        final <C extends Component> void applyBeanBindings(BeanPropertyInputFormBuilder<C, T> beanFormBuilder) {
            EntityFormBindingSupport.applyFieldBindings(beanFormBuilder, fieldBindings);
            EntityFormBindingSupport.applyPathPropertyBindings(beanFormBuilder, pathPropertyBindings);
            EntityFormRequiredFieldSupport.applyRequiredBindings(beanFormBuilder, requiredBindings);
            if (autoRequiredIndicators) {
                EntityFormRequiredFieldSupport.applyAutoRequiredFromAnnotations(beanFormBuilder, beanClass, requiredBindings);
            }
        }

        /**
         * Finishes a bean-mode panel: applies read-only mode and the initial bean value, both
         * optional and shared by every bean-mode builder variant.
         */
        final EntityFormPanel<T> finishBeanPanel(EntityFormPanel<T> panel) {
            if (readOnly) panel.setReadOnly(true);
            if (initialBean != null) panel.setBean(initialBean);
            return panel;
        }
    }

    // -----------------------------------------------------------------------
    // Internal: DefaultBeanBuilder
    // -----------------------------------------------------------------------

    private static final class DefaultBeanBuilder<T> extends AbstractBeanFormPanelBuilder<T, BeanBuilder<T>>
            implements BeanBuilder<T> {

        @SuppressWarnings("rawtypes")
        private Consumer<BeanPropertyInputFormBuilder<?, T>> formConfig;
        private Consumer<Component> initializer;
        private LayoutMode layoutMode = LayoutMode.FORM;

        DefaultBeanBuilder(Class<T> beanClass) {
            super(beanClass);
        }

        @Override
        protected BeanBuilder<T> self() {
            return this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <C extends Component> BeanBuilder<T> configure(Consumer<BeanPropertyInputFormBuilder<C, T>> config) {
            this.formConfig = (Consumer) config;
            return this;
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public <C extends Component> BeanBuilder<T> initializer(Consumer<C> initializer) {
            this.initializer = (Consumer) initializer;
            return this;
        }

        @Override
        public BeanBuilder<T> layout(LayoutMode layoutMode) {
            this.layoutMode = Objects.requireNonNull(layoutMode, "layoutMode must not be null");
            return this;
        }

        @Override
        public <C extends Component> BeanBuilder<T> withPostProcessor(TriConsumer<C, Property<?>, Input<?>> postProcessor) {
            this.postProcessors.add(adaptPostProcessor(postProcessor));
            return this;
        }

        @Override
        public EntityFormPanel<T> build() {
            validateFooterConfig();

            if (layoutMode == LayoutMode.GRID) {
                Div content = new Div();
                content.addClassNames(CssClasses.CLASS_ENTITY_FORM_PANEL_GRID, CssClasses.CLASS_GRID, CssClasses.CLASS_GRID_COLS_12, CssClasses.CLASS_GAP_M);

                BeanPropertyInputFormBuilder<Div, T> beanFormBuilder =
                        new com.holonplatform.vaadin.flow.internal.components.DefaultBeanPropertyInputForm.DefaultBuilder<>(content, beanClass)
                                .configure(fb -> fb
                                        .enterMovesFocusToNext(true)
                                        .validateOnEnterFocusMove(true)
                                        .validateOnValueChange(true));

                if (propertyNames != null) {
                    beanFormBuilder.properties(propertyNames);
                }

                final List<FormLayout.ResponsiveStep> responsiveSteps = EntityFormLayoutSupport.buildResponsiveSteps(responsiveStepsConfig);

                if (formConfig != null) {
                    formConfig.accept(beanFormBuilder);
                }

                applyBeanBindings(beanFormBuilder);

                if (initializer != null) {
                    initializer.accept(content);
                }

                BeanPropertyInputForm<T> beanForm = beanFormBuilder.build();

                return finishBeanPanel(assemblePanel(beanForm, beanForm::getBean, LayoutMode.GRID, responsiveSteps,
                        columnLengthAwareWidth ? beanClass : null));
            }

            // Build the BeanPropertyInputForm with default ENTER navigation enabled.
            BeanPropertyInputFormBuilder<FormLayout, T> beanFormBuilder =
                    BeanPropertyInputForm.formLayout(beanClass)
                            .configure(fb -> fb
                                    .enterMovesFocusToNext(true)     // Enter → next field
                                    .validateOnEnterFocusMove(true)  // stay on invalid field
                                    .validateOnValueChange(true));   // inline errors while typing

            if (propertyNames != null) {
                beanFormBuilder.properties(propertyNames);
            }

            // Developer config is applied after defaults so it can selectively override.
            if (formConfig != null) {
                formConfig.accept(beanFormBuilder);
            }

            applyBeanBindings(beanFormBuilder);

            Consumer<FormLayout> layoutInitializer = initializer != null ? layout -> initializer.accept(layout) : null;
            if (responsiveStepsConfig != null) {
                FormResponsiveStepBuilder responsiveStepsBuilder = FormResponsiveStepBuilder.create();
                responsiveStepsConfig.accept(responsiveStepsBuilder);
                Consumer<FormLayout> responsiveInitializer = layout -> layout.setResponsiveSteps(responsiveStepsBuilder.build());
                layoutInitializer = (layoutInitializer == null) ? responsiveInitializer : layoutInitializer.andThen(responsiveInitializer);
            }

            Consumer<FormLayout> finalLayoutInitializer = layoutInitializer;
            if (finalLayoutInitializer != null) {
                beanFormBuilder.configure(fb -> fb.initializer(finalLayoutInitializer));
            }

            BeanPropertyInputForm<T> beanForm = beanFormBuilder.build();

            return finishBeanPanel(assemblePanel(beanForm, beanForm::getBean, LayoutMode.FORM, List.of(), null));
        }
    }

    // -----------------------------------------------------------------------
    // Internal: AbstractPropertyFormPanelBuilder — shared by PropertyBuilder
    // -----------------------------------------------------------------------

    /**
     * Adds PropertySet-mode-only state to {@link AbstractFormPanelBuilder}: the backing
     * {@link PropertySet} and the auto-required-indicators pass-through — shared by
     * {@link DefaultPropertyBuilder}. PropertySet-mode has no bean class to derive
     * bindings/required-annotations from, so it is otherwise a thin layer over
     * {@link AbstractFormPanelBuilder}.
     */
    private abstract static class AbstractPropertyFormPanelBuilder<SELF> extends AbstractFormPanelBuilder<PropertyBox, SELF> {

        final PropertySet<?> propertySet;

        AbstractPropertyFormPanelBuilder(PropertySet<?> propertySet) {
            this.propertySet = propertySet;
        }

        /**
         * Finishes a PropertySet-mode panel: propagates the auto-required-indicators flag to
         * the built panel and applies read-only mode.
         */
        final EntityFormPanel<PropertyBox> finishPropertyPanel(EntityFormPanel<PropertyBox> panel) {
            panel.setAutoRequiredIndicators(autoRequiredIndicators);
            if (readOnly) panel.setReadOnly(true);
            return panel;
        }
    }

    // -----------------------------------------------------------------------
    // Internal: DefaultPropertyBuilder
    // -----------------------------------------------------------------------

    private static final class DefaultPropertyBuilder extends AbstractPropertyFormPanelBuilder<PropertyBuilder>
            implements PropertyBuilder {

        @SuppressWarnings("rawtypes")
        private Consumer formConfig;
        private Consumer<Component> initializer;
        private LayoutMode layoutMode = LayoutMode.FORM;

        DefaultPropertyBuilder(PropertySet<?> propertySet) {
            super(propertySet);
        }

        @Override
        protected PropertyBuilder self() {
            return this;
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public <C extends Component> PropertyBuilder configure(Consumer<PropertyInputFormBuilder<C>> config) {
            this.formConfig = (Consumer) config;
            return this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <C extends Component> PropertyBuilder initializer(Consumer<C> initializer) {
            this.initializer = (Consumer<Component>) initializer;
            return this;
        }

        @Override
        public PropertyBuilder layout(LayoutMode layoutMode) {
            this.layoutMode = Objects.requireNonNull(layoutMode, "layoutMode must not be null");
            return this;
        }

        @Override
        public <C extends Component> PropertyBuilder withPostProcessor(TriConsumer<C, Property<?>, Input<?>> postProcessor) {
            this.postProcessors.add(adaptPostProcessor(postProcessor));
            return this;
        }

        @Override
        public EntityFormPanel<PropertyBox> build() {
            validateFooterConfig();

            if (layoutMode == LayoutMode.GRID) {
                Div content = new Div();
                content.addClassNames(CssClasses.CLASS_ENTITY_FORM_PANEL_GRID, CssClasses.CLASS_GRID, CssClasses.CLASS_GRID_COLS_12, CssClasses.CLASS_GAP_M);

                PropertyInputFormBuilder<Div> formBuilder =
                        PropertyInputForm.builder(content, propertySet.stream().toArray(Property[]::new))
                                .composer(com.holonplatform.vaadin.flow.components.Composable.componentContainerComposer())
                                .enterMovesFocusToNext(true)
                                .validateOnEnterFocusMove(true)
                                .validateOnValueChange(true);

                if (formConfig != null) {
                    formConfig.accept(formBuilder);
                }

                if (initializer != null) {
                    initializer.accept(content);
                }

                final List<FormLayout.ResponsiveStep> responsiveSteps = EntityFormLayoutSupport.buildResponsiveSteps(responsiveStepsConfig);

                PropertyInputForm propertyForm = formBuilder.build();

                return finishPropertyPanel(assemblePanel(propertyForm, propertyForm::getValue, LayoutMode.GRID, responsiveSteps, null));
            }
            PropertyInputFormBuilder<FormLayout> formBuilder =
                    PropertyInputForm.formLayout(propertySet)
                            .enterMovesFocusToNext(true)     // Enter → next field
                            .validateOnEnterFocusMove(true)  // stay on invalid field
                            .validateOnValueChange(true);    // inline errors while typing

            if (formConfig != null) {
                formConfig.accept(formBuilder);
            }

            Consumer<FormLayout> layoutInitializer = initializer != null ? layout -> initializer.accept(layout) : null;
            if (responsiveStepsConfig != null) {
                FormResponsiveStepBuilder responsiveStepsBuilder = FormResponsiveStepBuilder.create();
                responsiveStepsConfig.accept(responsiveStepsBuilder);
                Consumer<FormLayout> responsiveInitializer = layout -> layout.setResponsiveSteps(responsiveStepsBuilder.build());
                layoutInitializer = (layoutInitializer == null) ? responsiveInitializer : layoutInitializer.andThen(responsiveInitializer);
            }

            Consumer<FormLayout> finalLayoutInitializer = layoutInitializer;
            if (finalLayoutInitializer != null) {
                formBuilder.initializer(finalLayoutInitializer);
            }

            PropertyInputForm propertyForm = formBuilder.build();

            return finishPropertyPanel(assemblePanel(propertyForm, propertyForm::getValue, LayoutMode.FORM, List.of(), null));
        }
    }

}
