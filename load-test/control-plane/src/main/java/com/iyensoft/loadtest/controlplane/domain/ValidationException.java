package com.iyensoft.loadtest.controlplane.domain;

import java.util.List;

/** Invalid input; carries every problem found so callers can fix them in one pass. */
public class ValidationException extends RuntimeException {

	private final List<String> errors;

	public ValidationException(String error) {
		this(List.of(error));
	}

	public ValidationException(List<String> errors) {
		super(String.join("; ", errors));
		this.errors = List.copyOf(errors);
	}

	public List<String> errors() {
		return errors;
	}

	public static void throwIfAny(List<String> errors) {
		if (!errors.isEmpty()) {
			throw new ValidationException(errors);
		}
	}
}
