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

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.Serializable;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.components.pdf.internal.DefaultPdfViewerBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.DomEvent;
import com.vaadin.flow.component.EventData;
import com.vaadin.flow.component.Focusable;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JavaScript;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.server.streams.UploadHandler;
import com.vaadin.flow.shared.Registration;

/**
 * A fully featured PDF viewer component for Vaadin Flow, backed by Mozilla PDF.js.
 *
 * <p>
 * The component renders a continuous, scrollable page stream with a text layer (so text can be selected and
 * searched) and a toolbar providing:
 * <ul>
 * <li>a thumbnail sidebar for jumping to any page</li>
 * <li>previous / next page buttons and a direct page number input</li>
 * <li>zoom in / zoom out and the symbolic zoom modes of {@link PdfZoom}</li>
 * <li>clockwise and counterclockwise rotation</li>
 * <li>full text search with highlighting</li>
 * <li>printing and downloading</li>
 * <li>full screen toggle</li>
 * </ul>
 *
 * <p>
 * The custom element {@code holon-pdf-viewer} is defined in
 * {@code META-INF/resources/pdf/holon-pdf-viewer.js} and served as a plain static resource, so it is available
 * in every consuming project without requiring a Vite frontend-bundle rebuild. PDF.js itself is imported
 * lazily from the jsDelivr CDN the first time a document is opened.
 *
 * <p>
 * The component has no intrinsic size: give it an explicit height (or let a flex parent stretch it), otherwise
 * the scrollable page area collapses. Example:
 *
 * <pre>
 * PdfViewer viewer = PdfViewer.builder()
 *         .src(DownloadHandler.forFile(invoicePdf))
 *         .fileName("invoice-2026-001.pdf")
 *         .zoom(PdfZoom.PAGE_WIDTH)
 *         .sidebarOpen(true)
 *         .fullSize()
 *         .build();
 * </pre>
 *
 * @since 12.0.1
 */
@Tag("holon-pdf-viewer")
@JavaScript(value = "context://pdf/holon-pdf-viewer.js")
public class PdfViewer extends Component implements HasSize, HasStyle, Focusable<PdfViewer> {

	private static final long serialVersionUID = 1L;

	private static final String PROPERTY_SRC = "src";
	private static final String PROPERTY_FILE_NAME = "fileName";
	private static final String PROPERTY_PDFJS_BASE_URL = "pdfJsBaseUrl";
	private static final String ATTRIBUTE_SRC = "src";
	private static final String ATTRIBUTE_FILE_NAME = "file-name";
	private static final String ATTRIBUTE_SAVE_TARGET = "save-target";

	private static final String DEFAULT_FILE_NAME = "document.pdf";

	/** Mirrored server side so that {@link #getPage()} does not require a client round trip. */
	private int currentPage = 1;

	/** Mirrored server side; updated from the client {@code document-loaded} event. */
	private int pageCount = 0;

	private String fileName = DEFAULT_FILE_NAME;

	/**
	 * Default constructor. Creates an empty viewer; use {@link #setSrc(String)} or one of its overloads to
	 * supply a document.
	 */
	public PdfViewer() {
		super();
		getElement().setAttribute("tabindex", "0");
		// Apply the deployment-wide PDF.js location, if one is configured.
		setPdfJsBaseUrl(null);
		// Keep the server-side page mirror in sync without requiring user listeners.
		addPageChangeListener(event -> this.currentPage = event.getPage());
		addDocumentLoadListener(event -> {
			this.pageCount = event.getPageCount();
			this.currentPage = 1;
		});
	}

	/**
	 * Creates a viewer showing the document served by the given handler.
	 * @param src the download handler streaming the PDF bytes, not <code>null</code>
	 */
	public PdfViewer(DownloadHandler src) {
		this();
		setSrc(src);
	}

	/**
	 * Creates a viewer showing the document available at the given URL.
	 * @param src the document URL, not <code>null</code>
	 */
	public PdfViewer(String src) {
		this();
		setSrc(src);
	}

	/**
	 * Gets a fluent builder to create and configure a {@link PdfViewer}.
	 * @return a new builder, never <code>null</code>
	 */
	public static PdfViewerBuilder builder() {
		return new DefaultPdfViewerBuilder();
	}

