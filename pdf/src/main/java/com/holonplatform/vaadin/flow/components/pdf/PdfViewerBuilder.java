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

import java.io.File;

import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.UploadHandler;

/**
 * Fluent builder for {@link PdfViewer} instances.
 *
 * <p>
 * Obtain an instance through {@link PdfViewer#builder()}.
 *
 * @since 12.0.1
 */
public interface PdfViewerBuilder {

	/**
	 * Sets the document to display using its URL.
	 * @param src the document URL, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder src(String src);

	/**
	 * Sets the document to display using a {@link DownloadHandler}.
	 * @param src the download handler, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder src(DownloadHandler src);

	/**
	 * Sets the document to display from an in-memory byte array.
	 * @param pdfBytes the raw PDF bytes, not <code>null</code>
	 * @param fileName the file name to use when downloading, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder src(byte[] pdfBytes, String fileName);

	/**
	 * Sets the document to display from a file on the server file system.
	 * @param pdfFile the PDF file, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder src(File pdfFile);

	/**
	 * Sets the file name proposed when downloading and used as the print job title.
	 * @param fileName the file name, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder fileName(String fileName);

	/**
	 * Overrides the base URL the PDF.js assets are loaded from, for deployments that self-host them instead
	 * of using the public CDN.
	 * @param pdfJsBaseUrl the base URL, or <code>null</code> to use the deployment default
	 * @return this builder
	 * @see PdfViewer#setPdfJsBaseUrl(String)
	 */
	PdfViewerBuilder pdfJsBaseUrl(String pdfJsBaseUrl);

	/**
	 * Sets the initial page.
	 * @param page the 1-based page number
	 * @return this builder
	 */
	PdfViewerBuilder page(int page);

	/**
	 * Sets a symbolic zoom mode.
	 * @param zoom the zoom mode, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder zoom(PdfZoom zoom);

	/**
	 * Sets an explicit zoom factor, where <code>1</code> means 100%.
	 * @param zoom the scale factor
	 * @return this builder
	 */
	PdfViewerBuilder zoom(double zoom);

	/**
	 * Sets the initial page rotation.
	 * @param degrees the rotation in degrees, rounded to the nearest multiple of 90
	 * @return this builder
	 */
	PdfViewerBuilder rotation(int degrees);

	/**
	 * Shows or hides the whole toolbar.
	 * @param visible whether the toolbar is visible
	 * @return this builder
	 */
	PdfViewerBuilder toolbarVisible(boolean visible);

	/**
	 * Enables or disables the thumbnail sidebar.
	 * @param enabled whether the sidebar is available
	 * @return this builder
	 */
	PdfViewerBuilder sidebarEnabled(boolean enabled);

	/**
	 * Opens or closes the thumbnail sidebar initially.
	 * @param open whether the sidebar starts open
	 * @return this builder
	 */
	PdfViewerBuilder sidebarOpen(boolean open);

	/**
	 * Enables or disables the zoom controls.
	 * @param enabled whether the zoom controls are shown
	 * @return this builder
	 */
	PdfViewerBuilder zoomEnabled(boolean enabled);

	/**
	 * Enables or disables the rotation controls.
	 * @param enabled whether the rotation buttons are shown
	 * @return this builder
	 */
	PdfViewerBuilder rotateEnabled(boolean enabled);

	/**
	 * Enables or disables the search feature.
	 * @param enabled whether searching is available
	 * @return this builder
	 */
	PdfViewerBuilder searchEnabled(boolean enabled);

	/**
	 * Enables or disables the print button.
	 * @param enabled whether printing is available
	 * @return this builder
	 */
	PdfViewerBuilder printEnabled(boolean enabled);

	/**
	 * Enables or disables the download button.
	 * @param enabled whether downloading is available
	 * @return this builder
	 */
	PdfViewerBuilder downloadEnabled(boolean enabled);

	/**
	 * Enables or disables the full screen button.
	 * @param enabled whether the full screen toggle is shown
	 * @return this builder
	 */
	PdfViewerBuilder fullscreenEnabled(boolean enabled);

	/**
	 * Sets the localized toolbar and message texts.
	 * @param i18n the translations, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder i18n(PdfViewerI18n i18n);

	/**
	 * Enables interactive annotation editing: free text, highlight, freehand drawing, image stamps and the
	 * predefined rubber-stamp badges.
	 * @param enabled whether annotation editing is allowed
	 * @return this builder
	 */
	PdfViewerBuilder annotationsEnabled(boolean enabled);

	/**
	 * Sets the handler receiving the annotated document when the user saves it, and shows the save button.
	 * @param handler the upload handler, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder saveHandler(UploadHandler handler);

	/**
	 * Sets which predefined stamps are offered in the annotation toolbar.
	 * @param stamps the stamps, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder stampPresets(PdfStamp... stamps);

	/**
	 * Sets the initially active annotation tool.
	 * @param tool the tool, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder annotationTool(PdfAnnotationTool tool);

	/**
	 * Sets the component width.
	 * @param width a CSS length, or <code>null</code> to remove the explicit width
	 * @return this builder
	 */
	PdfViewerBuilder width(String width);

	/**
	 * Sets the component height.
	 * @param height a CSS length, or <code>null</code> to remove the explicit height
	 * @return this builder
	 */
	PdfViewerBuilder height(String height);

	/**
	 * Sizes the component to 100% width and height.
	 * @return this builder
	 */
	PdfViewerBuilder fullSize();

	/**
	 * Adds one or more CSS class names to the component.
	 * @param classNames the class names, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder styleNames(String... classNames);

	/**
	 * Adds a document load listener.
	 * @param listener the listener, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder withDocumentLoadListener(ComponentEventListener<PdfViewer.DocumentLoadEvent> listener);

	/**
	 * Adds a page change listener.
	 * @param listener the listener, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder withPageChangeListener(ComponentEventListener<PdfViewer.PageChangeEvent> listener);

	/**
	 * Adds a search result listener.
	 * @param listener the listener, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder withSearchResultListener(ComponentEventListener<PdfViewer.SearchResultEvent> listener);

	/**
	 * Adds an error listener.
	 * @param listener the listener, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder withErrorListener(ComponentEventListener<PdfViewer.PdfErrorEvent> listener);

	/**
	 * Adds an annotations changed listener.
	 * @param listener the listener, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder withAnnotationsChangedListener(
			ComponentEventListener<PdfViewer.AnnotationsChangedEvent> listener);

	/**
	 * Adds an annotations saved listener.
	 * @param listener the listener, not <code>null</code>
	 * @return this builder
	 */
	PdfViewerBuilder withAnnotationsSavedListener(
			ComponentEventListener<PdfViewer.AnnotationsSavedEvent> listener);

	/**
	 * Builds the configured viewer.
	 * @return a new {@link PdfViewer} instance, never <code>null</code>
	 */
	PdfViewer build();

}
