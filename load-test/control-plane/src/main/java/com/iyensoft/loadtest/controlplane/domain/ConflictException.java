package com.iyensoft.loadtest.controlplane.domain;

/** The request is valid but conflicts with current state (duplicate key, illegal transition, safety rule). */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}
}
