package com.iyensoft.loadtest.converter.vaadin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import tools.jackson.databind.JsonNode;

/**
 * Client-side mirror of the Vaadin Flow state tree, built from the {@code changes} of init and UIDL responses.
 * <p>
 * Node ids depend on how many components a session created before, so replaying a recorded id is fragile.
 * This model describes a node by what the user saw instead: tag plus attribute {@code id}, {@code label}, child
 * text, {@code headerTitle} or {@code placeholder}, and the position among equally described nodes. The
 * {@code VaadinSession.node()} function in {@code vaadin-k6.js} applies exactly the same rules at run time.
 */
final class NodeModel {

	/** How a node is found again: {@code by} is null when only the tag (and position) identifies it. */
	record Locator(String tag, String by, String value, int nth) {
	}

	/** Describing properties, in order of preference. Keep in sync with LOCATOR_KEYS in vaadin-k6.js. */
	static final List<String> LOCATOR_KEYS = List.of("id", "label", "text", "headerTitle", "placeholder");

	private static final int FEATURE_TAG = 0;
	private static final int FEATURE_PROPERTIES = 1;
	private static final int FEATURE_CHILDREN = 2;
	private static final int FEATURE_ATTRIBUTES = 3;
	private static final int FEATURE_TEXT = 7;

	private static final class Node {
		final int id;
		String tag;
		String text;
		final Map<String, String> described = new HashMap<>();
		final List<Integer> children = new ArrayList<>();

		Node(int id) {
			this.id = id;
		}
	}

	private final Map<Integer, Node> nodes = new HashMap<>();

	void reset() {
		nodes.clear();
	}

	boolean isPasswordField(int id) {
		Node n = nodes.get(id);
		return n != null && "vaadin-password-field".equals(n.tag);
	}

	void apply(JsonNode message) {
		for (JsonNode change : message.path("changes")) {
			if (!change.path("node").isNumber()) {
				continue;
			}
			int id = change.path("node").asInt();
			String type = change.path("type").asString("");
			if ("detach".equals(type)) {
				nodes.remove(id);
				continue;
			}
			Node n = nodes.computeIfAbsent(id, Node::new);
			int feature = change.path("feat").asInt(-1);
			switch (type) {
				case "put" -> put(n, feature, change.path("key").asString(""), change.path("value"));
				case "remove" -> {
					if (feature == FEATURE_PROPERTIES || feature == FEATURE_ATTRIBUTES) {
						n.described.remove(describedKey(feature, change.path("key").asString("")));
					}
				}
				case "splice" -> {
					if (feature == FEATURE_CHILDREN) {
						splice(n, change);
					}
				}
				case "clear" -> {
					if (feature == FEATURE_CHILDREN) {
						n.children.clear();
					}
				}
				default -> {
					// attach and other features carry nothing a locator uses
				}
			}
		}
	}

	private static void put(Node n, int feature, String key, JsonNode value) {
		if (feature == FEATURE_TAG && "tag".equals(key)) {
			n.tag = value.asString(null);
		} else if (feature == FEATURE_TEXT && "text".equals(key)) {
			n.text = value.isString() ? value.asString() : null;
		} else if (feature == FEATURE_PROPERTIES || feature == FEATURE_ATTRIBUTES) {
			String k = describedKey(feature, key);
			if (k != null) {
				if (value.isString()) {
					n.described.put(k, value.asString());
				} else {
					n.described.remove(k);
				}
			}
		}
	}

	private static String describedKey(int feature, String key) {
		if (feature == FEATURE_ATTRIBUTES) {
			return "id".equals(key) ? "id" : null;
		}
		return switch (key) {
			case "label", "headerTitle", "placeholder" -> key;
			default -> null;
		};
	}

	private static void splice(Node n, JsonNode change) {
		int index = Math.min(change.path("index").asInt(0), n.children.size());
		int remove = Math.min(change.path("remove").asInt(0), n.children.size() - index);
		for (int i = 0; i < remove; i++) {
			n.children.remove(index);
		}
		int at = index;
		for (JsonNode added : change.path("addNodes")) {
			n.children.add(at++, added.asInt());
		}
	}

	private String value(Node n, String key) {
		if (!"text".equals(key)) {
			return n.described.get(key);
		}
		StringBuilder text = new StringBuilder();
		for (Integer child : n.children) {
			Node c = nodes.get(child);
			if (c != null && c.text != null) {
				text.append(c.text);
			}
		}
		String t = text.toString().trim();
		return t.isEmpty() ? null : t;
	}

	/**
	 * Describes node {@code id}, or returns null when the node or its tag is unknown. {@code usable} rejects
	 * values that must not identify a node, e.g. values containing a parameterised literal.
	 */
	Locator locate(int id, Predicate<String> usable) {
		Node target = nodes.get(id);
		if (target == null || target.tag == null) {
			return null;
		}
		String by = null;
		String value = null;
		for (String key : LOCATOR_KEYS) {
			String v = value(target, key);
			if (v != null && !v.isEmpty() && usable.test(v)) {
				by = key;
				value = v;
				break;
			}
		}
		int nth = 0;
		for (Node n : nodes.values()) {
			if (n.id < target.id && target.tag.equals(n.tag)
					&& (by == null || value.equals(value(n, by)))) {
				nth++;
			}
		}
		return new Locator(target.tag, by, value, nth);
	}
}