	// -----------------------------------------------------------------------
	// Document source
	// -----------------------------------------------------------------------

	/**
	 * Sets the document to display using its URL.
	 * <p>
	 * The URL must be same origin, or be served with CORS headers that allow the application origin, otherwise
	 * the browser blocks the request.
	 * @param src the document URL, or <code>null</code> to clear the viewer
	 */
	public void setSrc(String src) {
		getElement().removeAttribute(ATTRIBUTE_SRC);
		if (src == null) {
			getElement().removeProperty(PROPERTY_SRC);
		} else {
			getElement().setProperty(PROPERTY_SRC, src);
		}
		resetDocumentState();
	}

	/**
	 * Sets the document to display using a {@link DownloadHandler}, which lets the PDF bytes be streamed from
	 * any backend source without exposing a public URL.
	 * @param src the download handler, not <code>null</code>
	 */
	public void setSrc(DownloadHandler src) {
		ObjectUtils.argumentNotNull(src, "Download handler must be not null");
		getElement().removeProperty(PROPERTY_SRC);
		getElement().setAttribute(ATTRIBUTE_SRC, src);
		resetDocumentState();
	}

	/**
	 * Sets the document to display from an in-memory byte array.
	 * <p>
	 * The array is retained for the lifetime of this component (or until the source is replaced), so prefer
	 * {@link #setSrc(DownloadHandler)} with a streaming handler for large documents.
	 * @param pdfBytes the raw PDF bytes, not <code>null</code>
	 * @param fileName the file name to use when downloading, not <code>null</code> nor empty
	 */
	public void setSrc(byte[] pdfBytes, String fileName) {
		ObjectUtils.argumentNotNull(pdfBytes, "PDF bytes must be not null");
		ObjectUtils.argumentNotNull(fileName, "File name must be not null");
		// Defensive copy: the caller must not be able to mutate the served bytes.
		final byte[] content = pdfBytes.clone();
		setFileName(fileName);
		setSrc(DownloadHandler.fromInputStream(event -> new DownloadResponse(new ByteArrayInputStream(content),
				fileName, "application/pdf", content.length)).inline());
	}

	/**
	 * Sets the document to display from a file on the server file system.
	 * @param pdfFile the PDF file, not <code>null</code>
	 */
	public void setSrc(File pdfFile) {
		ObjectUtils.argumentNotNull(pdfFile, "PDF file must be not null");
		setFileName(pdfFile.getName());
		setSrc(DownloadHandler.forFile(pdfFile).inline());
	}

	/**
	 * Clears the viewer, releasing the currently displayed document.
	 */
	public void clear() {
		setSrc((String) null);
	}

	private void resetDocumentState() {
		this.currentPage = 1;
		this.pageCount = 0;
	}

	private static String escapeJson(String value) {
		if (value == null) {
			return "";
		}
		final StringBuilder sb = new StringBuilder(value.length() + 8);
		for (int i = 0; i < value.length(); i++) {
			final char c = value.charAt(i);
			switch (c) {
			case '"' -> sb.append("\\\"");
			case '\\' -> sb.append("\\\\");
			case '\n' -> sb.append("\\n");
			case '\r' -> sb.append("\\r");
			case '\t' -> sb.append("\\t");
			default -> {
				if (c < 0x20) {
					sb.append(String.format("\\u%04x", (int) c));
				} else {
					sb.append(c);
				}
			}
			}
		}
		return sb.toString();
	}

	/**
	 * Sets the file name proposed by the browser when the user downloads the document, and used as the print
	 * job title.
	 * @param fileName the file name, or <code>null</code> to restore the default
	 */
	public void setFileName(String fileName) {
		this.fileName = (fileName == null || fileName.isBlank()) ? DEFAULT_FILE_NAME : fileName;
		getElement().removeAttribute(ATTRIBUTE_FILE_NAME);
		getElement().setProperty(PROPERTY_FILE_NAME, this.fileName);
	}

	/**
	 * Gets the file name used for downloads.
	 * @return the file name, never <code>null</code>
	 */
	public String getFileName() {
		return fileName;
	}

