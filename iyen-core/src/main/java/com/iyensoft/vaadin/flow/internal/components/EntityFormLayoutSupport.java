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
package com.iyensoft.vaadin.flow.internal.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.Property;
import com.holonplatform.vaadin.flow.components.PropertyInputForm;
import com.holonplatform.vaadin.flow.components.builders.FormResponsiveStepBuilder;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;

import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import static com.holonplatform.core.internal.utils.FormatUtils.toSentenceCase;

/**
 * Internal support for {@code EntityFormPanel}'s layout concerns: the annotation-driven
 * input-width tier system ({@code @Column(length)} / {@code @Size(max)} / {@code @Min}/{@code @Max}),
 * the CSS-grid ({@link Div}) layout engine, {@code FormLayout} last-row stretching, and
 * automatic sentence-case label derivation.
 *
 * <p>Extracted out of {@code EntityFormPanel} because it is a self-contained, stateless unit
 * (pure functions of the form / bean class) with no dependency on any builder's mutable state —
 * and is therefore independently testable.</p>
 */
public final class EntityFormLayoutSupport {

    private EntityFormLayoutSupport() {
    }

    // -----------------------------------------------------------------------
    // Input width-tier system — driven by @Column(length) / @Size(max)
    // -----------------------------------------------------------------------

    /**
     * Resolved input-width tier driven by {@code @Column(length)} or {@code @Size(max)}.
     * Applied in bean-mode only when {@code columnLengthAwareWidth(true)} is set.
     *
     * <p>Instead of constraining the input with {@code max-width} (which leaves blank space
     * inside the grid cell), the tier controls the <strong>column span</strong> allocated to
     * the field so the input always fills 100% of its (tier-sized) cell.</p>
     *
     * <ul>
     *   <li>{@code XS} / {@code SM} — smallest useful unit: 1 column</li>
     *   <li>{@code MD}              — medium: 2 columns (or full row when max ≤ 2)</li>
     *   <li>{@code UNCONSTRAINED}   — full row: all available columns</li>
     * </ul>
     */
    public enum FieldWidthTier {
        UNCONSTRAINED,
        XS,
        SM,
        MD;

        public static FieldWidthTier of(int columnLength) {
            if (columnLength <= 0 || columnLength > 100) return UNCONSTRAINED;
            if (columnLength <= 10) return XS;
            if (columnLength <= 30) return SM;
            return MD;
        }

        /**
         * Returns the number of form-layout columns this tier should occupy,
         * capped by the supplied {@code maxColumns}.
         *
         * <pre>
         * maxColumns=3 : XS→1  SM→1  MD→2  UNCONSTRAINED→3
         * maxColumns=2 : XS→1  SM→1  MD→2  UNCONSTRAINED→2
         * maxColumns=1 : everything→1
         * </pre>
         */
        public int formColspan(int maxColumns) {
            return switch (this) {
                case XS, SM -> 1;
                case MD -> Math.clamp((int) Math.ceil(maxColumns * 2.0 / 3), 1, maxColumns);
                case UNCONSTRAINED -> maxColumns;
            };
        }

        /**
         * Returns the 12-column CSS-grid span for this tier at a given column count.
         *
         * <pre>
         * maxColumns=3 : XS→4  SM→4  MD→8  UNCONSTRAINED→12
         * maxColumns=2 : XS→6  SM→6  MD→12 UNCONSTRAINED→12
         * maxColumns=1 : everything→12
         * </pre>
         */
        public int gridSpan(int maxColumns) {
            int tileColumns = switch (this) {
                case XS, SM -> 1;
                case MD -> Math.clamp(maxColumns, 1, (int) Math.ceil(maxColumns * 2.0 / 3));
                case UNCONSTRAINED -> maxColumns;
            };
            return Math.max(1, Math.round(12.0f * tileColumns / maxColumns));
        }
    }

