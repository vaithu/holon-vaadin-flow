package com.holonplatform.vaadin.flow.demo.ui.views;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;

import com.holonplatform.vaadin.flow.components.pdf.PdfAnnotationTool;
import com.holonplatform.vaadin.flow.components.pdf.PdfStamp;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewer;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewerI18n;
import com.holonplatform.vaadin.flow.components.pdf.PdfZoom;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.TextFieldVariant;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.UploadHandler;

/**
 * Showcase page for the {@link PdfViewer} component.
 *
 * <p>
 * The page is laid out as a product-style document workspace: a branded sample statement rendered in a
 * "stage", a control rail that drives the component's public API from the server, and a live event feed that
 * shows every client interaction surfacing as a Flow event.
 */
@PageTitle("PDF Viewer – Holon Demo")
@Route(value = "pdf-viewer", layout = DemoMainLayout.class)
@StyleSheet("context://pdf-viewer-demo.css")
public class PdfViewerDemoView extends Div {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

	/** Keeps the feed from growing without bound during a long demo session. */
	private static final int MAX_LOG_ENTRIES = 40;

	private final PdfViewer viewer;

	/**
	 * Single-line status. The end-to-end suite asserts on this text, so its wording is part of the demo's
	 * contract and must not drift.
	 */
	private final Span status = new Span("Preparing the sample document…");

	private final Div log = new Div();

	/** Last annotated document received from the browser, kept so the demo can prove the round trip. */
	private byte[] savedDocument;

	public PdfViewerDemoView() {
		addClassName("app-view");

		viewer = buildViewer();
		wireEvents();

		add(hero(), stats(), workspace(), features());
	}

	// -----------------------------------------------------------------------
	// Viewer
	// -----------------------------------------------------------------------

	private PdfViewer buildViewer() {
		PdfViewer pdfViewer = PdfViewer.builder()
				.src(PdfSampleDocument.create(), PdfSampleDocument.FILE_NAME)
				.zoom(PdfZoom.PAGE_WIDTH)
				.sidebarOpen(true)
				.annotationsEnabled(true)
				.stampPresets(PdfStamp.PAID, PdfStamp.APPROVED, PdfStamp.REJECTED, PdfStamp.DRAFT,
						PdfStamp.CONFIDENTIAL)
				.i18n(new PdfViewerI18n().setFindPlaceholder("Find in statement…"))
				.width("100%")
				.height("760px")
				.build();
		pdfViewer.setId("demo-pdf-viewer");
		// Round-trips the annotated document so the demo can prove the edits were really embedded.
		pdfViewer.setSaveHandler(UploadHandler.inMemory((metadata, bytes) -> this.savedDocument = bytes));
		return pdfViewer;
	}

	private void wireEvents() {
		viewer.addDocumentLoadListener(event -> {
			setStatus("Loaded " + event.getPageCount() + " pages — on page " + viewer.getPage());
			logEntry("ok", "document-loaded · " + event.getPageCount() + " pages");
		});
		viewer.addPageChangeListener(event -> {
			setStatus("Loaded " + viewer.getPageCount() + " pages — on page " + event.getPage());
			logEntry(null, "page-changed · page " + event.getPage() + " of " + viewer.getPageCount());
		});
		viewer.addSearchResultListener(event -> {
			setStatus("Search \"" + event.getQuery() + "\": " + event.getMatchCount() + " match(es)");
			logEntry(event.getMatchCount() > 0 ? "ok" : "warn",
					"search-result · \"" + event.getQuery() + "\" → " + event.getMatchCount() + " match(es)"
							+ (event.getMatchCount() > 0 ? ", showing " + event.getCurrentMatch() : ""));
		});
		viewer.addErrorListener(event -> {
			setStatus("Error: " + event.getMessage());
			logEntry("err", "pdf-error · " + event.getMessage());
		});
		viewer.addAnnotationsChangedListener(event -> {
			setStatus(event.isDirty() ? "Document has unsaved annotations" : "No annotations");
			logEntry(event.isDirty() ? "warn" : null,
					"annotations-changed · " + (event.isDirty() ? "unsaved changes" : "clean"));
		});
		viewer.addAnnotationToolChangeListener(event -> {
			setStatus("Annotation tool: " + event.getTool());
			logEntry(null, "tool-changed · " + event.getTool());
		});
		viewer.addAnnotationsSavedListener(event -> {
			setStatus("Saved " + event.getSize() + " bytes as " + event.getFileName() + " — "
					+ describeSavedDocument());
			logEntry("ok", "annotations-saved · " + event.getSize() + " bytes, " + describeSavedDocument());
		});
	}

