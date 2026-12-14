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

import java.io.Serial;
import com.holonplatform.auth.annotations.Authenticate;
import com.holonplatform.core.i18n.Caption;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.core.internal.Logger;
import com.holonplatform.core.internal.utils.AnnotationUtils;
import com.holonplatform.core.internal.utils.ClassUtils;
import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.core.internal.utils.TypeUtils;
import com.holonplatform.vaadin.flow.internal.VaadinLogger;
import com.holonplatform.vaadin.flow.navigator.NavigationParameterMapper;
import com.holonplatform.vaadin.flow.navigator.annotations.OnLeave;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameterRecord;
import com.holonplatform.vaadin.flow.navigator.annotations.ConfirmLeave;
import com.holonplatform.vaadin.flow.navigator.HasUnsavedChanges;
import com.holonplatform.vaadin.flow.navigator.internal.UnsavedChangesSupport;
import com.holonplatform.vaadin.flow.navigator.internal.NavigationParameterValidation;
import com.vaadin.flow.signals.local.ValueSignal;
import com.holonplatform.vaadin.flow.navigator.annotations.OnShow;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.holonplatform.vaadin.flow.navigator.exceptions.NavigationTargetConfigurationException;
import com.holonplatform.vaadin.flow.navigator.internal.DefaultNavigationParameterMapper;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.router.internal.RouteUtil;
import com.vaadin.flow.server.VaadinContext;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import jakarta.annotation.security.DenyAll;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Default {@link NavigationTargetConfiguration} implementation.
 *
 * @since 5.2.0
 */
public class DefaultNavigationTargetConfiguration implements NavigationTargetConfiguration {

    @Serial
    private static final long serialVersionUID = -7603415697370663443L;

    private static final Logger LOGGER = VaadinLogger.create();

    /**
     * Matches a route template parameter segment (<code>:name</code>, <code>:name?</code>, <code>:name*</code> or
     * <code>:name(regex)</code>), capturing the parameter name.
     */
    private static final Pattern ROUTE_TEMPLATE_PARAMETER = Pattern
            .compile("(?:^|/):([^/?*(]+)");

    private final Class<?> navigationTarget;
    private final VaadinContext vaadinContext;

    private final String routePath;

    private final Localizable caption;

    private final Map<String, QueryParameterDefinition> queryParameterDefinitions;

    private final Map<String, RouteParameterDefinition> routeParameterDefinitions;

    private final List<Field> validatedParameterFields;

    private final List<RecordQueryParameterDefinition> recordQueryParameterDefinitions;

    private final List<Method> onShowMethods;
    private final List<Method> onLeaveMethods;

    private final Localizable confirmLeaveMessage;
    private final List<Field> confirmLeaveFields;

    private final boolean authenticationRequired;
    private final boolean accessDenied;
    private final Authenticate authenticate;
    private final Set<String> authorization;

