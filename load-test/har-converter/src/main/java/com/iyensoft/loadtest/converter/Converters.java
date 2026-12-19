package com.iyensoft.loadtest.converter;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;
import java.util.ServiceLoader;

/** Looks up {@link HarToK6Converter} implementations registered through {@link ServiceLoader}. */
public final class Converters {

	/** Build version of this library, e.g. {@code 0.1.0-SNAPSHOT}; {@code unknown} outside a Maven build. */
	public static final String BUILD_VERSION = loadVersion();

	private Converters() {
	}

	private static String loadVersion() {
		try (InputStream in = Converters.class.getResourceAsStream("build.properties")) {
			if (in == null) {
				return "unknown";
			}
			Properties p = new Properties();
			p.load(in);
			return p.getProperty("version", "unknown");
		}
		catch (IOException e) {
			return "unknown";
		}
	}

	public static List<HarToK6Converter> available() {
		return ServiceLoader.load(HarToK6Converter.class).stream().map(ServiceLoader.Provider::get).toList();
	}

	public static HarToK6Converter byId(String id) {
		return available().stream()
				.filter(c -> c.id().equals(id))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown converter '" + id + "'. Available: "
						+ available().stream().map(HarToK6Converter::id).toList()));
	}
}
