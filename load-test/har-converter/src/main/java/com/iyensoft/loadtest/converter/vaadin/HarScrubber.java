package com.iyensoft.loadtest.converter.vaadin;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

/**
 * Removes credentials and session secrets from a HAR recording before it is stored or shared (spec section 13):
 * cookies, authentication and CSRF headers, sensitive query and form values, Vaadin password-field values and
 * login event passwords. The result still converts: the converter takes passwords from an environment variable
 * and correlates session values at run time.
 */
public final class HarScrubber {

	public static final String REDACTED = "REDACTED";

	/** Names whose values are secrets; same intent as the control plane's SecretScanner. */
	private static final Pattern SENSITIVE = Pattern.compile(
			"(?i).*(passw|passwd|pwd|secret|token|api[-_]?key|cookie|authorization|jsessionid|session[-_]?id|csrf|xsrf).*");

	public record Report(int headersRemoved, int cookiesRemoved, int valuesRedacted) {
	}

	private final ObjectMapper mapper = JsonMapper.builder().build();

	/** Reads a HAR, writes the scrubbed HAR and reports what was removed. */
	public Report scrub(InputStream har, OutputStream out) throws IOException {
		JsonNode root = mapper.readTree(har);
		JsonNode entries = root.path("log").path("entries");
		if (!entries.isArray()) {
			throw new IOException("Not a HAR file (log.entries missing)");
		}
		Counter c = new Counter();
		NodeModel model = new NodeModel();
		for (JsonNode entry : entries) {
			if (entry instanceof ObjectNode e) {
				scrubEntry(e, model, c);
			}
		}
		mapper.writeValue(out, root);
		return new Report(c.headers, c.cookies, c.values);
	}

	private static final class Counter {
		int headers;
		int cookies;
		int values;
	}

	private void scrubEntry(ObjectNode entry, NodeModel model, Counter c) {
		JsonNode request = entry.path("request");
		JsonNode response = entry.path("response");
		if (request instanceof ObjectNode req) {
			c.headers += removeHeaders(req);
			c.cookies += clearCookies(req);
			scrubUrl(req, c);
			if (req.path("queryString") instanceof ArrayNode qs) {
				c.values += redactParams(qs);
			}
			if (req.path("postData") instanceof ObjectNode post) {
				scrubPostData(post, req.path("url").asString(""), model, c);
			}
		}
		if (response instanceof ObjectNode res) {
			c.headers += removeHeaders(res);
			c.cookies += clearCookies(res);
			trackNodes(request.path("url").asString(""), res, model);
		}
	}

	private static int removeHeaders(ObjectNode message) {
		if (!(message.path("headers") instanceof ArrayNode headers)) {
			return 0;
		}
		int removed = 0;
		for (int i = headers.size() - 1; i >= 0; i--) {
			String name = headers.get(i).path("name").asString("").toLowerCase(Locale.ROOT);
			if (SENSITIVE.matcher(name).matches() || name.equals("set-cookie2")) {
				headers.remove(i);
				removed++;
			}
		}
		return removed;
	}

	private static int clearCookies(ObjectNode message) {
		if (message.path("cookies") instanceof ArrayNode cookies && !cookies.isEmpty()) {
			int n = cookies.size();
			cookies.removeAll();
			return n;
		}
		return 0;
	}

	private static int redactParams(ArrayNode params) {
		int redacted = 0;
		for (JsonNode p : params) {
			if (p instanceof ObjectNode param && SENSITIVE.matcher(param.path("name").asString("")).matches()
					&& !REDACTED.equals(param.path("value").asString(""))) {
				param.put("value", REDACTED);
				redacted++;
			}
		}
		return redacted;
	}

	private static void scrubUrl(ObjectNode request, Counter c) {
		String url = request.path("url").asString("");
		int q = url.indexOf('?');
		if (q < 0) {
			return;
		}
		int[] count = new int[1];
		String query = redactUrlEncoded(url.substring(q + 1), count);
		if (count[0] > 0) {
			request.put("url", url.substring(0, q + 1) + query);
			c.values += count[0];
		}
	}