    /**
     * Constructor.
     * @param navigationTarget The navigation target class (not null)
     * @throws NavigationTargetConfigurationException If a configuration error occurred
     */
    public DefaultNavigationTargetConfiguration(Class<?> navigationTarget, VaadinContext vaadinContext) {
        super();
        ObjectUtils.argumentNotNull(navigationTarget, "Navigation target class must be not null");
        this.navigationTarget = navigationTarget;
        this.vaadinContext = vaadinContext;
        // security annotations precedence: DenyAll, AnonymousAllowed, RolesAllowed, PermitAll
        this.accessDenied = isDenyAll(navigationTarget);
        final boolean anonymousAllowed = !this.accessDenied
                && navigationTarget.isAnnotationPresent(AnonymousAllowed.class);
        this.authenticate = anonymousAllowed ? null : getAuthentication(navigationTarget);
        final Optional<Set<String>> roles = anonymousAllowed ? Optional.empty()
                : getAuthorizationRoles(navigationTarget);
        this.authorization = roles.orElse(Collections.emptySet());
        this.authenticationRequired = (this.authenticate != null) || roles.isPresent();
        if (navigationTarget.isAnnotationPresent(Route.class)) {
            this.routePath = RouteUtil.resolve(vaadinContext, navigationTarget);
        } else {
            this.routePath = null;
        }
        if (navigationTarget.isAnnotationPresent(Caption.class)) {
            final Caption captionAnnotation = navigationTarget.getAnnotation(Caption.class);
            this.caption = Localizable.builder().message(captionAnnotation.value())
                    .messageCode(AnnotationUtils.getStringValue(captionAnnotation.messageCode())).build();
        } else {
            this.caption = null;
        }
        this.onShowMethods = detectAnnotatedMethods(navigationTarget, OnShow.class, AfterNavigationEvent.class);
        this.onLeaveMethods = detectAnnotatedMethods(navigationTarget, OnLeave.class, BeforeLeaveEvent.class);
        this.confirmLeaveFields = detectConfirmLeaveFields(navigationTarget);
        this.confirmLeaveMessage = getConfirmLeaveMessage(navigationTarget, !this.confirmLeaveFields.isEmpty());
        this.queryParameterDefinitions = detectURLParameters(navigationTarget);
        this.routeParameterDefinitions = detectRouteParameters(navigationTarget, getRouteTemplateParameterNames());
        this.recordQueryParameterDefinitions = detectRecordQueryParameters(navigationTarget,
                queryParameterDefinitions.keySet());
        this.validatedParameterFields = Collections.unmodifiableList(Stream.concat(Stream
                .concat(queryParameterDefinitions.values().stream(), routeParameterDefinitions.values().stream())
                .filter(d -> ParameterContainerType.SIGNAL != d.getParameterContainerType())
                .map(NavigationParameterDefinition::getField),
                recordQueryParameterDefinitions.stream().map(RecordQueryParameterDefinition::getField))
                .filter(NavigationParameterValidation::isConstrained).toList());
    }

    /*
     * (non-Javadoc)
     * @see com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#
     * getNavigationTarget()
     */
    @Override
    public Class<?> getNavigationTarget() {
        return navigationTarget;
    }

    /*
     * (non-Javadoc)
     * @see
     * com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#getRoutePath()
     */
    @Override
    public Optional<String> getRoutePath() {
        return Optional.ofNullable(routePath);
    }

    /*
     * (non-Javadoc)
     * @see com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#getCaption()
     */
    @Override
    public Optional<Localizable> getCaption() {
        return Optional.ofNullable(caption);
    }

    /*
     * (non-Javadoc)
     * @see
     * com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#getURLParameters()
     */
    @Override
    public Map<String, QueryParameterDefinition> getQueryParameters() {
        return queryParameterDefinitions;
    }

    @Override
    public Map<String, RouteParameterDefinition> getRouteParameters() {
        return routeParameterDefinitions;
    }

    @Override
    public List<RecordQueryParameterDefinition> getRecordQueryParameters() {
        return recordQueryParameterDefinitions;
    }