	private void setStatus(String text) {
		status.setText(text);
	}

	/** Prepends an entry to the live feed; {@code severity} may be {@code null}, "ok", "warn" or "err". */
	private void logEntry(String severity, String text) {
		Div entry = new Div();
		entry.addClassName("pdfdemo-log__entry");
		if (severity != null) {
			entry.addClassName("pdfdemo-log__entry--" + severity);
		}

		Span dot = new Span();
		dot.addClassName("pdfdemo-log__dot");
		Span time = new Span(LocalTime.now().format(TIME));
		time.addClassName("pdfdemo-log__time");
		Span message = new Span(text);
		message.addClassName("pdfdemo-log__text");

		entry.add(dot, time, message);
		log.addComponentAsFirst(entry);

		while (log.getComponentCount() > MAX_LOG_ENTRIES) {
			log.remove(log.getComponentAt(log.getComponentCount() - 1));
		}
	}

	// -----------------------------------------------------------------------
	// Page sections
	// -----------------------------------------------------------------------

	private Component hero() {
		Div hero = new Div();
		hero.addClassName("pdfdemo-hero");

		Div eyebrow = new Div(new Icon(VaadinIcon.FILE_TEXT_O), new Span("Document experience"));
		eyebrow.addClassName("pdfdemo-hero__eyebrow");

		H1 title = new H1("A complete PDF workspace, inside your Vaadin app");
		title.addClassName("pdfdemo-hero__title");

		Paragraph lead = new Paragraph(
				"Open, read, search, mark up and sign off documents without leaving the application — and "
						+ "without a single page of rendering work hitting your server. Everything on this "
						+ "page is driven from plain Java through the PdfViewer API.");
		lead.addClassName("pdfdemo-hero__lead");

		Div chips = new Div(
				chip(VaadinIcon.SHIELD, "Self-hosted PDF.js 6.4.299"),
				chip(VaadinIcon.FLASH, "No frontend build"),
				chip(VaadinIcon.DESKTOP, "100% client-side rendering"),
				chip(VaadinIcon.PENCIL, "Annotations embedded in the PDF"),
				chip(VaadinIcon.GLOBE, "Fully localisable"));
		chips.addClassName("pdfdemo-hero__chips");

		hero.add(eyebrow, title, lead, chips);
		return hero;
	}

	private static Component chip(VaadinIcon icon, String text) {
		Span chip = new Span(new Icon(icon), new Span(text));
		chip.addClassName("pdfdemo-chip");
		return chip;
	}

	private Component stats() {
		Div row = new Div(
				stat("6", "Pages in the sample", "A branded statement generated on the fly with PDFBox"),
				stat("0", "Server CPU per page", "Rasterisation happens entirely in the browser"),
				stat("5", "Annotation tools", "Select, free text, highlight, freehand and stamps"),
				stat("7", "Server-side events", "Every client interaction is observable in Java"));
		row.addClassName("pdfdemo-stats");
		return row;
	}

	private static Component stat(String value, String label, String hint) {
		Div card = new Div();
		card.addClassName("pdfdemo-stat");

		Div valueDiv = new Div(value);
		valueDiv.addClassName("pdfdemo-stat__value");
		Div labelDiv = new Div(label);
		labelDiv.addClassName("pdfdemo-stat__label");
		Div hintDiv = new Div(hint);
		hintDiv.addClassName("pdfdemo-stat__hint");

		card.add(valueDiv, labelDiv, hintDiv);
		return card;
	}

	private Component workspace() {
		Div dots = new Div();
		dots.addClassName("pdfdemo-stage__dots");
		dots.add(new Span(), new Span(), new Span());

		Span file = new Span(PdfSampleDocument.FILE_NAME);
		file.addClassName("pdfdemo-stage__file");
		Span spacer = new Span();
		spacer.addClassName("pdfdemo-stage__spacer");
		Span badge = new Span("Review copy");
		badge.addClassNames("app-badge", "app-badge--primary");

		Div bar = new Div(dots, file, spacer, badge);
		bar.addClassName("pdfdemo-stage__bar");

		Div stage = new Div(bar, viewer);
		stage.addClassName("pdfdemo-stage");

		Div workspace = new Div(stage, rail());
		workspace.addClassName("pdfdemo-workspace");
		return workspace;
	}

