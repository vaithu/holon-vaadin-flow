package com.iyensoft.vaadin.flow.io.components;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import com.iyensoft.vaadin.flow.io.engine.ImportTemplate;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Builds the download links used by the import and export dialogs.
 *
 * @since 12.0.1
 */
final class BulkIoDownloads {

	private BulkIoDownloads() {
	}

	/**
	 * Build a link that downloads the import template for a schema.
	 *
	 * <p>
	 * Templates are a header row, one example row and the guidance block, so they are small enough
	 * to render into memory on demand. Generating them per request also means they can never go
	 * stale relative to the schema.
	 * </p>
	 *
	 * @param schema the schema to describe
	 * @param format the template format
	 * @param text the link text
	 * @return the download link
	 */
	static Anchor templateLink(ImportSchema schema, TabularFormat format, String text) {
		final String fileName = ImportTemplate.fileName(schema, format);
		final DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
			final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
			ImportTemplate.write(schema, format, buffer);
			final byte[] bytes = buffer.toByteArray();
			return new DownloadResponse(new ByteArrayInputStream(bytes), fileName, format.getContentType(),
					bytes.length);
		}, fileName);
		return link(handler, text, false);
	}

	/**
	 * Build a link that downloads every template in one zip archive.
	 *
	 * @param schemas the schemas to describe, one template per schema
	 * @param format the format of the templates inside the archive
	 * @param text the link text
	 * @param primary whether to render the link as the primary action
	 * @return the download link
	 */
	static Anchor archiveLink(List<ImportSchema> schemas, TabularFormat format, String text, boolean primary) {
		final String fileName = ImportTemplate.archiveFileName(format);
		final DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
			final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
			ImportTemplate.writeArchive(schemas, format, buffer);
			final byte[] bytes = buffer.toByteArray();
			return new DownloadResponse(new ByteArrayInputStream(bytes), fileName, "application/zip", bytes.length);
		}, fileName);
		return link(handler, text, primary);
	}

	private static Anchor link(DownloadHandler handler, String text, boolean primary) {
		final Anchor anchor = new Anchor(handler, "");
		anchor.getElement().setAttribute("download", true);
		anchor.getStyle().set("text-decoration", "none");
		final Button button = new Button(text);
		button.addThemeVariants(primary ? ButtonVariant.LUMO_PRIMARY : ButtonVariant.LUMO_TERTIARY_INLINE);
		anchor.add(button);
		return anchor;
	}

}