    /**
     * Detect the {@link QueryParameterRecord} annotated fields on given navigation target class.
     * @param navigationTarget navigation target class
     * @param queryParameterNames The simple query parameter names, to detect duplicates
     * @return The record query parameters definitions
     * @throws NavigationTargetConfigurationException If a parameter configuration error occurred
     */
    private static List<RecordQueryParameterDefinition> detectRecordQueryParameters(Class<?> navigationTarget,
            Set<String> queryParameterNames) throws NavigationTargetConfigurationException {
        final List<Field> fields = getAnnotatedFields(navigationTarget, QueryParameterRecord.class).toList();
        if (fields.isEmpty()) {
            return Collections.emptyList();
        }
        final Set<String> names = new HashSet<>(queryParameterNames);
        final List<RecordQueryParameterDefinition> definitions = new ArrayList<>(fields.size());
        for (Field field : fields) {
            validateNavigationParameterField(navigationTarget, field);
            final Class<?> recordType = field.getType();
            if (!recordType.isRecord()) {
                throw new NavigationTargetConfigurationException("The navigation target class ["
                        + navigationTarget.getName() + "] field [" + field.getName()
                        + "] annotated with @QueryParameterRecord must be of Record type");
            }
            final String prefix = field.getAnnotation(QueryParameterRecord.class).prefix().trim();
            final RecordComponent[] recordComponents = recordType.getRecordComponents();
            final Class<?>[] constructorTypes = new Class<?>[recordComponents.length];
            final List<QueryParameterDefinition> components = new ArrayList<>(recordComponents.length);
            try {
                for (int i = 0; i < recordComponents.length; i++) {
                    final RecordComponent rc = recordComponents[i];
                    constructorTypes[i] = rc.getType();
                    final Field componentField = recordType.getDeclaredField(rc.getName());
                    if (ValueSignal.class.isAssignableFrom(componentField.getType())) {
                        throw new NavigationTargetConfigurationException("Record [" + recordType.getName()
                                + "] component [" + rc.getName() + "]: ValueSignal type is not supported");
                    }
                    final QueryParameter annotation = componentField.getAnnotation(QueryParameter.class);
                    final String name = prefix + getNavigationParameterName(componentField,
                            (annotation != null) ? annotation.value() : "");
                    if (!names.add(name)) {
                        throw new NavigationTargetConfigurationException("Duplicate query parameter name: " + name
                                + " in navigation target class [" + navigationTarget.getName() + "]");
                    }
                    final DefaultQueryParameterDefinition definition = new DefaultQueryParameterDefinition(name,
                            getNavigationParameterType(recordType, componentField),
                            getNavigationParameterContainerType(componentField), componentField);
                    if (annotation != null) {
                        definition.setRequired(annotation.required());
                    }
                    configureNavigationParameter(definition, componentField, null,
                            (annotation != null) ? annotation.defaultValue() : "");
                    components.add(definition);
                }
                final Constructor<?> constructor = recordType.getDeclaredConstructor(constructorTypes);
                constructor.setAccessible(true);
                definitions.add(new DefaultRecordQueryParameterDefinition(field, constructor, components));
            } catch (NavigationTargetConfigurationException e) {
                throw e;
            } catch (Exception e) {
                throw new NavigationTargetConfigurationException("Navigation target class ["
                        + navigationTarget.getName() + "] record parameter [" + field.getName()
                        + "] detection failed", e);
            }
        }
        return Collections.unmodifiableList(definitions);
    }

    /**
     * Get the parameter names declared in the navigation target route template, including any parent layout
     * <code>RoutePrefix</code>, if the route is statically declared and registered at startup.
     * @return Optional route template parameter names, empty if the route template cannot be statically resolved
     */
    private Optional<Set<String>> getRouteTemplateParameterNames() {
        final Route route = navigationTarget.getAnnotation(Route.class);
        if (route == null || !route.registerAtStartup()) {
            return Optional.empty();
        }
        final Set<String> names = new HashSet<>();
        final Matcher matcher = ROUTE_TEMPLATE_PARAMETER
                .matcher(RouteUtil.getRoutePath(vaadinContext, navigationTarget));
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return Optional.of(names);
    }

    /*
     * (non-Javadoc)
     * @see
     * com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#getOnShowMethods()
     */
    @Override
    public List<Method> getOnShowMethods() {
        return onShowMethods;
    }

    /*
     * (non-Javadoc)
     * @see com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration#getOnLeaveMethods()
     */
    @Override
    public List<Method> getOnLeaveMethods() {
        return onLeaveMethods;
    }

    @Override
    public Optional<Localizable> getConfirmLeaveMessage() {
        return Optional.ofNullable(confirmLeaveMessage);
    }

    @Override
    public List<Field> getConfirmLeaveFields() {
        return confirmLeaveFields;
    }

    @Override
    public List<Field> getValidatedParameterFields() {
        return validatedParameterFields;
    }

