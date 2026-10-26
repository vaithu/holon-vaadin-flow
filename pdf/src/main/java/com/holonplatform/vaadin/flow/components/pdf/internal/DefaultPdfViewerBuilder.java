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
package com.holonplatform.vaadin.flow.components.pdf.internal;

import java.io.File;

import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.components.pdf.PdfAnnotationTool;
import com.holonplatform.vaadin.flow.components.pdf.PdfStamp;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewer;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewerBuilder;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewerI18n;
import com.holonplatform.vaadin.flow.components.pdf.PdfZoom;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.UploadHandler;

/**
 * Default {@link PdfViewerBuilder} implementation.
 *
 * <p>
 * Configuration is applied eagerly to the {@link PdfViewer} instance held by the builder, so
 * {@link #build()} simply returns it.
 *
 * @since 12.0.1
 */
public class DefaultPdfViewerBuilder implements PdfViewerBuilder {

	private final PdfViewer instance = new PdfViewer();

	@Override
	public PdfViewerBuilder src(String src) {
		ObjectUtils.argumentNotNull(src, "Source URL must be not null");
		instance.setSrc(src);
		return this;
	}

	@Override
	public PdfViewerBuilder src(DownloadHandler src) {
		instance.setSrc(src);
		return this;
	}

	@Override
	public PdfViewerBuilder src(byte[] pdfBytes, String fileName) {
		instance.setSrc(pdfBytes, fileName);
		return this;
	}

	@Override
	public PdfViewerBuilder src(File pdfFile) {
		instance.setSrc(pdfFile);
		return this;
	}

	@Override
	public PdfViewerBuilder fileName(String fileName) {
		ObjectUtils.argumentNotNull(fileName, "File name must be not null");
		instance.setFileName(fileName);
		return this;
	}

	@Override
	public PdfViewerBuilder pdfJsBaseUrl(String pdfJsBaseUrl) {
		instance.setPdfJsBaseUrl(pdfJsBaseUrl);
		return this;
	}

	@Override
	public PdfViewerBuilder page(int page) {
		instance.setPage(page);
		return this;
	}

	@Override
	public PdfViewerBuilder zoom(PdfZoom zoom) {
		instance.setZoom(zoom);
		return this;
	}

	@Override
	public PdfViewerBuilder zoom(double zoom) {
		instance.setZoom(zoom);
		return this;
	}

	@Override
	public PdfViewerBuilder rotation(int degrees) {
		instance.setRotation(degrees);
		return this;
	}

	@Override
	public PdfViewerBuilder toolbarVisible(boolean visible) {
		instance.setToolbarVisible(visible);
		return this;
	}

	@Override
	public PdfViewerBuilder sidebarEnabled(boolean enabled) {
		instance.setSidebarEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder sidebarOpen(boolean open) {
		instance.setSidebarOpen(open);
		return this;
	}

	@Override
	public PdfViewerBuilder zoomEnabled(boolean enabled) {
		instance.setZoomEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder rotateEnabled(boolean enabled) {
		instance.setRotateEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder searchEnabled(boolean enabled) {
		instance.setSearchEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder printEnabled(boolean enabled) {
		instance.setPrintEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder downloadEnabled(boolean enabled) {
		instance.setDownloadEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder fullscreenEnabled(boolean enabled) {
		instance.setFullscreenEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder i18n(PdfViewerI18n i18n) {
		ObjectUtils.argumentNotNull(i18n, "I18n configuration must be not null");
		instance.setI18n(i18n);
		return this;
	}

	@Override
	public PdfViewerBuilder annotationsEnabled(boolean enabled) {
		instance.setAnnotationsEnabled(enabled);
		return this;
	}

	@Override
	public PdfViewerBuilder saveHandler(UploadHandler handler) {
		ObjectUtils.argumentNotNull(handler, "Upload handler must be not null");
		instance.setSaveHandler(handler);
		return this;
	}

	@Override
	public PdfViewerBuilder stampPresets(PdfStamp... stamps) {
		instance.setStampPresets(stamps);
		return this;
	}

	@Override
	public PdfViewerBuilder annotationTool(PdfAnnotationTool tool) {
		instance.setAnnotationTool(tool);
		return this;
	}

	@Override
	public PdfViewerBuilder width(String width) {
		instance.setWidth(width);
		return this;
	}

	@Override
	public PdfViewerBuilder height(String height) {
		instance.setHeight(height);
		return this;
	}

	@Override
	public PdfViewerBuilder fullSize() {
		instance.setSizeFull();
		return this;
	}

	@Override
	public PdfViewerBuilder styleNames(String... classNames) {
		ObjectUtils.argumentNotNull(classNames, "Class names must be not null");
		instance.addClassNames(classNames);
		return this;
	}

	@Override
	public PdfViewerBuilder withDocumentLoadListener(ComponentEventListener<PdfViewer.DocumentLoadEvent> listener) {
		instance.addDocumentLoadListener(listener);
		return this;
	}

	@Override
	public PdfViewerBuilder withPageChangeListener(ComponentEventListener<PdfViewer.PageChangeEvent> listener) {
		instance.addPageChangeListener(listener);
		return this;
	}

	@Override
	public PdfViewerBuilder withSearchResultListener(ComponentEventListener<PdfViewer.SearchResultEvent> listener) {
		instance.addSearchResultListener(listener);
		return this;
	}

	@Override
	public PdfViewerBuilder withErrorListener(ComponentEventListener<PdfViewer.PdfErrorEvent> listener) {
		instance.addErrorListener(listener);
		return this;
	}

	@Override
	public PdfViewerBuilder withAnnotationsChangedListener(
			ComponentEventListener<PdfViewer.AnnotationsChangedEvent> listener) {
		instance.addAnnotationsChangedListener(listener);
		return this;
	}

	@Override
	public PdfViewerBuilder withAnnotationsSavedListener(
			ComponentEventListener<PdfViewer.AnnotationsSavedEvent> listener) {
		instance.addAnnotationsSavedListener(listener);
		return this;
	}

	@Override
	public PdfViewer build() {
		return instance;
	}

}
