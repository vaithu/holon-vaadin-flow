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
 * Symbolic zoom modes supported by the {@link PdfViewer}.
 *
 * <p>
 * In contrast to an explicit numeric scale (see {@link PdfViewer#setZoom(double)}), a symbolic mode is
 * re-evaluated client side whenever the viewer is resized, so the document keeps fitting the available space.
 *
 * @since 12.0.1
 */
public enum PdfZoom {

	/**
	 * Fit the page width, but never magnify beyond 125%. This is the default and mirrors the PDF.js
	 * <em>Automatic</em> zoom heuristic.
	 */
	AUTOMATIC("auto"),

	/** Scale so that a whole page fits both the width and the height of the viewport. */
	PAGE_FIT("page-fit"),

	/** Scale so that the page width fills the viewport width. */
	PAGE_WIDTH("page-width"),

	/** Render at 100%, i.e. one PDF point per CSS pixel. */
	ACTUAL_SIZE("page-actual");

	private final String clientValue;

	PdfZoom(String clientValue) {
		this.clientValue = clientValue;
	}

	/**
	 * Gets the value understood by the client-side component.
	 * @return the client-side zoom mode identifier, never <code>null</code>
	 */
	public String getClientValue() {
		return clientValue;
	}

}
