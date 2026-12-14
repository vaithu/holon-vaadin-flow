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
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;

import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.QueryParameterDefinition;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.RecordQueryParameterDefinition;

/**
 * Default {@link RecordQueryParameterDefinition} implementation.
 *
 * @since 12.0.1
 */
public class DefaultRecordQueryParameterDefinition implements RecordQueryParameterDefinition {

	@Serial
	private static final long serialVersionUID = -4502858466839427412L;

	private final Field field;
	private final Constructor<?> constructor;
	private final List<QueryParameterDefinition> components;

	public DefaultRecordQueryParameterDefinition(Field field, Constructor<?> constructor,
			List<QueryParameterDefinition> components) {
		super();
		this.field = field;
		this.constructor = constructor;
		this.components = List.copyOf(components);
	}

	@Override
	public Field getField() {
		return field;
	}

	@Override
	public Constructor<?> getConstructor() {
		return constructor;
	}

	@Override
	public List<QueryParameterDefinition> getComponents() {
		return components;
	}

	@Override
	public String toString() {
		return "RecordQueryParameterDefinition [field=" + field.getName() + ", components=" + components + "]";
	}

}
