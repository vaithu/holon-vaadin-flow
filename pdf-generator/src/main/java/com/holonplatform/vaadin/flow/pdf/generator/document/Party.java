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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;

/**
 * An addressed party: the customer, the vendor, the ship-to site or the remit-to entity.
 *
 * <p>
 * This is the one piece of CRM data every printed document needs, so every domain in this module
 * addresses parties through it rather than through loose name and address strings.
 *
 * @param name the legal or trading name, not <code>null</code> and not blank
 * @param addressLines the address, one entry per line, not <code>null</code>
 * @param taxId the tax registration identifier, may be <code>null</code>
 * @param email the contact email address, may be <code>null</code>
 *
 * @since 12.0.1
 */
public record Party(String name, List<String> addressLines, String taxId, String email) implements Serializable {

	public Party {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("Party name must not be null or blank");
		}
		addressLines = (addressLines == null) ? List.of() : List.copyOf(addressLines);
	}

	/**
	 * Creates a party from a name and an inline address.
	 * @param name the party name, not <code>null</code> and not blank
	 * @param addressLines the address lines
	 * @return the party, never <code>null</code>
	 */
	public static Party of(String name, String... addressLines) {
		return new Party(name, Arrays.asList(addressLines), null, null);
	}

	/**
	 * Returns a copy of this party carrying a tax registration identifier.
	 * @param taxId the tax id, may be <code>null</code>
	 * @return a new party, never <code>null</code>
	 */
	public Party withTaxId(String taxId) {
		return new Party(name, addressLines, taxId, email);
	}

	/**
	 * Returns a copy of this party carrying a contact email address.
	 * @param email the email address, may be <code>null</code>
	 * @return a new party, never <code>null</code>
	 */
	public Party withEmail(String email) {
		return new Party(name, addressLines, taxId, email);
	}

	/**
	 * Renders this party as a captioned block in a {@link DocumentView}. The tax id and email, when
	 * present, are appended as extra address lines so they travel with the address.
	 * @param caption the block caption, e.g. {@code "BILL TO"}, not <code>null</code>
	 * @return the party block, never <code>null</code>
	 */
	public DocumentView.Party asBlock(String caption) {
		Objects.requireNonNull(caption, "Party block caption must not be null");
		List<String> lines = new ArrayList<>(addressLines);
		if (taxId != null && !taxId.isBlank()) {
			lines.add("Tax ID " + taxId);
		}
		if (email != null && !email.isBlank()) {
			lines.add(email);
		}
		return new DocumentView.Party(caption, name, lines);
	}
}
