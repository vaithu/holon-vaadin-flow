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
package com.holonplatform.vaadin.flow.navigator.internal.config;

import com.holonplatform.auth.annotations.Authenticate;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.navigator.annotations.OnLeave;
import com.holonplatform.vaadin.flow.navigator.annotations.OnShow;
import com.vaadin.flow.server.VaadinContext;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Navigation target class (view) configuration.
 *
 * @since 5.2.0
 */
public interface NavigationTargetConfiguration extends Serializable {

	/**
	 * Get the navigation target class.
	 * @return the navigation target class
	 */
	Class<?> getNavigationTarget();

	/**
	 * Get the navigation target route path, if available.
	 * @return Optional navigation target route path
	 */
	Optional<String> getRoutePath();

	/**
	 * Get the navigation target caption, if available.
	 * @return Optional navigation target caption
	 */
	Optional<Localizable> getCaption();

	/**
	 * Get the navigation target class query parameters definitions, if any.
	 * @return the navigation target class query parameters definitions, or an empty map if none
	 */
	Map<String, QueryParameterDefinition> getQueryParameters();

	/**
	 * Get the navigation target class route template parameters definitions, if any.
	 * @return the navigation target class route template parameters definitions, or an empty map if none
	 */
	default Map<String, RouteParameterDefinition> getRouteParameters() {
		return Collections.emptyMap();
	}

	/**
	 * Get the navigation target class {@link Record} type query parameters definitions, if any.
	 * @return the record query parameters definitions, or an empty list if none
	 * @since 12.0.1
	 */
	default List<RecordQueryParameterDefinition> getRecordQueryParameters() {
		return Collections.emptyList();
	}

	/**
	 * Get the navigation target class {@link OnShow} annotated methods, if any.
	 * @return the navigation target class {@link OnShow} annotated methods, or an empty list if none
	 */
	List<Method> getOnShowMethods();

	/**
	 * Get the navigation target class {@link OnLeave} annotated methods, if any.
	 * @return the navigation target class {@link OnLeave} annotated methods, or an empty list if none
	 * @since 12.0.1
	 */
	default List<Method> getOnLeaveMethods() {
		return Collections.emptyList();
	}

	/**
	 * Get the unsaved changes leave guard confirmation message, if the leave guard is enabled for the navigation
	 * target.
	 * @return Optional confirmation message, empty if the leave guard is not enabled
	 * @since 12.0.1
	 */
	default Optional<Localizable> getConfirmLeaveMessage() {
		return Optional.empty();
	}

	/**
	 * Get the navigation target fields to inspect to detect unsaved changes.
	 * @return The unsaved changes fields, empty if none
	 * @since 12.0.1
	 */
	default List<Field> getConfirmLeaveFields() {
		return Collections.emptyList();
	}

	/**
	 * Get the navigation parameter fields declaring Bean Validation constraints, to be validated after the parameter
	 * values injection.
	 * @return The validated parameter fields, empty if none
	 * @since 12.0.1
	 */
	default List<Field> getValidatedParameterFields() {
		return Collections.emptyList();
	}

	/**
	 * Check whether authentication is required to access this navigation target.
	 * @return whether authentication is required to access this navigation targe
	 */
	boolean isAuthenticationRequired();

	/**
	 * Get the navigation target class {@link Authenticate} annotation, if available.
	 * @return Optional navigation target class {@link Authenticate} annotation
	 */
	Optional<Authenticate> getAuthentication();

	/**
	 * Get the authorization roles required to access this navigation target, if any.
	 * @return the authorization roles, an empty set if none
	 */
	Set<String> getAuthorization();

	/**
	 * Get whether the access to this navigation target is always denied, for example when the navigation target class
	 * is annotated with <code>jakarta.annotation.security.DenyAll</code>.
	 * @return <code>true</code> if the access to this navigation target is always denied
	 * @since 12.0.1
	 */
	default boolean isAccessDenied() {
		return false;
	}

	// ------- builders

	/**
	 * Create a new {@link NavigationTargetConfiguration} for given navigation target.
	 * @param navigationTarget The navigation target class (not null)
	 * @param vaadinContext The Vaadin context
	 * @return A new {@link NavigationTargetConfiguration}
	 */
	static NavigationTargetConfiguration create(Class<?> navigationTarget, VaadinContext vaadinContext) {
		return new DefaultNavigationTargetConfiguration(navigationTarget, vaadinContext);
	}

	// ------ parameter definitions

	/**
	 * URL query navigation parameter definition.
	 */
	interface QueryParameterDefinition extends NavigationParameterDefinition {

		/**
		 * Get the query parameter name.
		 * @return the query parameter name.
		 */
		String getName();

	}

	/**
	 * Route template navigation parameter definition.
	 */
	interface RouteParameterDefinition extends NavigationParameterDefinition {

		/**
		 * Get the route template parameter name.
		 * @return the route template parameter name.
		 */
		String getName();

	}

	/**
	 * {@link Record} type query parameters group definition.
	 * @since 12.0.1
	 */
	interface RecordQueryParameterDefinition extends Serializable {

		/**
		 * Get the navigation target class field bound to the record.
		 * @return the record field
		 */
		Field getField();

		/**
		 * Get the record canonical constructor.
		 * @return the record canonical constructor
		 */
		java.lang.reflect.Constructor<?> getConstructor();

		/**
		 * Get the record component query parameter definitions, in record components order. The definitions field is
		 * the record component field.
		 * @return the record component query parameter definitions
		 */
		List<QueryParameterDefinition> getComponents();

	}

	/**
	 * Base navigation parameter definition.
	 */
	interface NavigationParameterDefinition extends Serializable {

		/**
		 * Get the parameter value type.
		 * @return the parameter value type
		 */
		Class<?> getType();

		/**
		 * Get the parameter container type.
		 * @return the parameter container type
		 */
		ParameterContainerType getParameterContainerType();

		/**
		 * Get whether the parameter is required.
		 * @return <code>true</code> if parameter is required, <code>false</code> otherwise
		 */
		boolean isRequired();

		/**
		 * Get the parameter default value, if available.
		 * @return Optional parameter default value
		 */
		Optional<Object> getDefaultValue();

		/**
		 * Get the navigation target class field bound to this parameter.
		 * @return the navigation target class field bound to this parameter
		 */
		Field getField();

		/**
		 * Get the navigation target class field write method, if available.
		 * @return Optional navigation target class field write method
		 */
		Optional<Method> getWriteMethod();

	}

	/**
	 * Parameter container types.
	 */
	enum ParameterContainerType {

		/**
		 * None
		 */
		NONE,

		/**
		 * {@link Optional} type container
		 */
		OPTIONAL,

		/**
		 * {@link Set} type contanier
		 */
		SET,

		/**
		 * {@link List} type contanier
		 */
		LIST,

		/**
		 * {@link com.vaadin.flow.signals.local.ValueSignal} type container (query parameters only), kept in sync
		 * with the URL query string.
		 * @since 12.0.1
		 */
		SIGNAL;

	}

}