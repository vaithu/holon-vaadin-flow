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

import java.lang.reflect.Field;

import com.holonplatform.vaadin.flow.HasFormView;
import com.holonplatform.vaadin.flow.navigator.HasUnsavedChanges;
import com.holonplatform.vaadin.flow.navigator.exceptions.NavigationTargetConfigurationException;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.vaadin.flow.data.binder.Binder;

/**
 * Unsaved changes detection support for the navigation targets leave guard.
 *
 * @since 12.0.1
 */
public final class UnsavedChangesSupport {

	private UnsavedChangesSupport() {
	}

	/**
	 * Checks whether given type is supported as unsaved changes source.
	 * @param type The type to check
	 * @return <code>true</code> if supported
	 */
	public static boolean isSupportedType(Class<?> type) {
		return HasUnsavedChanges.class.isAssignableFrom(type) || HasFormView.class.isAssignableFrom(type)
				|| Binder.class.isAssignableFrom(type);
	}

	/**
	 * Checks whether given object has unsaved changes.
	 * @param source The object to check (may be null)
	 * @return <code>true</code> if the object is a supported unsaved changes source and has unsaved changes
	 */
	public static boolean hasUnsavedChanges(Object source) {
		if (source instanceof HasUnsavedChanges h) {
			return h.hasUnsavedChanges();
		}
		if (source instanceof HasFormView<?> f) {
			return f.hasChanges();
		}
		if (source instanceof Binder<?> b) {
			return b.hasChanges();
		}
		return false;
	}

	/**
	 * Checks whether given navigation target instance has unsaved changes, using the navigation target itself and the
	 * configured unsaved changes fields.
	 * @param configuration The navigation target configuration
	 * @param navigationTarget The navigation target instance
	 * @return <code>true</code> if there are unsaved changes
	 */
	public static boolean hasUnsavedChanges(NavigationTargetConfiguration configuration, Object navigationTarget) {
		if (hasUnsavedChanges(navigationTarget)) {
			return true;
		}
		for (Field field : configuration.getConfirmLeaveFields()) {
			try {
				if (hasUnsavedChanges(field.get(navigationTarget))) {
					return true;
				}
			} catch (IllegalAccessException e) {
				throw new NavigationTargetConfigurationException(
						"Failed to read the value of field [" + field.getName() + "]", e);
			}
		}
		return false;
	}

}
