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
package com.holonplatform.vaadin.flow.navigator.internal.listeners;

import java.io.Serial;
import com.holonplatform.core.internal.utils.TypeUtils;
import com.holonplatform.vaadin.flow.navigator.LocalizedPageTitleGenerator;
import com.holonplatform.vaadin.flow.navigator.NavigationParameterMapper;
import com.holonplatform.vaadin.flow.navigator.annotations.LocalizedPageTitle;
import com.holonplatform.vaadin.flow.navigator.annotations.OnShow;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.exceptions.InvalidNavigationParameterException;
import com.holonplatform.vaadin.flow.navigator.internal.NavigationParameterUtils;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.NavigationParameterDefinition;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.ParameterContainerType;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.RouteParameterDefinition;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationListener;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.ListenerPriority;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.server.VaadinService;
import org.apache.commons.lang3.reflect.FieldUtils;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.QueryParameterDefinition;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.RecordQueryParameterDefinition;
import com.holonplatform.vaadin.flow.navigator.internal.NavigationParameterValidation;
import com.vaadin.flow.signals.local.ValueSignal;

import java.util.*;
import java.util.stream.Collectors;

/**
 * An {@link AfterNavigationListener} to process navigation targets, setting {@link QueryParameter} and
 * {@link com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter} values and firing {@link OnShow}
 * annotated methods.
 *
 * @since 5.2.0
 */
