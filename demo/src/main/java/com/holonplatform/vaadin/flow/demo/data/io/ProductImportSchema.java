package com.holonplatform.vaadin.flow.demo.data.io;

import java.math.BigDecimal;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;

import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * The bulk import/export contract for {@link com.holonplatform.vaadin.flow.demo.data.entity.Product}.
 *
 * <p>
 * This single definition drives all three user-facing options — the downloadable template, the
 * importer's validation, and the exporter's output. That is the whole point of defining it once:
 * the format shown to the customer cannot drift away from the format the importer actually
 * accepts, because there is only one description of it.
 * </p>
 *
 * <p>
 * {@code id} and {@code createdDate} are deliberately absent. The database generates both, so
 * accepting them from a file would let a customer collide with existing keys.
 * </p>
 */
public final class ProductImportSchema {

    public static final DataTarget<?> TARGET = DataTarget.named("product");

    public static final StringProperty NAME = StringProperty.create("name");
    public static final StringProperty CATEGORY = StringProperty.create("category");
    public static final NumericProperty<BigDecimal> PRICE = NumericProperty.bigDecimalType("price");
    public static final PathProperty<Boolean> ACTIVE = PathProperty.create("active", Boolean.class);

    private static final ImportSchema SCHEMA = ImportSchema.builder("Product", TARGET)
            .column(ImportColumn.of(NAME, "Name")
                    .required()
                    .example("Thermal Printer TP-80")
                    .notes("Shown in the catalogue. Keep it under 120 characters."))
            .column(ImportColumn.of(CATEGORY, "Category")
                    .example("Peripherals")
                    .notes("Free text. Leave blank if the product is uncategorised."))
            .column(ImportColumn.of(PRICE, "Price")
                    .example("249.00")
                    .notes("List price excluding tax. Must not be negative."))
            .column(ImportColumn.of(ACTIVE, "Active")
                    .required()
                    .example("true")
                    // the column is NOT NULL in the database, so a blank cell has to be rejected
                    // here with a readable message rather than surfacing as a constraint violation
                    .notes("Whether the product can be sold. Use true unless it is discontinued."))
            .note("One product per row. The file is matched by column heading, not by position.")
            .build();

    private ProductImportSchema() {
    }

    /**
     * Get the shared schema instance.
     *
     * @return the product import/export schema
     */
    public static ImportSchema get() {
        return SCHEMA;
    }

}