    /**
     * Get the leave guard confirmation message, if the leave guard is enabled for the navigation target.
     * @param navigationTarget The navigation target class
     * @param hasFields Whether {@link ConfirmLeave} annotated fields are available
     * @return The confirmation message, <code>null</code> if the leave guard is not enabled
     */
    private static Localizable getConfirmLeaveMessage(Class<?> navigationTarget, boolean hasFields) {
        final ConfirmLeave confirmLeave = navigationTarget.getAnnotation(ConfirmLeave.class);
        if (confirmLeave != null) {
            return Localizable.builder().message(confirmLeave.value())
                    .messageCode(AnnotationUtils.getStringValue(confirmLeave.messageCode())).build();
        }
        if (hasFields || HasUnsavedChanges.class.isAssignableFrom(navigationTarget)) {
            return Localizable.builder().message(ConfirmLeave.DEFAULT_MESSAGE)
                    .messageCode(ConfirmLeave.DEFAULT_MESSAGE_CODE).build();
        }
        return null;
    }

    /**
     * Detect the {@link ConfirmLeave} annotated fields, checking their type.
     * @param navigationTarget The navigation target class
     * @return The unsaved changes fields
     * @throws NavigationTargetConfigurationException If a field type is not supported
     */
    private static List<Field> detectConfirmLeaveFields(Class<?> navigationTarget) {
        final List<Field> fields = getAnnotatedFields(navigationTarget, ConfirmLeave.class).toList();
        for (Field field : fields) {
            if (!UnsavedChangesSupport.isSupportedType(field.getType())) {
                throw new NavigationTargetConfigurationException("The field [" + field.getName()
                        + "] of navigation target class [" + navigationTarget.getName()
                        + "] annotated with @ConfirmLeave is of unsupported type [" + field.getType().getName()
                        + "]: supported types are HasUnsavedChanges, HasFormView and Binder");
            }
            field.setAccessible(true);
        }
        return Collections.unmodifiableList(fields);
    }

    /*
     * (non-Javadoc)
     * @see com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#
     * isAuthenticationRequired()
     */
    @Override
    public boolean isAuthenticationRequired() {
        return authenticationRequired;
    }

    /*
     * (non-Javadoc)
     * @see
     * com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#getAuthentication(
     * )
     */
    @Override
    public Optional<Authenticate> getAuthentication() {
        return Optional.ofNullable(authenticate);
    }

    /*
     * (non-Javadoc)
     * @see
     * com.holonplatform.vaadin.flow.navigator.internal.NavigationTargetConfiguration#getAuthorization()
     */
    @Override
    public Set<String> getAuthorization() {
        return authorization;
    }

    /*
     * (non-Javadoc)
     * @see com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration#isAccessDenied()
     */
    @Override
    public boolean isAccessDenied() {
        return accessDenied;
    }

    /**
     * Checks whether the given navigation target class is annotated with {@link DenyAll}.
     * @param navigationTarget Navigation target class
     * @return <code>true</code> if the {@link DenyAll} annotation is present
     */
    private static boolean isDenyAll(Class<?> navigationTarget) {
        return isSecurityAnnotationsPresent(navigationTarget.getClassLoader())
                && navigationTarget.isAnnotationPresent(DenyAll.class);
    }

    /**
     * Get the {@link Authenticate} annotation of the given navigation target, checking its parent
     * layouts too.
     * @param navigationTarget The navigation target
     * @return The {@link Authenticate} annotation, <code>null</code> if not found
     */
    private Authenticate getAuthentication(Class<?> navigationTarget) {
        // check target class
        if (navigationTarget.isAnnotationPresent(Authenticate.class)) {
            return navigationTarget.getAnnotation(Authenticate.class);
        }
        // check parent layouts
        final String route = navigationTarget.isAnnotationPresent(Route.class)
                ? RouteUtil.getRoutePath(vaadinContext, navigationTarget)
                : null;
        final List<Class<? extends RouterLayout>> layouts = (route != null)
                ? RouteUtil.getParentLayouts(vaadinContext, navigationTarget, route)
                : RouteUtil.getParentLayoutsForNonRouteTarget(navigationTarget);
        for (Class<? extends RouterLayout> layout : layouts) {
            if (layout.isAnnotationPresent(Authenticate.class)) {
                return layout.getAnnotation(Authenticate.class);
            }
        }
        return null;
    }

