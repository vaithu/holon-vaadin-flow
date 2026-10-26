package com.iyensoft.vaadin.flow.io.schema;

import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.holonplatform.core.property.Property;
import com.holonplatform.core.property.PropertyBox;

/**
 * Binds one column of a tabular file to one {@link Property}, together with everything the user
 * needs to know in order to fill that column in correctly: whether it is mandatory, what format is
 * accepted, and a valid example value.
 *
 * <p>
 * The same metadata drives all three features: it is written into the import template, quoted back
 * in the error message when a row fails, and used to parse the value.
 * </p>
 *
 * @param <T> the property value type
 *
 * @since 12.0.1
 */
public final class ImportColumn<T> implements Serializable {

	private static final long serialVersionUID = 1L;

	private final Property<T> property;
	private final String header;
	private final boolean required;
	private final String formatHint;
	private final String example;
	private final String notes;
	private final ValueParser<T> parser;
	private final Function<T, String> formatter;

	private ImportColumn(Builder<T> builder) {
		this.property = builder.property;
		this.header = builder.header;
		this.required = builder.required;
		this.formatHint = builder.formatHint != null ? builder.formatHint
				: ValueParsers.formatHint(builder.property.getType());
		this.example = builder.example != null ? builder.example : ValueParsers.example(builder.property.getType());
		this.notes = builder.notes != null ? builder.notes : "";
		this.parser = builder.parser != null ? builder.parser : defaultParser(builder.property);
		this.formatter = builder.formatter != null ? builder.formatter : ValueFormatters.forProperty(builder.property);
	}

	@SuppressWarnings("unchecked")
	private static <T> ValueParser<T> defaultParser(Property<T> property) {
		return ValueParsers.forType((Class<T>) property.getType());
	}

	/**
	 * Start building a column bound to a property, using the property name as the column header.
	 *
	 * @param <T> the property value type
	 * @param property the bound property
	 * @return a new builder
	 */
	public static <T> Builder<T> of(Property<T> property) {
		return new Builder<>(property, property.getName());
	}

	/**
	 * Start building a column bound to a property, with an explicit column header.
	 *
	 * @param <T> the property value type
	 * @param property the bound property
	 * @param header the column header as it appears in the file
	 * @return a new builder
	 */
	public static <T> Builder<T> of(Property<T> property, String header) {
		return new Builder<>(property, header);
	}

	/**
	 * Get the bound property.
	 *
	 * @return the property
	 */
	public Property<T> getProperty() {
		return property;
	}

	/**
	 * Get the column header as it must appear in the file.
	 *
	 * @return the header
	 */
	public String getHeader() {
		return header;
	}

	/**
	 * Whether a value is mandatory for every row.
	 *
	 * @return {@code true} if the column may not be left blank
	 */
	public boolean isRequired() {
		return required;
	}

	/**
	 * Get the human-readable description of the accepted format.
	 *
	 * @return the format hint
	 */
	public String getFormatHint() {
		return formatHint;
	}

	/**
	 * Get a valid example value for this column.
	 *
	 * @return the example value
	 */
	public String getExample() {
		return example;
	}

	/**
	 * Get any additional notes shown in the template guidance.
	 *
	 * @return the notes, possibly empty
	 */
	public String getNotes() {
		return notes;
	}

	/**
	 * Parse a raw cell value and set it on the row being built.
	 *
	 * @param builder the row builder
	 * @param rawValue the raw cell value, possibly {@code null} or blank
	 * @throws ValueParseException if the value is missing but required, or cannot be parsed
	 */
	public void apply(PropertyBox.Builder builder, String rawValue) throws ValueParseException {
		final String value = rawValue == null ? "" : rawValue.trim();
		if (value.isEmpty()) {
			if (required) {
				throw new ValueParseException("a value is required but the cell is empty");
			}
			return;
		}
		builder.set(property, parser.parse(value));
	}

	/**
	 * Render the value of this column from a row, for export.
	 *
	 * @param row the row to read
	 * @return the rendered value, never {@code null}
	 */
	public String render(PropertyBox row) {
		return Optional.ofNullable(row.getValue(property)).map(formatter).orElse("");
	}

	@Override
	public String toString() {
		return "ImportColumn[" + header + "]";
	}

	// =========================================================================
	// Builder
	// =========================================================================

	/**
	 * Builder for {@link ImportColumn}.
	 *
	 * @param <T> the property value type
	 */
	public static final class Builder<T> {

		private final Property<T> property;
		private final String header;
		private boolean required;
		private String formatHint;
		private String example;
		private String notes;
		private ValueParser<T> parser;
		private Function<T, String> formatter;

		private Builder(Property<T> property, String header) {
			this.property = Objects.requireNonNull(property, "Property must not be null");
			this.header = Objects.requireNonNull(header, "Column header must not be null");
		}

		/**
		 * Mark the column as mandatory: a blank cell fails the import.
		 *
		 * @return this builder
		 */
		public Builder<T> required() {
			return required(true);
		}

		/**
		 * Set whether the column is mandatory.
		 *
		 * @param required {@code true} if a blank cell should fail the import
		 * @return this builder
		 */
		public Builder<T> required(boolean required) {
			this.required = required;
			return this;
		}

		/**
		 * Override the description of the accepted format. Defaults to a description derived from
		 * the property type.
		 *
		 * @param formatHint the format description, in the user's terms
		 * @return this builder
		 */
		public Builder<T> format(String formatHint) {
			this.formatHint = formatHint;
			return this;
		}

		/**
		 * Override the example value. Defaults to an example derived from the property type.
		 *
		 * @param example a valid example value
		 * @return this builder
		 */
		public Builder<T> example(String example) {
			this.example = example;
			return this;
		}

		/**
		 * Add a note shown alongside this column in the template guidance, for rules the format
		 * hint cannot express (for example "must match an existing customer code").
		 *
		 * @param notes the note text
		 * @return this builder
		 */
		public Builder<T> notes(String notes) {
			this.notes = notes;
			return this;
		}

		/**
		 * Override the parser. Required for property types with no built-in parser.
		 *
		 * @param parser the parser
		 * @return this builder
		 */
		public Builder<T> parser(ValueParser<T> parser) {
			this.parser = parser;
			return this;
		}

		/**
		 * Override how values are rendered on export. Must produce something the configured parser
		 * accepts, so that an export can be re-imported unchanged.
		 *
		 * @param formatter the formatter
		 * @return this builder
		 */
		public Builder<T> formatter(Function<T, String> formatter) {
			this.formatter = formatter;
			return this;
		}

		/**
		 * Build the column.
		 *
		 * @return the column
		 */
		public ImportColumn<T> build() {
			return new ImportColumn<>(this);
		}
	}

}
