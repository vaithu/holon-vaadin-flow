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
package com.holonplatform.vaadin.flow.demo.ui.views;

import java.io.ByteArrayInputStream;
import java.util.regex.Pattern;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

/**
 * Builds a download {@link Anchor} for a freshly generated PDF, using Vaadin 25's
 * {@link DownloadHandler} API rather than the superseded {@code StreamResource} pattern.
 */
final class PdfDownloadHelper {

	/** Path separators, Windows-reserved characters and control characters. */
	private static final Pattern UNSAFE = Pattern.compile("[\\\\/:*?\"<>|\\x00-\\x1F]");

	/** Collapses runs of replacement underscores. */
	private static final Pattern RUN_OF_UNDERSCORES = Pattern.compile("_+");

	private PdfDownloadHelper() {
	}

	/**
	 * Builds a hidden PDF download anchor. Must be called on the Vaadin UI thread: the constructor
	 * registers the handler with the current session's resource registry.
	 * @param pdfBytes the document bytes, not <code>null</code>
	 * @param filename the suggested filename, not <code>null</code> and not blank
	 * @return the anchor
	 */
	static Anchor pdfAnchor(byte[] pdfBytes, String filename) {
		Anchor anchor = new Anchor(pdfDownloadHandler(pdfBytes, filename), sanitize(filename));
		anchor.getElement().getStyle().set("display", "none");
		return anchor;
	}

	/**
	 * Builds a {@link DownloadHandler} for a PDF. No UI context is required at this point.
	 * @param pdfBytes the document bytes, not <code>null</code>
	 * @param filename the suggested filename, not <code>null</code> and not blank
	 * @return the download handler
	 */
	static DownloadHandler pdfDownloadHandler(byte[] pdfBytes, String filename) {
		return DownloadHandler.fromInputStream(event -> buildResponse(pdfBytes, filename, "application/pdf"));
	}

	/**
	 * Builds a {@link DownloadResponse} from bytes, filename and MIME type.
	 * @param bytes the content, not <code>null</code>
	 * @param filename the suggested filename, not <code>null</code> and not blank
	 * @param contentType the MIME type, not <code>null</code> and not blank
	 * @return the download response
	 */
	static DownloadResponse buildResponse(byte[] bytes, String filename, String contentType) {
		if (bytes == null) {
			throw new IllegalArgumentException("Bytes must not be null");
		}
		if (filename == null || filename.isBlank()) {
			throw new IllegalArgumentException("Filename must not be null or blank");
		}
		if (contentType == null || contentType.isBlank()) {
			throw new IllegalArgumentException("Content type must not be null or blank");
		}
		return new DownloadResponse(new ByteArrayInputStream(bytes), sanitize(filename), contentType, bytes.length);
	}

	/**
	 * Strips characters that confuse browsers and file systems in a {@code Content-Disposition}
	 * filename.
	 * @param filename the raw filename, not <code>null</code>
	 * @return the sanitized filename
	 */
	static String sanitize(String filename) {
		String cleaned = UNSAFE.matcher(filename).replaceAll("_");
		return RUN_OF_UNDERSCORES.matcher(cleaned).replaceAll("_").strip();
	}
}