	// -----------------------------------------------------------------------
	// Control rail
	// -----------------------------------------------------------------------

	private Component rail() {
		Div rail = new Div(navigateGroup(), viewGroup(), findGroup(), annotateGroup(), deliverGroup(),
				configureGroup(), activityGroup());
		rail.addClassName("pdfdemo-rail");
		return rail;
	}

	private Component navigateGroup() {
		IntegerField page = new IntegerField();
		page.setMin(1);
		page.setMax(PdfSampleDocument.PAGES);
		page.setValue(1);
		page.setStepButtonsVisible(true);
		page.addThemeVariants(TextFieldVariant.LUMO_SMALL);
		page.setTooltipText("Jump to a page");

		Button go = compact("Go", VaadinIcon.ARROW_RIGHT, () -> {
			Integer value = page.getValue();
			if (value != null) {
				viewer.setPage(value);
			}
		});
		go.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

		Div row = new Div(page, go);
		row.addClassName("pdfdemo-row");

		Div buttons = new Div(
				button("server-first", "First page", VaadinIcon.ANGLE_DOUBLE_LEFT, () -> viewer.setPage(1)),
				button("server-prev", "Previous page", VaadinIcon.ANGLE_LEFT, viewer::previousPage),
				button("server-next", "Next page", VaadinIcon.ANGLE_RIGHT, viewer::nextPage),
				button("server-last", "Last page", VaadinIcon.ANGLE_DOUBLE_RIGHT,
						() -> viewer.setPage(PdfSampleDocument.PAGES)));
		buttons.addClassName("pdfdemo-grid");

		return group(VaadinIcon.FILE_TREE, "Navigate", buttons, row);
	}

	private Component viewGroup() {
		Div controls = new Div(
				button("server-zoom-in", "Zoom in", VaadinIcon.SEARCH_PLUS, viewer::zoomIn),
				button("server-zoom-out", "Zoom out", VaadinIcon.SEARCH_MINUS, viewer::zoomOut),
				button("server-rotate", "Rotate 90° clockwise", VaadinIcon.ROTATE_RIGHT,
						() -> viewer.rotate(90)),
				button("server-rotate-left", "Rotate 90° counter-clockwise", VaadinIcon.ROTATE_LEFT,
						() -> viewer.rotate(-90)),
				button("server-fullscreen", "Full screen", VaadinIcon.EXPAND_FULL,
						() -> viewer.setFullscreen(true)));
		controls.addClassName("pdfdemo-grid");

		Div presets = new Div(
				compact("Fit width", null, () -> viewer.setZoom(PdfZoom.PAGE_WIDTH)),
				compact("Fit page", null, () -> viewer.setZoom(PdfZoom.PAGE_FIT)),
				compact("Actual", null, () -> viewer.setZoom(PdfZoom.ACTUAL_SIZE)),
				compact("Auto", null, () -> viewer.setZoom(PdfZoom.AUTOMATIC)),
				compact("150%", null, () -> viewer.setZoom(1.5d)));
		presets.addClassName("pdfdemo-grid");

		return group(VaadinIcon.VIEWPORT, "View", controls, presets);
	}

	private Component findGroup() {
		TextField query = new TextField();
		query.setPlaceholder("Search the document");
		query.setValue("Holon");
		query.setClearButtonVisible(true);
		query.addThemeVariants(TextFieldVariant.LUMO_SMALL);
		query.addKeyPressListener(Key.ENTER, event -> viewer.search(query.getValue()));

		Button find = compact("Find", VaadinIcon.SEARCH, () -> viewer.search(query.getValue()));
		find.setId("server-search");
		find.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

		Div row = new Div(query, find);
		row.addClassName("pdfdemo-row");

		Div shortcuts = new Div(
				compact("MARKER-PAGE-4", null, () -> viewer.search("MARKER-PAGE-4")),
				compact("Total due", null, () -> viewer.search("Total due")),
				compact("Open find bar", null, () -> viewer.setFindBarVisible(true)));
		shortcuts.addClassName("pdfdemo-grid");

		return group(VaadinIcon.SEARCH, "Find", row, shortcuts);
	}

