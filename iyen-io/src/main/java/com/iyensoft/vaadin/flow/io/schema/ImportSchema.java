package com.iyensoft.vaadin.flow.io.schema;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.property.Property;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.PropertySet;

/**
 * The contract between the application and the customer's file: which columns exist, which are
 * mandatory, what each one accepts, and which data target the rows are written to.
 *
 * <p>
 * A schema is the single source of truth for import, export and the downloadable template, so a
 * template generated from it is guaranteed to import successfully once filled in with valid
 * values.
 * </p>
 *
 * @since 12.0.1
 */
public final class ImportSchema implements Serializable {

	private static final long serialVersionUID = 1L;

	private final String entityLabel;
	private final DataTarget<?> target;
	private final List<ImportColumn<?>> columns;
	private final List<String> generalNotes;
	private final PropertySet<?> propertySet;

	private ImportSchema(Builder builder) {
		this.entityLabel = builder.entityLabel;
		this.target = builder.target;
		this.columns = List.copyOf(builder.columns);
		this.generalNotes = List.copyOf(builder.generalNotes);
		this.propertySet = PropertySet.of(columns.stream().map(ImportColumn::getProperty).collect(Collectors.toList()));
		final List<String> duplicates = findDuplicateHeaders(this.columns);
		if (!duplicates.isEmpty()) {
			throw new IllegalArgumentException("Duplicate column headers in import schema: " + duplicates);
		}
	}

	private static List<String> findDuplicateHeaders(List<ImportColumn<?>> columns) {
		final Map<String, Long> counts = columns.stream()
				.collect(Collectors.groupingBy(c -> normalize(c.getHeader()), Collectors.counting()));
		return counts.entrySet().stream().filter(e -> e.getValue() > 1).map(Map.Entry::getKey).sorted().toList();
	}

	/**
	 * Start building a schema.
	 *
	 * @param entityLabel the user-facing name of what is being imported, e.g. {@code "Customer"}
	 * @param target the data target rows are written to
	 * @return a new builder
	 */
	public static Builder builder(String entityLabel, DataTarget<?> target) {
		return new Builder(entityLabel, target);
	}

	/**
	 * Get the user-facing name of the imported entity.
	 *
	 * @return the entity label
	 */
	public String getEntityLabel() {
		return entityLabel;
	}

	/**
	 * Get the data target rows are written to.
	 *
	 * @return the data target
	 */
	public DataTarget<?> getTarget() {
		return target;
	}

	/**
	 * Get the columns, in file order.
	 *
	 * @return the columns
	 */
	public List<ImportColumn<?>> getColumns() {
		return columns;
	}

	/**
	 * Get notes that apply to the file as a whole, shown in the template guidance.
	 *
	 * @return the general notes
	 */
	public List<String> getGeneralNotes() {
		return generalNotes;
	}

	/**
	 * Get the property set covering every column, used for bulk writes and queries.
	 *
	 * @return the property set
	 */
	public PropertySet<?> getPropertySet() {
		return propertySet;
	}

	/**
	 * Get the header row, in file order.
	 *
	 * @return the headers
	 */
	public List<String> getHeaders() {
		return columns.stream().map(ImportColumn::getHeader).toList();
	}

	/**
	 * Get a row of valid example values, one per column, for the template.
	 *
	 * @return the example row
	 */
	public List<String> getExampleRow() {
		return columns.stream().map(ImportColumn::getExample).toList();
	}

	/**
	 * Match the file's header row against the schema and build a header-to-position index.
	 *
	 * <p>
	 * Matching ignores case and surrounding whitespace, and extra columns in the file are ignored,
	 * so a file exported from elsewhere does not have to match byte for byte. Every mandatory
	 * column must be present.
	 * </p>
	 *
	 * @param fileHeaders the header values read from the file
	 * @return the position of each schema column in the file row, by column header
	 * @throws ImportRowException if a required column is missing
	 */
	public Map<String, Integer> resolveHeaders(List<String> fileHeaders) {
		final Map<String, Integer> positions = new LinkedHashMap<>();
		for (int i = 0; i < fileHeaders.size(); i++) {
			positions.putIfAbsent(normalize(fileHeaders.get(i)), i);
		}
		final Map<String, Integer> resolved = new LinkedHashMap<>();
		final List<String> missing = new ArrayList<>();
		for (ImportColumn<?> column : columns) {
			final Integer position = positions.get(normalize(column.getHeader()));
			if (position == null) {
				if (column.isRequired()) {
					missing.add(column.getHeader());
				}
				continue;
			}
			resolved.put(column.getHeader(), position);
		}
		if (!missing.isEmpty()) {
			throw new ImportRowException(1,
					"the file is missing the required column(s) " + String.join(", ", missing),
					"The header row must contain: " + String.join(", ", getHeaders())
							+ ". Download the import template to get a file with the correct header row.",
					null);
		}
		return resolved;
	}

