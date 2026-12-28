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

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameterRecord;

/**
 * {@link QueryParameterRecord} support utilities.
 *
 * @since 12.0.1
 */
public final class RecordQueryParameters {

	private RecordQueryParameters() {
	}

	/**
	 * Get the query parameter names and values of given record, using the same naming rules of the
	 * {@link QueryParameterRecord} annotation. <code>null</code> and empty values are skipped.
	 * @param prefix Optional parameter names prefix (may be null)
	 * @param record The record (not null)
	 * @return The query parameter names and values
	 * @throws IllegalArgumentException If the record components cannot be read
	 */
	public static Map<String, List<Object>> getQueryParameters(String prefix, Record record) {
		if (record == null) {
			throw new IllegalArgumentException("The record must be not null");
		}
		final String namePrefix = (prefix != null) ? prefix.trim() : "";
		final Map<String, List<Object>> parameters = new LinkedHashMap<>();
		for (RecordComponent rc : record.getClass().getRecordComponents()) {
			final List<Object> values = getValues(readComponent(record, rc));
			if (!values.isEmpty()) {
				parameters.put(namePrefix + getName(record.getClass(), rc), values);
			}
		}
		return parameters;
	}

	private static String getName(Class<?> recordType, RecordComponent rc) {
		try {
			final QueryParameter annotation = recordType.getDeclaredField(rc.getName())
					.getAnnotation(QueryParameter.class);
			if (annotation != null && !annotation.value().isBlank()) {
				return annotation.value().trim();
			}
		} catch (NoSuchFieldException e) {
			// ignore
		}
		return rc.getName();
	}

	private static Object readComponent(Record record, RecordComponent rc) {
		try {
			final var accessor = rc.getAccessor();
			accessor.setAccessible(true);
			return accessor.invoke(record);
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to read record component [" + rc.getName() + "]", e);
		}
	}

	private static List<Object> getValues(Object value) {
		if (value == null) {
			return Collections.emptyList();
		}
		if (value instanceof Optional<?> optional) {
			return optional.<List<Object>>map(Collections::singletonList).orElse(Collections.emptyList());
		}
		if (value instanceof Collection<?> collection) {
			final List<Object> values = new ArrayList<>(collection.size());
			collection.stream().filter(v -> v != null).forEach(values::add);
			return values;
		}
		return Collections.singletonList(value);
	}

}
