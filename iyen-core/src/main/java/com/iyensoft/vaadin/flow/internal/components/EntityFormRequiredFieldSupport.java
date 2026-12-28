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

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.core.property.Property;
import com.holonplatform.vaadin.flow.components.builders.BeanPropertyInputFormBuilder;
import com.vaadin.flow.component.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Internal support for {@code EntityFormPanel}'s required-field handling: explicit
 * {@code required(fieldName, message)} bindings with a literal message, and automatic
 * required-indicator derivation from Bean Validation annotations
 * ({@code @NotBlank} / {@code @NotNull} / {@code @NotEmpty}).
 *
 * <p>Extracted out of {@code EntityFormPanel} because annotation scanning is a pure,
 * cacheable function of the bean {@link Class} with no dependency on any builder's mutable
 * state, and is therefore independently testable.</p>
 */
public final class EntityFormRequiredFieldSupport {

    private EntityFormRequiredFieldSupport() {
    }

    /**
     * Internal holder for a {@code required(fieldName, message)} call.
     */
    public record RequiredBinding(String fieldName, String message) {
    }

    /**
     * Applies stored {@link RequiredBinding}s to the given form builder.
     * Each binding marks the field as required with the supplied literal message,
     * bypassing the generic {@code holon.common.validation.message.required} key.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T, C extends Component> void applyRequiredBindings(
            BeanPropertyInputFormBuilder<C, T> beanFormBuilder,
            List<RequiredBinding> requiredBindings) {
        if (requiredBindings == null || requiredBindings.isEmpty()) return;
        for (RequiredBinding binding : requiredBindings) {
            beanFormBuilder.property(binding.fieldName()).ifPresent(p ->
                                                                            beanFormBuilder.configure(f -> f.required((Property) p, binding.message())));
        }
    }

    /**
     * Cache of the required-field metadata derived by reflection from a bean class.
     *
     * <p>Deriving it is expensive — a full {@code getDeclaredFields()} walk of the class
     * hierarchy plus {@code getAnnotations()} and a reflective {@code message()} invocation per
     * annotated field — and the result is a pure function of the bean {@link Class}. It was
     * previously recomputed on <em>every</em> form build, i.e. once per user opening the form.
     * Caching it turns a per-user reflection cost into a one-off per bean type.</p>
     *
     * <p>Growth is bounded by the number of bean classes the application declares, not by the
     * number of users or sessions, and the keys are {@link Class} objects held alive by their own
     * class loader anyway — so this is a bounded cache, not a leak.</p>
     */
    private static final java.util.Map<Class<?>, List<RequiredFieldMeta>> REQUIRED_META_CACHE =
            new ConcurrentHashMap<>();

    /**
     * Required-field metadata derived from a bean-validation annotation.
     *
     * @param fieldName     the declaring field name
     * @param customMessage the explicit annotation message, or {@code null} to use Holon's default
     */
    public record RequiredFieldMeta(String fieldName, String customMessage) {
    }

    /**
     * Scans {@code beanClass} for {@code @NotBlank} / {@code @NotNull} / {@code @NotEmpty}
     * annotations and wires each field through the builder-level {@code required()} API so that:
     * <ul>
     *   <li>Custom messages (e.g. {@code @NotBlank(message = "Email is required")}) are forwarded
     *       verbatim — no {@code holon.common.validation.message.required} key lookup occurs.</li>
     *   <li>Fields using the default Jakarta message key fall back to Holon's default required message.</li>
     *   <li>Fields already covered by an explicit {@code .required(fieldName, message)} call are skipped.</li>
     * </ul>
     * Called instead of {@code panel.setAutoRequiredIndicators(true)} for bean-mode builders.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T, C extends Component> void applyAutoRequiredFromAnnotations(
            BeanPropertyInputFormBuilder<C, T> beanFormBuilder,
            Class<T> beanClass,
            List<RequiredBinding> explicitRequiredBindings) {

        final Set<String> explicitFields =
                explicitRequiredBindings == null || explicitRequiredBindings.isEmpty()
                ? Set.of()
                : explicitRequiredBindings.stream()
                        .map(RequiredBinding::fieldName)
                        .collect(Collectors.toSet());

        for (RequiredFieldMeta meta : requiredFieldMeta(beanClass)) {
            if (explicitFields.contains(meta.fieldName())) {
                continue; // explicit required() call already handles this field
            }
            final String customMessage = meta.customMessage();
            beanFormBuilder.property(meta.fieldName()).ifPresent(p -> {
                if (customMessage != null) {
                    beanFormBuilder.configure(f -> f.required((Property) p, localizable(customMessage)));
                } else {
                    beanFormBuilder.configure(f -> f.required((Property) p));
                }
            });
        }
    }

    /**
     * The message of a constraint as the form shows it. A message written as {@code {some.key}} is a message code, as
     * Holon core reads it for its own constraints: it is looked up in the language of the session, and shows the key
     * itself when the key is missing. Any other text is shown as it is.
     */
    private static Localizable localizable(String constraintMessage) {
        if (constraintMessage.length() > 2 && constraintMessage.startsWith("{") && constraintMessage.endsWith("}")) {
            String code = constraintMessage.substring(1, constraintMessage.length() - 1);
            return Localizable.of(code, code);
        }
        return Localizable.of(constraintMessage);
    }

    /**
     * Returns the cached required-field metadata for {@code beanClass}, computing it on first use.
     *
     * @param beanClass the bean type to introspect
     * @return the required-field metadata, in declaration order; never {@code null}
     */
    public static List<RequiredFieldMeta> requiredFieldMeta(Class<?> beanClass) {
        return REQUIRED_META_CACHE.computeIfAbsent(beanClass, EntityFormRequiredFieldSupport::computeRequiredFieldMeta);
    }

    private static List<RequiredFieldMeta> computeRequiredFieldMeta(Class<?> beanClass) {
        final List<RequiredFieldMeta> meta = new ArrayList<>();
        Class<?> cls = beanClass;
        while (cls != null && cls != Object.class) {
            for (java.lang.reflect.Field field : cls.getDeclaredFields()) {
                Optional<java.lang.annotation.Annotation> requiredAnnotation = Arrays
                        .stream(field.getAnnotations())
                        .filter(ann -> {
                            final String annSimpleName = ann.annotationType().getSimpleName();
                            return annSimpleName.equals("NotBlank") || annSimpleName.equals("NotNull")
                                   || annSimpleName.equals("NotEmpty");
                        })
                        .findFirst();
                if (requiredAnnotation.isPresent()) {
                    java.lang.annotation.Annotation ann = requiredAnnotation.get();
                    String rawMessage = null;
                    try {
                        rawMessage = (String) ann.annotationType().getMethod("message").invoke(ann);
                    } catch (Exception ignored) {
                    }

                    final boolean isDefaultKey = rawMessage == null
                                                 || rawMessage.startsWith("{jakarta.")
                                                 || rawMessage.startsWith("{javax.");

                    meta.add(new RequiredFieldMeta(field.getName(), isDefaultKey ? null : rawMessage));
                }
            }
            cls = cls.getSuperclass();
        }
        return List.copyOf(meta);
    }
}