	/**
	 * Convert one file row into a writable row.
	 *
	 * @param values the raw cell values of the row
	 * @param headerPositions the index produced by {@link #resolveHeaders(List)}
	 * @param rowNumber the 1-based row number as shown in the user's editor
	 * @return the converted row
	 * @throws ImportRowException if any cell is missing or cannot be parsed
	 */
	public PropertyBox toRow(List<String> values, Map<String, Integer> headerPositions, long rowNumber) {
		final PropertyBox.Builder builder = PropertyBox.builder(propertySet);
		for (ImportColumn<?> column : columns) {
			final Integer position = headerPositions.get(column.getHeader());
			final String raw = position == null || position >= values.size() ? null : values.get(position);
			try {
				column.apply(builder, raw);
			} catch (ValueParseException e) {
				throw new ImportRowException(rowNumber, column.getHeader(), raw, e.getMessage(),
						column.getFormatHint(), column.getExample(), e);
			}
		}
		try {
			return builder.build();
		} catch (RuntimeException e) {
			// property-level validators configured on the Property itself reject the row here
			throw new ImportRowException(rowNumber, "the row was rejected (" + e.getMessage() + ")",
					"Check the values against the 'How to fill this in' guidance in the import template.", e);
		}
	}

	private static String normalize(String header) {
		return header == null ? "" : header.trim().toLowerCase(Locale.ROOT);
	}

	// =========================================================================
	// Builder
	// =========================================================================

	/**
	 * Builder for {@link ImportSchema}.
	 */
	public static final class Builder {

		private final String entityLabel;
		private final DataTarget<?> target;
		private final List<ImportColumn<?>> columns = new ArrayList<>();
		private final List<String> generalNotes = new ArrayList<>();

		private Builder(String entityLabel, DataTarget<?> target) {
			this.entityLabel = Objects.requireNonNull(entityLabel, "Entity label must not be null");
			this.target = Objects.requireNonNull(target, "Data target must not be null");
		}

		/**
		 * Add a fully configured column.
		 *
		 * @param column the column
		 * @return this builder
		 */
		public Builder column(ImportColumn<?> column) {
			columns.add(Objects.requireNonNull(column, "Column must not be null"));
			return this;
		}

		/**
		 * Add a column built from a builder.
		 *
		 * @param column the column builder
		 * @return this builder
		 */
		public Builder column(ImportColumn.Builder<?> column) {
			return column(column.build());
		}

		/**
		 * Add an optional column bound to a property, using the property name as the header and
		 * the type's default format and example.
		 *
		 * @param property the property
		 * @return this builder
		 */
		public Builder column(Property<?> property) {
			return column(ImportColumn.of(property).build());
		}

		/**
		 * Add a mandatory column bound to a property, using the property name as the header.
		 *
		 * @param property the property
		 * @return this builder
		 */
		public Builder requiredColumn(Property<?> property) {
			return column(ImportColumn.of(property).required().build());
		}

		/**
		 * Add a note about the file as a whole, shown in the template guidance.
		 *
		 * @param note the note text
		 * @return this builder
		 */
		public Builder note(String note) {
			generalNotes.add(Objects.requireNonNull(note, "Note must not be null"));
			return this;
		}

		/**
		 * Build the schema.
		 *
		 * @return the schema
		 * @throws IllegalArgumentException if no columns were added, or headers are duplicated
		 */
		public ImportSchema build() {
			if (columns.isEmpty()) {
				throw new IllegalArgumentException("An import schema must declare at least one column");
			}
			return new ImportSchema(this);
		}
	}

}
