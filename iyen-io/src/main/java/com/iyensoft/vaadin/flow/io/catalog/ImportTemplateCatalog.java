package com.iyensoft.vaadin.flow.io.catalog;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * The list of everything an application can import, so that a user can find the right template
 * without having to first find the screen the import lives on.
 *
 * <p>
 * Each entry points at the same {@link ImportSchema} the corresponding importer validates against,
 * which is what makes a central catalogue safe to publish: it cannot advertise a format the
 * importer would reject, because there is only one description of that format.
 * </p>
 *
 * <pre>{@code
 * ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
 *         .entry(ProductImportSchema.get(), "Products sold through the catalogue.")
 *         .entry(CustomerImportSchema.get(), "Companies you invoice.", "Customers view")
 *         .build();
 * }</pre>
 *
 * @since 12.0.1
 */
public final class ImportTemplateCatalog implements Serializable {

	private static final long serialVersionUID = 1L;

	private final List<Entry> entries;

	private ImportTemplateCatalog(List<Entry> entries) {
		this.entries = List.copyOf(entries);
	}

	/**
	 * Start building a catalogue.
	 *
	 * @return a new builder
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Get the entries, in the order they were declared.
	 *
	 * @return the entries, never {@code null}
	 */
	public List<Entry> getEntries() {
		return entries;
	}

	/**
	 * Find an entry by its key.
	 *
	 * @param key the key, as produced by {@link Entry#getKey()}
	 * @return the entry, or empty if the catalogue has no such entry
	 */
	public Optional<Entry> find(String key) {
		return entries.stream().filter(entry -> entry.getKey().equals(key)).findFirst();
	}

	/**
	 * Get the schemas of every entry, in declaration order.
	 *
	 * @return the schemas
	 */
	public List<ImportSchema> getSchemas() {
		return entries.stream().map(Entry::getSchema).toList();
	}

	/**
	 * Get how many imports the catalogue describes.
	 *
	 * @return the number of entries
	 */
	public int size() {
		return entries.size();
	}

	/**
	 * Builder for {@link ImportTemplateCatalog}.
	 */
	public static final class Builder {

		private final List<Entry> entries = new ArrayList<>();

		private Builder() {
		}

		/**
		 * Add an import to the catalogue.
		 *
		 * @param schema the schema describing the file that import accepts
		 * @param description what the import is for, in the user's language
		 * @return this builder
		 */
		public Builder entry(ImportSchema schema, String description) {
			return entry(schema, description, null);
		}

		/**
		 * Add an import to the catalogue, naming the screen it is performed on.
		 *
		 * @param schema the schema describing the file that import accepts
		 * @param description what the import is for, in the user's language
		 * @param usedOn where in the application the import is run, for example "Products view";
		 *        may be {@code null}
		 * @return this builder
		 */
		public Builder entry(ImportSchema schema, String description, String usedOn) {
			entries.add(new Entry(schema, description, usedOn));
			return this;
		}

		/**
		 * Build the catalogue.
		 *
		 * @return the catalogue
		 * @throws IllegalStateException if two entries would share the same key
		 */
		public ImportTemplateCatalog build() {
			final long distinct = entries.stream().map(Entry::getKey).distinct().count();
			if (distinct != entries.size()) {
				throw new IllegalStateException(
						"Two catalogue entries share the same key; entity labels must be unique");
			}
			return new ImportTemplateCatalog(entries);
		}
	}

	/**
	 * One importable thing: the schema that defines its file format, plus the wording that helps a
	 * user decide whether it is the import they are looking for.
	 */
	public static final class Entry implements Serializable {

		private static final long serialVersionUID = 1L;

		private final ImportSchema schema;
		private final String description;
		private final String usedOn;

		Entry(ImportSchema schema, String description, String usedOn) {
			this.schema = Objects.requireNonNull(schema, "Import schema must not be null");
			this.description = Objects.requireNonNull(description, "Description must not be null");
			this.usedOn = usedOn;
		}

		/**
		 * Get a stable identifier derived from the entity label, usable in a URL or a test.
		 *
		 * @return the key, for example {@code sales-order}
		 */
		public String getKey() {
			return schema.getEntityLabel().toLowerCase(Locale.ROOT).replace(' ', '-');
		}

		/**
		 * Get the schema describing the file this import accepts.
		 *
		 * @return the schema
		 */
		public ImportSchema getSchema() {
			return schema;
		}

		/**
		 * Get what this import is for, in the user's language.
		 *
		 * @return the description
		 */
		public String getDescription() {
			return description;
		}

		/**
		 * Get where in the application this import is run.
		 *
		 * @return the screen name, or empty if it was not given
		 */
		public Optional<String> getUsedOn() {
			return Optional.ofNullable(usedOn);
		}

		/**
		 * Get how many of the columns must be filled in.
		 *
		 * @return the number of required columns
		 */
		public long getRequiredColumnCount() {
			return schema.getColumns().stream().filter(column -> column.isRequired()).count();
		}
	}

}