	private Component annotateGroup() {
		Div tools = new Div(
				button("server-tool-none", "Select tool", VaadinIcon.POINTER,
						() -> viewer.setAnnotationTool(PdfAnnotationTool.NONE)),
				button("server-tool-freetext", "Free text tool", VaadinIcon.TEXT_LABEL,
						() -> viewer.setAnnotationTool(PdfAnnotationTool.FREE_TEXT)),
				button("server-tool-highlight", "Highlight tool", VaadinIcon.PAINTBRUSH,
						() -> viewer.setAnnotationTool(PdfAnnotationTool.HIGHLIGHT)),
				button("server-tool-ink", "Draw tool", VaadinIcon.PENCIL,
						() -> viewer.setAnnotationTool(PdfAnnotationTool.INK)));
		tools.addClassName("pdfdemo-grid");

		Div stamps = new Div(
				stampButton("server-stamp-paid", PdfStamp.PAID),
				stampButton("server-stamp-approved", PdfStamp.APPROVED),
				stampButton("server-stamp-rejected", PdfStamp.REJECTED),
				stampButton("server-stamp-draft", PdfStamp.DRAFT),
				stampButton("server-stamp-confidential", PdfStamp.CONFIDENTIAL));
		stamps.addClassName("pdfdemo-grid");

		Div history = new Div(
				button("server-undo", "Undo", VaadinIcon.ARROW_BACKWARD, viewer::undo),
				button("server-redo", "Redo", VaadinIcon.ARROW_FORWARD, viewer::redo),
				button("server-delete", "Delete selected", VaadinIcon.TRASH,
						viewer::deleteSelectedAnnotations),
				compact("Discard all", null, viewer::discardAnnotations));
		history.addClassName("pdfdemo-grid");

		return group(VaadinIcon.PENCIL, "Annotate", tools, stamps, history);
	}

	private Button stampButton(String id, PdfStamp stamp) {
		Button button = compact(stamp.name(), null, () -> viewer.addStamp(stamp));
		button.setId(id);
		button.setTooltipText("Drop a " + stamp.name() + " stamp on the current page");
		return button;
	}

	private Component deliverGroup() {
		Button save = compact("Save annotations", VaadinIcon.CLOUD_UPLOAD, viewer::saveAnnotations);
		save.setId("server-save");
		save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

		Div buttons = new Div(
				save,
				button("server-print", "Print", VaadinIcon.PRINT, viewer::print),
				button("server-download", "Download", VaadinIcon.DOWNLOAD, viewer::download));
		buttons.addClassName("pdfdemo-grid");

		return group(VaadinIcon.PAPERPLANE, "Deliver", buttons);
	}

	private Component configureGroup() {
		Div toggles = new Div(
				toggle("Toolbar", viewer::setToolbarVisible),
				toggle("Sidebar", viewer::setSidebarEnabled),
				toggle("Zoom", viewer::setZoomEnabled),
				toggle("Rotate", viewer::setRotateEnabled),
				toggle("Search", viewer::setSearchEnabled),
				toggle("Print", viewer::setPrintEnabled),
				toggle("Download", viewer::setDownloadEnabled),
				toggle("Full screen", viewer::setFullscreenEnabled),
				toggle("Annotations", viewer::setAnnotationsEnabled));
		toggles.addClassName("pdfdemo-grid");

		Div hint = new Div("Every control is independently switchable, so one component serves both a "
				+ "read-only portal and a full review workspace.");
		hint.addClassName("pdfdemo-stat__hint");

		return group(VaadinIcon.SLIDERS, "Configure", toggles, hint);
	}

	private static Component toggle(String label, Consumer<Boolean> action) {
		Checkbox checkbox = new Checkbox(label, true);
		checkbox.addValueChangeListener(event -> action.accept(event.getValue()));
		return checkbox;
	}

	private Component activityGroup() {
		status.setId("demo-pdf-state");
		status.addClassName("pdfdemo-status");
		log.addClassName("pdfdemo-log");
		return group(VaadinIcon.FLASH, "Live server events", status, log);
	}

	// -----------------------------------------------------------------------
	// Feature grid
	// -----------------------------------------------------------------------