	/**
	 * Forces the current document to be re-fetched and re-rendered.
	 */
	public void reload() {
		getElement().callJsFunction("reload");
	}

	// -----------------------------------------------------------------------
	// PDF.js engine location
	// -----------------------------------------------------------------------

	/**
	 * Name of the system property setting the deployment-wide PDF.js base URL,
	 * <code>{@value}</code>.
	 */
	public static final String PDFJS_BASE_URL_PROPERTY = "holon.vaadin.pdf.pdfjs-base-url";

	private static volatile String defaultPdfJsBaseUrl = System.getProperty(PDFJS_BASE_URL_PROPERTY);

	private String pdfJsBaseUrl;

	/**
	 * Sets the deployment-wide base URL the PDF.js assets are loaded from, overriding the copy bundled into
	 * the module jar.
	 * <p>
	 * By default the viewer is fully self-hosted: the build packages the required subset of the
	 * <code>pdfjs-dist</code> release into <code>META-INF/resources/pdfjs</code>, which keeps the component
	 * working offline and in air-gapped installations, avoids leaking tenant IP addresses to a third party,
	 * and allows a <code>script-src 'self'</code> content security policy. Override this only to serve the
	 * assets from somewhere else, such as a shared corporate CDN or a dedicated asset host.
	 * <p>
	 * The special value <code>cdn</code> selects the public jsDelivr build of the pinned PDF.js version.
	 * Relative values are resolved against the application root client side, so they keep working under a
	 * non-root servlet context path. The value may also be set without code through the
	 * {@value #PDFJS_BASE_URL_PROPERTY} system property.
	 * <p>
	 * This is deployment configuration, not per-request state: it is read when a viewer is constructed, so
	 * changing it does not affect viewers that already exist.
	 * @param baseUrl the base URL, with or without a trailing slash, or <code>null</code> to restore the
	 *        bundled self-hosted default
	 */
	public static void setDefaultPdfJsBaseUrl(String baseUrl) {
		defaultPdfJsBaseUrl = baseUrl;
	}

	/**
	 * Gets the deployment-wide PDF.js base URL.
	 * @return the configured base URL, or <code>null</code> if the bundled self-hosted assets are in use
	 */
	public static String getDefaultPdfJsBaseUrl() {
		return defaultPdfJsBaseUrl;
	}

	/**
	 * Overrides, for this viewer only, the base URL the PDF.js assets are loaded from.
	 * <p>
	 * See {@link #setDefaultPdfJsBaseUrl(String)} for the expected layout. Changing the value re-imports the
	 * rendering engine and reloads the document.
	 * @param baseUrl the base URL, or <code>null</code> to fall back to the deployment default
	 */
	public void setPdfJsBaseUrl(String baseUrl) {
		this.pdfJsBaseUrl = baseUrl;
		final String effective = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.trim() : defaultPdfJsBaseUrl;
		if (effective == null || effective.isBlank()) {
			getElement().removeProperty(PROPERTY_PDFJS_BASE_URL);
		} else {
			getElement().setProperty(PROPERTY_PDFJS_BASE_URL, effective.trim());
		}
	}

	/**
	 * Gets the base URL this viewer loads the PDF.js assets from.
	 * @return the effective base URL, or <code>null</code> if the bundled self-hosted assets are in use
	 */
	public String getPdfJsBaseUrl() {
		return (pdfJsBaseUrl != null && !pdfJsBaseUrl.isBlank()) ? pdfJsBaseUrl.trim() : defaultPdfJsBaseUrl;
	}

	// -----------------------------------------------------------------------
	// Navigation
	// -----------------------------------------------------------------------

	/**
	 * Scrolls to the given page.
	 * @param page the 1-based page number; values outside the document range are clamped client side
	 */
	public void setPage(int page) {
		this.currentPage = Math.max(1, page);
		getElement().callJsFunction("goToPage", page);
	}

	/**
	 * Gets the page currently shown at the top of the viewport.
	 * <p>
	 * The value is mirrored from the client; register a {@link PageChangeEvent} listener to be notified of
	 * user-initiated changes.
	 * @return the 1-based current page number
	 */
	public int getPage() {
		return currentPage;
	}

