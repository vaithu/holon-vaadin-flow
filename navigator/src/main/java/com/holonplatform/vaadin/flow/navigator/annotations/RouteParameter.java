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
package com.holonplatform.vaadin.flow.navigator.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;

/**
 * Annotation which can be used on a navigation target class field to inject the value of a <em>route template</em>
 * parameter, i.e. a <code>:name</code> segment declared in the {@link Route} path (for example
 * <code>@Route("order/:orderId/:tab?")</code>).
 * <p>
 * If the parameter name (i.e. the annotation {@link #value()}) is blank or empty, the annotated field name will be used
 * as parameter name. For routes registered at startup, the parameter name must match a parameter declared in the
 * route template (including any <code>RoutePrefix</code> of the parent layouts), otherwise a configuration error is
 * thrown.
 * </p>
 * <p>
 * The same value types supported by {@link QueryParameter} are supported. The {@link Optional} type can be used for
 * optional (<code>:name?</code>) template parameters, while the {@link List} and {@link Set} types can be used for
 * wildcard (<code>:name*</code>) template parameters to obtain each path segment as a separate value.
 * </p>
 * <p>
 * To build URLs and navigate to routes which declare template parameters, use
 * {@link com.holonplatform.vaadin.flow.navigator.NavigationURLBuilder#withRouteParameter(String, Object)} or the
 * {@link com.holonplatform.vaadin.flow.navigator.Navigator} methods which accept a {@link RouteParameters} instance.
 * </p>
 * 
 * @since 12.0.1
 * 
 * @see QueryParameter
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@Documented
@Inherited
public @interface RouteParameter {

	/**
	 * The name of the route template parameter which value has to be injected into the annotated navigation target
	 * class field.
	 * <p>
	 * If the parameter name is blank or empty, the annotated field name will be used as parameter name.
	 * </p>
	 * @return the parameter name, or empty to use the annotated field name
	 */
	String value() default "";

	/**
	 * Declares this parameter as required. Only meaningful for optional (<code>:name?</code>) or wildcard
	 * (<code>:name*</code>) template parameters: if the parameter value is not available and no {@link #defaultValue()}
	 * is defined, the navigation is rerouted to the error view.
	 * <p>
	 * Default is <code>false</code>.
	 * </p>
	 * @return <code>true</code> if parameter is required, <code>false</code> (default) otherwise
	 */
	boolean required() default false;

	/**
	 * Get the default parameter value if no value is provided.
	 * <p>
	 * The same String representation rules described in {@link QueryParameter#defaultValue()} apply.
	 * </p>
	 * @return the default parameter value, or an empty String for none
	 */
	String defaultValue() default "";

}