    /**
     * Resolves the effective column length for a bean field via annotation reflection.
     *
     * <p><strong>Resolution order (first match wins at each tier):</strong></p>
     * <ol>
     *   <li>{@code @Column(length=N)} where N &gt; 0 and N ≠ 255 — authoritative schema width;
     *       255 is the JPA spec default and is skipped to avoid false positives.</li>
     *   <li>{@code @Size(max=N)} where N ≠ {@link Integer#MAX_VALUE} — Bean Validation string length.</li>
     *   <li>{@code @Max(value=N)} / {@code @Min(value=N)} — numeric bounds; the digit count of the
     *       boundary value is used as the effective length (e.g. {@code @Max(9999)} → 4 chars → XS).
     *       Negative {@code @Min} values add one extra char for the minus sign.</li>
     * </ol>
     *
     * <p>Uses annotation reflection (no compile-time dependency on JPA or Bean Validation APIs).
     * Walks the class hierarchy for inherited fields. Returns {@code 0} if undeterminable.</p>
     *
     * @param beanClass the entity / bean class to inspect
     * @param fieldName the simple field name (e.g. {@code "firstName"})
     * @return resolved length, or {@code 0} if not determinable
     */
    public static int resolveColumnLength(Class<?> beanClass, String fieldName) {
        Class<?> cls = beanClass;
        while (cls != null && cls != Object.class) {
            try {
                java.lang.reflect.Field f = cls.getDeclaredField(fieldName);
                int sizeMax = 0;  // from @Size(max)
                int numDigits = 0;  // from @Max / @Min digit count

                for (java.lang.annotation.Annotation ann : f.getAnnotations()) {
                    String name = ann.annotationType().getSimpleName();
                    try {
                        switch (name) {
                            case "Column" -> {
                                int len = (int) ann.annotationType().getMethod("length").invoke(ann);
                                if (len > 0 && len != 255) return len; // authoritative; skip JPA default
                            }
                            case "Size" -> {
                                int max = (int) ann.annotationType().getMethod("max").invoke(ann);
                                if (max != Integer.MAX_VALUE) sizeMax = max;
                            }
                            case "Max" -> {
                                long val = (long) ann.annotationType().getMethod("value").invoke(ann);
                                if (val < Long.MAX_VALUE) {
                                    numDigits = Math.max(numDigits, Long.toString(val).length());
                                }
                            }
                            case "Min" -> {
                                long val = (long) ann.annotationType().getMethod("value").invoke(ann);
                                int digits = Long.toString(Math.abs(val)).length() + (val < 0 ? 1 : 0);
                                numDigits = Math.max(numDigits, digits);
                            }
                            default -> { /* other annotations ignored */ }
                        }
                    } catch (Exception ignored) {
                    }
                }

                if (sizeMax > 0) return sizeMax;       // @Size beats @Min/@Max
                if (numDigits > 0) return numDigits;   // @Min/@Max fallback
                break; // field found — stop climbing
            } catch (NoSuchFieldException e) {
                cls = cls.getSuperclass();
            } catch (Exception e) {
                break;
            }
        }
        return 0;
    }

    /**
     * Builds a component → {@link FieldWidthTier} map from the form's current bindings.
     *
     * @param form      the form to inspect
     * @param beanClass the bean class for annotation resolution, or {@code null} in
     *                  PropertySet-mode (in which case an empty map is returned)
     */
    public static Map<Component, FieldWidthTier> buildTierMap(PropertyInputForm form, Class<?> beanClass) {
        Map<Component, FieldWidthTier> map = new IdentityHashMap<>();
        if (beanClass == null) {
            return map;
        }
        form.getBindings().forEach(binding -> {
            Property<?> prop = binding.getProperty();
            if (prop instanceof PathProperty<?> pp) {
                int colLen = resolveColumnLength(beanClass, pp.relativeName());
                map.put(binding.getElement().getComponent(), FieldWidthTier.of(colLen));
            }
        });
        return map;
    }

    // -----------------------------------------------------------------------
    // Labels
    // -----------------------------------------------------------------------

    /**
     * Derives a sentence-case label from the property name for every binding whose
     * input has no explicit label set.
     */
    public static void applyDefaultLabels(PropertyInputForm form) {
        form.getBindings().forEach(binding -> {
            Property<?> property = binding.getProperty();
            binding.getElement().hasLabel().ifPresent(hasLabel -> {
                String current = hasLabel.getLabel();
                String rawName = property.getName();
                if (current == null || current.isBlank() || current.equals(rawName)) {
                    hasLabel.setLabel(toSentenceCase(rawName));
                }
            });
        });
    }

    // -----------------------------------------------------------------------
    // FormLayout last-row stretching
    // -----------------------------------------------------------------------

    /**
     * Stretches the final, incomplete row of a {@link FormLayout} to fill the available width.
     */
    public static void applyStretchLastRow(FormLayout layout, PropertyInputForm form) {
        final var inputs = form.getBindings()
                .map(binding -> binding.getElement())
                .toList();
        final var children = layout.getChildren().toList();

        if (inputs.isEmpty() || children.size() < inputs.size()) {
            return;
        }

        final int columns = layout.getResponsiveSteps().stream()
                .mapToInt(step -> step.toJson().path("columns").asInt(1))
                .max()
                .orElse(1);

        if (columns <= 1) {
            return;
        }

        final int remainder = inputs.size() % columns;
        if (remainder == 0) {
            return;
        }

        final int startIndex = inputs.size() - remainder;
        final int baseSpan = columns / remainder;
        final int extraColumns = columns % remainder;

        for (int i = 0; i < remainder; i++) {
            final int span = baseSpan + (i < extraColumns ? 1 : 0);
            layout.setColspan(children.get(startIndex + i), span);
        }
    }

    // -----------------------------------------------------------------------
    // CSS-grid (Div) layout engine
    // -----------------------------------------------------------------------

