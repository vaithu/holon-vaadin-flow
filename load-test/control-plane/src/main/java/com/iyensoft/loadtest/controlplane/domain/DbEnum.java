package com.iyensoft.loadtest.controlplane.domain;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Enum whose lowercase wire/database value differs from its constant name. */
public interface DbEnum {

	String value();

	static <E extends Enum<E> & DbEnum> E of(Class<E> type, String value) {
		for (E constant : type.getEnumConstants()) {
			if (constant.value().equals(value)) {
				return constant;
			}
		}
		throw new ValidationException("'%s' is not one of [%s]".formatted(value,
				Arrays.stream(type.getEnumConstants()).map(DbEnum::value).collect(Collectors.joining(", "))));
	}
}
