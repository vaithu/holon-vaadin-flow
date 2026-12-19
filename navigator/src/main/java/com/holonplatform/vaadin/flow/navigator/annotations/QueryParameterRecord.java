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
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds a group of URL query parameters to a navigation target field of {@link Record} type.
 * <p>
 * Each record component is bound to the query parameter with the same name (optionally prefixed using
 * {@link #prefix()}). The record components can be annotated with {@link QueryParameter} to customize the parameter
 * name, the default value and to declare the parameter as required. The supported record component types are the
 * same supported by the {@link QueryParameter} annotation, including the {@link java.util.Optional},
 * {@link java.util.List} and {@link java.util.Set} containers.
 * </p>
 * <p>
 * The record instance is created using the canonical constructor after each navigation to the navigation target.
 * Use <code>NavigationURLBuilder.withQueryParameters(Record)</code> to build a navigation URL from a record instance.
 * </p>
 * <p>
 * Example:
 * </p>
 *
 * <pre>
 * public record OrderFilter(String customer, &#64;QueryParameter(defaultValue = "1") int page, List&lt;String&gt; tags) {
 * }
 *
 * &#64;Route("orders")
 * public class OrdersView extends VerticalLayout {
 *
 * 	&#64;QueryParameterRecord
 * 	private OrderFilter filter;
 *
 * }
 * </pre>
 *
 * @since 12.0.1
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface QueryParameterRecord {

	/**
	 * An optional prefix to prepend to each record component query parameter name.
	 * @return The query parameter names prefix
	 */
	String prefix() default "";

}
