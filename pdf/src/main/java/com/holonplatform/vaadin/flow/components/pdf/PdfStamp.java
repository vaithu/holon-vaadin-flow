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
package com.holonplatform.vaadin.flow.components.pdf;

/**
 * The rubber-stamp badges {@link PdfViewer} can apply to a page with a single click.
 *
 * <p>
 * A stamp is rasterized client side into a framed, coloured badge and inserted through the PDF.js image-stamp
 * editor, so the user can freely move and resize it afterwards and it is embedded into the document bytes
 * produced by {@link PdfViewer#download()} and {@link PdfViewer#saveAnnotations()}.
 *
 * <p>
 * Arbitrary labels are supported as well through {@link PdfViewer#addStamp(String)}.
 *
 * @since 12.0.1
 */
public enum PdfStamp {

	/** A green <em>PAID</em> badge. */
	PAID("paid"),

	/** A blue <em>APPROVED</em> badge. */
	APPROVED("approved"),

	/** A red <em>REJECTED</em> badge. */
	REJECTED("rejected"),

	/** A grey <em>DRAFT</em> badge. */
	DRAFT("draft"),

	/** An amber <em>CONFIDENTIAL</em> badge. */
	CONFIDENTIAL("confidential");

	private final String clientValue;

	PdfStamp(String clientValue) {
		this.clientValue = clientValue;
	}

	/**
	 * Gets the identifier understood by the client-side element.
	 * @return the client-side stamp identifier, never <code>null</code>
	 */
	public String getClientValue() {
		return clientValue;
	}
}