	/**
	 * Gets the number of pages of the loaded document.
	 * @return the page count, or <code>0</code> if no document is loaded yet
	 */
	public int getPageCount() {
		return pageCount;
	}

	/**
	 * Scrolls to the next page.
	 */
	public void nextPage() {
		getElement().callJsFunction("nextPage");
	}

	/**
	 * Scrolls to the previous page.
	 */
	public void previousPage() {
		getElement().callJsFunction("previousPage");
	}

	// -----------------------------------------------------------------------
	// Zoom and rotation
	// -----------------------------------------------------------------------

	/**
	 * Sets a symbolic zoom mode, which is re-evaluated whenever the viewer is resized.
	 * @param zoom the zoom mode, not <code>null</code>
	 */
	public void setZoom(PdfZoom zoom) {
		ObjectUtils.argumentNotNull(zoom, "Zoom mode must be not null");
		getElement().setProperty("zoom", zoom.getClientValue());
	}

	/**
	 * Sets an explicit zoom factor.
	 * @param zoom the scale factor, where <code>1</code> means 100%; clamped client side to the range
	 *        <code>0.1</code>&#8230;<code>10</code>
	 */
	public void setZoom(double zoom) {
		getElement().setProperty("zoom", zoom);
	}

	/**
	 * Zooms in by one step of the predefined zoom ladder.
	 */
	public void zoomIn() {
		getElement().callJsFunction("zoomIn");
	}

	/**
	 * Zooms out by one step of the predefined zoom ladder.
	 */
	public void zoomOut() {
		getElement().callJsFunction("zoomOut");
	}

	/**
	 * Sets the page rotation.
	 * @param degrees the rotation in degrees; rounded to the nearest multiple of 90 and normalized to
	 *        <code>0</code>, <code>90</code>, <code>180</code> or <code>270</code>
	 */
	public void setRotation(int degrees) {
		getElement().setProperty("rotation", degrees);
	}

	/**
	 * Rotates the document relative to its current rotation.
	 * @param degrees the delta in degrees, typically <code>90</code> or <code>-90</code>
	 */
	public void rotate(int degrees) {
		getElement().callJsFunction("rotate", degrees);
	}

	// -----------------------------------------------------------------------
	// Search
	// -----------------------------------------------------------------------

	/**
	 * Opens the find bar and searches for the given phrase, highlighting every match and scrolling to the
	 * first one.
	 * <p>
	 * Register a {@link SearchResultEvent} listener to receive the match count.
	 * @param query the phrase to search for, not <code>null</code>
	 */
	public void search(String query) {
		ObjectUtils.argumentNotNull(query, "Search query must be not null");
		getElement().callJsFunction("find", query);
	}

	/**
	 * Shows or hides the find bar.
	 * @param visible <code>true</code> to open the find bar, <code>false</code> to close it and clear the
	 *        highlights
	 */
	public void setFindBarVisible(boolean visible) {
		getElement().callJsFunction("toggleFindBar", visible);
	}

	// -----------------------------------------------------------------------
	// Actions
	// -----------------------------------------------------------------------

	/**
	 * Triggers the browser print dialog for the loaded document.
	 * <p>
	 * Pages are rasterized at 150 DPI into a hidden same-origin frame, so printing works for every source
	 * type and does not depend on a browser PDF plug-in.
	 */
	public void print() {
		getElement().callJsFunction("print");
	}

	/**
	 * Triggers a client-side download of the loaded document, using {@link #getFileName()} as the file name.
	 */
	public void download() {
		getElement().callJsFunction("download");
	}

	/**
	 * Requests or exits browser full screen mode for this viewer.
	 * <p>
	 * Browsers only grant a full screen request during a user gesture, so calling this from a non-interactive
	 * server round trip may be rejected.
	 * @param fullscreen <code>true</code> to enter full screen, <code>false</code> to leave it
	 */
	public void setFullscreen(boolean fullscreen) {
		getElement().callJsFunction("toggleFullscreen", fullscreen);
	}

	// -----------------------------------------------------------------------
	// Toolbar configuration
	// -----------------------------------------------------------------------

