package com.iyensoft.loadtest.controlplane.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Column helpers shared by the stores: timestamps, UUIDs and JSONB (read as text, written via CAST). */
@Component
public class Rows {

	private final JsonMapper json;

	public Rows(JsonMapper json) {
		this.json = json;
	}

	public JsonNode json(ResultSet rs, String column) throws SQLException {
		String text = rs.getString(column);
		return text == null ? null : json.readTree(text);
	}

	public String text(JsonNode node) {
		return node == null ? null : json.writeValueAsString(node);
	}

	public static Instant instant(ResultSet rs, String column) throws SQLException {
		OffsetDateTime t = rs.getObject(column, OffsetDateTime.class);
		return t == null ? null : t.toInstant();
	}

	public static UUID uuid(ResultSet rs, String column) throws SQLException {
		return rs.getObject(column, UUID.class);
	}

	public static Integer nullableInt(ResultSet rs, String column) throws SQLException {
		int v = rs.getInt(column);
		return rs.wasNull() ? null : v;
	}
}