    /**
     * Get the authorization roles checking standard security annotations.
     * @param navigationTarget Navigation target class
     * @return Optional authorization roles
     */
    private static Optional<Set<String>> getAuthorizationRoles(Class<?> navigationTarget) {
        if (isSecurityAnnotationsPresent(navigationTarget.getClassLoader())) {
            if (navigationTarget.isAnnotationPresent(PermitAll.class)) {
                return Optional.of(Collections.emptySet());
            }
            if (navigationTarget.isAnnotationPresent(RolesAllowed.class)) {
                return Optional.of(Arrays.asList(navigationTarget.getAnnotation(RolesAllowed.class).value()).stream()
                        .filter(r -> r != null).filter(r -> !r.trim().equals("")).collect(Collectors.toSet()));
            }
        }
        return Optional.empty();
    }

    /**
     * Detect the valid navigation target class methods with given annotation.
     * @@param navigationTarget Navigation target class
     * @param annotationType Method annotation type
     * @param optionalParameterType Optional method parameter type
     * @return List of valid methods
     * @throws NavigationTargetConfigurationException If a method validation fails
     */
    private static List<Method> detectAnnotatedMethods(Class<?> navigationTarget,
                                                       Class<? extends Annotation> annotationType, Class<?> optionalParameterType)
            throws NavigationTargetConfigurationException {
        final List<Method> methods = new LinkedList<>();
        getPublicAnnotatedMethods(navigationTarget, annotationType).forEach(method -> {
            methods.add(validateMethod(navigationTarget, annotationType, optionalParameterType, method));
        });
        return methods;
    }

    /**
     * Check given method to control if it is valid for given annotation type and optional parameter
     * type.
     * @param navigationTarget Navigation target class
     * @param annotationType Method annotation type
     * @param optionalParameterType Optional method parameter type
     * @param method The method to check
     * @return the validated method
     * @throws NavigationTargetConfigurationException If method validation fails
     */
    private static Method validateMethod(Class<?> navigationTarget, Class<? extends Annotation> annotationType,
                                         Class<?> optionalParameterType, Method method) throws NavigationTargetConfigurationException {
        if (method.getReturnType() != Void.class && method.getReturnType() != Void.TYPE) {
            throw new NavigationTargetConfigurationException(
                    "Invalid " + annotationType.getSimpleName() + " annotated method in navigation target class ["
                            + navigationTarget.getName() + "]: method must return void");
        }
        if (method.getParameterCount() > 1) {
            throw new NavigationTargetConfigurationException("Invalid " + annotationType.getSimpleName()
                    + " annotated method in navigation target class [" + navigationTarget.getName()
                    + "]: method must have either no parameters or only one parameter of type ["
                    + optionalParameterType.getName() + "]");
        }
        if (method.getParameterCount() == 1) {
            final Parameter param = method.getParameters()[0];
            if (param.isVarArgs() || !(optionalParameterType.isAssignableFrom(param.getType()))) {
                throw new NavigationTargetConfigurationException("Invalid " + annotationType.getSimpleName()
                        + " annotated method in navigation target class [" + navigationTarget.getName()
                        + "]: method must have either no parameters or only one parameter of type ["
                        + optionalParameterType.getName() + "]");
            }
        }
        return method;
    }