	/**
	 * Shows or hides the whole toolbar.
	 * @param visible <code>true</code> to show the toolbar (default), <code>false</code> to hide it
	 */
	public void setToolbarVisible(boolean visible) {
		getElement().setProperty("toolbarVisible", visible);
	}

	/**
	 * Enables or disables the thumbnail sidebar and its toggle button.
	 * @param enabled <code>true</code> to allow the sidebar (default), <code>false</code> to remove it
	 */
	public void setSidebarEnabled(boolean enabled) {
		getElement().setProperty("sidebarEnabled", enabled);
	}

	/**
	 * Opens or closes the thumbnail sidebar.
	 * @param open <code>true</code> to open the sidebar, <code>false</code> to close it (default)
	 */
	public void setSidebarOpen(boolean open) {
		getElement().setProperty("sidebarOpen", open);
	}

	/**
	 * Enables or disables the zoom controls.
	 * @param enabled <code>true</code> to show the zoom controls (default), <code>false</code> to hide them
	 */
	public void setZoomEnabled(boolean enabled) {
		getElement().setProperty("zoomEnabled", enabled);
	}

	/**
	 * Enables or disables the rotation controls.
	 * @param enabled <code>true</code> to show the rotation buttons (default), <code>false</code> to hide them
	 */
	public void setRotateEnabled(boolean enabled) {
		getElement().setProperty("rotateEnabled", enabled);
	}

	/**
	 * Enables or disables the search feature.
	 * @param enabled <code>true</code> to show the find button (default), <code>false</code> to hide it and
	 *        disable the <code>Ctrl+F</code> shortcut
	 */
	public void setSearchEnabled(boolean enabled) {
		getElement().setProperty("searchEnabled", enabled);
	}

	/**
	 * Enables or disables the print button.
	 * @param enabled <code>true</code> to show the print button (default), <code>false</code> to hide it
	 */
	public void setPrintEnabled(boolean enabled) {
		getElement().setProperty("printEnabled", enabled);
	}

	/**
	 * Enables or disables the download button.
	 * @param enabled <code>true</code> to show the download button (default), <code>false</code> to hide it
	 */
	public void setDownloadEnabled(boolean enabled) {
		getElement().setProperty("downloadEnabled", enabled);
	}

	/**
	 * Enables or disables the full screen button.
	 * @param enabled <code>true</code> to show the full screen button (default), <code>false</code> to hide it
	 */
	public void setFullscreenEnabled(boolean enabled) {
		getElement().setProperty("fullscreenEnabled", enabled);
	}

	/**
	 * Sets the localized texts used by the toolbar, find bar and status messages.
	 * @param i18n the translations, or <code>null</code> to restore the built-in defaults
	 */
	public void setI18n(PdfViewerI18n i18n) {
		getElement().setProperty("i18n", (i18n != null) ? i18n.toJson() : "{}");
	}

	// -----------------------------------------------------------------------
	// Annotations
	// -----------------------------------------------------------------------

	/**
	 * Enables or disables interactive annotation editing.
	 * <p>
	 * When enabled, an <em>Annotate</em> toggle appears in the toolbar, revealing a second toolbar with the
	 * tools of {@link PdfAnnotationTool}, colour and size controls, the predefined stamps and undo / redo /
	 * delete buttons. Annotations are real PDF annotations and are embedded into the bytes produced by
	 * {@link #download()} and {@link #saveAnnotations()}.
	 * <p>
	 * Because PDF.js can only create its annotation editor while a document is being opened, toggling this
	 * setting on an already loaded document transparently reloads it, discarding unsaved annotations.
	 * @param enabled <code>true</code> to allow annotation editing, <code>false</code> to disable it (default)
	 */
	public void setAnnotationsEnabled(boolean enabled) {
		getElement().setProperty("annotationsEnabled", enabled);
	}

