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
import java.lang.reflect.Field;
import java.util.Objects;

import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.ParameterContainerType;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.RouteParameterDefinition;

/**
 * Default {@link RouteParameterDefinition} implementation.
 *
 * @since 12.0.1
 */
public class DefaultRouteParameterDefinition extends AbstractNavigationParameterDefinition
		implements RouteParameterDefinition {

	@Serial
	private static final long serialVersionUID = -2195893408541093316L;

	private final String name;

	public DefaultRouteParameterDefinition(String name, Class<?> type, ParameterContainerType containerType,
			Field field) {
		super(type, containerType, field);
		ObjectUtils.argumentNotNull(name, "Parameter name must be not null");
		this.name = name;
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public String toString() {
		return "Route parameter [name=" + name + ", type=" + getType().getName() + "]";
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(name);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (obj == null || getClass() != obj.getClass()) {
			return false;
		}
		return Objects.equals(name, ((DefaultRouteParameterDefinition) obj).name);
	}

}
