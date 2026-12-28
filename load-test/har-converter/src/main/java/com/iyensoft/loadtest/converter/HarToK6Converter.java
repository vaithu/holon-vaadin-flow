package com.iyensoft.loadtest.converter;

import java.io.IOException;

/**
 * Converts a browser HAR recording into a runnable k6 script. Implementations are discovered with
 * {@link java.util.ServiceLoader}, so alternative converters (for example the licensed Vaadin TestBench
 * converter) can be plugged in without changing callers.
 */
public interface HarToK6Converter {

	/** Stable identifier used to select the converter, e.g. {@code open-vaadin}. */
	String id();

	String description();

	/** Version recorded with every scenario version this converter produces (provenance, reproducibility). */
	default String version() {
		return Converters.BUILD_VERSION;
	}

	ConversionResult convert(ConversionRequest request) throws IOException;
}