	/**
	 * Sets the handler receiving the annotated document when the user saves it.
	 * <p>
	 * The handler is invoked with a {@code multipart/form-data} upload whose single part carries the full PDF
	 * bytes, annotations included, under {@link #getFileName()}. Setting a handler also enables the toolbar
	 * save button and the <code>Ctrl+S</code> shortcut.
	 * <p>
	 * Example:
	 *
	 * <pre>
	 * viewer.setSaveHandler(UploadHandler.inMemory((meta, bytes) -&gt; repository.store(meta.fileName(), bytes)));
	 * </pre>
	 *
	 * @param handler the upload handler receiving the annotated document, or <code>null</code> to remove it
	 *        and hide the save button
	 */
	public void setSaveHandler(UploadHandler handler) {
		if (handler == null) {
			getElement().removeAttribute(ATTRIBUTE_SAVE_TARGET);
			getElement().setProperty("saveEnabled", false);
		} else {
			getElement().setAttribute(ATTRIBUTE_SAVE_TARGET, handler);
			getElement().setProperty("saveEnabled", true);
		}
	}

	/**
	 * Activates an annotation tool, as if the user had clicked its toolbar button.
	 * <p>
	 * Requires {@link #setAnnotationsEnabled(boolean)} to have been enabled; selecting any tool other than
	 * {@link PdfAnnotationTool#NONE} also opens the annotation toolbar.
	 * @param tool the tool to activate, not <code>null</code>
	 */
	public void setAnnotationTool(PdfAnnotationTool tool) {
		ObjectUtils.argumentNotNull(tool, "Annotation tool must be not null");
		getElement().callJsFunction("setTool", tool.getClientValue());
	}

	/**
	 * Shows or hides the annotation toolbar.
	 * @param visible <code>true</code> to open the annotation toolbar, <code>false</code> to close it and
	 *        deactivate the current tool
	 */
	public void setAnnotationToolbarVisible(boolean visible) {
		getElement().callJsFunction("toggleEditBar", visible);
	}

	/**
	 * Sets which predefined stamps are offered in the annotation toolbar drop-down.
	 * <p>
	 * Defaults to {@link PdfStamp#PAID}, {@link PdfStamp#APPROVED} and {@link PdfStamp#REJECTED}. Passing an
	 * empty list hides the stamp controls.
	 * @param stamps the stamps to offer, not <code>null</code>
	 */
	public void setStampPresets(PdfStamp... stamps) {
		ObjectUtils.argumentNotNull(stamps, "Stamps must be not null");
		setStampPresets(Arrays.stream(stamps).map(PdfStamp::getClientValue).collect(Collectors.toList()));
	}

	/**
	 * Sets which stamps are offered in the annotation toolbar drop-down, using arbitrary labels.
	 * <p>
	 * Labels matching a {@link PdfStamp} identifier reuse its colour; any other label is rendered with the
	 * colour currently selected in the annotation toolbar.
	 * @param stamps the stamp labels to offer, not <code>null</code>
	 */
	public void setStampPresets(List<String> stamps) {
		ObjectUtils.argumentNotNull(stamps, "Stamps must be not null");
		final StringBuilder json = new StringBuilder("[");
		for (int i = 0; i < stamps.size(); i++) {
			if (i > 0) {
				json.append(',');
			}
			json.append('"').append(escapeJson(stamps.get(i))).append('"');
		}
		getElement().setProperty("stampPresets", json.append(']').toString());
	}

	/**
	 * Applies a predefined rubber-stamp badge to the current page.
	 * <p>
	 * The stamp is inserted as a movable, resizable image annotation and can be undone with {@link #undo()}.
	 * @param stamp the stamp to apply, not <code>null</code>
	 */
	public void addStamp(PdfStamp stamp) {
		ObjectUtils.argumentNotNull(stamp, "Stamp must be not null");
		addStamp(stamp.getClientValue());
	}

	/**
	 * Applies a rubber-stamp badge with an arbitrary label to the current page.
	 * @param label the stamp text, not <code>null</code> nor empty
	 */
	public void addStamp(String label) {
		ObjectUtils.argumentNotNull(label, "Stamp label must be not null");
		getElement().callJsFunction("addStamp", label);
	}

	/**
	 * Undoes the last annotation change.
	 */
	public void undo() {
		getElement().executeJs("this._uiManager && this._uiManager.undo()");
	}