@ListenerPriority(Integer.MAX_VALUE)
public class DefaultNavigationTargetAfterNavigationListener extends AbstractNavigationTargetListener
		implements AfterNavigationListener {

	@Serial
	private static final long serialVersionUID = 3389997906125447359L;

	/*
	 * (non-Javadoc)
	 * @see
	 * com.vaadin.flow.router.internal.AfterNavigationHandler#afterNavigation(com.vaadin.flow.router.
	 * AfterNavigationEvent)
	 */
	@Override
	public void afterNavigation(AfterNavigationEvent event) {
		if (event.getActiveChain() != null && !event.getActiveChain().isEmpty()) {
			// current navigation target
			final HasElement navigationTarget = event.getActiveChain().get(0);
			if (navigationTarget != null) {
				LOGGER.debug(() -> "Process navigation target [" + navigationTarget.getClass().getName()
						+ "] after navigation");
				// configuration
				final NavigationTargetConfiguration configuration = getNavigationTargetConfigurationRegistry()
						.getConfiguration(navigationTarget.getClass(), VaadinService.getCurrent().getContext());
				// set query parameters
				final boolean signalSync = navigationTarget instanceof Component;
				if (signalSync) {
					QueryParameterSignalSync.prepare((Component) navigationTarget, configuration, event.getLocation());
				}
				setQueryParameterValues(navigationTarget, configuration, event.getLocation());
				if (signalSync) {
					QueryParameterSignalSync.activate((Component) navigationTarget);
				}
				// set route parameters
				setRouteParameterValues(navigationTarget, configuration, event.getRouteParameters());
				setRecordQueryParameterValues(navigationTarget, configuration, event.getLocation());
				// validate parameters
				NavigationParameterValidation.validate(navigationTarget, configuration.getValidatedParameterFields());
				// fire OnShow methods
				configuration.getOnShowMethods().forEach(method -> {
					LOGGER.debug(() -> "Invoke OnShow method [" + method.getName() + "] for navigation target ["
							+ navigationTarget.getClass().getName() + "]");
					invokeMethod(navigationTarget, method, event);
				});
				// localized page title
				applyLocalizedPageTitle(event, navigationTarget);
			}
		}
	}

	/**
	 * Apply the {@link LocalizedPageTitle} page title, if the navigation target class is annotated with it. The title
	 * is applied before the client response, since the Vaadin router updates the page title after the navigation
	 * listeners invocation.
	 * @param event The navigation event
	 * @param navigationTarget The navigation target instance
	 */
	@SuppressWarnings("unchecked")
	private static void applyLocalizedPageTitle(AfterNavigationEvent event, HasElement navigationTarget) {
		if (navigationTarget instanceof HasDynamicTitle && ((HasDynamicTitle) navigationTarget).getPageTitle() != null) {
			return;
		}
		final VaadinService service = VaadinService.getCurrent();
		final Class<?> applicationClass = (service != null && service.getInstantiator() != null)
				? service.getInstantiator().getApplicationClass(navigationTarget)
				: null;
		final Class<?> targetClass = (applicationClass != null) ? applicationClass : navigationTarget.getClass();
		if (!targetClass.isAnnotationPresent(LocalizedPageTitle.class) || !Component.class.isAssignableFrom(targetClass)) {
			return;
		}
		final PageTitle pageTitle = targetClass.getAnnotation(PageTitle.class);
		final String title = LocalizedPageTitleGenerator.getLocalizedTitle((Class<? extends Component>) targetClass,
				(pageTitle != null) ? pageTitle.value() : "", false);
		final UI ui = event.getLocationChangeEvent().getUI();
		ui.beforeClientResponse(ui, context -> ui.getPage().setTitle(title));
	}

	/**
	 * Set the query parameter values for given navigation target instance.
	 * @param navigationTargetInstance the navigation target instance
	 * @param configuration the navigation target configuration
	 * @param location The current URL location
	 */
	private static void setQueryParameterValues(HasElement navigationTargetInstance,
												NavigationTargetConfiguration configuration, Location location) {
		// get and decode query paremeters
		final Map<String, List<String>> queryParameters = NavigationParameterUtils
				.decodeParameters(location.getQueryParameters().getParameters());
		configuration.getQueryParameters().forEach((name, definition) -> {
			// process parameter definition
			LOGGER.debug(() -> "Process query parameter [" + name + "] for navigation target ["
					+ navigationTargetInstance.getClass().getName() + "]");
			final List<String> queryParameterValues = queryParameters.get(name);
			setParameterValues(navigationTargetInstance, definition, "query", name,
					(queryParameterValues != null) ? queryParameterValues : Collections.emptyList());
		});
	}

	/**
	 * Set the route template parameter values for given navigation target instance.
	 * @param navigationTargetInstance the navigation target instance
	 * @param configuration the navigation target configuration
	 * @param routeParameters The current route parameters
	 */
	private static void setRouteParameterValues(HasElement navigationTargetInstance,
			NavigationTargetConfiguration configuration, RouteParameters routeParameters) {
		configuration.getRouteParameters().forEach((name, definition) -> {
			LOGGER.debug(() -> "Process route parameter [" + name + "] for navigation target ["
					+ navigationTargetInstance.getClass().getName() + "]");
			setParameterValues(navigationTargetInstance, definition, "route", name,
					getRouteParameterValues(definition, routeParameters));
		});
	}

	/**
	 * Get the raw values of the route parameter bound to given definition. Wildcard values are split into path
	 * segments when the parameter field is a {@link List} or a {@link Set}.
	 * @param definition The route parameter definition
	 * @param routeParameters The current route parameters
	 * @return The raw route parameter values, empty if none
	 */
	private static List<String> getRouteParameterValues(RouteParameterDefinition definition,
			RouteParameters routeParameters) {
		if (routeParameters == null) {
			return Collections.emptyList();
		}
		final ParameterContainerType containerType = definition.getParameterContainerType();
		if (ParameterContainerType.LIST == containerType || ParameterContainerType.SET == containerType) {
			return routeParameters.getWildcard(definition.getName()).stream()
					.map(NavigationParameterUtils::decodePathSegment).collect(Collectors.toList());
		}
		return routeParameters.get(definition.getName()).map(NavigationParameterUtils::decodePathSegment)
				.map(Collections::singletonList).orElse(Collections.emptyList());
	}

	/**
	 * Deserialize the given raw parameter values and set them on the navigation target instance.
	 * @param navigationTargetInstance the navigation target instance
	 * @param definition the parameter definition
	 * @param kind the parameter kind description, used for error messages
	 * @param name the parameter name
	 * @param rawValues the raw parameter values
	 */
	private static void setParameterValues(HasElement navigationTargetInstance,
			NavigationParameterDefinition definition, String kind, String name, List<String> rawValues) {
		setParameterValue(navigationTargetInstance, definition, resolveParameterValue(definition, kind, name, rawValues));
	}

	/**
	 * Deserialize the given raw parameter values and get the value to set according to the parameter container type.
	 * @param definition the parameter definition
	 * @param kind the parameter kind description, used for error messages
	 * @param name the parameter name
	 * @param rawValues the raw parameter values
	 * @return the parameter value
	 */
	private static Object resolveParameterValue(NavigationParameterDefinition definition, String kind, String name,
			List<String> rawValues) {
		final List<?> values = getParameterValue(definition,
				NavigationParameterMapper.get().deserialize(definition.getType(), rawValues));
		if (values.isEmpty()) {
			// check required
			if (definition.isRequired()) {
				throw new InvalidNavigationParameterException(
						"The value of the " + kind + " parameter [" + name + "] is required");
			}
			return getNullParameterValue(definition.getType(), definition.getParameterContainerType());
		}
		return switch (definition.getParameterContainerType()) {
			case OPTIONAL -> Optional.ofNullable(values.get(0));
			case LIST -> values;
			case SET -> new HashSet<>(values);
			default -> values.get(0);
		};
	}

	/**
	 * Create and set the {@link Record} type query parameter values for given navigation target instance.
	 * @param navigationTargetInstance the navigation target instance
	 * @param configuration the navigation target configuration
	 * @param location The current URL location
	 */
	private static void setRecordQueryParameterValues(HasElement navigationTargetInstance,
			NavigationTargetConfiguration configuration, Location location) {
		if (configuration.getRecordQueryParameters().isEmpty()) {
			return;
		}
		final Map<String, List<String>> queryParameters = NavigationParameterUtils
				.decodeParameters(location.getQueryParameters().getParameters());
		for (RecordQueryParameterDefinition definition : configuration.getRecordQueryParameters()) {
			final List<QueryParameterDefinition> components = definition.getComponents();
			final Object[] args = new Object[components.size()];
			for (int i = 0; i < args.length; i++) {
				final QueryParameterDefinition component = components.get(i);
				final List<String> rawValues = queryParameters.get(component.getName());
				args[i] = resolveParameterValue(component, "query", component.getName(),
						(rawValues != null) ? rawValues : Collections.emptyList());
			}
			try {
				FieldUtils.writeField(definition.getField(), navigationTargetInstance,
						definition.getConstructor().newInstance(args), true);
			} catch (Exception e) {
				throw new InvalidNavigationParameterException("Failed to set record query parameter ["
						+ definition.getField().getName() + "] value on navigation target ["
						+ navigationTargetInstance.getClass().getName() + "]", e);
			}
		}
	}

	/**
	 * Get the parameter values, checking default value if given values null or is empty.
	 * @param definition The parameter definition
	 * @param values The parameter values
	 * @return the parameter values
	 */
	private static List<?> getParameterValue(NavigationParameterDefinition definition, List<?> values) {
		if (values == null || values.isEmpty()) {
			// check default
			return definition.getDefaultValue().map(defaultValue -> Collections.singletonList(defaultValue))
					.orElse(Collections.emptyList());
		}
		return values;
	}

	/**
	 * Set the parameter value which corresponds to given definition on the provided navigation target
	 * instance.
	 * @param navigationTarget The navigation target instance
	 * @param definition The parameter definition
	 * @param value The parameter value
	 * @throws InvalidNavigationParameterException If an error occurred
	 */
	private static void setParameterValue(Object navigationTarget, NavigationParameterDefinition definition,
										  Object value) throws InvalidNavigationParameterException {
		if (ParameterContainerType.SIGNAL == definition.getParameterContainerType()) {
			setSignalParameterValue(navigationTarget, definition, value);
			return;
		}
		if (definition.getWriteMethod().isPresent()) {
			// use write method
			try {
				definition.getWriteMethod().get().invoke(navigationTarget, new Object[] { value });
			} catch (Exception e) {
				throw new InvalidNavigationParameterException("Failed to set navigation parameter ["
						+ definition.toString() + "] value on navigation target ["
						+ navigationTarget.getClass().getName() + "] using value [" + value + "]", e);
			}
		} else {
			// use field
			try {
				FieldUtils.writeField(definition.getField(), navigationTarget, value, true);
			} catch (Exception e) {
				throw new InvalidNavigationParameterException("Failed to set navigation parameter ["
						+ definition.toString() + "] value on navigation target ["
						+ navigationTarget.getClass().getName() + "] using value [" + value + "]", e);
			}
		}
	}

	/**
	 * Set the value of a {@link ValueSignal} type parameter, creating the signal if the field value is
	 * <code>null</code>.
	 * @param navigationTarget The navigation target instance
	 * @param definition The parameter definition
	 * @param value The parameter value
	 * @throws InvalidNavigationParameterException If an error occurred
	 */
	@SuppressWarnings("unchecked")
	private static void setSignalParameterValue(Object navigationTarget, NavigationParameterDefinition definition,
			Object value) throws InvalidNavigationParameterException {
		try {
			final ValueSignal<Object> signal = (ValueSignal<Object>) FieldUtils.readField(definition.getField(),
					navigationTarget, true);
			if (signal != null) {
				signal.set(value);
			} else {
				FieldUtils.writeField(definition.getField(), navigationTarget, new ValueSignal<>(value), true);
			}
		} catch (Exception e) {
			throw new InvalidNavigationParameterException("Failed to set navigation parameter ["
					+ definition.toString() + "] signal value on navigation target ["
					+ navigationTarget.getClass().getName() + "] using value [" + value + "]", e);
		}
	}

	/**
	 * Get the null parameter value according to type, taking into account primitive types.
	 * @param type Parameter value type
	 * @param parameterContainerType Parameter container type
	 * @return the null parameter value
	 */
	private static Object getNullParameterValue(Class<?> type, ParameterContainerType parameterContainerType) {
		if (ParameterContainerType.OPTIONAL == parameterContainerType) {
			return Optional.empty();
		}
		if (ParameterContainerType.LIST == parameterContainerType) {
			return Collections.emptyList();
		}
		if (ParameterContainerType.SET == parameterContainerType) {
			return Collections.emptySet();
		}
		if (TypeUtils.isPrimitiveBoolean(type)) {
			return Boolean.FALSE;
		}
		if (TypeUtils.isPrimitiveInt(type)) {
			return 0;
		}
		if (TypeUtils.isPrimitiveLong(type)) {
			return 0L;
		}
		if (TypeUtils.isPrimitiveFloat(type)) {
			return 0f;
		}
		if (TypeUtils.isPrimitiveDouble(type)) {
			return 0d;
		}
		return null;
	}

}