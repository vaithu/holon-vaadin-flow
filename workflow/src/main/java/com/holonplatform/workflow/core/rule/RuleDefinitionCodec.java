package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.exception.WorkflowDefinitionException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes a list of {@link RuleDefinition}s as JSON, so a tenant's
 * rules fit in a single text column. Deliberately tiny and dependency-free
 * (the engine core has no third-party dependencies); it understands only the
 * shape this class itself produces:
 * <pre>[{"type":"amount","params":{"threshold":"10000"},"children":[],
 *   "escalationDays":2,"escalationRole":"director"}]</pre>
 */
public final class RuleDefinitionCodec {

    private RuleDefinitionCodec() {
    }

    // ------------------------------------------------------------ writing

    public static String toJson(List<RuleDefinition> rules) {
        StringBuilder sb = new StringBuilder();
        writeList(rules, sb);
        return sb.toString();
    }

    /** Package-private so the stage codec can reuse the list writer without re-implementing it. */
    static void writeList(List<RuleDefinition> rules, StringBuilder sb) {
        sb.append('[');
        for (int i = 0; i < rules.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            write(rules.get(i), sb);
        }
        sb.append(']');
    }

    private static void write(RuleDefinition r, StringBuilder sb) {
        sb.append("{\"type\":");
        quote(r.getType(), sb);
        sb.append(",\"params\":{");
        boolean first = true;
        // sorted keys => stable output, easy to diff and to assert on
        for (Map.Entry<String, String> e : new java.util.TreeMap<>(r.getParams()).entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            quote(e.getKey(), sb);
            sb.append(':');
            quote(e.getValue(), sb);
        }
        sb.append("},\"children\":");
        writeList(r.getChildren(), sb);
        if (r.getEscalationDays() != null) {
            sb.append(",\"escalationDays\":").append(r.getEscalationDays());
        }
        if (r.getEscalationRole() != null) {
            sb.append(",\"escalationRole\":");
            quote(r.getEscalationRole(), sb);
        }
        sb.append('}');
    }

    private static void quote(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    // ------------------------------------------------------------ reading

    public static List<RuleDefinition> fromJson(String json) {
        if (json == null) {
            throw new WorkflowDefinitionException("rule JSON is null");
        }
        Parser p = new Parser(json);
        Object root = p.parseValue();
        p.expectEnd();
        return toRules(root);
    }

    /** Package-private so the stage codec can reuse the JSON-to-rules parser. */
    @SuppressWarnings("unchecked")
    static List<RuleDefinition> toRules(Object node) {
        if (!(node instanceof List<?> list)) {
            throw new WorkflowDefinitionException("rule JSON: expected an array of rules");
        }
        List<RuleDefinition> rules = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) {
                throw new WorkflowDefinitionException("rule JSON: each rule must be an object");
            }
            Map<String, Object> obj = (Map<String, Object>) m;
            Object type = obj.get("type");
            if (!(type instanceof String t) || t.isBlank()) {
                throw new WorkflowDefinitionException("rule JSON: rule without a 'type'");
            }
            Map<String, String> params = new LinkedHashMap<>();
            Object rawParams = obj.get("params");
            if (rawParams != null) {
                if (!(rawParams instanceof Map<?, ?> pm)) {
                    throw new WorkflowDefinitionException("rule JSON: 'params' must be an object");
                }
                for (Map.Entry<?, ?> e : pm.entrySet()) {
                    if (!(e.getValue() instanceof String v)) {
                        throw new WorkflowDefinitionException("rule JSON: parameter values must be strings");
                    }
                    params.put((String) e.getKey(), v);
                }
            }
            Object rawChildren = obj.get("children");
            List<RuleDefinition> children = rawChildren == null ? List.of() : toRules(rawChildren);
            Integer days = null;
            Object rawDays = obj.get("escalationDays");
            if (rawDays != null) {
                if (!(rawDays instanceof Long l)) {
                    throw new WorkflowDefinitionException("rule JSON: 'escalationDays' must be an integer");
                }
                days = Math.toIntExact(l);
            }
            Object role = obj.get("escalationRole");
            if (role != null && !(role instanceof String)) {
                throw new WorkflowDefinitionException("rule JSON: 'escalationRole' must be a string");
            }
            rules.add(new RuleDefinition(t, params, children, days, (String) role));
        }
        return rules;
    }

    /** Minimal recursive-descent JSON parser: objects, arrays, strings, integers, null, booleans. */
    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        void expectEnd() {
            skipWs();
            if (pos != s.length()) {
                throw error("unexpected trailing content");
            }
        }

        Object parseValue() {
            skipWs();
            if (pos >= s.length()) {
                throw error("unexpected end of input");
            }
            char c = s.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't', 'f', 'n' -> parseLiteral();
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++; // {
            skipWs();
            if (peek() == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                if (peek() != '"') {
                    throw error("expected a string key");
                }
                String key = parseString();
                skipWs();
                expect(':');
                map.put(key, parseValue());
                skipWs();
                if (peek() == ',') {
                    pos++;
                } else if (peek() == '}') {
                    pos++;
                    return map;
                } else {
                    throw error("expected ',' or '}'");
                }
            }
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++; // [
            skipWs();
            if (peek() == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWs();
                if (peek() == ',') {
                    pos++;
                } else if (peek() == ']') {
                    pos++;
                    return list;
                } else {
                    throw error("expected ',' or ']'");
                }
            }
        }

        private String parseString() {
            pos++; // opening quote
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= s.length()) {
                    throw error("unterminated string");
                }
                char c = s.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                if (pos >= s.length()) {
                    throw error("unterminated escape");
                }
                char e = s.charAt(pos++);
                switch (e) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 > s.length()) {
                            throw error("truncated unicode escape");
                        }
                        try {
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException ex) {
                            throw error("bad unicode escape");
                        }
                        pos += 4;
                    }
                    default -> throw error("bad escape \\" + e);
                }
            }
        }

        private Object parseLiteral() {
            if (s.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            if (s.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw error("unexpected literal");
        }

        private Long parseNumber() {
            int start = pos;
            if (peek() == '-') {
                pos++;
            }
            while (pos < s.length() && Character.isDigit(s.charAt(pos))) {
                pos++;
            }
            if (start == pos || (pos == start + 1 && s.charAt(start) == '-')) {
                throw error("unexpected character");
            }
            try {
                return Long.parseLong(s.substring(start, pos));
            } catch (NumberFormatException e) {
                throw error("bad number");
            }
        }

        private char peek() {
            return pos < s.length() ? s.charAt(pos) : '\0';
        }

        private void expect(char c) {
            if (peek() != c) {
                throw error("expected '" + c + "'");
            }
            pos++;
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        private WorkflowDefinitionException error(String msg) {
            return new WorkflowDefinitionException("rule JSON: " + msg + " at position " + pos);
        }
    }
}
