package com.iyensoft.vaadin.flow.io;

import java.time.LocalDate;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.property.TemporalProperty;

import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * A single schema fixture shared by the import, export, template and format tests, so that every
 * layer is exercised against the same column definitions.
 */
public final class TestProducts {

	public static final NumericProperty<Long> ID = NumericProperty.longType("id");
	public static final StringProperty CODE = StringProperty.create("code");
	public static final StringProperty NAME = StringProperty.create("name");
	public static final NumericProperty<Integer> QUANTITY = NumericProperty.integerType("quantity");
	public static final TemporalProperty<LocalDate> LAUNCH_DATE = TemporalProperty.localDate("launchDate");

	public static final DataTarget<?> TARGET = DataTarget.named("products");

	private TestProducts() {
	}

	public static ImportSchema schema() {
		return ImportSchema.builder("Product", TARGET)
				.column(ImportColumn.of(ID, "Id"))
				.column(ImportColumn.of(CODE, "Code").required().notes("Must be unique"))
				.column(ImportColumn.of(NAME, "Name").required())
				.column(ImportColumn.of(QUANTITY, "Quantity"))
				.column(ImportColumn.of(LAUNCH_DATE, "Launch date"))
				.note("Do not rename or reorder the header row.")
				.build();
	}

	public static PropertyBox product(long id, String code, String name, int quantity, LocalDate launchDate) {
		return PropertyBox.builder(schema().getPropertySet()).set(ID, id).set(CODE, code).set(NAME, name)
				.set(QUANTITY, quantity).set(LAUNCH_DATE, launchDate).build();
	}

}
