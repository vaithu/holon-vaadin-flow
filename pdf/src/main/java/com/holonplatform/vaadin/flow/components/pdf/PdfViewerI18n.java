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

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Localizable texts used by the {@link PdfViewer} toolbar, find bar and status messages.
 *
 * <p>
 * Every property is optional: unset properties fall back to the built-in English default of the client-side
 * component. Instances are mutable and use a fluent setter style:
 *
 * <pre>
 * viewer.setI18n(new PdfViewerI18n().setPrint("Stampa").setDownload("Scarica"));
 * </pre>
 *
 * @since 12.0.1
 */
public class PdfViewerI18n implements Serializable {

	private static final long serialVersionUID = 1L;

	/** Keys are the property names expected by the client-side component. */
	private final Map<String, String> values = new LinkedHashMap<>();

	private PdfViewerI18n set(String key, String value) {
		if (value == null) {
			values.remove(key);
		} else {
			values.put(key, value);
		}
		return this;
	}

	/**
	 * Gets the raw key/value map backing this instance.
	 * @return a modifiable view of the configured translations, never <code>null</code>
	 */
	public Map<String, String> getValues() {
		return values;
	}

	/**
	 * Sets an arbitrary translation key directly. Useful to supply keys added by a newer client-side version.
	 * @param key translation key, not <code>null</code>
	 * @param value translated text, or <code>null</code> to reset to the default
	 * @return this instance for method chaining
	 */
	public PdfViewerI18n setValue(String key, String value) {
		if (key == null) {
			throw new IllegalArgumentException("Translation key must be not null");
		}
		return set(key, value);
	}

	// -----------------------------------------------------------------------
	// Toolbar
	// -----------------------------------------------------------------------

