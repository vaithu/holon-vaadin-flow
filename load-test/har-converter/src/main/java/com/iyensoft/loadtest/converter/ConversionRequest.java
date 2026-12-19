package com.iyensoft.loadtest.converter;

import java.nio.file.Path;
import java.util.Objects;

/**
 * @param harFile      recorded HAR file
 * @param outputDir    directory that receives the generated script and its support files
 * @param scenarioName base name for generated files, e.g. {@code customer-edit}
 * @param options      conversion options
 */
public record ConversionRequest(Path harFile, Path outputDir, String scenarioName, ConversionOptions options) {

	public ConversionRequest {
		Objects.requireNonNull(harFile, "harFile");
		Objects.requireNonNull(outputDir, "outputDir");
		Objects.requireNonNull(scenarioName, "scenarioName");
		options = options == null ? ConversionOptions.defaults() : options;
	}
}