	/** Redacts sensitive fields of an application/x-www-form-urlencoded string, keeping field order. */
	static String redactUrlEncoded(String encoded, int[] count) {
		List<String> parts = new ArrayList<>();
		for (String pair : encoded.split("&", -1)) {
			int eq = pair.indexOf('=');
			String name = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
			if (eq >= 0 && SENSITIVE.matcher(name).matches() && !pair.substring(eq + 1).equals(REDACTED)) {
				parts.add(pair.substring(0, eq + 1) + URLEncoder.encode(REDACTED, StandardCharsets.UTF_8));
				count[0]++;
			} else {
				parts.add(pair);
			}
		}
		return String.join("&", parts);
	}

	private void scrubPostData(ObjectNode post, String url, NodeModel model, Counter c) {
		if (post.path("params") instanceof ArrayNode params) {
			c.values += redactParams(params);
		}
		String text = post.path("text").asString("");
		if (text.isEmpty()) {
			return;
		}
		String mime = post.path("mimeType").asString("").toLowerCase(Locale.ROOT);
		if (mime.startsWith("application/x-www-form-urlencoded")) {
			int[] count = new int[1];
			String redacted = redactUrlEncoded(text, count);
			if (count[0] > 0) {
				post.put("text", redacted);
				c.values += count[0];
			}
		} else if (url.contains("v-r=uidl") && mime.contains("json")) {
			JsonNode body = parse(text);
			if (body instanceof ObjectNode uidl && scrubUidl(uidl, model, c)) {
				post.put("text", mapper.writeValueAsString(uidl));
			}
		}
	}

	/** Password-field values and login-event passwords in UIDL requests. */
	private static boolean scrubUidl(ObjectNode uidl, NodeModel model, Counter c) {
		boolean changed = false;
		for (JsonNode rpc : uidl.path("rpc")) {
			if (!(rpc instanceof ObjectNode invocation)) {
				continue;
			}
			String type = invocation.path("type").asString("");
			if ("mSync".equals(type) && invocation.path("value").isString()
					&& model.isPasswordField(invocation.path("node").asInt(-1))
					&& !REDACTED.equals(invocation.path("value").asString())) {
				invocation.set("value", new StringNode(REDACTED));
				c.values++;
				changed = true;
			}
			if ("event".equals(type) && invocation.path("data") instanceof ObjectNode data) {
				for (String field : new ArrayList<>(data.propertyNames())) {
					String name = field.toLowerCase(Locale.ROOT);
					if (SENSITIVE.matcher(name).matches() && !name.contains("csrf") && data.path(field).isString()
							&& !REDACTED.equals(data.path(field).asString())) {
						data.set(field, new StringNode(REDACTED));
						c.values++;
						changed = true;
					}
				}
			}
		}
		return changed;
	}

	private void trackNodes(String url, ObjectNode response, NodeModel model) {
		boolean init = url.contains("v-r=init");
		if (!init && !url.contains("v-r=uidl")) {
			return;
		}
		JsonNode content = response.path("content");
		String text = content.path("text").asString("");
		if (text.isEmpty()) {
			return;
		}
		if ("base64".equals(content.path("encoding").asString(""))) {
			text = new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8);
		}
		JsonNode body = parse(text);
		if (init) {
			model.reset();
			model.apply(body.path("appConfig").path("uidl"));
		} else {
			model.apply(body);
		}
	}

	private JsonNode parse(String json) {
		try {
			String text = json.startsWith("for(;;);") ? json.substring(8) : json;
			JsonNode node = mapper.readTree(text);
			return node.isArray() && !node.isEmpty() ? node.get(0) : node;
		} catch (RuntimeException e) {
			return mapper.createObjectNode();
		}
	}
}