	/**
	 * Sets the accessible name of the toolbar.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setToolbar(String value) { return set("toolbar", value); }

	/**
	 * Sets the thumbnails toggle button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setThumbnails(String value) { return set("thumbnails", value); }

	/**
	 * Sets the previous page button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setPreviousPage(String value) { return set("previousPage", value); }

	/**
	 * Sets the next page button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setNextPage(String value) { return set("nextPage", value); }

	/**
	 * Sets the page number field tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setPageNumber(String value) { return set("pageNumber", value); }

	/**
	 * Sets the separator shown before the total page count (defaults to <code>/</code>).
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setOf(String value) { return set("of", value); }

	/**
	 * Sets the word used in per-page accessible labels (defaults to <code>Page</code>).
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setPage(String value) { return set("page", value); }

	// -----------------------------------------------------------------------
	// Zoom
	// -----------------------------------------------------------------------

	/**
	 * Sets the zoom select tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoom(String value) { return set("zoom", value); }

	/**
	 * Sets the zoom in button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoomIn(String value) { return set("zoomIn", value); }

	/**
	 * Sets the zoom out button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoomOut(String value) { return set("zoomOut", value); }

	/**
	 * Sets the label of the {@link PdfZoom#AUTOMATIC} zoom option.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoomAuto(String value) { return set("zoomAuto", value); }

	/**
	 * Sets the label of the {@link PdfZoom#PAGE_FIT} zoom option.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoomPageFit(String value) { return set("zoomPageFit", value); }

	/**
	 * Sets the label of the {@link PdfZoom#PAGE_WIDTH} zoom option.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoomPageWidth(String value) { return set("zoomPageWidth", value); }

	/**
	 * Sets the label of the {@link PdfZoom#ACTUAL_SIZE} zoom option.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setZoomActual(String value) { return set("zoomActual", value); }

	// -----------------------------------------------------------------------
	// Rotation / actions
	// -----------------------------------------------------------------------

	/**
	 * Sets the rotate clockwise button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setRotateClockwise(String value) { return set("rotateClockwise", value); }

	/**
	 * Sets the rotate counterclockwise button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setRotateCounterclockwise(String value) { return set("rotateCounterclockwise", value); }

	/**
	 * Sets the print button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setPrint(String value) { return set("print", value); }

	/**
	 * Sets the download button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setDownload(String value) { return set("download", value); }

	/**
	 * Sets the full screen button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setFullscreen(String value) { return set("fullscreen", value); }

	/**
	 * Sets the close button tooltip of the find bar.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setClose(String value) { return set("close", value); }

	// -----------------------------------------------------------------------
	// Find bar
	// -----------------------------------------------------------------------

	/**
	 * Sets the find button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setFind(String value) { return set("find", value); }

	/**
	 * Sets the find input placeholder.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setFindPlaceholder(String value) { return set("findPlaceholder", value); }

	/**
	 * Sets the find previous button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setFindPrevious(String value) { return set("findPrevious", value); }

	/**
	 * Sets the find next button tooltip.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setFindNext(String value) { return set("findNext", value); }

	/**
	 * Sets the "match case" checkbox label.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setMatchCase(String value) { return set("matchCase", value); }

	/**
	 * Sets the message shown while a search is running.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setSearching(String value) { return set("searching", value); }

	/**
	 * Sets the message shown when a search yields no result.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setNotFound(String value) { return set("notFound", value); }

	/**
	 * Sets the word separating the current match index from the match count (defaults to <code>of</code>).
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setOfMatches(String value) { return set("ofMatches", value); }

	// -----------------------------------------------------------------------
	// Status messages
	// -----------------------------------------------------------------------

	/**
	 * Sets the message shown while the document is loading.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setLoading(String value) { return set("loading", value); }

	/**
	 * Sets the message shown when the PDF.js engine cannot be loaded.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setLoadError(String value) { return set("loadError", value); }

	/**
	 * Sets the message shown when the document cannot be opened.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setDocumentError(String value) { return set("documentError", value); }

	/**
	 * Sets the message shown while the print output is being prepared.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setPreparingPrint(String value) { return set("preparingPrint", value); }

	/**
	 * Sets the message shown when printing fails.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setPrintError(String value) { return set("printError", value); }

	// ----------------------------------------------------------------- annotations

	/**
	 * Sets the tooltip of the annotation toolbar toggle.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setAnnotate(String value) { return set("annotate", value); }

	/**
	 * Sets the accessible name of the annotation toolbar.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setAnnotationToolbar(String value) { return set("annotationToolbar", value); }

	/**
	 * Sets the tooltip of the selection (no tool) button.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setToolSelect(String value) { return set("toolSelect", value); }

	/**
	 * Sets the tooltip of the free text annotation tool.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setToolFreeText(String value) { return set("toolFreeText", value); }

	/**
	 * Sets the tooltip of the highlight annotation tool.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setToolHighlight(String value) { return set("toolHighlight", value); }

	/**
	 * Sets the tooltip of the freehand drawing tool.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setToolDraw(String value) { return set("toolDraw", value); }

	/**
	 * Sets the tooltip of the image stamp tool.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setToolImage(String value) { return set("toolImage", value); }

	/**
	 * Sets the label of the stamp selector.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setStamps(String value) { return set("stamps", value); }

	/**
	 * Sets the tooltip of the apply stamp button.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setAddStamp(String value) { return set("addStamp", value); }

	/**
	 * Sets the visible label of a predefined stamp.
	 * @param stamp the stamp, not <code>null</code>
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setStampLabel(PdfStamp stamp, String value) {
		return set("stamp." + stamp.getClientValue(), value);
	}

	/**
	 * Sets the tooltip of the annotation colour picker.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setColor(String value) { return set("color", value); }

	/**
	 * Sets the tooltip of the annotation thickness / font size slider.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setThickness(String value) { return set("thickness", value); }

	/**
	 * Sets the tooltip of the undo button.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setUndo(String value) { return set("undo", value); }

	/**
	 * Sets the tooltip of the redo button.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setRedo(String value) { return set("redo", value); }

	/**
	 * Sets the tooltip of the delete selection button.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setDeleteAnnotation(String value) { return set("deleteAnnotation", value); }

	/**
	 * Sets the tooltip of the save button.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setSave(String value) { return set("save", value); }

	/**
	 * Sets the message shown while the annotated document is being uploaded.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setSaving(String value) { return set("saving", value); }

	/**
	 * Sets the message shown when saving fails.
	 * @param value text, nullable
	 * @return this instance
	 */
	public PdfViewerI18n setSaveError(String value) { return set("saveError", value); }

	// -----------------------------------------------------------------------

	/**
	 * Serializes this instance to the flat JSON object expected by the client-side component.
	 * @return a JSON object string, never <code>null</code>
	 */
	public String toJson() {
		StringBuilder json = new StringBuilder(values.size() * 24 + 2).append('{');
		boolean first = true;
		for (Map.Entry<String, String> entry : values.entrySet()) {
			if (!first) {
				json.append(',');
			}
			first = false;
			escape(json, entry.getKey()).append(':');
			escape(json, entry.getValue());
		}
		return json.append('}').toString();
	}

	private static StringBuilder escape(StringBuilder target, String value) {
		target.append('"');
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
			case '"' -> target.append("\\\"");
			case '\\' -> target.append("\\\\");
			case '\n' -> target.append("\\n");
			case '\r' -> target.append("\\r");
			case '\t' -> target.append("\\t");
			case '\b' -> target.append("\\b");
			case '\f' -> target.append("\\f");
			default -> {
				if (c < 0x20 || c == 0x2028 || c == 0x2029) {
					target.append(String.format("\\u%04x", (int) c));
				} else {
					target.append(c);
				}
			}
			}
		}
		return target.append('"');
	}

}
