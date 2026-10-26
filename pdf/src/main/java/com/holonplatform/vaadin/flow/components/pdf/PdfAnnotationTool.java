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
 * The annotation editing tools offered by {@link PdfViewer} when annotation support is enabled through
 * {@link PdfViewer#setAnnotationsEnabled(boolean)}.
 *
 * <p>
 * Each tool maps to the corresponding PDF.js annotation editor, and every annotation created with it becomes a
 * real PDF annotation, embedded into the document bytes produced by {@link PdfViewer#download()} and
 * {@link PdfViewer#saveAnnotations()}.
 *
 * @since 12.0.1
 */
public enum PdfAnnotationTool {

	/** No tool: clicking and dragging selects text and existing annotations as usual. */
	NONE("none"),

	/** Free text: click anywhere on a page and type. Colour and font size are configurable. */
	FREE_TEXT("freetext"),

	/**
	 * Highlight: select text to highlight it, or drag freely to paint a highlight. Colour and thickness are
	 * configurable.
	 */
	HIGHLIGHT("highlight"),

	/** Ink: draw freehand with the mouse, pen or finger. Colour and thickness are configurable. */
	INK("ink"),

	/** Image stamp: drop or pick an image, then move and resize it. Used by the predefined stamps as well. */
	STAMP("stamp");

	private final String clientValue;

	PdfAnnotationTool(String clientValue) {
		this.clientValue = clientValue;
	}

	/**
	 * Gets the identifier understood by the client-side element.
	 * @return the client-side tool identifier, never <code>null</code>
	 */
	public String getClientValue() {
		return clientValue;
	}
}
