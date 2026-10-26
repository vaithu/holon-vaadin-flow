package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.core.beans.BeanPropertySet;
import com.holonplatform.vaadin.flow.ai.form.BeanPropertyInputFormAIController;
import com.holonplatform.vaadin.flow.ai.provider.CancellableLLMProvider;
import com.holonplatform.vaadin.flow.components.BeanPropertyInputForm;
import com.holonplatform.vaadin.flow.components.pdf.PdfViewer;
import com.holonplatform.vaadin.flow.demo.data.entity.InvoiceDraft;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.ai.orchestrator.AIOrchestrator;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.component.upload.receivers.MultiFileMemoryBuffer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Demo page: an {@link InvoiceDraft} form that an AI assistant pre-fills from either an uploaded
 * PDF invoice or pasted invoice text, using {@link BeanPropertyInputFormAIController}.
 *
 * <p>Ollama's chat API (via Spring AI's {@code OllamaChatModel}) forwards <em>any</em> attachment
 * as a raw base64 "image" regardless of its declared MIME type — there is no PDF-specific or
 * document-ingestion path, so a text-only local model (e.g. {@code qwen2.5:7b}) never actually
 * reads an attached PDF's content that way. This view works around that by extracting the PDF's
 * text itself (with Apache PDFBox, server-side, on upload) and sending that text as a normal chat
 * message instead of as a binary attachment — which works identically whether the invoice arrived
 * as a PDF or was pasted as plain text, since both paths end up calling
 * {@link AIOrchestrator#prompt(String)} with the same kind of text content.
 *
 * <p>Both paths route through the same tightly-scoped {@code Form_fillFromText} tool (see
 * {@link BeanPropertyInputFormAIController}): only the four whitelisted fields can be set, nothing
 * is ever auto-saved, and AI-filled inputs are visually highlighted so the user can review them
 * before confirming. Each highlighted field also carries:
 * <ul>
 * <li>a self-reported <em>confidence</em> (high/medium/low — see
 * {@link com.holonplatform.vaadin.flow.ai.form.ConfidenceLevel}), shown as a colored outline
 * (green/amber/red) and tooltip, mirroring the commercial {@code FormAIController}'s
 * confidence-on-field-marker feature (Vaadin 25.3+);</li>
 * <li>a short self-reported <em>reason</em> (e.g. the source snippet it was read from), appended to
 * the same tooltip;</li>
 * <li>a one-click <em>revert</em> icon that restores just that field's pre-AI value
 * ({@link BeanPropertyInputFormAIController#revertField(String)}) — editing a field by hand clears
 * its highlight automatically, since it's then considered human-verified;</li>
 * <li>a dashed <em>"could not verify"</em> outline when the filled value doesn't literally appear
 * in the source text the model was given — a lightweight, local cross-check independent of
 * whatever confidence the model itself reported.</li>
 * </ul>
 *
 * <p>Multiple PDFs can be uploaded at once: they're queued and processed one at a time via the
 * "Process next queued invoice" button, so each document gets the model's full attention (and the
 * user time to review/save/clear) before the next one is extracted.
 */
@PageTitle("Invoice AI Form Fill – Holon Demo")
@Route(value = "invoice-ai-form-fill", layout = DemoMainLayout.class)
public class InvoiceAIFormFillDemoView extends Div {

    /** The bean property names the assistant is allowed to fill — used both by the controller and
     *  by this view's local cross-check / revert wiring. */
    private static final List<String> FILLABLE_PROPERTIES = List.of("supplierName", "invoiceNumber", "amount",
            "dueDate");

    private final BeanPropertySet<InvoiceDraft> propertySet = BeanPropertySet.create(InvoiceDraft.class);
    private final Deque<QueuedInvoice> invoiceQueue = new ArrayDeque<>();
    private final java.util.Map<String, com.holonplatform.core.Registration> unverifiedResetRegistrations =
            new java.util.HashMap<>();
    private String lastSourceText;

    /** Every AI-driven field change this session, newest first — exported as JSON on demand. */
    private final List<AuditEntry> auditLog = new ArrayList<>();
    /** Invoices already saved this session — used for the duplicate-invoice warning on Save. */
    private final List<InvoiceDraft> savedInvoices = new ArrayList<>();
    private Grid<AuditEntry> auditGrid;
    private Button auditExportButton;
    private PdfViewer pdfViewer;
    private Div pdfViewerPanel;

    /** A PDF queued for sequential AI extraction (see {@link #buildAssistantPanel}). */
    private record QueuedInvoice(String fileName, String text, byte[] pdfBytes) {
    }

    /** One row of the audit trail: a single AI-driven field change. */
    private record AuditEntry(String timestamp, String property, String oldValue, String newValue,
            String confidence) {
    }

    private static final String SYSTEM_PROMPT = """
            You are a helpful assistant that extracts invoice details from text the user provides \
            — either typed directly, pasted, or extracted from an uploaded PDF — and fills an \
            invoice form with the Form_fillFromText tool. Only these fields may be set: \
            supplierName (the vendor/company that issued the invoice), invoiceNumber, amount \
            (a plain decimal number with no currency symbol or thousands separator, e.g. "1234.56"), \
            and dueDate (ISO format yyyy-MM-dd). Only fill a field when its value is clearly present \
            in the text — never guess or invent a value for a field you cannot find. For every field \
            you fill, also report how confident you are in the value and a short reason (e.g. the \
            exact snippet it came from), as instructed by the Form_fillFromText tool description. \
            After filling, briefly confirm what was filled and remind the user to review the form \
            before saving.""";

    // Confidence-level color coding, revert-icon affordance and the "could not verify against
    // source text" marker applied to AI-filled fields (see showHighlight()/cross-check callbacks
    // below) — a light-DOM <style> block, since the classes are set directly on each field's host
    // element. The one-shot "fill pulse" keyframe briefly scales/glows a field the instant the AI
    // writes to it, drawing the eye to what just changed (replays each time the "ai-filled" class
    // is (re-)added, e.g. when a subsequent batch invoice updates the same field again).
    private static final String CONFIDENCE_STYLES = """
            <style>
              .ai-filled {
                outline: 2px solid var(--lumo-primary-color);
                outline-offset: 2px;
                border-radius: var(--lumo-border-radius-m);
                transition: outline-color 0.2s ease-in-out;
                animation: ai-fill-pulse 0.6s ease-out;
              }
              .ai-confidence-high { outline-color: var(--lumo-success-color); }
              .ai-confidence-medium { outline-color: var(--lumo-warning-color); }
              .ai-confidence-low { outline-color: var(--lumo-error-color); }
              .ai-unverified { outline-style: dashed; }
              @keyframes ai-fill-pulse {
                0% { outline-offset: 2px; box-shadow: 0 0 0 0 var(--lumo-primary-color-50pct); }
                50% { outline-offset: 5px; box-shadow: 0 0 0 6px transparent; }
                100% { outline-offset: 2px; box-shadow: 0 0 0 0 transparent; }
              }
            </style>""";

    public InvoiceAIFormFillDemoView(LLMProvider llmProvider) {
        addClassName("app-view");

        add(new Html(CONFIDENCE_STYLES));
        add(new H1("Invoice AI Form Fill"),
                new Paragraph(
                        "Upload one or more invoice PDFs (queued and processed one at a time), or "
                        + "paste text, and the assistant extracts the supplier, invoice number, "
                        + "amount and due date into the form on the left — for you to review and "
                        + "confirm before saving. Hover a filled field for details, or click the "
                        + "\u21ba icon to revert just that field."),
                confidenceLegend());

        BeanPropertyInputForm<InvoiceDraft> form = BeanPropertyInputForm.formLayout(InvoiceDraft.class).build();

        Div formPanel = buildFormPanel(form);
        pdfViewerPanel = buildPdfViewerPanel();
        Div assistantPanel = buildAssistantPanel(llmProvider, form);

        SplitLayout rightSplit = new SplitLayout(pdfViewerPanel, assistantPanel);
        rightSplit.setSizeFull();
        rightSplit.setSplitterPosition(45);
        pdfViewerPanel.setVisible(false);

        SplitLayout split = new SplitLayout(formPanel, rightSplit);
        split.setSizeFull();
        split.setHeight("680px");
        split.setSplitterPosition(32);

        add(split);
        add(buildAuditLogPanel());
    }

    /**
     * The side-by-side PDF preview pane: hidden until an invoice PDF is uploaded, then shows the
     * exact document the model extracted from — next to the form and the chat — so the user can
     * visually cross-check the AI-filled values against the original source without leaving the
     * page or re-opening the file elsewhere.
     */
    private Div buildPdfViewerPanel() {
        pdfViewer = new PdfViewer();
        pdfViewer.setSizeFull();
        pdfViewer.setToolbarVisible(true);
        pdfViewer.setAnnotationsEnabled(false);

        Div panel = new Div(pdfViewer);
        panel.addClassName("invoice-ai-demo__pdf-panel");
        panel.setHeightFull();
        panel.getStyle().set("display", "flex").set("flex-direction", "column");
        return panel;
    }

    private static Div confidenceLegend() {
        Div legend = new Div(
                legendChip("var(--lumo-success-color)", "High confidence — copied directly from the source"),
                legendChip("var(--lumo-warning-color)", "Medium confidence — interpreted/combined from the source"),
                legendChip("var(--lumo-error-color)", "Low confidence — unclear source, possibly a guess"),
                legendChip("var(--lumo-contrast-60pct)", "Dashed outline — value not found verbatim in the source"));
        legend.getStyle()
                .set("display", "flex")
                .set("flex-wrap", "wrap")
                .set("gap", "var(--lumo-space-m)")
                .set("margin-bottom", "var(--lumo-space-s)")
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)");
        return legend;
    }

    private static Span legendChip(String color, String description) {
        Span swatch = new Span();
        swatch.getStyle()
                .set("display", "inline-block")
                .set("width", "0.75em")
                .set("height", "0.75em")
                .set("border-radius", "50%")
                .set("background", color)
                .set("margin-right", "var(--lumo-space-xs)")
                .set("vertical-align", "middle");
        return new Span(swatch, new Span(description));
    }

    // ── Invoice form (left) ───────────────────────────────────────────────────

    private Div buildFormPanel(BeanPropertyInputForm<InvoiceDraft> form) {
        Button save = new Button("Save", VaadinIcon.CHECK.create());
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.addClickListener(e -> {
            try {
                InvoiceDraft invoice = form.getBean();
                findDuplicate(invoice).ifPresent(duplicate -> Notification.show(
                        "Possible duplicate: invoice " + duplicate.getInvoiceNumber() + " from "
                                + duplicate.getSupplierName() + " was already saved this session.",
                        5000, Notification.Position.MIDDLE));
                savedInvoices.add(invoice);
                Notification.show(
                        "Saved: " + invoice.getSupplierName() + " / " + invoice.getInvoiceNumber(),
                        3000, Notification.Position.BOTTOM_START);
            } catch (Exception validationError) {
                Notification.show("Please complete all required fields before saving.", 3000,
                        Notification.Position.BOTTOM_START);
            }
        });
        Button clear = new Button("Clear", e -> form.clear());

        Div panel = new Div(form.getComponent(), new HorizontalLayout(save, clear));
        panel.getStyle().set("padding", "var(--lumo-space-m)");
        return panel;
    }

    /**
     * Looks for an already-saved invoice (this session) that shares the same invoice number and
     * supplier as {@code candidate} — a lightweight guard against accidentally re-submitting the
     * same document twice (e.g. re-uploading the same PDF, or the model re-extracting a document
     * already queued earlier).
     */
    private Optional<InvoiceDraft> findDuplicate(InvoiceDraft candidate) {
        if (candidate.getInvoiceNumber() == null || candidate.getSupplierName() == null) {
            return Optional.empty();
        }
        return savedInvoices.stream()
                .filter(saved -> saved.getInvoiceNumber() != null && saved.getSupplierName() != null
                        && saved.getInvoiceNumber().equalsIgnoreCase(candidate.getInvoiceNumber())
                        && saved.getSupplierName().equalsIgnoreCase(candidate.getSupplierName()))
                .findFirst();
    }

    // ── Audit log — every AI-driven field change this session, exportable as JSON. ───────────

    private Div buildAuditLogPanel() {
        auditGrid = new Grid<>(AuditEntry.class, false);
        auditGrid.addColumn(AuditEntry::timestamp).setHeader("Time").setAutoWidth(true).setFlexGrow(0);
        auditGrid.addColumn(AuditEntry::property).setHeader("Field").setAutoWidth(true).setFlexGrow(0);
        auditGrid.addColumn(AuditEntry::oldValue).setHeader("Previous value").setAutoWidth(true);
        auditGrid.addColumn(AuditEntry::newValue).setHeader("New value").setAutoWidth(true);
        auditGrid.addColumn(AuditEntry::confidence).setHeader("Confidence").setAutoWidth(true).setFlexGrow(0);
        auditGrid.setAllRowsVisible(true);
        auditGrid.setItems(auditLog);

        Button exportButton = new Button("Export audit log (JSON)", VaadinIcon.DOWNLOAD.create());
        exportButton.setEnabled(false);
        auditExportButton = exportButton;
        Anchor download = new Anchor(new StreamResource("invoice-ai-audit-log.json",
                () -> new ByteArrayInputStream(buildAuditLogJson().getBytes(StandardCharsets.UTF_8))),
                "");
        download.getElement().setAttribute("download", true);
        download.removeAll();
        download.add(exportButton);
        exportButton.addClickListener(e -> {
            if (auditLog.isEmpty()) {
                Notification.show("No AI-driven field changes recorded yet.", 2500,
                        Notification.Position.BOTTOM_START);
            }
        });

        Details details = new Details("Audit log — every AI-driven field change this session", auditGrid);
        details.setOpened(false);

        Div panel = new Div(details, download);
        panel.getStyle().set("padding", "0 var(--lumo-space-m) var(--lumo-space-m)");
        return panel;
    }

    /** Appends each AI-driven field change to the audit trail and refreshes the grid/export button. */
    private void recordAuditEntries(List<BeanPropertyInputFormAIController.FieldValueChange> changes) {
        String timestamp = DateTimeFormatter.ofPattern("HH:mm:ss").format(java.time.LocalTime.now());
        for (BeanPropertyInputFormAIController.FieldValueChange change : changes) {
            auditLog.add(0, new AuditEntry(timestamp, change.property(),
                    String.valueOf(change.oldValue()), String.valueOf(change.newValue()),
                    change.confidence().map(Enum::name).orElse("unrated")));
        }
        if (auditGrid != null) {
            auditGrid.setItems(auditLog);
        }
        if (auditExportButton != null) {
            auditExportButton.setEnabled(!auditLog.isEmpty());
        }
    }

    private String buildAuditLogJson() {
        StringBuilder json = new StringBuilder("[\n");
        for (int i = 0; i < auditLog.size(); i++) {
            AuditEntry entry = auditLog.get(i);
            json.append("  {")
                    .append("\"timestamp\":\"").append(jsonEscape(entry.timestamp())).append("\",")
                    .append("\"property\":\"").append(jsonEscape(entry.property())).append("\",")
                    .append("\"oldValue\":\"").append(jsonEscape(entry.oldValue())).append("\",")
                    .append("\"newValue\":\"").append(jsonEscape(entry.newValue())).append("\",")
                    .append("\"confidence\":\"").append(jsonEscape(entry.confidence())).append("\"")
                    .append("}");
            if (i < auditLog.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }
        json.append("]");
        return json.toString();
    }

    private static String jsonEscape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // ── AI assistant (right): upload / paste + chat, same Stop-button and sticky
    // layout pattern as ProductAIAssistantDemoView. ──────────────────────────────

    private Div buildAssistantPanel(LLMProvider llmProvider, BeanPropertyInputForm<InvoiceDraft> form) {
        BeanPropertyInputFormAIController<InvoiceDraft> formController = BeanPropertyInputFormAIController
                .attach(form, InvoiceDraft.class, FILLABLE_PROPERTIES.toArray(String[]::new));

        MessageList messageList = new MessageList();
        messageList.setMarkdown(true);
        messageList.setWidthFull();

        MessageInput messageInput = new MessageInput();
        messageInput.setWidth(null);
        messageInput.getStyle().set("flex", "1 1 0").set("min-width", "0");

        Button stopButton = new Button("Stop", VaadinIcon.STOP.create());
        stopButton.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
        stopButton.setVisible(false);
        stopButton.getStyle().set("flex", "0 0 auto");

        Span queueStatus = new Span();
        queueStatus.getStyle().set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)");
        Button processNextButton = new Button("Process next queued invoice", VaadinIcon.ARROW_RIGHT.create());
        processNextButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        processNextButton.setEnabled(false);
        updateQueueStatus(queueStatus, processNextButton);

        CancellableLLMProvider cancellableProvider = CancellableLLMProvider.wrap(llmProvider);
        stopButton.addClickListener(e -> {
            if (cancellableProvider.cancelCurrent()) {
                setBusy(messageInput, stopButton, false);
                Notification.show("Response stopped.", 2000, Notification.Position.BOTTOM_START);
            }
        });

        AIOrchestrator orchestrator = AIOrchestrator.builder(cancellableProvider, SYSTEM_PROMPT)
                .withMessageList(messageList)
                .withInput(messageInput)
                .withController(formController)
                .withRequestListener(event -> {
                    setBusy(messageInput, stopButton, true);
                    processNextButton.setEnabled(false);
                })
                .withResponseListener(event -> getUI().ifPresent(ui -> ui.access(() -> {
                    setBusy(messageInput, stopButton, false);
                    updateQueueStatus(queueStatus, processNextButton);
                })))
                .build();

        // Cross-check: flag any AI-filled field whose value can't be found verbatim in the source
        // text the model was given — independent of whatever confidence level the model itself
        // self-reported, as a lightweight sanity net against misreads/hallucination.
        formController.addFieldValueChangedListener(changes -> {
            String sourceText = lastSourceText;
            for (BeanPropertyInputFormAIController.FieldValueChange change : changes) {
                boolean verified = sourceText != null
                        && isVerifiedInSource(change.property(), change.newValue(), sourceText);
                markUnverified(form, change.property(), !verified);
            }
            recordAuditEntries(changes);
        });

        // ── Upload (PDF, one or many) — extracts text server-side with PDFBox and sends it as a
        // normal prompt, rather than as a binary attachment (see class javadoc for why). Multiple
        // files are queued and processed one at a time so each gets the model's full attention. ──
        MultiFileMemoryBuffer buffer = new MultiFileMemoryBuffer();
        Upload upload = new Upload(buffer);
        upload.setAcceptedFileTypes("application/pdf", ".pdf");
        upload.setMaxFiles(10);
        upload.setDropAllowed(true);
        upload.addSucceededListener(event -> {
            try (InputStream input = buffer.getInputStream(event.getFileName())) {
                byte[] pdfBytes = readAllBytes(input);
                String text = extractPdfText(pdfBytes);
                if (text.isBlank()) {
                    Notification.show(
                            "No extractable text found in \"" + event.getFileName()
                                    + "\" — is it a scanned image rather than a text PDF?",
                            4000, Notification.Position.BOTTOM_START);
                    return;
                }
                boolean wasEmpty = invoiceQueue.isEmpty();
                invoiceQueue.addLast(new QueuedInvoice(event.getFileName(), text, pdfBytes));
                updateQueueStatus(queueStatus, processNextButton);
                if (wasEmpty && messageInput.isEnabled()) {
                    // Nothing in flight yet — start immediately, preserving the single-upload flow.
                    processNextQueuedInvoice(orchestrator, queueStatus, processNextButton);
                } else {
                    Notification.show("Queued \"" + event.getFileName() + "\" (" + invoiceQueue.size()
                            + " waiting).", 3000, Notification.Position.BOTTOM_START);
                }
            } catch (IOException readError) {
                Notification.show("Could not read uploaded file: " + readError.getMessage(), 4000,
                        Notification.Position.BOTTOM_START);
            }
        });
        processNextButton.addClickListener(e -> processNextQueuedInvoice(orchestrator, queueStatus,
                processNextButton));

        // ── Paste text — same tool, same prompt() call, just without the PDF step. ─────────
        TextArea pasteArea = new TextArea("Or paste invoice text");
        pasteArea.setWidthFull();
        pasteArea.setPlaceholder("Paste the invoice text here (supplier, invoice #, amount, due date)…");
        Button fillFromTextButton = new Button("Fill from pasted text", VaadinIcon.FILE_TEXT.create());
        fillFromTextButton.addClickListener(e -> {
            if (!pasteArea.isEmpty()) {
                lastSourceText = pasteArea.getValue();
                orchestrator.prompt("Here is invoice text. Please extract the fields and fill the "
                        + "form:\n\n" + pasteArea.getValue());
                pasteArea.clear();
            }
        });

        Div uploadRow = new Div(upload, pasteArea, fillFromTextButton,
                new HorizontalLayout(processNextButton, queueStatus));
        uploadRow.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "var(--lumo-space-s)")
                .set("padding", "var(--lumo-space-s)")
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)");

        Div messagesArea = new Div(messageList);
        messagesArea.addClassName("invoice-ai-demo__messages");
        messagesArea.getStyle()
                .set("flex", "1 1 auto")
                .set("min-height", "0")
                .set("overflow-y", "auto")
                .set("padding", "0 var(--lumo-space-s)");

        HorizontalLayout inputBar = new HorizontalLayout(messageInput, stopButton);
        inputBar.addClassName("invoice-ai-demo__input-bar");
        inputBar.setWidthFull();
        inputBar.setAlignItems(FlexComponent.Alignment.CENTER);
        inputBar.getStyle()
                .set("position", "sticky")
                .set("bottom", "0")
                .set("flex", "0 0 auto")
                .set("background", "var(--lumo-base-color)")
                .set("border-top", "1px solid var(--lumo-contrast-10pct)")
                .set("padding", "var(--lumo-space-s)");

        Div panel = new Div(uploadRow, messagesArea, inputBar);
        panel.addClassName("invoice-ai-demo__assistant-panel");
        panel.setHeightFull();
        panel.getStyle().set("display", "flex").set("flex-direction", "column");
        return panel;
    }

    private static void setBusy(MessageInput messageInput, Button stopButton, boolean busy) {
        messageInput.setEnabled(!busy);
        stopButton.setVisible(busy);
    }

    // ── Batch upload queue ────────────────────────────────────────────────────

    private void updateQueueStatus(Span queueStatus, Button processNextButton) {
        int remaining = invoiceQueue.size();
        queueStatus.setText(remaining == 0 ? "No invoices queued"
                : remaining + " invoice" + (remaining == 1 ? "" : "s") + " queued");
        processNextButton.setEnabled(remaining > 0);
    }

    private void processNextQueuedInvoice(AIOrchestrator orchestrator, Span queueStatus, Button processNextButton) {
        QueuedInvoice next = invoiceQueue.pollFirst();
        updateQueueStatus(queueStatus, processNextButton);
        if (next == null) {
            Notification.show("No queued invoices to process.", 2000, Notification.Position.BOTTOM_START);
            return;
        }
        lastSourceText = next.text();
        if (pdfViewer != null) {
            pdfViewer.setSrc(next.pdfBytes(), next.fileName());
            if (pdfViewerPanel != null) {
                pdfViewerPanel.setVisible(true);
            }
        }
        orchestrator.prompt("I uploaded an invoice PDF named \"" + next.fileName()
                + "\". Please extract the fields and fill the form. Document text follows:\n\n" + next.text());
    }

    // ── Cross-check: does the AI-filled value literally appear in the source text? ────────────

    private boolean isVerifiedInSource(String property, Object value, String sourceText) {
        if (value == null) {
            return true;
        }
        return switch (property) {
            case "amount" -> value instanceof BigDecimal amount && verifyAmount(amount, sourceText);
            case "dueDate" -> value instanceof LocalDate date && verifyDate(date, sourceText);
            default -> normalizeLoose(sourceText).contains(normalizeLoose(value.toString()));
        };
    }

    private static boolean verifyAmount(BigDecimal amount, String sourceText) {
        String digitsOnly = sourceText.replaceAll("[^0-9.]", "");
        String plain = amount.stripTrailingZeros().toPlainString();
        String twoDecimals = amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
        return digitsOnly.contains(plain) || digitsOnly.contains(twoDecimals);
    }

    private static boolean verifyDate(LocalDate date, String sourceText) {
        String normalizedSource = normalizeLoose(sourceText);
        List<String> representations = List.of(
                date.format(DateTimeFormatter.ISO_LOCAL_DATE),
                date.format(DateTimeFormatter.ofPattern("M/d/yyyy", Locale.ENGLISH)),
                date.format(DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH)),
                date.getDayOfMonth() + " " + date.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " "
                        + date.getYear(),
                date.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + date.getDayOfMonth() + ", "
                        + date.getYear());
        return representations.stream().map(InvoiceAIFormFillDemoView::normalizeLoose)
                .anyMatch(normalizedSource::contains);
    }

    private static String normalizeLoose(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /**
     * Adds/removes the {@code "ai-unverified"} dashed-outline marker on a field, independent of the
     * controller's own confidence highlight. The first time a field is marked unverified, a
     * one-shot listener is attached to clear the marker as soon as the user edits that field by
     * hand (mirroring the controller's own edit-resets-confidence behavior).
     */
    private void markUnverified(BeanPropertyInputForm<InvoiceDraft> form, String property, boolean unverified) {
        form.getInput(propertySet.property(property)).ifPresent(input -> {
            var component = input.getComponent();
            if (unverified) {
                component.getElement().getClassList().add("ai-unverified");
                unverifiedResetRegistrations.computeIfAbsent(property, p -> {
                    @SuppressWarnings("unchecked")
                    var objectInput = (com.holonplatform.vaadin.flow.components.Input<Object>) input;
                    return objectInput.addValueChangeListener(changeEvent -> {
                        if (changeEvent.isUserOriginated()) {
                            component.getElement().getClassList().remove("ai-unverified");
                        }
                    });
                });
            } else {
                component.getElement().getClassList().remove("ai-unverified");
            }
        });
    }

    private static byte[] readAllBytes(InputStream input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        input.transferTo(out);
        return out.toByteArray();
    }

    private static String extractPdfText(byte[] pdfBytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            return new PDFTextStripper().getText(document);
        }
    }
}