    /**
     * Detect the {@link QueryParameter} annotated fields ong given navigation target class.
     * @param navigationTarget navigation target class
     * @return The detected navigation parameters definitions
     * @throws NavigationTargetConfigurationException If a parameter configuration error occurred
     */
    private static Map<String, QueryParameterDefinition> detectURLParameters(Class<?> navigationTarget)
            throws NavigationTargetConfigurationException {
        try {
            final Map<String, QueryParameterDefinition> queryParameters = new LinkedHashMap<>(8);
            // get property descriptors
            final Map<String, PropertyDescriptor> propertyDescriptors = getPropertyDescriptors(navigationTarget);
            // query parameters
            getAnnotatedFields(navigationTarget, QueryParameter.class).forEach(field -> {
                // get annotation
                final QueryParameter annotation = field.getAnnotation(QueryParameter.class);
                if (annotation != null) {
                    // validate
                    validateNavigationParameterField(navigationTarget, field);
                    // parameter name
                    final String name = getNavigationParameterName(field, annotation.value());
                    // parameter type
                    final Class<?> type = getNavigationParameterType(navigationTarget, field);
                    // definition
                    final DefaultQueryParameterDefinition definition = new DefaultQueryParameterDefinition(name, type,
                            getNavigationParameterContainerType(field), field);
                    definition.setRequired(annotation.required());
                    // configure
                    configureNavigationParameter(definition, field, propertyDescriptors.get(field.getName()),
                            annotation.defaultValue());
                    // avoid duplicates
                    if (queryParameters.values().contains(definition)) {
                        throw new NavigationTargetConfigurationException("Duplicate query parameter name: " + name
                                + " in navigation target class [" + navigationTarget.getName() + "]");
                    }
                    // content definition
                    queryParameters.put(name, definition);
                }
            });
            return queryParameters;
        } catch (NavigationTargetConfigurationException e) {
            throw e;
        } catch (Exception e) {
            throw new NavigationTargetConfigurationException(
                    "Navigation target class [" + navigationTarget.getName() + "] parameters detection failed", e);
        }
    }

    /**
     * Detect the {@link RouteParameter} annotated fields on given navigation target class.
     * @param navigationTarget navigation target class
     * @param templateParameterNames Optional route template parameter names, used to validate the declared parameter
     *        names when available
     * @return The detected route parameters definitions
     * @throws NavigationTargetConfigurationException If a parameter configuration error occurred
     */
    private static Map<String, RouteParameterDefinition> detectRouteParameters(Class<?> navigationTarget,
            Optional<Set<String>> templateParameterNames) throws NavigationTargetConfigurationException {
        try {
            final Map<String, RouteParameterDefinition> routeParameters = new LinkedHashMap<>(4);
            final List<Field> fields = getAnnotatedFields(navigationTarget, RouteParameter.class)
                    .collect(Collectors.toList());
            if (fields.isEmpty()) {
                return Collections.emptyMap();
            }
            final Map<String, PropertyDescriptor> propertyDescriptors = getPropertyDescriptors(navigationTarget);
            for (Field field : fields) {
                final RouteParameter annotation = field.getAnnotation(RouteParameter.class);
                validateNavigationParameterField(navigationTarget, field);
                if (ValueSignal.class.isAssignableFrom(field.getType())) {
                    throw new NavigationTargetConfigurationException("Route parameter field [" + field.getName()
                            + "] of navigation target class [" + navigationTarget.getName()
                            + "]: ValueSignal type is supported only for query parameters");
                }
                final String name = getNavigationParameterName(field, annotation.value());
                if (templateParameterNames.isPresent() && !templateParameterNames.get().contains(name)) {
                    throw new NavigationTargetConfigurationException("Route parameter [" + name
                            + "] declared by field [" + field.getName() + "] of navigation target class ["
                            + navigationTarget.getName() + "] is not defined in the route template. Available: "
                            + templateParameterNames.get());
                }
                final Class<?> type = getNavigationParameterType(navigationTarget, field);
                final DefaultRouteParameterDefinition definition = new DefaultRouteParameterDefinition(name, type,
                        getNavigationParameterContainerType(field), field);
                definition.setRequired(annotation.required());
                configureNavigationParameter(definition, field, propertyDescriptors.get(field.getName()),
                        annotation.defaultValue());
                if (routeParameters.containsKey(name)) {
                    throw new NavigationTargetConfigurationException("Duplicate route parameter name: " + name
                            + " in navigation target class [" + navigationTarget.getName() + "]");
                }
                routeParameters.put(name, definition);
            }
            return Collections.unmodifiableMap(routeParameters);
        } catch (NavigationTargetConfigurationException e) {
            throw e;
        } catch (Exception e) {
            throw new NavigationTargetConfigurationException("Navigation target class [" + navigationTarget.getName()
                    + "] route parameters detection failed", e);
        }
    }

