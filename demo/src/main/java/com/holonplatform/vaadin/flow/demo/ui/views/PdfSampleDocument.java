package com.holonplatform.vaadin.flow.demo.ui.views;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Builds the sample document shown by {@link PdfViewerDemoView}.
 *
 * <p>
 * The document is generated on the fly with Apache PDFBox so the demo stays self-contained, and is laid out
 * like a real business statement rather than placeholder text: a branded cover, tables, prose and a sign-off
 * page give the viewer realistic content to scroll, search, zoom and annotate.
 *
 * <p>
 * Every page carries a unique <code>MARKER-PAGE-n</code> reference in its footer, which the demo and the
 * end-to-end tests use to prove that full-text search jumps to the right page.
 */
final class PdfSampleDocument {

	/** Page count of the generated sample. */
	static final int PAGES = 6;

	static final String FILE_NAME = "holon-sample.pdf";

	private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
	private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
	private static final float MARGIN = 56f;
	private static final float CONTENT_WIDTH = PAGE_WIDTH - (2 * MARGIN);

	private static final Color BRAND = new Color(0x46, 0x5F, 0xFF);
	private static final Color BRAND_DARK = new Color(0x2A, 0x31, 0xD8);
	private static final Color INK = new Color(0x10, 0x18, 0x28);
	private static final Color MUTED = new Color(0x47, 0x54, 0x67);
	private static final Color FAINT = new Color(0x98, 0xA2, 0xB3);
	private static final Color RULE = new Color(0xE4, 0xE7, 0xEC);
	private static final Color ZEBRA = new Color(0xF7, 0xF9, 0xFC);
	private static final Color SUCCESS = new Color(0x02, 0x7A, 0x48);
	private static final Color SUCCESS_BG = new Color(0xEC, 0xFD, 0xF3);
	private static final Color WHITE = Color.WHITE;

	private final PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
	private final PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

	private PdfSampleDocument() {
	}

	/**
	 * Builds the sample document.
	 * @return the raw PDF bytes
	 */
	static byte[] create() {
		return new PdfSampleDocument().build();
	}

