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
package com.holonplatform.vaadin.flow;

/**
 * Declares an object which can have unsaved changes.
 * <p>
 * Exposes unsaved state without prescribing how it is tracked or how leaving is confirmed. Navigation and component
 * close guards can use the same contract while retaining their own lifecycle handling.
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
