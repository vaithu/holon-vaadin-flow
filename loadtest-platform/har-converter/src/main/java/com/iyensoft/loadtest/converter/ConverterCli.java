package com.iyensoft.loadtest.converter;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.iyensoft.loadtest.converter.vaadin.HarScrubber;
import com.iyensoft.loadtest.converter.vaadin.VaadinHarConverter;

/**
 * Command line entry point.
 *
 * <pre>
 * java -jar har-converter-cli.jar --har rec.har --out k6 --name customer-edit \
 *      [--converter open-vaadin] [--param "Customer 00042=search"] [--password-env CRM_TEST_PASSWORD] \
 *      [--expect-text "Customer saved"] [--include-static] [--scrub-to clean.har]
 * </pre>
 * {@code --scrub-to} first writes a copy of the HAR without cookies, credentials and session secrets and then
 * converts that copy; without {@code --out} it only scrubs.
 */
public final class ConverterCli {

	private ConverterCli() {
	}

	public static void main(String[] args) throws Exception {
		Path har = null;
		Path out = null;
		Path scrubTo = null;
		String name = null;
		String converterId = VaadinHarConverter.ID;
		Map<String, String> parameters = new LinkedHashMap<>();
		List<String> expectedTexts = new ArrayList<>();
		ConversionOptions options = ConversionOptions.defaults();
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			switch (arg) {
				case "--har" -> har = Path.of(value(args, ++i, arg));
				case "--out" -> out = Path.of(value(args, ++i, arg));
				case "--scrub-to" -> scrubTo = Path.of(value(args, ++i, arg));
				case "--name" -> name = value(args, ++i, arg);
				case "--converter" -> converterId = value(args, ++i, arg);
				case "--password-env" -> options = options.withPasswordEnv(value(args, ++i, arg));
				case "--include-static" -> options = options.withIncludeStaticResources(true);
				case "--expect-text" -> expectedTexts.add(value(args, ++i, arg));
				case "--param" -> {
					String mapping = value(args, ++i, arg);
					int eq = mapping.lastIndexOf('=');
					if (eq <= 0) {
						throw new IllegalArgumentException("--param expects <recorded value>=<column>: " + mapping);
					}
					parameters.put(mapping.substring(0, eq), mapping.substring(eq + 1));
				}
				case "--list" -> {
					Converters.available().forEach(c -> System.out.println(c.id() + "\t" + c.description()));
					return;
				}
				default -> throw new IllegalArgumentException("Unknown argument: " + arg);
			}
		}
		if (har != null && scrubTo != null) {
			try (InputStream in = Files.newInputStream(har); OutputStream o = Files.newOutputStream(scrubTo)) {
				HarScrubber.Report r = new HarScrubber().scrub(in, o);
				System.out.println("Scrubbed: " + scrubTo + " (" + r.headersRemoved() + " headers, "
						+ r.cookiesRemoved() + " cookies removed, " + r.valuesRedacted() + " values redacted)");
			}
			har = scrubTo;
			if (out == null) {
				return;
			}
		}
		if (har == null || out == null) {
			System.err.println("Usage: --har <file.har> --out <dir> [--name <scenario>] [--converter <id>]"
					+ " [--param <recorded>=<column>]... [--expect-text <text>]... [--password-env <VAR>]"
					+ " [--include-static] [--scrub-to <clean.har>] | --list");
			System.exit(2);
			return;
		}
		if (name == null) {
			name = har.getFileName().toString().replaceFirst("\\.har$", "");
		}
		ConversionResult result = Converters.byId(converterId)
				.convert(new ConversionRequest(har, out, name,
						options.withParameters(parameters).withExpectedTexts(expectedTexts)));
		System.out.println("Script:   " + result.script());
		result.supportFiles().forEach(f -> System.out.println("Support:  " + f));
		System.out.println("Replayed: " + result.replayedRequests() + " requests, skipped: " + result.skippedRequests());
		result.warnings().forEach(w -> System.out.println("WARNING:  " + w));
	}

	private static String value(String[] args, int index, String option) {
		if (index >= args.length) {
			throw new IllegalArgumentException(option + " requires a value");
		}
		return args[index];
	}
}
