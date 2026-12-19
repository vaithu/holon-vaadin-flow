package com.iyensoft.loadtest.converter.vaadin;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.converter.ConversionOptions;
import com.iyensoft.loadtest.converter.ConversionRequest;
import com.iyensoft.loadtest.converter.ConversionResult;
import com.iyensoft.loadtest.converter.HarToK6Converter;
import com.iyensoft.loadtest.converter.vaadin.HarReader.Entry;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

/**
 * Open-source converter from a Vaadin Flow (Spring Security) HAR recording to a k6 script.
 * <p>
 * Requests are replayed in recorded order with redirects disabled. Session-specific values are correlated at
 * run time by the {@code vaadin-k6.js} runtime: Spring CSRF token, UI id, Vaadin security key, sync/client ids,
 * state-tree node ids and data-communicator item keys. Node ids are resolved by what the user saw (tag, label,
 * button text, ...; see {@link NodeModel}); a grid item whose column held a parameterised value is selected by
 * that value, other items by position.
 */
public final class VaadinHarConverter implements HarToK6Converter {

	public static final String ID = "open-vaadin";
	static final String RUNTIME_FILE = "vaadin-k6.js";

	private static final Pattern STATIC_RESOURCE = Pattern.compile(
			"(?i)^/(VAADIN/(build|static|themes)/|themes/|icons/|images/|frontend/)"
					+ "|\\.(js|mjs|css|map|png|jpe?g|gif|svg|ico|webp|woff2?|ttf|eot|webmanifest)$"
					+ "|^/offline\\.html$");
	private static final Set<String> USER_EVENTS = Set.of("click", "item-click", "item-double-click", "change",
			"dblclick", "keydown", "keyup", "keypress", "input", "submit", "login", "selected-items-changed");
	private static final Pattern MARKER = Pattern.compile("\"@@JS\\{(.*?)\\}@@\"");
	private static final Pattern COLUMN = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

	private final ObjectMapper mapper = JsonMapper.builder().build();

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String description() {
		return "Open-source Vaadin Flow HAR to k6 converter (Apache-2.0, no license key)";
	}

	@Override
	public ConversionResult convert(ConversionRequest request) throws IOException {
		ConversionOptions options = request.options();
		options.parameters().values().forEach(column -> {
			if (!COLUMN.matcher(column).matches()) {
				throw new IllegalArgumentException("Invalid data column name '" + column + "'");
			}
		});
		List<Entry> entries = HarReader.read(mapper, request.harFile());
		if (entries.isEmpty()) {
			throw new IOException("HAR contains no requests: " + request.harFile());
		}
		Generation gen = new Generation(options, entries.getFirst().origin());
		for (Entry entry : entries) {
			gen.accept(entry);
		}

		Files.createDirectories(request.outputDir());
		Path script = request.outputDir().resolve(request.scenarioName() + ".js");
		Files.writeString(script, gen.script(request), StandardCharsets.UTF_8);
		List<Path> support = new ArrayList<>();
		support.add(copyRuntime(request.outputDir()));
		if (gen.usesLogin) {
			Path users = request.outputDir().resolve(request.scenarioName() + "-users.csv");
			Files.writeString(users, "username\n" + csv(gen.recordedUsername) + "\n", StandardCharsets.UTF_8);
			support.add(users);
		}
		if (!gen.usedColumns.isEmpty()) {
			Path data = request.outputDir().resolve(request.scenarioName() + "-data.csv");
			List<String> columns = new ArrayList<>(gen.usedColumns.keySet());
			String header = String.join(",", columns);
			String row = String.join(",", columns.stream().map(c -> csv(gen.usedColumns.get(c))).toList());
			Files.writeString(data, header + "\n" + row + "\n", StandardCharsets.UTF_8);
			support.add(data);
		}
		return new ConversionResult(script, support, gen.replayed, gen.skipped, gen.warnings);
	}

	private Path copyRuntime(Path outputDir) throws IOException {
		Path target = outputDir.resolve(RUNTIME_FILE);
		try (InputStream in = VaadinHarConverter.class.getResourceAsStream(RUNTIME_FILE)) {
			if (in == null) {
				throw new IOException("Runtime resource missing: " + RUNTIME_FILE);
			}
			Files.write(target, in.readAllBytes());
		}
		return target;
	}

