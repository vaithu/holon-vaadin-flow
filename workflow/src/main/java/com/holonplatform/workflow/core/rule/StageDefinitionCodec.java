package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.exception.WorkflowDefinitionException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes a list of {@link ApprovalStage}s as JSON, so a tenant's
 * approval chain fits in a single text column. Same dependency-free style
 * as {@link RuleDefinitionCodec}; emits and consumes only the shape this
 * class itself produces.
 */
public final class StageDefinitionCodec {

    private StageDefinitionCodec() {
    }

    public static String toJson(List<ApprovalStage> stages) {
        StringBuilder sb = new StringBuilder();
        writeList(stages, sb);
        return sb.toString();
    }

    private static void writeList(List<ApprovalStage> stages, StringBuilder sb) {
        sb.append('[');
        for (int i = 0; i < stages.size(); i++) {
            if (i > 0) sb.append(',');
            write(stages.get(i), sb);
        }
        sb.append(']');
    }

    private static void write(ApprovalStage s, StringBuilder sb) {
        sb.append("{\"name\":");
        quote(s.getName(), sb);
        sb.append(",\"rules\":");
        RuleDefinitionCodec.writeList(s.getRules(), sb);
        if (s.getTimeoutDays() != null) {
            sb.append(",\"timeoutDays\":").append(s.getTimeoutDays());
        }
        if (s.getEscalationRole() != null) {
            sb.append(",\"escalationRole\":");
            quote(s.getEscalationRole(), sb);
        }
        sb.append('}');
    }

    public static List<ApprovalStage> fromJson(String json) {
        if (json == null) {
            throw new WorkflowDefinitionException("stages JSON is null");
        }
        Parser p = new Parser(json);
        Object root = p.parseValue();
        p.expectEnd();
        return toStages(root);
    }

    @SuppressWarnings("unchecked")
    private static List<ApprovalStage> toStages(Object node) {
        if (!(node instanceof List<?> list)) {
            throw new WorkflowDefinitionException("stages JSON: expected an array of stages");
        }
        List<ApprovalStage> stages = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) {
                throw new WorkflowDefinitionException("stages JSON: each stage must be an object");
            }
            Map<String, Object> obj = (Map<String, Object>) m;
            Object name = obj.get("name");
            if (!(name instanceof String n) || n.isBlank()) {
                throw new WorkflowDefinitionException("stages JSON: stage without a 'name'");
            }
            Object rawRules = obj.get("rules");
            List<RuleDefinition> rules = RuleDefinitionCodec.toRules(rawRules);
            Integer days = null;
            Object rawDays = obj.get("timeoutDays");
            if (rawDays != null) {
                if (!(rawDays instanceof Long l)) {
                    throw new WorkflowDefinitionException("stages JSON: 'timeoutDays' must be an integer");
                }
                days = Math.toIntExact(l);
            }
            Object role = obj.get("escalationRole");
            if (role != null && !(role instanceof String)) {
                throw new WorkflowDefinitionException("stages JSON: 'escalationRole' must be a string");
            }
            stages.add(new ApprovalStage(n, rules, days, (String) role));
        }
        return stages;
    }

    // ---- minimal JSON helpers (mirror RuleDefinitionCodec's, scoped to stages) ----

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
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
    }

    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) { this.s = s; }

        void expectEnd() {
            skipWs();
            if (pos != s.length()) throw new WorkflowDefinitionException(
                    "stages JSON: unexpected trailing content at " + pos);
        }

        Object parseValue() {
            skipWs();
            if (pos >= s.length()) throw error("unexpected end of input");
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
            Map<String, Object> map = new java.util.LinkedHashMap<>();
            pos++;
            skipWs();
            if (peek() == '}') { pos++; return map; }
            while (true) {
                skipWs();
                if (peek() != '"') throw error("expected a string key");
                String key = parseString();
                skipWs();
                expect(':');
                map.put(key, parseValue());
                skipWs();
                if (peek() == ',') pos++;
                else if (peek() == '}') { pos++; return map; }
                else throw error("expected ',' or '}'");
            }
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++;
            skipWs();
            if (peek() == ']') { pos++; return list; }
            while (true) {
                list.add(parseValue());
                skipWs();
                if (peek() == ',') pos++;
                else if (peek() == ']') { pos++; return list; }
                else throw error("expected ',' or ']'");
            }
        }

        private String parseString() {
            pos++;
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (pos >= s.length()) throw error("unterminated string");
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                if (pos >= s.length()) throw error("unterminated escape");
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
                        if (pos + 4 > s.length()) throw error("truncated unicode escape");
                        try { sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16)); }
                        catch (NumberFormatException ex) { throw error("bad unicode escape"); }
                        pos += 4;
                    }
                    default -> throw error("bad escape \\" + e);
                }
            }
        }

        private Object parseLiteral() {
            if (s.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            if (s.startsWith("null", pos)) { pos += 4; return null; }
            throw error("unexpected literal");
        }

        private Long parseNumber() {
            int start = pos;
            if (peek() == '-') pos++;
            while (pos < s.length() && Character.isDigit(s.charAt(pos))) pos++;
            if (start == pos || (pos == start + 1 && s.charAt(start) == '-')) throw error("unexpected character");
            try { return Long.parseLong(s.substring(start, pos)); }
            catch (NumberFormatException e) { throw error("bad number"); }
        }

        private char peek() { return pos < s.length() ? s.charAt(pos) : '\0'; }

        private void expect(char c) {
            if (peek() != c) throw error("expected '" + c + "'");
            pos++;
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        private WorkflowDefinitionException error(String msg) {
            return new WorkflowDefinitionException("stages JSON: " + msg + " at position " + pos);
        }
    }
}