    /**
     * Validate given navigation parameter field.
     * @param navigationTarget navigation target class
     * @param field navigation parameter field
     */
    private static void validateNavigationParameterField(Class<?> navigationTarget, Field field) {
        // check not final (signal fields may be final, since the signal value is updated)
        if (Modifier.isFinal(field.getModifiers()) && !ValueSignal.class.isAssignableFrom(field.getType())) {
            throw new NavigationTargetConfigurationException("The navigation target class ["
                    + navigationTarget.getName() + "] field [" + field.getName() + "] must not be declared as final");
        }
    }

    /**
     * Common navigation parameter configuration.
     * @param definition Parameter definition
     * @param field Parameter field
     * @param propertyDescriptor Field property descriptor
     * @param defaultValue Optional default value
     */
    private static void configureNavigationParameter(AbstractNavigationParameterDefinition definition, Field field,
                                                     PropertyDescriptor propertyDescriptor, String defaultValue) {
        // default value
        NavigationParameterMapper.get().deserialize(definition.getType(), AnnotationUtils.getStringValue(defaultValue))
                .ifPresent(value -> {
                    definition.setDefaultValue(value);
                });
        // getter and setter
        if (propertyDescriptor != null) {
            // check methods parameter consistency
            if (propertyDescriptor.getWriteMethod() != null
                    && propertyDescriptor.getWriteMethod().getParameterTypes().length == 1 && TypeUtils.isAssignable(
                    propertyDescriptor.getWriteMethod().getParameterTypes()[0], field.getType())) {
                definition.setWriteMethod(propertyDescriptor.getWriteMethod());
            }
        }
    }

    /**
     * Get the parameter name, either using the annotation name or the field name if empty.
     * @param field The parameter field
     * @param name The parameter annotation name
     * @return The parameter name
     */
    private static String getNavigationParameterName(Field field, String name) {
        if (name.trim().equals("")) {
            return field.getName();
        }
        return name.trim();
    }

    /**
     * Validate and get the navigation parameter field type.
     * @param navigationTarget the navigation target class
     * @param field the parameter field
     * @return the parameter field type
     * @throws NavigationTargetConfigurationException If type validation fails
     */
    private static Class<?> getNavigationParameterType(Class<?> navigationTarget, Field field)
            throws NavigationTargetConfigurationException {
        final Class<?> type = field.getType();
        // check signal
        if (ValueSignal.class.isAssignableFrom(type)) {
            final Class<?> elementType = getParametrizedElementType(field);
            if (elementType == null) {
                throw new NavigationTargetConfigurationException("The navigation target class ["
                        + navigationTarget.getName() + "] signal parameter field [" + field.getName()
                        + "] must declare the signal value type");
            }
            return validateParameterType(navigationTarget, field, elementType);
        }
        // check container
        if (List.class.isAssignableFrom(type) || Set.class.isAssignableFrom(type)
                || Optional.class.isAssignableFrom(type)) {
            // check element type
            final Class<?> elementType = getParametrizedElementType(field);
            if (elementType != null) {
                return validateParameterType(navigationTarget, field, elementType);
            }
            return type;
        }
        return validateParameterType(navigationTarget, field, type);
    }

    /**
     * Validate the navigation parameter field type.
     * @param navigationTarget the navigation target class
     * @param field the parameter field
     * @param type The field type
     * @return The field type
     * @throws NavigationTargetConfigurationException If validation fails
     */
    private static Class<?> validateParameterType(Class<?> navigationTarget, Field field, Class<?> type)
            throws NavigationTargetConfigurationException {
        if (!DefaultNavigationParameterMapper.isSupportedType(type)) {
            throw new NavigationTargetConfigurationException("Invalid navigation target class ["
                    + navigationTarget.getName() + "] parameter field [" + field.getName() + "] type: " + type);
        }
        return type;
    }