	/**
	 * Redoes the last undone annotation change.
	 */
	public void redo() {
		getElement().executeJs("this._uiManager && this._uiManager.redo()");
	}

	/**
	 * Deletes the currently selected annotations.
	 */
	public void deleteSelectedAnnotations() {
		getElement().executeJs("this._uiManager && this._uiManager.delete()");
	}

	/**
	 * Discards every unsaved annotation by re-opening the document from its source.
	 */
	public void discardAnnotations() {
		getElement().callJsFunction("discardAnnotations");
	}

	/**
	 * Serializes the document with its annotations and uploads it to the handler registered through
	 * {@link #setSaveHandler(UploadHandler)}.
	 * <p>
	 * Does nothing if no handler is registered. Register an
	 * {@link #addAnnotationsSavedListener(ComponentEventListener) annotations saved listener} to be notified
	 * once the upload completed.
	 */
	public void saveAnnotations() {
		getElement().callJsFunction("save");
	}

	// -----------------------------------------------------------------------
	// Events
	// -----------------------------------------------------------------------

	/**
	 * Adds a listener notified whenever a document finishes loading.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addDocumentLoadListener(ComponentEventListener<DocumentLoadEvent> listener) {
		return addListener(DocumentLoadEvent.class, listener);
	}

	/**
	 * Adds a listener notified whenever the visible page changes, whether by scrolling or by using the
	 * navigation controls.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addPageChangeListener(ComponentEventListener<PageChangeEvent> listener) {
		return addListener(PageChangeEvent.class, listener);
	}

	/**
	 * Adds a listener notified whenever a search completes.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addSearchResultListener(ComponentEventListener<SearchResultEvent> listener) {
		return addListener(SearchResultEvent.class, listener);
	}

	/**
	 * Adds a listener notified whenever the client-side viewer reports a failure, for example because the
	 * document could not be opened.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addErrorListener(ComponentEventListener<PdfErrorEvent> listener) {
		return addListener(PdfErrorEvent.class, listener);
	}

	/**
	 * Adds a listener notified whenever the set of unsaved annotations becomes non-empty or empty again.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addAnnotationsChangedListener(ComponentEventListener<AnnotationsChangedEvent> listener) {
		return addListener(AnnotationsChangedEvent.class, listener);
	}

	/**
	 * Adds a listener notified once the annotated document has been successfully uploaded to the handler
	 * registered through {@link #setSaveHandler(UploadHandler)}.
	 * <p>
	 * The listener runs after the upload handler itself, so the stored document is already available.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addAnnotationsSavedListener(ComponentEventListener<AnnotationsSavedEvent> listener) {
		return addListener(AnnotationsSavedEvent.class, listener);
	}

	/**
	 * Adds a listener notified whenever the active annotation tool changes.
	 * @param listener the listener, not <code>null</code>
	 * @return a registration to remove the listener
	 */
	public Registration addAnnotationToolChangeListener(
			ComponentEventListener<AnnotationToolChangeEvent> listener) {
		return addListener(AnnotationToolChangeEvent.class, listener);
	}

	/**
	 * Fired when the set of unsaved annotations becomes non-empty, or empty again.
	 */
	@DomEvent("annotations-changed")
	public static class AnnotationsChangedEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final boolean dirty;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param dirty whether the document currently carries annotations
		 */
		public AnnotationsChangedEvent(PdfViewer source, boolean fromClient,
				@EventData("event.detail.dirty") boolean dirty) {
			super(source, fromClient);
			this.dirty = dirty;
		}

