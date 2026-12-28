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
package com.holonplatform.vaadin.flow.navigator;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.holonplatform.vaadin.flow.navigator.internal.RecordQueryParameters;

/**
 * A builder to compose a navigation URL.
 * 
 * @param <B> Concrete builder type
 *
 * @since 5.2.0
 */
public interface NavigationURLBuilder<B extends NavigationURLBuilder<B>> extends Serializable {

	/**
	 * Add query parameter values to be included in the navigation URL.
	 * <p>
	 * If one or more values was previously associated to given parameter <code>name</code>, the given
	 * <code>values</code> will be added to the existing values set.
	 * </p>
	 * @param <T> Parameter type
	 * @param name The parameter name (not null)
	 * @param values The parameter values
	 * @return this
	 */
	@SuppressWarnings("unchecked")
	default <T> B withQueryParameter(String name, T... values) {
		return withQueryParameter(name, (values != null) ? Arrays.asList(values) : Collections.emptyList());
	}

	/**
	 * Add query parameter values to be included in the navigation URL.
	 * <p>
	 * If one or more values was previously associated to given parameter <code>name</code>, the given
	 * <code>values</code> will be added to the existing values set.
	 * </p>
	 * @param <T> Parameter type
	 * @param name The parameter name (not null)
	 * @param values The parameter values
	 * @return this
	 */
	<T> B withQueryParameter(String name, List<T> values);

	/**
	 * Add the query parameters bound to the components of given {@link Record}, using the same naming rules of the
	 * {@link com.holonplatform.vaadin.flow.navigator.annotations.QueryParameterRecord} annotation (the record
	 * component name or the {@link com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter} annotation
	 * name). <code>null</code> and empty component values are skipped.
	 * @param record The record (not null)
	 * @return this
	 * @since 12.0.1
	 */
	default B withQueryParameters(Record record) {
		return withQueryParameters(null, record);
	}

	/**
	 * Add the query parameters bound to the components of given {@link Record}, prepending given prefix to each
	 * parameter name.
	 * @param prefix The parameter names prefix (may be null)
	 * @param record The record (not null)
	 * @return this
	 * @see #withQueryParameters(Record)
	 * @since 12.0.1
	 */
	@SuppressWarnings("unchecked")
	default B withQueryParameters(String prefix, Record record) {
		RecordQueryParameters.getQueryParameters(prefix, record).forEach(this::withQueryParameter);
		return (B) this;
	}

	/**
	 * Add a URL path parameter value to be included in the navigation URL.
	 * @param <T> Parameter type
	 * @param pathParameter The parameter value (not null)
	 * @return this
	 */
	<T> B withPathParameter(T pathParameter);

	/**
	 * Set the value of a route template parameter, i.e. a <code>:name</code> segment declared in the navigation target
	 * route (for example <code>@Route("order/:orderId")</code>).
	 * <p>
	 * The value is serialized using the {@link NavigationParameterMapper}, so the same value types supported for query
	 * parameters can be used. A {@link java.util.Collection} value is serialized as multiple path segments, to be used
	 * with wildcard (<code>:name*</code>) template parameters. A <code>null</code> value removes any previously set
	 * value, which can be used to omit an optional (<code>:name?</code>) template parameter.
	 * </p>
	 * <p>
	 * Route parameters are only supported when the builder is bound to a navigation target class, for example using
	 * {@link Navigator#navigation(Class)} or {@link NavigationLink#builder(Class)}.
	 * </p>
	 * @param name The route parameter name (not null)
	 * @param value The route parameter value
	 * @return this
	 * @throws IllegalStateException If the builder is not bound to a navigation target class
	 * @since 12.0.1
	 * @see com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter
	 */
	B withRouteParameter(String name, Object value);

	/**
	 * Set whether to URL-encode the query parameter names and values, using the <code>UTF-8</code> charset.
	 * <p>
	 * Default is <code>true</code>.
	 * </p>
	 * @param encode Whether to URL-encode the query parameter
	 * @return this
	 */
	B encodeQueryParameters(boolean encode);

}