	private Component features() {
		H2 title = new H2("Everything the component gives you");
		Paragraph lead = new Paragraph(
				"One dependency, one Java API. No npm packages to manage, no Vite rebuild, and no PDF "
						+ "bytes streamed through your server more than once.");
		Div head = new Div(title, lead);
		head.addClassName("pdfdemo-section-head");

		Div grid = new Div(
				feature(VaadinIcon.LINES, "Continuous scrolling",
						"Smooth scrolling across the whole document, with a thumbnail rail for jumping "
								+ "between pages."),
				feature(VaadinIcon.SEARCH_PLUS, "Zoom and fit modes",
						"Step zoom, fit-width, fit-page, actual size and arbitrary scale factors, all "
								+ "settable from the server."),
				feature(VaadinIcon.ROTATE_RIGHT, "Rotation",
						"Rotate the whole document in either direction to deal with scans that arrive "
								+ "sideways."),
				feature(VaadinIcon.SEARCH, "Full-text search",
						"Searches the real text layer, reports the match count back to the server and "
								+ "scrolls to each hit."),
				feature(VaadinIcon.PENCIL, "Freehand and text mark-up",
						"Free text notes, colour highlights over selected text, and freehand ink drawn "
								+ "straight onto the page."),
				feature(VaadinIcon.DIPLOMA, "Predefined stamps",
						"Drop PAID, APPROVED, REJECTED, DRAFT or CONFIDENTIAL stamps with a single Java "
								+ "call — or define your own labels."),
				feature(VaadinIcon.CLOUD_UPLOAD, "Annotations saved into the PDF",
						"Mark-ups are embedded as native PDF annotations and posted back to the server, so "
								+ "any reader can display them."),
				feature(VaadinIcon.PRINT, "Print and download",
						"Browser-native printing of the rendered document and a one-click download of the "
								+ "original file."),
				feature(VaadinIcon.BOLT, "Server-side events",
						"Document load, page change, search results, tool changes, annotation state and "
								+ "errors all surface as Flow events."),
				feature(VaadinIcon.SHIELD, "Self-hosted and CSP-friendly",
						"PDF.js is packaged into the jar and served from your own origin, so there is no "
								+ "third-party CDN call at runtime."),
				feature(VaadinIcon.GLOBE, "Fully localisable",
						"Every label, tooltip and status message is overridable through a single i18n "
								+ "object."),
				feature(VaadinIcon.SLIDERS, "Granular feature flags",
						"Toolbar, sidebar, zoom, rotation, search, print, download, full screen and "
								+ "annotations toggle independently."));
		grid.addClassName("pdfdemo-features");

		return new Div(head, grid);
	}

	private static Component feature(VaadinIcon icon, String title, String text) {
		Div iconBox = new Div(new Icon(icon));
		iconBox.addClassName("pdfdemo-feature__icon");
		Div titleDiv = new Div(title);
		titleDiv.addClassName("pdfdemo-feature__title");
		Div textDiv = new Div(text);
		textDiv.addClassName("pdfdemo-feature__text");

		Div card = new Div(iconBox, titleDiv, textDiv);
		card.addClassName("pdfdemo-feature");
		return card;
	}

	// -----------------------------------------------------------------------
	// Helpers
	// -----------------------------------------------------------------------

	private static Component group(VaadinIcon icon, String label, Component... content) {
		Div labelDiv = new Div(new Icon(icon), new Span(label));
		labelDiv.addClassName("pdfdemo-group__label");

		Div group = new Div(labelDiv);
		group.addClassName("pdfdemo-group");
		group.add(content);
		return group;
	}

	/** Icon-only rail button; the caption becomes both the tooltip and the accessible name. */
	private static Button button(String id, String caption, VaadinIcon icon, Runnable action) {
		Button button = new Button(new Icon(icon), event -> action.run());
		button.setId(id);
		button.setTooltipText(caption);
		button.setAriaLabel(caption);
		button.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
		return button;
	}

	/** Small labelled button, used where the action needs a word rather than a glyph. */
	private static Button compact(String caption, VaadinIcon icon, Runnable action) {
		Button button = icon == null ? new Button(caption) : new Button(caption, new Icon(icon));
		button.addClickListener(event -> action.run());
		button.addThemeVariants(ButtonVariant.LUMO_SMALL);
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

}