		/**
		 * Gets whether the document currently carries annotations.
		 * @return <code>true</code> if at least one annotation exists
		 */
		public boolean isDirty() {
			return dirty;
		}
	}

	/**
	 * Fired once the annotated document has been uploaded to the registered save handler.
	 */
	@DomEvent("annotations-saved")
	public static class AnnotationsSavedEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final String fileName;
		private final int size;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param fileName the uploaded file name
		 * @param size the uploaded size in bytes
		 */
		public AnnotationsSavedEvent(PdfViewer source, boolean fromClient,
				@EventData("event.detail.fileName") String fileName, @EventData("event.detail.size") int size) {
			super(source, fromClient);
			this.fileName = fileName;
			this.size = size;
		}

		/**
		 * Gets the name under which the document was uploaded.
		 * @return the file name
		 */
		public String getFileName() {
			return fileName;
		}

		/**
		 * Gets the size of the uploaded document.
		 * @return the size in bytes
		 */
		public int getSize() {
			return size;
		}
	}

	/**
	 * Fired when the active annotation tool changes, whether from the toolbar or from the server side.
	 */
	@DomEvent("tool-changed")
	public static class AnnotationToolChangeEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final PdfAnnotationTool tool;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param tool the client-side identifier of the activated tool
		 */
		public AnnotationToolChangeEvent(PdfViewer source, boolean fromClient,
				@EventData("event.detail.tool") String tool) {
			super(source, fromClient);
			this.tool = Arrays.stream(PdfAnnotationTool.values())
					.filter(candidate -> candidate.getClientValue().equals(tool)).findFirst()
					.orElse(PdfAnnotationTool.NONE);
		}

		/**
		 * Gets the activated tool.
		 * @return the tool, never <code>null</code>
		 */
		public PdfAnnotationTool getTool() {
			return tool;
		}
	}

	/**
	 * Fired when a document has been successfully loaded and its page count is known.
	 */
	@DomEvent("document-loaded")
	public static class DocumentLoadEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final int pageCount;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param pageCount the number of pages of the loaded document
		 */
		public DocumentLoadEvent(PdfViewer source, boolean fromClient,
				@EventData("event.detail.pages") int pageCount) {
			super(source, fromClient);
			this.pageCount = pageCount;
		}

		/**
		 * Gets the number of pages of the loaded document.
		 * @return the page count
		 */
		public int getPageCount() {
			return pageCount;
		}
	}

	/**
	 * Fired when the page shown at the top of the viewport changes.
	 */
	@DomEvent("page-changed")
	public static class PageChangeEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final int page;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param page the new 1-based page number
		 */
		public PageChangeEvent(PdfViewer source, boolean fromClient, @EventData("event.detail.page") int page) {
			super(source, fromClient);
			this.page = page;
		}

		/**
		 * Gets the new current page.
		 * @return the 1-based page number
		 */
		public int getPage() {
			return page;
		}
	}

	/**
	 * Fired when a search completes, whether or not it produced matches.
	 */
	@DomEvent("search-result")
	public static class SearchResultEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final String query;
		private final int matchCount;
		private final int currentMatch;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param query the searched phrase
		 * @param matchCount the total number of matches
		 * @param currentMatch the 1-based index of the highlighted match, or <code>0</code> if there is none
		 */
		public SearchResultEvent(PdfViewer source, boolean fromClient,
				@EventData("event.detail.query") String query,
				@EventData("event.detail.matches") int matchCount,
				@EventData("event.detail.current") int currentMatch) {
			super(source, fromClient);
			this.query = query;
			this.matchCount = matchCount;
			this.currentMatch = currentMatch;
		}

		/**
		 * Gets the searched phrase.
		 * @return the query
		 */
		public String getQuery() {
			return query;
		}

		/**
		 * Gets the total number of matches found in the document.
		 * @return the match count
		 */
		public int getMatchCount() {
			return matchCount;
		}

		/**
		 * Gets the index of the currently highlighted match.
		 * @return the 1-based match index, or <code>0</code> if there is no match
		 */
		public int getCurrentMatch() {
			return currentMatch;
		}
	}

	/**
	 * Fired when the client-side viewer reports a failure.
	 */
	@DomEvent("pdf-error")
	public static class PdfErrorEvent extends ComponentEvent<PdfViewer> implements Serializable {

		private static final long serialVersionUID = 1L;

		private final String message;

		/**
		 * Constructor.
		 * @param source the viewer
		 * @param fromClient whether the event originated from the client
		 * @param message the failure description reported by the client
		 */
		public PdfErrorEvent(PdfViewer source, boolean fromClient,
				@EventData("event.detail.message") String message) {
			super(source, fromClient);
			this.message = message;
		}

		/**
		 * Gets the failure description reported by the client.
		 * @return the error message
		 */
		public String getMessage() {
			return message;
		}
	}

}
