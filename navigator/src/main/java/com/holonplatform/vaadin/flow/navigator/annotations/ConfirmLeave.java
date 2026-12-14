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

import com.holonplatform.vaadin.flow.navigator.HasUnsavedChanges;

/**
 * Enables the <em>unsaved changes</em> leave guard for a route target: when navigating away from the route target and
 * there are unsaved changes, the navigation is postponed and a confirmation dialog is shown to the user. The
 * navigation proceeds only if the user confirms.
 * <p>
 * The unsaved changes are detected using:
 * <ul>
 * <li>The route target itself, if it implements {@link HasUnsavedChanges} (in this case the annotation is optional)
 * or <code>com.holonplatform.vaadin.flow.HasFormView</code>.</li>
 * <li>The route target fields annotated with {@link ConfirmLeave}, which must be of type {@link HasUnsavedChanges},
 * <code>com.holonplatform.vaadin.flow.HasFormView</code> or <code>com.vaadin.flow.data.binder.Binder</code>.</li>
 * </ul>
 * <p>
 * When used on the route target class, the annotation attributes can be used to customize the confirmation message.
 * Any {@link OnLeave} annotated method is invoked before the unsaved changes check. Only in-application navigation is
 * guarded: browser page reloads or closings are not.
 * </p>
 *
 * @since 12.0.1
 */
@Target({ ElementType.TYPE, ElementType.FIELD })
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface ConfirmLeave {

	/**
	 * Default confirmation message
	 */
	static final String DEFAULT_MESSAGE = "There are unsaved changes. Do you want to leave anyway?";

	/**
	 * Default confirmation message localization code
	 */
	static final String DEFAULT_MESSAGE_CODE = "com.holonplatform.vaadin.flow.navigator.confirm.leave";

	/**
	 * The confirmation message.
	 * @return The confirmation message
	 */
	String value() default DEFAULT_MESSAGE;

	/**
	 * The confirmation message localization code.
	 * @return The confirmation message code
	 */
	String messageCode() default DEFAULT_MESSAGE_CODE;

}