    /**
     * Applies the CSS-grid layout classes (12-column grid, responsive {@code col-span-N}
     * modifiers) to a {@link Div}-based form container.
     */
    public static void applyGridDivLayout(Div layout,
                                           PropertyInputForm form,
                                           List<FormLayout.ResponsiveStep> responsiveSteps,
                                           boolean stretchLastRow,
                                           Map<Component, FieldWidthTier> tierMap) {

        layout.addClassName(CssClasses.CLASS_ENTITY_FORM_PANEL_GRID);
        layout.addClassNames(CssClasses.CLASS_GRID, CssClasses.CLASS_GRID_COLS_12, CssClasses.CLASS_GAP_M);

        final List<Component> children = form.getBindings()
                .map(binding -> binding.getElement().getComponent())
                .toList();

        if (children.isEmpty()) {
            return;
        }

        final boolean hasTiers = tierMap != null && !tierMap.isEmpty();
        final List<GridStep> steps = normalizeGridSteps(responsiveSteps);

        for (GridStep step : steps) {
            final String prefix = step.prefix();
            final int columns = Math.max(1, step.columns());
            final int baseSpan = spanFor(columns);

            for (int index = 0; index < children.size(); index++) {
                Component child = children.get(index);

                if (hasTiers) {
                    // Tier-based span: short fields get fewer columns, long fields get more.
                    // All inputs still fill 100% of their cell.
                    FieldWidthTier tier = tierMap.getOrDefault(child, FieldWidthTier.UNCONSTRAINED);
                    addGridSpanClass(child, prefix, tier.gridSpan(columns));
                } else {
                    // Equal spans (default): every field occupies the same number of columns.
                    final int rowStart = index / columns * columns;
                    final int rowSize = Math.min(columns, children.size() - rowStart);
                    final int span = stretchLastRow && rowSize < columns ? spanFor(rowSize) : baseSpan;
                    addGridSpanClass(child, prefix, span);
                }
            }
        }
    }

    private static List<GridStep> normalizeGridSteps(List<FormLayout.ResponsiveStep> responsiveSteps) {
        if (responsiveSteps == null || responsiveSteps.isEmpty()) {
            return List.of(new GridStep(null, 1));
        }

        return responsiveSteps.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(UIUtils::parseMinWidth))
                .map(step -> new GridStep(prefixForResponsiveStep(step), responsiveStepColumns(step)))
                .toList();
    }

    private static int responsiveStepColumns(FormLayout.ResponsiveStep step) {
        final var json = step.toJson();
        return json != null && json.has("columns") ? Math.max(1, json.get("columns").asInt(1)) : 1;
    }

    private static String prefixForResponsiveStep(FormLayout.ResponsiveStep step) {
        final int minWidth = UIUtils.parseMinWidth(step);
        return switch (minWidth) {
            case 0 -> null;
            case 576 -> ViewMode.MOBILE.getPrefix();
            case 768 -> ViewMode.TABLET.getPrefix();
            case 992 -> ViewMode.DESKTOP.getPrefix();
            case 1200 -> ViewMode.LARGE_DESKTOP.getPrefix();
            case 1400 -> ViewMode.ULTRA_WIDE.getPrefix();
            default -> minWidth < 768 ? ViewMode.MOBILE.getPrefix()
                                      : minWidth < 992 ? ViewMode.TABLET.getPrefix()
                                                       : minWidth < 1200 ? ViewMode.DESKTOP.getPrefix()
                                                                         : minWidth < 1400 ? ViewMode.LARGE_DESKTOP.getPrefix()
                                                                                           : ViewMode.ULTRA_WIDE.getPrefix();
        };
    }

    private static int spanFor(int columns) {
        if (columns <= 1) {
            return 12;
        }
        return Math.max(1, 12 / columns);
    }

    private static void addGridSpanClass(Component component, String prefix, int span) {
        final String className = CssClasses.CLASS_COL_SPAN + span;
        if (prefix == null || prefix.isBlank()) {
            component.addClassName(className);
        } else {
            component.addClassName(prefix + ":" + className);
        }
    }

    private record GridStep(String prefix, int columns) {
    }

    // -----------------------------------------------------------------------
    // Responsive steps
    // -----------------------------------------------------------------------

    /**
     * Builds the list of {@link FormLayout.ResponsiveStep}s from a
     * {@link FormResponsiveStepBuilder} configurer, or an empty list when {@code config} is
     * {@code null}.
     */
    public static List<FormLayout.ResponsiveStep> buildResponsiveSteps(Consumer<FormResponsiveStepBuilder> config) {
        if (config == null) {
            return List.of();
        }
        FormResponsiveStepBuilder responsiveStepsBuilder = FormResponsiveStepBuilder.create();
        config.accept(responsiveStepsBuilder);
        return responsiveStepsBuilder.build();
    }
}

