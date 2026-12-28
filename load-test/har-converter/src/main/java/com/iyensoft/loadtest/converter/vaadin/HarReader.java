package com.iyensoft.loadtest.converter.vaadin;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Minimal HAR 1.2 reader that keeps only what the converter needs. */
final class HarReader {

	record Entry(int index, String method, URI url, String requestMimeType, String requestBody, int status,
			String responseMimeType, String responseBody, Map<String, String> responseHeaders) {

		String pathAndQuery() {
			String path = url.getRawPath() == null || url.getRawPath().isEmpty() ? "/" : url.getRawPath();
			return url.getRawQuery() == null ? path : path + "?" + url.getRawQuery();
		}

		String origin() {
			return url.getScheme() + "://" + url.getRawAuthority();
		}

		String query(String name) {
			String query = url.getRawQuery();
			if (query == null) {
				return null;
			}
			for (String part : query.split("&")) {
				int eq = part.indexOf('=');
				String key = eq < 0 ? part : part.substring(0, eq);
				if (key.equals(name)) {
					return eq < 0 ? "" : part.substring(eq + 1);
				}
			}
			return null;
		}
	}

	private HarReader() {
	}

	static List<Entry> read(ObjectMapper mapper, Path harFile) throws IOException {
		JsonNode root;
		try (InputStream in = Files.newInputStream(harFile)) {
			root = mapper.readTree(in);
		}
		JsonNode entries = root.path("log").path("entries");
		if (!entries.isArray()) {
			throw new IOException("Not a HAR file (log.entries missing): " + harFile);
		}
		List<Entry> result = new ArrayList<>();
		int index = 0;
		for (JsonNode entry : entries) {
			JsonNode request = entry.path("request");
			JsonNode response = entry.path("response");
			JsonNode content = response.path("content");
			Map<String, String> headers = new LinkedHashMap<>();
			for (JsonNode header : response.path("headers")) {
				headers.put(text(header.path("name")).toLowerCase(Locale.ROOT), text(header.path("value")));
			}
			String body = text(content.path("text"));
			if (!body.isEmpty() && "base64".equals(text(content.path("encoding")))) {
				body = new String(Base64.getDecoder().decode(body), StandardCharsets.UTF_8);
			}
			result.add(new Entry(index++, text(request.path("method")), URI.create(text(request.path("url"))),
					text(request.path("postData").path("mimeType")), text(request.path("postData").path("text")),
					response.path("status").asInt(), text(content.path("mimeType")), body, headers));
		}
		return result;
	}

	private static String text(JsonNode node) {
		return node == null || node.isMissingNode() || node.isNull() ? "" : node.asString();
	}
}
