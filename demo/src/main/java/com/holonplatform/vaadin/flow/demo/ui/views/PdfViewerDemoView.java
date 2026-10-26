package com.holonplatform.vaadin.flow.demo.ui.views;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import com.holonplatform.vaadin.flow.components.pdf.PdfAnnotationTool;
import com.holonplatform.vaadin.flow.components.pdf.PdfStamp;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewer;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewerI18n;
import com.holonplatform.vaadin.flow.components.pdf.PdfZoom;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.UploadHandler;

/**
 * Demo page for the {@link PdfViewer} component.
 *
 * <p>
 * A multi-page sample document is generated on the fly with Apache PDFBox so the demo is self-contained and
 * exercises page navigation, search and thumbnails without shipping a binary fixture.
 */
@PageTitle("PDF Viewer – Holon Demo")
@Route(value = "pdf-viewer", layout = DemoMainLayout.class)
public class PdfViewerDemoView extends Div {

	private static final int SAMPLE_PAGES = 6;

	/** Last annotated document received from the browser, kept so the demo can prove the round trip. */
	private byte[] savedDocument;

	public PdfViewerDemoView() {
		addClassName("app-view");

		add(new H1("PdfViewer"));
		add(new Paragraph("PdfViewer renders PDF documents with Mozilla PDF.js as a Vaadin Flow server-side "
				+ "component: continuous scrolling, a thumbnail sidebar, zoom, rotation, selectable text, "
				+ "full-text search, printing and downloading. PDF.js is loaded lazily from the jsDelivr CDN "
				+ "on first use, so no frontend rebuild is required."));

		byte[] sample = createSampleDocument();

		PdfViewer viewer = PdfViewer.builder()
				.src(sample, "holon-sample.pdf")
				.zoom(PdfZoom.PAGE_WIDTH)
				.sidebarOpen(true)
				.annotationsEnabled(true)
				.stampPresets(PdfStamp.PAID, PdfStamp.APPROVED, PdfStamp.REJECTED)
				.i18n(new PdfViewerI18n().setFindPlaceholder("Find in document…"))
				.width("100%")
				.height("700px")
				.build();
		viewer.setId("demo-pdf-viewer");

		Span state = new Span("No document loaded yet.");
		state.setId("demo-pdf-state");
		viewer.addDocumentLoadListener(
				event -> state.setText("Loaded " + event.getPageCount() + " pages — on page " + viewer.getPage()));
		viewer.addPageChangeListener(
				event -> state.setText("Loaded " + viewer.getPageCount() + " pages — on page " + event.getPage()));
		viewer.addSearchResultListener(event -> state
				.setText("Search \"" + event.getQuery() + "\": " + event.getMatchCount() + " match(es)"));
		viewer.addErrorListener(event -> state.setText("Error: " + event.getMessage()));
		viewer.addAnnotationsChangedListener(
				event -> state.setText(event.isDirty() ? "Document has unsaved annotations" : "No annotations"));
		viewer.addAnnotationToolChangeListener(event -> state.setText("Annotation tool: " + event.getTool()));

		// Round-trips the annotated document back to the server so the demo can prove the edits were embedded.
		viewer.setSaveHandler(UploadHandler.inMemory((metadata, bytes) -> this.savedDocument = bytes));
		viewer.addAnnotationsSavedListener(event -> state
				.setText("Saved " + event.getSize() + " bytes as " + event.getFileName() + " — "
						+ describeSavedDocument()));

		HorizontalLayout controls = new HorizontalLayout(
				newButton("server-next", "Next page", viewer::nextPage),
				newButton("server-prev", "Previous page", viewer::previousPage),
				newButton("server-last", "Go to last page", () -> viewer.setPage(SAMPLE_PAGES)),
				newButton("server-zoom-in", "Zoom in", viewer::zoomIn),
				newButton("server-zoom-out", "Zoom out", viewer::zoomOut),
				newButton("server-rotate", "Rotate 90°", () -> viewer.rotate(90)),
				newButton("server-search", "Search \"Holon\"", () -> viewer.search("Holon")),
				newButton("server-print", "Print", viewer::print),
				newButton("server-download", "Download", viewer::download));
		controls.setWrap(true);
		controls.setAlignItems(FlexComponent.Alignment.CENTER);

		HorizontalLayout annotationControls = new HorizontalLayout(
				newButton("server-stamp-paid", "Stamp PAID", () -> viewer.addStamp(PdfStamp.PAID)),
				newButton("server-stamp-approved", "Stamp APPROVED", () -> viewer.addStamp(PdfStamp.APPROVED)),
				newButton("server-stamp-rejected", "Stamp REJECTED", () -> viewer.addStamp(PdfStamp.REJECTED)),
				newButton("server-tool-freetext", "Free text tool",
						() -> viewer.setAnnotationTool(PdfAnnotationTool.FREE_TEXT)),
				newButton("server-tool-highlight", "Highlight tool",
						() -> viewer.setAnnotationTool(PdfAnnotationTool.HIGHLIGHT)),
				newButton("server-tool-ink", "Draw tool", () -> viewer.setAnnotationTool(PdfAnnotationTool.INK)),
				newButton("server-tool-none", "Select tool",
						() -> viewer.setAnnotationTool(PdfAnnotationTool.NONE)),
				newButton("server-undo", "Undo", viewer::undo),
				newButton("server-save", "Save annotations", viewer::saveAnnotations));
		annotationControls.setWrap(true);
		annotationControls.setAlignItems(FlexComponent.Alignment.CENTER);

		add(controls, annotationControls, state, viewer);
	}

	private static Button newButton(String id, String caption, Runnable action) {
		Button button = new Button(caption, event -> action.run());
		button.setId(id);
		return button;
	}

	/** Re-parses the document that came back from the browser and reports the annotations it now carries. */
	private String describeSavedDocument() {
		if (savedDocument == null) {
			return "nothing saved yet";
		}
		try (PDDocument document = Loader.loadPDF(savedDocument)) {
			int annotations = 0;
			for (PDPage page : document.getPages()) {
				annotations += page.getAnnotations().size();
			}
			return annotations + " annotation(s) embedded in " + document.getNumberOfPages() + " page(s)";
		} catch (IOException e) {
			return "the saved document could not be parsed: " + e.getMessage();
		}
	}

	/** Builds a small multi-page PDF with predictable, searchable text content. */
	private static byte[] createSampleDocument() {
		try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			for (int pageNumber = 1; pageNumber <= SAMPLE_PAGES; pageNumber++) {
				PDPage page = new PDPage(PDRectangle.A4);
				document.addPage(page);
				try (PDPageContentStream content = new PDPageContentStream(document, page)) {
					content.beginText();
					content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 28);
					content.newLineAtOffset(60, 760);
					content.showText("Holon Platform — sample page " + pageNumber);
					content.endText();

					content.beginText();
					content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
					content.setLeading(18);
					content.newLineAtOffset(60, 710);
					content.showText("This page exists to exercise the Holon PdfViewer component.");
					content.newLine();
					content.showText("Unique marker for this page: MARKER-PAGE-" + pageNumber);
					content.newLine();
					content.newLine();
					for (int line = 1; line <= 24; line++) {
						content.showText("Line " + line + " of page " + pageNumber
								+ " — selectable text rendered through the PDF.js text layer.");
						content.newLine();
					}
					content.endText();
				}
			}
			document.save(out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to build the sample PDF document", e);
		}
	}

}
