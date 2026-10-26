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
package com.holonplatform.vaadin.flow.pdf.generator.template;

import java.awt.Color;

import org.openpdf.text.Element;
import org.openpdf.text.Image;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException;

/**
 * Layout primitives for embedding a {@link PaymentQr} into a document.
 *
 * @since 12.0.1
 */
public final class QrPrimitives {

	/** Rendered side length of an embedded QR code, in PDF points. */
	public static final float QR_SIZE_PT = 100f;

	/** Padding applied inside the bordered QR cell, in PDF points. */
	private static final float QR_PADDING_PT = 8f;

	/** Width of the QR column: the code plus its padding and border. */
	private static final float QR_COLUMN_PT = QR_SIZE_PT + (2 * QR_PADDING_PT) + 2f;

	/** Width of the caption column, in PDF points. */
	private static final float CAPTION_COLUMN_PT = 150f;

	private QrPrimitives() {
	}

	/**
	 * Converts raw PNG bytes into an OpenPDF image scaled to fit a square of the given size.
	 * @param pngBytes the PNG bytes, not <code>null</code>
	 * @param sizePt the target side length in PDF points
	 * @return the scaled image, never <code>null</code>
	 * @throws PdfGenerationException if the bytes could not be decoded
	 */
	public static Image toImage(byte[] pngBytes, float sizePt) {
		try {
			Image image = Image.getInstance(pngBytes);
			image.scaleToFit(sizePt, sizePt);
			return image;
		} catch (Exception e) {
			throw new PdfGenerationException("Failed to decode the generated QR code image", e);
		}
	}

	/**
	 * Creates a bordered cell holding a QR code, optionally captioned underneath.
	 * @param pngBytes the QR code PNG bytes, not <code>null</code>
	 * @param caption an optional caption, may be <code>null</code> or blank
	 * @param fonts the active typography, not <code>null</code>
	 * @param borderColor the border color, not <code>null</code>
	 * @return the cell
	 */
	public static PdfPCell borderedQrPanel(byte[] pngBytes, String caption, RenderContext.Fonts fonts,
			Color borderColor) {
		PdfPCell cell = new PdfPCell();
		cell.setBorder(Rectangle.BOX);
		cell.setBorderWidth(0.5f);
		cell.setBorderColor(borderColor);
		cell.setHorizontalAlignment(Element.ALIGN_CENTER);
		cell.setVerticalAlignment(Element.ALIGN_TOP);
		cell.setPadding(QR_PADDING_PT);
		cell.addElement(toImage(pngBytes, QR_SIZE_PT));
		if (caption != null && !caption.isBlank()) {
			cell.addElement(new Paragraph(caption, fonts.regular(8)));
		}
		return cell;
	}

	/**
	 * Creates a QR panel with its caption lines laid out beside the code.
	 *
	 * <p>
	 * The panel uses locked, absolute column widths so that the code is never scaled down below
	 * {@link #QR_SIZE_PT} nor allowed to overflow its border, whatever the page width or margins.
	 * Position it with {@code setHorizontalAlignment(...)} on the returned table.
	 * @param qr the resolved payment QR, not <code>null</code>
	 * @param fonts the active typography, not <code>null</code>
	 * @param borderColor the QR border color, not <code>null</code>
	 * @param qrFirst <code>true</code> to place the code on the left, <code>false</code> on the
	 *        right
	 * @return the panel table
	 */
	public static PdfPTable captionedQrPanel(PaymentQr qr, RenderContext.Fonts fonts, Color borderColor,
			boolean qrFirst) {
		PdfPTable panel = new PdfPTable(2);
		panel.setTotalWidth(qrFirst ? new float[] { QR_COLUMN_PT, CAPTION_COLUMN_PT }
				: new float[] { CAPTION_COLUMN_PT, QR_COLUMN_PT });
		panel.setLockedWidth(true);
		panel.setSpacingBefore(12f);

		PdfPCell code = borderedQrPanel(qr.png(), null, fonts, borderColor);
		PdfPCell caption = captionCell(qr, fonts, qrFirst);

		if (qrFirst) {
			panel.addCell(code);
			panel.addCell(caption);
		} else {
			panel.addCell(caption);
			panel.addCell(code);
		}
		return panel;
	}

	private static PdfPCell captionCell(PaymentQr qr, RenderContext.Fonts fonts, boolean padLeft) {
		PdfPCell cell = new PdfPCell();
		cell.setBorder(Rectangle.NO_BORDER);
		cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
		if (padLeft) {
			cell.setPaddingLeft(10f);
		} else {
			cell.setPaddingRight(10f);
		}
		Paragraph headline = new Paragraph(qr.headline(), fonts.bold(10));
		headline.setSpacingAfter(2);
		cell.addElement(headline);
		for (String line : qr.details()) {
			cell.addElement(new Paragraph(line, fonts.regular(8)));
		}
		return cell;
	}
}
