package com.iyensoft.vaadin.flow.io.engine;

import java.io.Serializable;

import com.holonplatform.core.property.PropertyBox;
import com.iyensoft.vaadin.flow.io.schema.ValueParseException;

/**
 * Optional hook for business rules that span several columns of a row and therefore cannot be
 * expressed as a single-column {@code ValueParser}.
 *
 * <p>
 * Throwing from here stops the import exactly as a parse failure does: the row is reported, the
 * transaction is rolled back, and nothing is persisted.
 * </p>
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface RowValidator extends Serializable {

	/**
	 * Validate a converted row.
	 *
	 * @param row the converted row
	 * @throws ValueParseException if the row breaks a business rule; the message should say what
	 *         is wrong and how to correct it
	 */
	void validate(PropertyBox row) throws ValueParseException;

}