    /**
     * Get the navigation parameter container type.
     * @param field the parameter field
     * @return the parameter container type
     */
    private static ParameterContainerType getNavigationParameterContainerType(Field field) {
        if (ValueSignal.class.isAssignableFrom(field.getType())) {
            return ParameterContainerType.SIGNAL;
        }
        if (Optional.class.isAssignableFrom(field.getType())) {
            return ParameterContainerType.OPTIONAL;
        }
        if (List.class.isAssignableFrom(field.getType())) {
            return ParameterContainerType.LIST;
        }
        if (Set.class.isAssignableFrom(field.getType())) {
            return ParameterContainerType.SET;
        }
        return ParameterContainerType.NONE;
    }

    private static Class<?> getParametrizedElementType(Field field) {
        try {
            final ParameterizedType pt = (ParameterizedType) field.getGenericType();
            final Type[] types = pt.getActualTypeArguments();
            if (types != null && types.length > 0) {
                return (Class<?>) types[0];
            }
            return null;
        } catch (Exception e) {
            LOGGER.warn("Failed to detect parametrized element type for field name [" + field.getName() + "]", e);
            return null;
        }
    }

    /**
     * Get the <code>public</code> annotated class methods with given <code>annotationType</code>,
     * inspecting the class hierarchy.
     * @param cls The class to inspect
     * @param annotationType The annotation class to detect
     * @return Stream of <code>public</code> annotated class methods
     */
    private static Stream<Method> getPublicAnnotatedMethods(Class<?> cls, Class<? extends Annotation> annotationType) {
        final List<Method> methods = new LinkedList<>();
        Class<?> currentClass = cls;
        while (currentClass != null) {
            for (final Method method : currentClass.getDeclaredMethods()) {
                if (method.isAnnotationPresent(annotationType) && Modifier.isPublic(method.getModifiers())) {
                    methods.add(method);
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        // reverse order to start from parent classes
        Collections.reverse(methods);
        return methods.stream();
    }

    /**
     * Get the <code>public</code> annotated class methods with given <code>annotationType</code>,
     * inspecting the class hierarchy.
     * @param cls The class to inspect
     * @param annotationType The annotation class to detect
     * @return Stream of annotated fields
     */
    private static Stream<Field> getAnnotatedFields(Class<?> cls, Class<? extends Annotation> annotationType) {
        final List<Field> fields = new LinkedList<>();
        Class<?> currentClass = cls;
        while (currentClass != null) {
            for (final Field field : currentClass.getDeclaredFields()) {
                if (field.isAnnotationPresent(annotationType)) {
                    fields.add(field);
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        return fields.stream();
    }

    /**
     * Get a field name - property descriptor map for given class.
     * @param cls The class to inspect
     * @return The field property descriptors map
     * @throws IntrospectionException If an error occurred
     */
    private static Map<String, PropertyDescriptor> getPropertyDescriptors(Class<?> cls) throws IntrospectionException {
        final PropertyDescriptor[] propertyDescriptors = Introspector.getBeanInfo(cls).getPropertyDescriptors();
        if (propertyDescriptors != null) {
            final Map<String, PropertyDescriptor> map = new HashMap<>(propertyDescriptors.length);
            for (PropertyDescriptor propertyDescriptor : propertyDescriptors) {
                map.put(propertyDescriptor.getName(), propertyDescriptor);
            }
            return map;
        }
        return Collections.emptyMap();
    }

    /**
     * Security annotations presence in classpath for classloader
     */
    private static final Map<ClassLoader, Boolean> SECURITY_ANNOTATIONS_PRESENT = new WeakHashMap<>();

    /**
     * Checks whether security annotations are available from classpath.
     * @param classLoader ClassLoader to use
     * @return <code>true</code> if present
     */
    private static boolean isSecurityAnnotationsPresent(ClassLoader classLoader) {
        if (SECURITY_ANNOTATIONS_PRESENT.containsKey(classLoader)) {
            Boolean present = SECURITY_ANNOTATIONS_PRESENT.get(classLoader);
            return (present != null && present.booleanValue());
        }
        boolean present = ClassUtils.isPresent("jakarta.annotation.security.RolesAllowed", classLoader);
        SECURITY_ANNOTATIONS_PRESENT.put(classLoader, present);
        return present;
    }

}