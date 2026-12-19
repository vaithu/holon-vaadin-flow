package com.iyensoft.loadtest.playwright;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The rows of a CSV file with a header line; fields may be quoted ({@code "a, b"}, {@code ""} for a quote). */
public final class DataSet {

	private final List<String> columns;
	private final List<Map<String, String>> rows;

	private DataSet(List<String> columns, List<Map<String, String>> rows) {
		this.columns = List.copyOf(columns);
		this.rows = Collections.unmodifiableList(rows);
	}

	public static DataSet read(Path csv) throws IOException {
		return parse(Files.readString(csv, StandardCharsets.UTF_8));
	}

	public static DataSet parse(String csv) {
		List<List<String>> records = records(csv.startsWith("\uFEFF") ? csv.substring(1) : csv);
		if (records.isEmpty()) {
			throw new IllegalArgumentException("CSV has no header line");
		}
		List<String> header = records.get(0).stream().map(String::strip).toList();
		List<Map<String, String>> rows = new ArrayList<>();
		for (List<String> record : records.subList(1, records.size())) {
			if (record.size() == 1 && record.get(0).isBlank()) {
				continue;
			}
			Map<String, String> row = new LinkedHashMap<>();
			for (int i = 0; i < header.size(); i++) {
				row.put(header.get(i), i < record.size() ? record.get(i) : "");
			}
			rows.add(Collections.unmodifiableMap(row));
		}
		return new DataSet(header, rows);
	}

	public List<String> columns() {
		return columns;
	}

	public List<Map<String, String>> rows() {
		return rows;
	}

	public int size() {
		return rows.size();
	}

	/** Row {@code index} modulo the number of rows. */
	public Map<String, String> row(long index) {
		if (rows.isEmpty()) {
			throw new IllegalStateException("data set has no rows");
		}
		return rows.get((int) Math.floorMod(index, (long) rows.size()));
	}

	private static List<List<String>> records(String text) {
		List<List<String>> records = new ArrayList<>();
		List<String> record = new ArrayList<>();
		StringBuilder field = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (quoted) {
				if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
					field.append('"');
					i++;
				}
				else if (c == '"') {
					quoted = false;
				}
				else {
					field.append(c);
				}
			}
			else if (c == '"' && field.isEmpty()) {
				quoted = true;
			}
			else if (c == ',') {
				record.add(field.toString());
				field.setLength(0);
			}
			else if (c == '\n' || c == '\r') {
				if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
					i++;
				}
				record.add(field.toString());
				field.setLength(0);
				records.add(record);
				record = new ArrayList<>();
			}
			else {
				field.append(c);
			}
		}
		if (!field.isEmpty() || !record.isEmpty()) {
			record.add(field.toString());
			records.add(record);
		}
		return records;
	}
}
