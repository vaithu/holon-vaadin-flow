/*
 * Copyright 2016-2017 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.holonplatform.vaadin.flow.pdf.generator.document;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * A single priced line on a {@link BusinessDocument}.
 *
 * <p>
 * The quantity is a {@link BigDecimal} so that hours, kilograms and litres bill as naturally as
 * whole units.
 *
 * @param description the line description, not <code>null</code>
 * @param quantity the quantity, must not be negative
 * @param unitPrice the price per unit, not <code>null</code>
 *
 * @since 12.0.1
 */
public record LineItem(String description, BigDecimal quantity, BigDecimal unitPrice) implements Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	public LineItem {
		Objects.requireNonNull(description, "Line item description must not be null");
		Objects.requireNonNull(quantity, "Line item quantity must not be null");
		Objects.requireNonNull(unitPrice, "Line item unit price must not be null");
		if (quantity.signum() < 0) {
			throw new IllegalArgumentException("Line item quantity must not be negative, was " + quantity);
		}
	}

	/**
	 * Gets the extended amount for this line, i.e. {@code unitPrice * quantity}.
	 * @return the line total, never <code>null</code>
	 */
	public BigDecimal lineTotal() {
		return unitPrice.multiply(quantity).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the quantity without trailing zeros, so {@code 3} prints as {@code "3"} rather than
	 * {@code "3.00"} while {@code 2.5} keeps its fraction.
	 * @return the formatted quantity, never <code>null</code>
	 */
	public String formattedQuantity() {
		BigDecimal stripped = quantity.stripTrailingZeros();
		return (stripped.scale() <= 0) ? stripped.toBigInteger().toString() : stripped.toPlainString();
	}
}