	private byte[] build() {
		try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			for (int pageNumber = 1; pageNumber <= PAGES; pageNumber++) {
				PDPage page = new PDPage(PDRectangle.A4);
				document.addPage(page);
				try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
					switch (pageNumber) {
						case 1 -> coverPage(cs);
						case 2 -> chargesPage(cs);
						case 3 -> serviceDetailsPage(cs);
						case 4 -> termsPage(cs);
						case 5 -> usagePage(cs);
						default -> signOffPage(cs);
					}
					footer(cs, pageNumber);
					pageReference(cs, pageNumber);
				}
			}
			document.save(out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to build the sample PDF document", e);
		}
	}

	// -----------------------------------------------------------------------
	// Pages
	// -----------------------------------------------------------------------

	private void coverPage(PDPageContentStream cs) throws IOException {
		float bandHeight = 250f;
		float bandTop = PAGE_HEIGHT - bandHeight;
		rect(cs, BRAND, 0, bandTop, PAGE_WIDTH, bandHeight);
		// Darker wedge for a little depth, echoing the hero gradient in the demo page.
		rect(cs, BRAND_DARK, 0, bandTop, 6, bandHeight);

		text(cs, bold, 10, new Color(0xC2, 0xD6, 0xFF), MARGIN, PAGE_HEIGHT - 70, "HOLON PLATFORM");
		text(cs, bold, 31, WHITE, MARGIN, PAGE_HEIGHT - 118, "Quarterly Service Statement");
		text(cs, regular, 13, new Color(0xDD, 0xE9, 0xFF), MARGIN, PAGE_HEIGHT - 144,
				"Document rendering services - Q3 2026");

		text(cs, regular, 10, new Color(0xC2, 0xD6, 0xFF), MARGIN, PAGE_HEIGHT - 196, "PREPARED FOR");
		text(cs, bold, 15, WHITE, MARGIN, PAGE_HEIGHT - 216, "Northwind Logistics B.V.");

		float y = bandTop - 56;
		y = metaRow(cs, y, "Statement number", "HP-2026-Q3-004871");
		y = metaRow(cs, y, "Issue date", "30 September 2026");
		y = metaRow(cs, y, "Billing period", "1 July 2026 - 30 September 2026");
		y = metaRow(cs, y, "Account manager", "A. Whitfield");
		y = metaRow(cs, y, "Payment terms", "Net 30 days");

		// Highlighted total, the kind of thing a reviewer would stamp or annotate.
		float boxTop = y - 28;
		float boxHeight = 86f;
		rect(cs, SUCCESS_BG, MARGIN, boxTop - boxHeight, CONTENT_WIDTH, boxHeight);
		rect(cs, SUCCESS, MARGIN, boxTop - boxHeight, 4, boxHeight);
		text(cs, regular, 10, SUCCESS, MARGIN + 22, boxTop - 30, "TOTAL DUE");
		text(cs, bold, 28, SUCCESS, MARGIN + 22, boxTop - 64, "EUR 48,250.00");
		text(cs, regular, 10, SUCCESS, PAGE_WIDTH - MARGIN - 150, boxTop - 30, "Due by 30 October 2026");

		float noteY = boxTop - boxHeight - 46;
		paragraph(cs, regular, 10.5f, MUTED, MARGIN, noteY, CONTENT_WIDTH, 16,
				"This statement is provided for review and approval. Use the annotation tools in the viewer "
						+ "to add a PAID, APPROVED or REJECTED stamp, highlight any line that needs attention, "
						+ "or draw directly on the page. Saving sends the annotated document back to the server "
						+ "as a real PDF with the mark-ups embedded.");
	}

	private void chargesPage(PDPageContentStream cs) throws IOException {
		float y = pageHeader(cs, "Summary of charges");

		y = paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"The table below breaks down the services delivered during the billing period. "
						+ "Quantities are measured at the end of each calendar month.") - 16;

		String[][] rows = {
				{ "Managed document rendering", "1,240,000", "pages", "18,600.00" },
				{ "Annotation and review workspace", "320", "seats", "12,800.00" },
				{ "Long-term archival storage", "4.8", "TB", "6,240.00" },
				{ "Outbound delivery and print relay", "86,400", "jobs", "5,184.00" },
				{ "Premium support retainer", "1", "quarter", "4,200.00" },
				{ "Compliance audit export", "12", "reports", "1,226.00" } };

		y = table(cs, y, new String[] { "Description", "Quantity", "Unit", "Amount (EUR)" },
				new float[] { 0.46f, 0.18f, 0.14f, 0.22f }, rows);

		y -= 26;
		y = totalRow(cs, y, "Subtotal", "48,250.00", false);
		y = totalRow(cs, y, "VAT (0% - reverse charge)", "0.00", false);
		totalRow(cs, y, "Total due", "48,250.00", true);
	}

	private void serviceDetailsPage(PDPageContentStream cs) throws IOException {
		float y = pageHeader(cs, "Service details");

		y = heading(cs, y, "Rendering throughput");
		y = paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"Documents are rasterised entirely in the browser. Because rendering never touches the "
						+ "application server, throughput scales with the number of connected clients rather "
						+ "than with server capacity, and a busy review period adds no measurable load to the "
						+ "backend.") - 18;

		y = heading(cs, y, "Review workflow");
		y = paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"Reviewers open a statement, work through it page by page using the thumbnail rail, and mark "
						+ "it up in place. Free-text notes, highlights, freehand drawing and predefined stamps "
						+ "are all available without leaving the page. Every action raises a server-side event, "
						+ "so an application can audit precisely what a reviewer did and when.") - 18;

		y = heading(cs, y, "Delivery and retention");
		y = paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"Approved statements are archived with their annotations embedded as native PDF objects, so "
						+ "they remain readable in any compliant reader. Retention follows the policy agreed in "
						+ "schedule 2 of the master agreement.") - 18;

		y = heading(cs, y, "Availability");
		paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"Measured availability for the period was 99.98%, against a contractual target of 99.9%. "
						+ "No service credits are applicable for this quarter.");
	}

	private void termsPage(PDPageContentStream cs) throws IOException {
		float y = pageHeader(cs, "Terms and conditions");

		String[] terms = {
				"Payment is due within 30 days of the issue date shown on the cover page. Late settlement "
						+ "may attract interest at the statutory rate.",
				"Quantities are metered continuously and reconciled at the end of each calendar month. "
						+ "Any dispute must be raised in writing within 15 days of the issue date.",
				"Seat counts reflect the peak number of named reviewers active at any point during the "
						+ "billing period, not the average.",
				"Archival storage is billed on the high-water mark for the period and includes replication "
						+ "to the secondary region.",
				"This statement does not alter the terms of the master services agreement. Where the two "
						+ "conflict, the master agreement prevails.",
				"Annotated copies returned through the review workspace are treated as the authoritative "
						+ "record of approval for the purposes of clause 11." };

		for (int i = 0; i < terms.length; i++) {
			text(cs, bold, 10.5f, BRAND, MARGIN, y, String.valueOf(i + 1) + ".");
			y = paragraph(cs, regular, 10.5f, MUTED, MARGIN + 22, y, CONTENT_WIDTH - 22, 16, terms[i]);
			y -= 12;
		}
	}

	private void usagePage(PDPageContentStream cs) throws IOException {
		float y = pageHeader(cs, "Appendix A - Usage breakdown");

		y = paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"Monthly detail behind the summary on page 2, provided for reconciliation against your own "
						+ "metering.") - 16;

		String[][] rows = {
				{ "July 2026", "402,180", "108", "1.6", "16,042.00" },
				{ "August 2026", "395,640", "104", "1.6", "15,788.00" },
				{ "September 2026", "442,180", "108", "1.6", "16,420.00" },
				{ "Quarter total", "1,240,000", "320", "4.8", "48,250.00" } };

		table(cs, y, new String[] { "Period", "Pages", "Seats", "Storage (TB)", "Amount (EUR)" },
				new float[] { 0.26f, 0.19f, 0.15f, 0.19f, 0.21f }, rows);
	}

	private void signOffPage(PDPageContentStream cs) throws IOException {
		float y = pageHeader(cs, "Approval and sign-off");

		y = paragraph(cs, regular, 10.5f, MUTED, MARGIN, y, CONTENT_WIDTH, 16,
				"By signing below, the named approver confirms that the services described in this statement "
						+ "were delivered and that the amount shown on the cover page is accepted for payment.")
				- 34;

		y = signatureBlock(cs, y, "Approved by", "Name and position");
		y -= 34;
		y = signatureBlock(cs, y, "Counter-signed by", "Holon Platform representative");

		y -= 44;
		rect(cs, ZEBRA, MARGIN, y - 72, CONTENT_WIDTH, 72);
		rect(cs, BRAND, MARGIN, y - 72, 4, 72);
		text(cs, bold, 10, BRAND_DARK, MARGIN + 20, y - 26, "REVIEWER NOTE");
		paragraph(cs, regular, 10, MUTED, MARGIN + 20, y - 44, CONTENT_WIDTH - 40, 14,
				"This block is a convenient target for the stamp and free-text annotation tools in the demo.");
	}

	// -----------------------------------------------------------------------
	// Building blocks
	// -----------------------------------------------------------------------

	/** Draws the running header and returns the y coordinate where content may start. */
	private float pageHeader(PDPageContentStream cs, String title) throws IOException {
		text(cs, regular, 9, FAINT, MARGIN, PAGE_HEIGHT - 52, "Holon Platform - Quarterly Service Statement");
		rect(cs, RULE, MARGIN, PAGE_HEIGHT - 64, CONTENT_WIDTH, 0.8f);
		text(cs, bold, 20, INK, MARGIN, PAGE_HEIGHT - 100, title);
		rect(cs, BRAND, MARGIN, PAGE_HEIGHT - 114, 46, 3);
		return PAGE_HEIGHT - 148;
	}

	private void footer(PDPageContentStream cs, int pageNumber) throws IOException {
		rect(cs, RULE, MARGIN, 64, CONTENT_WIDTH, 0.8f);
		text(cs, regular, 8.5f, FAINT, MARGIN, 50, "Holon Platform");

		String centre = "Page " + pageNumber + " of " + PAGES;
		text(cs, regular, 8.5f, FAINT, (PAGE_WIDTH - width(regular, 8.5f, centre)) / 2, 50, centre);
	}

	/**
	 * Draws the unique, searchable per-page reference in the top right corner. It is deliberately kept near
	 * the top of the page so that scrolling a search hit into view leaves that page as the current one.
	 */
	private void pageReference(PDPageContentStream cs, int pageNumber) throws IOException {
		boolean onCoverBand = pageNumber == 1;
		Color colour = onCoverBand ? new Color(0xC2, 0xD6, 0xFF) : FAINT;
		float baseline = onCoverBand ? PAGE_HEIGHT - 70 : PAGE_HEIGHT - 52;
		String reference = "Ref: MARKER-PAGE-" + pageNumber;
		float size = onCoverBand ? 10 : 9;
		text(cs, regular, size, colour, PAGE_WIDTH - MARGIN - width(regular, size, reference), baseline,
				reference);
	}

	private float metaRow(PDPageContentStream cs, float y, String label, String value) throws IOException {
		text(cs, regular, 10, FAINT, MARGIN, y, label.toUpperCase());
		text(cs, bold, 11, INK, MARGIN + 190, y, value);
		rect(cs, RULE, MARGIN, y - 12, CONTENT_WIDTH, 0.6f);
		return y - 32;
	}

	private float heading(PDPageContentStream cs, float y, String title) throws IOException {
		text(cs, bold, 12.5f, INK, MARGIN, y, title);
		return y - 20;
	}

	/** Renders a zebra-striped table and returns the y coordinate below it. */
	private float table(PDPageContentStream cs, float y, String[] headers, float[] weights, String[][] rows)
			throws IOException {
		float rowHeight = 26f;

		rect(cs, BRAND, MARGIN, y - 8, CONTENT_WIDTH, rowHeight);
		float x = MARGIN;
		for (int column = 0; column < headers.length; column++) {
			float columnWidth = CONTENT_WIDTH * weights[column];
			boolean numeric = column > 0;
			float textX = numeric
					? x + columnWidth - 12 - width(bold, 9.5f, headers[column])
					: x + 12;
			text(cs, bold, 9.5f, WHITE, textX, y, headers[column]);
			x += columnWidth;
		}
		y -= rowHeight;

		for (int rowIndex = 0; rowIndex < rows.length; rowIndex++) {
			String[] row = rows[rowIndex];
			boolean last = rowIndex == rows.length - 1;
			boolean emphasised = last && row[0].toLowerCase().contains("total");

			if (emphasised) {
				rect(cs, new Color(0xEC, 0xF3, 0xFF), MARGIN, y - 8, CONTENT_WIDTH, rowHeight);
			} else if (rowIndex % 2 == 1) {
				rect(cs, ZEBRA, MARGIN, y - 8, CONTENT_WIDTH, rowHeight);
			}

			x = MARGIN;
			for (int column = 0; column < row.length; column++) {
				float columnWidth = CONTENT_WIDTH * weights[column];
				PDFont font = emphasised ? bold : regular;
				Color color = emphasised ? BRAND_DARK : (column == 0 ? INK : MUTED);
				boolean numeric = column > 0;
				float textX = numeric
						? x + columnWidth - 12 - width(font, 9.5f, row[column])
						: x + 12;
				text(cs, font, 9.5f, color, textX, y, row[column]);
				x += columnWidth;
			}
			rect(cs, RULE, MARGIN, y - 8, CONTENT_WIDTH, 0.5f);
			y -= rowHeight;
		}
		return y;
	}

	private float totalRow(PDPageContentStream cs, float y, String label, String amount, boolean emphasised)
			throws IOException {
		float labelX = MARGIN + CONTENT_WIDTH * 0.52f;
		PDFont font = emphasised ? bold : regular;
		float size = emphasised ? 12.5f : 10.5f;
		Color color = emphasised ? BRAND_DARK : MUTED;

		if (emphasised) {
			rect(cs, new Color(0xEC, 0xF3, 0xFF), labelX - 14, y - 10, PAGE_WIDTH - MARGIN - labelX + 14, 34);
		}
		text(cs, font, size, color, labelX, y, label);
		text(cs, font, size, color, PAGE_WIDTH - MARGIN - width(font, size, amount), y, amount);
		return y - (emphasised ? 36 : 24);
	}

	private float signatureBlock(PDPageContentStream cs, float y, String label, String hint) throws IOException {
		float lineWidth = CONTENT_WIDTH * 0.56f;
		text(cs, bold, 10, INK, MARGIN, y, label);
		rect(cs, new Color(0xD0, 0xD5, 0xDD), MARGIN, y - 42, lineWidth, 0.8f);
		text(cs, regular, 9, FAINT, MARGIN, y - 56, hint);

		text(cs, bold, 10, INK, MARGIN + lineWidth + 34, y, "Date");
		rect(cs, new Color(0xD0, 0xD5, 0xDD), MARGIN + lineWidth + 34, y - 42,
				CONTENT_WIDTH - lineWidth - 34, 0.8f);
		return y - 56;
	}

	// -----------------------------------------------------------------------
	// Primitives
	// -----------------------------------------------------------------------

	private static void text(PDPageContentStream cs, PDFont font, float size, Color color, float x, float y,
			String value) throws IOException {
		cs.beginText();
		cs.setFont(font, size);
		cs.setNonStrokingColor(color);
		cs.newLineAtOffset(x, y);
		cs.showText(value);
		cs.endText();
	}

	private static void rect(PDPageContentStream cs, Color color, float x, float y, float w, float h)
			throws IOException {
		cs.setNonStrokingColor(color);
		cs.addRect(x, y, w, h);
		cs.fill();
	}

	private static float paragraph(PDPageContentStream cs, PDFont font, float size, Color color, float x,
			float y, float maxWidth, float leading, String value) throws IOException {
		for (String line : wrap(font, size, maxWidth, value)) {
			text(cs, font, size, color, x, y, line);
			y -= leading;
		}
		return y;
	}

	private static List<String> wrap(PDFont font, float size, float maxWidth, String value) throws IOException {
		List<String> lines = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		for (String word : value.split(" ")) {
			String candidate = current.isEmpty() ? word : current + " " + word;
			if (!current.isEmpty() && width(font, size, candidate) > maxWidth) {
				lines.add(current.toString());
				current = new StringBuilder(word);
			} else {
				current = new StringBuilder(candidate);
			}
		}
		if (!current.isEmpty()) {
			lines.add(current.toString());
		}
		return lines;
	}

	private static float width(PDFont font, float size, String value) throws IOException {
		return font.getStringWidth(value) / 1000f * size;
	}

}
