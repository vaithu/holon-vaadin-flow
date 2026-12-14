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

import com.holonplatform.vaadin.flow.navigator.annotations.ConfirmLeave;

/**
 * Declares an object which can have unsaved changes.
 * <p>
 * When a route target class implements this interface, a confirmation dialog is automatically shown to the user when
 * navigating away from the route target and {@link #hasUnsavedChanges()} returns <code>true</code>. The
 * {@link ConfirmLeave} annotation can be used to customize the confirmation message. Route target fields of this type
 * annotated with {@link ConfirmLeave} are checked too.
 * </p>
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface HasUnsavedChanges {

	/**
	 * Gets whether there are unsaved changes.
	 * @return <code>true</code> if there are unsaved changes, <code>false</code> otherwise
	 */
	boolean hasUnsavedChanges();

}
