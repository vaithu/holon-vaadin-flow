package com.iyensoft.loadtest.instrumentation.jdbc;

import java.util.Locale;

/** Low-cardinality SQL operation classification used as the {@code operation} tag. */
public final class SqlOperation {

	private SqlOperation() {
	}

	/**
	 * Returns {@code select}, {@code insert}, {@code update}, {@code delete}, {@code merge},
	 * {@code call}, {@code with}, {@code ddl}, {@code transaction} or {@code other} from the first
	 * keyword of the statement, skipping whitespace, comments and opening parentheses.
	 */
	public static String of(String sql) {
		if (sql == null) {
			return "other";
		}
		int i = 0;
		int n = sql.length();
		while (i < n) {
			char c = sql.charAt(i);
			if (Character.isWhitespace(c) || c == '(') {
				i++;
			} else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
				int eol = sql.indexOf('\n', i);
				i = eol < 0 ? n : eol + 1;
			} else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
				int end = sql.indexOf("*/", i + 2);
				i = end < 0 ? n : end + 2;
			} else {
				break;
			}
		}
		int start = i;
		while (i < n && (Character.isLetter(sql.charAt(i)) || sql.charAt(i) == '{')) {
			i++;
		}
		String keyword = sql.substring(start, i).toLowerCase(Locale.ROOT);
		return switch (keyword) {
			case "select", "values", "table", "show" -> "select";
			case "insert", "update", "delete", "merge", "with" -> keyword;
			case "upsert" -> "insert";
			case "call", "{call", "exec", "execute" -> "call";
			case "create", "alter", "drop", "truncate", "comment", "grant", "revoke" -> "ddl";
			case "begin", "commit", "rollback", "savepoint", "release", "set", "start" -> "transaction";
			default -> keyword.startsWith("{") ? "call" : "other";
		};
	}
}
