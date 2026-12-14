/*
 * Copyright 2016-2018 Axioma srl.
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
package com.holonplatform.vaadin.flow.navigator.internal;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.holonplatform.core.internal.Logger;
import com.holonplatform.core.internal.utils.ClassUtils;
import com.holonplatform.vaadin.flow.internal.VaadinLogger;
import com.holonplatform.vaadin.flow.navigator.exceptions.InvalidNavigationParameterException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.apache.commons.lang3.reflect.FieldUtils;

/**
 * Bean Validation (<code>jakarta.validation</code>) support for the navigation parameters.
 * <p>
 * The validation is enabled only when the Bean Validation API is available in classpath: in this case, the
 * navigation parameter fields annotated with a Bean Validation constraint are validated after the parameter values
 * injection, throwing an {@link InvalidNavigationParameterException} if a constraint is violated. A Bean Validation
 * provider (for example Hibernate Validator) is required at runtime.
 * </p>
 *
 * @since 12.0.1
 */
public final class NavigationParameterValidation {

	private static final Logger LOGGER = VaadinLogger.create();

	private static final String CONSTRAINT_ANNOTATION = "jakarta.validation.Constraint";
	private static final String VALID_ANNOTATION = "jakarta.validation.Valid";

	private static final boolean AVAILABLE = ClassUtils.isPresent("jakarta.validation.Validation",
			NavigationParameterValidation.class.getClassLoader());

	private NavigationParameterValidation() {
	}

	/**
	 * Gets whether the Bean Validation API is available.
	 * @return <code>true</code> if available
	 */
	public static boolean isAvailable() {
		return AVAILABLE;
	}

	/**
	 * Checks whether given field declares at least one Bean Validation constraint, either on the field or on its type
	 * arguments.
	 * @param field The field to check
	 * @return <code>true</code> if the field is constrained and the Bean Validation API is available
	 */
	public static boolean isConstrained(Field field) {
		if (!AVAILABLE || field == null) {
			return false;
		}
		if (hasConstraint(field.getAnnotations())) {
			return true;
		}
		return hasConstraint(field.getAnnotatedType());
	}

	/**
	 * Validate the given navigation target parameter fields.
	 * @param navigationTarget The navigation target instance
	 * @param fields The constrained parameter fields
	 * @throws InvalidNavigationParameterException If a constraint is violated
	 */
	public static void validate(Object navigationTarget, List<Field> fields)
			throws InvalidNavigationParameterException {
		if (AVAILABLE && navigationTarget != null && fields != null && !fields.isEmpty()) {
			BeanValidation.validate(navigationTarget, fields);
		}
	}

	private static boolean hasConstraint(AnnotatedType annotatedType) {
		if (annotatedType == null) {
			return false;
		}
		if (hasConstraint(annotatedType.getAnnotations())) {
			return true;
		}
		if (annotatedType instanceof AnnotatedParameterizedType pt) {
			for (AnnotatedType argument : pt.getAnnotatedActualTypeArguments()) {
				if (hasConstraint(argument)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean hasConstraint(Annotation[] annotations) {
		for (Annotation annotation : annotations) {
			final Class<? extends Annotation> type = annotation.annotationType();
			if (VALID_ANNOTATION.equals(type.getName())) {
				return true;
			}
			for (Annotation meta : type.getAnnotations()) {
				if (CONSTRAINT_ANNOTATION.equals(meta.annotationType().getName())) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Isolates the Bean Validation API references, loaded only when the API is available.
	 */
	private static final class BeanValidation {

		private static final Validator VALIDATOR = createValidator();

		private static Validator createValidator() {
			try {
				return Validation.buildDefaultValidatorFactory().getValidator();
			} catch (RuntimeException e) {
				LOGGER.warn("Bean Validation provider not available: navigation parameters validation is disabled", e);
				return null;
			}
		}

		private static Object readField(Object target, Field field) {
			try {
				return FieldUtils.readField(field, target, true);
			} catch (IllegalAccessException e) {
				throw new InvalidNavigationParameterException("Failed to read field [" + field.getName() + "]", e);
			}
		}

		static void validate(Object navigationTarget, List<Field> fields) {
			if (VALIDATOR == null) {
				return;
			}
			final List<String> messages = new ArrayList<>();
			for (Field field : fields) {
				final Set<ConstraintViolation<Object>> violations = VALIDATOR.validateProperty(navigationTarget,
						field.getName());
				violations.forEach(v -> messages.add(v.getPropertyPath() + ": " + v.getMessage()));
				// cascade validation is not performed by validateProperty
				if (field.isAnnotationPresent(Valid.class)) {
					final Object value = readField(navigationTarget, field);
					if (value != null) {
						VALIDATOR.validate(value).forEach(
								v -> messages.add(field.getName() + "." + v.getPropertyPath() + ": " + v.getMessage()));
					}
				}
			}
			if (!messages.isEmpty()) {
				throw new InvalidNavigationParameterException("Invalid navigation parameters for navigation target ["
						+ navigationTarget.getClass().getName() + "]: "
						+ messages.stream().sorted().collect(Collectors.joining(", ")));
			}
		}

	}

}
