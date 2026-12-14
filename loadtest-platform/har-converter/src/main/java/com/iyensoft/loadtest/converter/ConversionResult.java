package com.iyensoft.loadtest.converter;

import java.nio.file.Path;
import java.util.List;

/**
 * @param script           generated k6 entry script
 * @param supportFiles     other generated files (runtime library, CSV templates)
 * @param replayedRequests number of HAR requests replayed by the script
 * @param skippedRequests  number of HAR requests deliberately left out (static resources, other origins)
 * @param warnings         things a person must review before trusting the script
 */
public record ConversionResult(Path script, List<Path> supportFiles, int replayedRequests, int skippedRequests,
		List<String> warnings) {

	public ConversionResult {
		supportFiles = List.copyOf(supportFiles);
		warnings = List.copyOf(warnings);
	}
}