	private static String csv(String value) {
		if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
			return "\"" + value.replace("\"", "\"\"") + "\"";
		}
		return value;
	}

	/** State of one conversion: mirrors the run-time correlation over the recorded responses. */
	private final class Generation {

		private final ConversionOptions options;
		private final String origin;
		private final StringBuilder body = new StringBuilder();
		private final List<String> warnings = new ArrayList<>();
		private final Map<Integer, Map<String, Integer>> recordedKeys = new HashMap<>();
		private final Map<Integer, Map<String, JsonNode>> recordedItems = new HashMap<>();
		private final NodeModel model = new NodeModel();
		private final Set<Integer> unresolvedNodes = new LinkedHashSet<>();
		private final Map<String, String> usedColumns = new LinkedHashMap<>();
		private int replayed;
		private int skipped;
		private int step;
		private boolean newPageShown;
		private boolean usesLogin;
		private boolean usesExpectations;
		private boolean usesPassword;
		private String recordedUsername = "";

		Generation(ConversionOptions options, String origin) {
			this.options = options;
			this.origin = origin;
		}

		void accept(Entry entry) {
			if (!entry.origin().equals(origin)) {
				skipped++;
				return;
			}
			String path = entry.url().getRawPath();
			String vr = entry.query("v-r");
			if (vr == null && STATIC_RESOURCE.matcher(path).find()) {
				if (options.includeStaticResources() && "GET".equals(entry.method())) {
					emitGet(entry, entry.status() == 304 ? 200 : entry.status());
				} else {
					skipped++;
				}
				return;
			}
			if (vr != null) {
				switch (vr) {
					case "init" -> emitInit(entry);
					case "uidl" -> emitUidl(entry);
					case "heartbeat" -> emitHeartbeat(entry);
					default -> unsupported(entry, "Vaadin request type v-r=" + vr);
				}
				return;
			}
			if (path.startsWith("/VAADIN/dynamic/")) {
				unsupported(entry, "session-bound dynamic resource");
				return;
			}
			if ("GET".equals(entry.method())) {
				emitGet(entry, entry.status());
			} else if ("POST".equals(entry.method())
					&& entry.requestMimeType().toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) {
				emitFormPost(entry);
			} else {
				unsupported(entry, entry.method() + " " + entry.requestMimeType());
			}
		}

		private void unsupported(Entry entry, String what) {
			skipped++;
			warnings.add("Request #" + entry.index() + " not replayed (" + what + "): " + entry.method() + " "
					+ entry.pathAndQuery());
		}

		private String name(String detail) {
			step++;
			return String.format(Locale.ROOT, "%02d %s", step, detail);
		}

		private void emitGet(Entry entry, int expectedStatus) {
			replayed++;
			boolean html = entry.responseMimeType().toLowerCase(Locale.ROOT).startsWith("text/html");
			String method = html ? "document" : "get";
			line("s.%s(%s, %d, %s);", method, js(entry.pathAndQuery()), expectedStatus,
					js(name("GET " + truncate(entry.url().getRawPath()))));
		}

		private void emitInit(Entry entry) {
			replayed++;
			recordedKeys.clear();
			recordedItems.clear();
			model.reset();
			JsonNode uidl = parse(entry.responseBody()).path("appConfig").path("uidl");
			if (uidl.isMissingNode()) {
				warnings.add("Request #" + entry.index() + ": init response has no appConfig.uidl");
			}
			model.apply(uidl);
			collectKeys(uidl);
			line("s.init(%s, %s);", js(entry.pathAndQuery()), js(name("init /" + entry.query("location"))));
		}

		private void emitHeartbeat(Entry entry) {
			replayed++;
			line("s.heartbeat(%s, %s);", js(entry.url().getRawPath()), js(name("heartbeat")));
		}

		private void emitUidl(Entry entry) {
			replayed++;
			JsonNode request = parse(entry.requestBody());
			JsonNode rpc = request.path("rpc");
			if (!rpc.isArray()) {
				warnings.add("Request #" + entry.index() + ": UIDL request without rpc array");
				rpc = mapper.createArrayNode();
			}
			ArrayNode rewritten = (ArrayNode) rpc.deepCopy();
			List<String> labels = new ArrayList<>();
			boolean userAction = false;
			boolean navigation = false;
			for (JsonNode node : rewritten) {
				if (!(node instanceof ObjectNode invocation)) {
					continue;
				}
				String type = invocation.path("type").asString();
				int target = invocation.path("node").asInt(-1);
				String targetJs = nodeExpression(entry, target);
				replaceNodeReferences(entry, invocation);
				switch (type) {
					case "mSync" -> {
						userAction = true;
						labels.add("sync " + invocation.path("property").asString());
						JsonNode value = invocation.path("value");
						if (value.isString() && model.isPasswordField(target)) {
							invocation.set("value", new StringNode("@@JS{PASSWORD}@@"));
							usesPassword = true;
						} else if (value.isString() && !"filter".equals(invocation.path("property").asString())
								&& isRecordedKey(target, value.asString())) {
							// e.g. a ComboBox selection syncs the selected item's data-communicator key
							invocation.set("value", itemKey(entry, target, targetJs, value.asString()));
						} else if (value.isString()) {
							invocation.set("value", parameter(value.asString()));
						}
					}
					case "event" -> {
						String event = invocation.path("event").asString();
						labels.add(event);
						userAction |= USER_EVENTS.contains(event);
						navigation |= "ui-navigate".equals(event);
						if (invocation.path("data") instanceof ObjectNode data) {
							for (String field : new ArrayList<>(data.propertyNames())) {
								String lower = field.toLowerCase(Locale.ROOT);
								if (field.endsWith("itemKey") && data.path(field).isString()) {
									data.set(field, itemKey(entry, target, targetJs, data.path(field).asString()));
								} else if (lower.endsWith("password") && data.path(field).isString()) {
									data.set(field, new StringNode("@@JS{PASSWORD}@@"));
									usesPassword = true;
								} else if (lower.endsWith("username") && data.path(field).isString()) {
									recordedUsername = data.path(field).asString();
									data.set(field, new StringNode("@@JS{user.username}@@"));
									usesLogin = true;
								}
							}
						}
					}
					case "publishedEventHandler" -> {
						String method = invocation.path("templateEventMethodName").asString();
						labels.add(method);
						if (invocation.path("templateEventMethodArgs") instanceof ArrayNode args) {
							for (int i = 0; i < args.size(); i++) {
								if (args.get(i).isString() && isRecordedKey(target, args.get(i).asString())) {
									args.set(i, itemKey(entry, target, targetJs, args.get(i).asString()));
								} else if (args.get(i).isString()) {
									// e.g. the ComboBox filter passed to setViewportRange
									args.set(i, parameter(args.get(i).asString()));
								}
							}
						}
					}
					default -> labels.add(type);
				}
			}
			if (userAction) {
				think();
			}
			String rpcJs = MARKER.matcher(mapper.writeValueAsString(rewritten))
					.replaceAll(m -> Matcher.quoteReplacement(unescape(m.group(1))));
			boolean endsSession = entry.responseBody().isEmpty() || entry.responseBody().contains("\"sessionExpired\":true");
			List<String> expected = options.expectedTexts().stream()
					.filter(t -> entry.responseBody().contains(js(t).substring(1, js(t).length() - 1)))
					.toList();
			usesExpectations |= !expected.isEmpty();
			String extra = "";
			if (endsSession || !expected.isEmpty()) {
				extra = ", { endsSession: " + endsSession + ", expect: " + mapper.writeValueAsString(expected) + " }";
			}
			line("s.uidl(%s, %s, %s%s);", js(entry.url().getRawPath()), rpcJs,
					js(name("uidl " + truncate(String.join(",", new LinkedHashSet<>(labels))))), extra);
			JsonNode response = parse(entry.responseBody());
			model.apply(response);
			collectKeys(response);
			if (navigation) {
				newPageShown = true;
			}
		}

		private void emitFormPost(Entry entry) {
			replayed++;
			List<String> fields = new ArrayList<>();
			boolean login = false;
			for (String pair : entry.requestBody().split("&")) {
				if (pair.isEmpty()) {
					continue;
				}
				int eq = pair.indexOf('=');
				String key = decode(eq < 0 ? pair : pair.substring(0, eq));
				String value = eq < 0 ? "" : decode(pair.substring(eq + 1));
				String expression;
				if (key.equals("_csrf")) {
					expression = "s.csrf";
				} else if (key.equals(options.usernameField())) {
					expression = "user.username";
					recordedUsername = value;
				} else if (key.equals(options.passwordField())) {
					expression = "PASSWORD";
					login = true;
				} else if (options.parameters().containsKey(value)) {
					expression = column(value);
				} else {
					expression = js(value);
				}
				fields.add(js(key) + ": " + expression);
			}
			usesLogin |= login;
			think();
			line("s.formPost(%s, { %s }, %d, %s%s);", js(entry.pathAndQuery()), String.join(", ", fields),
					entry.status(), js(name("POST " + truncate(entry.url().getRawPath()))), login ? ", true" : "");
		}

		private void think() {
			line("s.think(%s);", js(newPageShown ? "page" : "action"));
			newPageShown = false;
		}

		private JsonNode parameter(String recorded) {
			return options.parameters().containsKey(recorded) ? new StringNode("@@JS{" + column(recorded) + "}@@")
					: new StringNode(recorded);
		}

		private String column(String recorded) {
			String column = options.parameters().get(recorded);
			usedColumns.putIfAbsent(column, recorded);
			return "row." + column;
		}

		private boolean isRecordedKey(int node, String key) {
			return recordedKeys.getOrDefault(node, Map.of()).containsKey(key);
		}

		/**
		 * Item keys are session specific. When the recorded item showed a parameterised value (e.g. the searched
		 * customer name) it is found by that value at run time, otherwise by its position in the component data.
		 */
		private JsonNode itemKey(Entry entry, int node, String nodeJs, String key) {
			Integer position = recordedKeys.getOrDefault(node, Map.of()).get(key);
			if (position == null) {
				warnings.add("Request #" + entry.index() + ": item key '" + key + "' of node " + node
						+ " was not sent by the server earlier; replayed literally");
				return new StringNode(key);
			}
			JsonNode item = recordedItems.getOrDefault(node, Map.of()).get(key);
			if (item != null) {
				for (String field : item.propertyNames()) {
					JsonNode v = item.get(field);
					if (!"key".equals(field) && v.isString() && options.parameters().containsKey(v.asString())) {
						return new StringNode("@@JS{s.keyWhere(" + nodeJs + ", " + js(field) + ", "
								+ column(v.asString()) + ")}@@");
					}
				}
			}
			return new StringNode("@@JS{s.key(" + nodeJs + ", " + position + ")}@@");
		}

		/** Run-time expression for a state-tree node id; the UI root (1) is the same in every session. */
		private String nodeExpression(Entry entry, int id) {
			if (id <= 1) {
				return Integer.toString(id);
			}
			NodeModel.Locator l = model.locate(id, this::usableLocatorValue);
			if (l == null) {
				if (unresolvedNodes.add(id)) {
					warnings.add("Request #" + entry.index() + ": node " + id
							+ " is unknown in the recorded responses; its id is replayed literally");
				}
				return Integer.toString(id);
			}
			return "s.node(" + js(l.tag()) + ", " + js(l.by()) + ", " + js(l.value()) + ", " + l.nth() + ")";
		}

		/** A value that changes per data row or user cannot identify a component. */
		private boolean usableLocatorValue(String value) {
			if (!recordedUsername.isEmpty() && value.contains(recordedUsername)) {
				return false;
			}
			return options.parameters().keySet().stream().noneMatch(value::contains);
		}

		/** Rewrites the invocation's target node and any {@code {"@v-node": n}} argument. */
		private void replaceNodeReferences(Entry entry, ObjectNode invocation) {
			if (invocation.path("node").isNumber()) {
				int id = invocation.path("node").asInt();
				if (id > 1) {
					invocation.set("node", new StringNode("@@JS{" + nodeExpression(entry, id) + "}@@"));
				}
			}
			for (String field : List.of("data", "templateEventMethodArgs", "value")) {
				rewriteNodeRefs(entry, invocation.get(field));
			}
		}

		private void rewriteNodeRefs(Entry entry, JsonNode json) {
			if (json instanceof ObjectNode object) {
				JsonNode ref = object.get("@v-node");
				if (ref != null && ref.isNumber() && ref.asInt() > 1) {
					object.set("@v-node", new StringNode("@@JS{" + nodeExpression(entry, ref.asInt()) + "}@@"));
				}
				for (String field : new ArrayList<>(object.propertyNames())) {
					if (!"@v-node".equals(field)) {
						rewriteNodeRefs(entry, object.get(field));
					}
				}
			} else if (json instanceof ArrayNode array) {
				array.forEach(child -> rewriteNodeRefs(entry, child));
			}
		}

		/** Same rules as VaadinSession.collectKeys in vaadin-k6.js. */
		private void collectKeys(JsonNode message) {
			for (JsonNode call : message.path("execute")) {
				if (!call.isArray() || call.size() < 4) {
					continue;
				}
				JsonNode script = call.get(call.size() - 1);
				if (!script.isString() || !script.asString().contains("$connector.set(")) {
					continue;
				}
				JsonNode target = call.get(0).path("@v-node");
				JsonNode index = call.get(1);
				JsonNode items = call.get(2);
				if (!target.isNumber() || !index.isNumber() || !items.isArray()) {
					continue;
				}
				Map<String, Integer> keys = recordedKeys.computeIfAbsent(target.asInt(), n -> new HashMap<>());
				Map<String, JsonNode> byKey = recordedItems.computeIfAbsent(target.asInt(), n -> new HashMap<>());
				for (int i = 0; i < items.size(); i++) {
					JsonNode key = items.get(i).path("key");
					if (key.isString()) {
						keys.put(key.asString(), index.asInt() + i);
						byKey.put(key.asString(), items.get(i));
					}
				}
			}
		}

		private JsonNode parse(String json) {
			if (json == null || json.isBlank()) {
				return mapper.createObjectNode();
			}
			String text = json.startsWith("for(;;);") ? json.substring(8) : json;
			JsonNode node = mapper.readTree(text);
			return node.isArray() && !node.isEmpty() ? node.get(0) : node;
		}

		private void line(String format, Object... args) {
			body.append("\t").append(String.format(Locale.ROOT, format, args)).append("\n");
		}

		String script(ConversionRequest request) {
			StringBuilder out = new StringBuilder();
			out.append("// Generated by the ").append(ID).append(" converter from ")
					.append(request.harFile().getFileName()).append(".\n");
			out.append("// Components are located by tag and visible label or text; review the script before use.\n");
			out.append("import { SharedArray } from 'k6/data';\n");
			out.append("import exec from 'k6/execution';\n");
			out.append("import { VaadinSession, forTenant, parseCsv } from './").append(RUNTIME_FILE).append("';\n\n");
			out.append("const SCENARIO = ").append(js(request.scenarioName())).append(";\n");
			out.append("const BASE_URL = __ENV.BASE_URL || ").append(js(origin)).append(";\n");
			if (usesLogin || usesPassword) {
				out.append("const PASSWORD = __ENV.").append(options.passwordEnv()).append(";\n");
			}
			if (usesLogin) {
				out.append("const users = new SharedArray(SCENARIO + ':users', () => parseCsv(open(__ENV.USERS_CSV || ")
						.append(js("./" + request.scenarioName() + "-users.csv")).append(")));\n");
			}
			if (!usedColumns.isEmpty()) {
				out.append("const data = new SharedArray(SCENARIO + ':data', () => parseCsv(open(__ENV.DATA_CSV || ")
						.append(js("./" + request.scenarioName() + "-data.csv")).append(")));\n");
			}
			out.append("""

					export const options = {
						scenarios: { [SCENARIO]: scenario() },
						thresholds: { checks: ['rate>0.99'], vaadin_uidl_ok: ['rate>0.99']%s },
						summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
					};

					function scenario() {
						const vus = Number(__ENV.VUS || 1);
						if (__ENV.DURATION) {
							return {
								executor: 'ramping-vus',
								startVUs: 0,
								stages: [
									{ duration: __ENV.RAMP_UP || '30s', target: vus },
									{ duration: __ENV.DURATION, target: vus },
									{ duration: __ENV.RAMP_DOWN || '10s', target: 0 },
								],
								gracefulRampDown: '60s',
							};
						}
						return { executor: 'per-vu-iterations', vus, iterations: Number(__ENV.ITERATIONS || 1), maxDuration: __ENV.MAX_DURATION || '30m' };
					}

					""".formatted(usesExpectations ? ", business_outcome_ok: ['rate>0.99']" : ""));
			if (usesLogin || usesPassword) {
				out.append("export function setup() {\n\tif (!PASSWORD) {\n\t\tthrow new Error('Set the ")
						.append(options.passwordEnv()).append(" environment variable (-e ")
						.append(options.passwordEnv()).append("=...)');\n\t}\n}\n\n");
			}
			out.append("export default function () {\n");
			if (usesLogin) {
				out.append("\tconst tenantUsers = forTenant('users', users);\n");
				out.append("\tconst user = tenantUsers[(exec.vu.idInTest - 1) % tenantUsers.length];\n");
			}
			if (!usedColumns.isEmpty()) {
				out.append("\tconst tenantData = forTenant('data', data);\n");
				out.append("\tconst row = tenantData[exec.scenario.iterationInTest % tenantData.length];\n");
			}
			out.append("\tconst s = new VaadinSession(BASE_URL);\n");
			out.append(body);
			out.append("}\n");
			return out.toString();
		}
	}

	private String js(String value) {
		return mapper.writeValueAsString(value);
	}

	/** Reverses the JSON string escaping applied to a marker expression. */
	private String unescape(String escaped) {
		return mapper.readValue("\"" + escaped + "\"", String.class);
	}

	private static String decode(String value) {
		return URLDecoder.decode(value, StandardCharsets.UTF_8);
	}

	private static String truncate(String value) {
		return value.length() <= 60 ? value : value.substring(0, 57) + "...";
	}
}
