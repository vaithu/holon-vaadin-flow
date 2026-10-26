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

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTemplatePreference;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.DunningLetter;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.DunningLevel;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.PaymentMethod;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.Receipt;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.Statement;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.TaxSummary;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.TrialBalance;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.Voucher;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.VoucherType;
import com.holonplatform.vaadin.flow.pdf.generator.document.BusinessDocument;
import com.holonplatform.vaadin.flow.pdf.generator.document.Party;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Showcase page for the {@code holon-vaadin-flow-pdf-generator} module: pick a tenant and a
 * layout, then download the rendered document.
 *
 * <p>
 * Every bundled domain — invoice, quotation, receipt, statement, voucher, dunning letter, trial
 * balance, tax summary — is rendered through every layout, which is the point of the module: the
 * business data decides what is printed, the layout decides only how it looks. Tenant branding and
 * the per-tenant allow-list both come from {@link TenantThemeService}.
 */
@PageTitle("PDF Generator – Holon Demo")
@Route(value = "pdf-generator", layout = DemoMainLayout.class)
public class PdfGeneratorDemoView extends VerticalLayout {

	private static final long serialVersionUID = 1L;

	private final transient TenantThemeService themes;
	private final transient PdfGenerator<PdfDocument> generator;
	private final transient TemplateRegistry<PdfDocument> templates;

	private final Select<TenantChoice> tenantSelect = new Select<>();
	private final Select<DocumentChoice> documentType = new Select<>();
	private final RadioButtonGroup<TemplateChoice> templateGallery = new RadioButtonGroup<>();

	/**
	 * Constructor.
	 * @param themes the tenant theme service, not <code>null</code>
	 * @param generator the PDF generator, not <code>null</code>
	 * @param templates the layout registry, not <code>null</code>
	 */
	public PdfGeneratorDemoView(TenantThemeService themes, PdfGenerator<PdfDocument> generator,
			TemplateRegistry<PdfDocument> templates) {
		this.themes = themes;
		this.generator = generator;
		this.templates = templates;

		setSizeFull();
		setPadding(true);
		setSpacing(true);
		setAlignItems(FlexComponent.Alignment.STRETCH);

		add(new H3("Generate a sample document"));
		add(new Paragraph("Pick a tenant, a document type and a template, then download. Rendering runs off "
				+ "the UI thread, so the page stays responsive. Every document type goes through the same "
				+ "four layouts — switching template changes the look only."));

		configureTenantSelect();
		configureDocumentType();
		configureTemplateGallery();

		Button download = new Button("Download PDF", event -> onDownload());
		download.setId("pdf-generator-download");
		download.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_LARGE);

		HorizontalLayout controls = new HorizontalLayout(tenantSelect, documentType, download);
		controls.setAlignItems(FlexComponent.Alignment.BASELINE);
		controls.setSpacing(true);

		add(controls);
		add(new H4("Template"));
		add(templateGallery);

		Paragraph note = new Paragraph("Each template applies the tenant's colours through TenantTheme. "
				+ "Preview thumbnails are packaged under /META-INF/holon/pdf-generator/templates/.");
		note.getStyle().set("color", "var(--lumo-secondary-text-color)").set("font-size",
				"var(--lumo-font-size-s)");
		add(note);
	}

	private void configureTenantSelect() {
		tenantSelect.setLabel("Tenant");
		tenantSelect.setId("pdf-generator-tenant");
		tenantSelect.setItems(new TenantChoice("acme", "ACME Logistics (Bold default)"),
				new TenantChoice("lumen", "Lumen Studio (Minimal default)"),
				new TenantChoice("default", "Default tenant (Modern default)"));
		tenantSelect.setItemLabelGenerator(TenantChoice::label);
	}

	private void configureDocumentType() {
		documentType.setLabel("Document type");
		documentType.setId("pdf-generator-doctype");
		documentType.setItems(documentChoices());
		documentType.setItemLabelGenerator(DocumentChoice::label);
		documentType.setValue(documentChoices().get(0));
	}

	private void configureTemplateGallery() {
		templateGallery.setRenderer(new ComponentRenderer<>(this::buildTemplateCard));
		// the renderer must exist before the first refresh, and the refresh before the initial value
		tenantSelect.addValueChangeListener(event -> refreshTemplatesForTenant(event.getValue().id()));
		tenantSelect.setValue(new TenantChoice("acme", "ACME Logistics (Bold default)"));
	}

	/** Rebuilds the gallery whenever the tenant changes: each tenant has its own allow-list. */
	private void refreshTemplatesForTenant(String tenantId) {
		TenantTemplatePreference preference = themes.templatePreference(tenantId);
		TenantTheme theme = themes.forTenant(tenantId);
		List<TemplateChoice> choices = templates.forTenant(preference).stream()
				.map(t -> new TemplateChoice(t.id(), t.displayName(), t.description(), previewDataUri(t.preview(theme))))
				.toList();

		templateGallery.setItems(choices);
		choices.stream().filter(c -> c.id().equals(preference.defaultTemplateId())).findFirst()
				.or(() -> choices.stream().findFirst()).ifPresent(templateGallery::setValue);
	}

	/** Renders a template option as a card: thumbnail, name and description. */
	private Span buildTemplateCard(TemplateChoice choice) {
		VerticalLayout card = new VerticalLayout();
		card.setPadding(true);
		card.setSpacing(false);
		card.setWidth("220px");
		card.setHeight("360px");
		card.getStyle().set("border", "1px solid var(--lumo-contrast-20pct)")
				.set("border-radius", "var(--lumo-border-radius-l)").set("background", "var(--lumo-base-color)")
				.set("overflow", "hidden");

		Image preview = new Image(choice.previewUri(), choice.label());
		preview.setWidth("200px");
		preview.setHeight("300px");
		preview.getStyle().set("object-fit", "contain");
		card.add(preview);

		Paragraph label = new Paragraph(choice.label());
		label.getStyle().set("font-weight", "600").set("margin", "8px 0 2px");

		Paragraph description = new Paragraph(choice.description());
		description.getStyle().set("color", "var(--lumo-secondary-text-color)")
				.set("font-size", "var(--lumo-font-size-s)").set("margin", "0");

		card.add(label, description);

		Span wrapper = new Span(card);
		wrapper.getStyle().set("display", "inline-block");
		return wrapper;
	}

	/** Inlines the themed SVG preview as a data URI, so no extra resource route is needed. */
	private String previewDataUri(byte[] svg) {
		return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg);
	}

	private void onDownload() {
		TemplateChoice template = templateGallery.getValue();
		TenantChoice tenant = tenantSelect.getValue();
		DocumentChoice choice = documentType.getValue();
		if (template == null || tenant == null || choice == null) {
			Notification.show("Pick a tenant, a document type and a template first.");
			return;
		}

		PdfDocument document = choice.factory().get();
		TenantTheme theme = themes.forTenant(tenant.id());
		String templateId = template.id();
		String filename = choice.prefix() + "-" + suffix() + ".pdf";
		UI ui = UI.getCurrent();

		CompletableFuture.supplyAsync(() -> generator.generate(document, theme, templateId))
				.whenComplete((pdf, failure) -> ui.access(() -> {
					if (failure != null) {
						Throwable cause = (failure.getCause() == null) ? failure : failure.getCause();
						Notification notification = Notification.show("PDF generation failed: "
								+ ((cause instanceof PdfGenerationException) ? cause.getMessage()
										: cause.toString()));
						notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
						return;
					}
					triggerDownload(ui, filename, pdf);
				}));
	}

	private void triggerDownload(UI ui, String filename, byte[] pdfBytes) {
		Anchor anchor = PdfDownloadHelper.pdfAnchor(pdfBytes, filename);
		ui.getElement().appendChild(anchor.getElement());
		anchor.getElement().executeJs("this.click();");
		Notification.show("Downloading " + PdfDownloadHelper.sanitize(filename));
	}

	/**
	 * One sample per bundled domain. Each entry is a record plus a {@code describe()} method in the
	 * module — the four layouts below need no knowledge of any of them.
	 * @return the selectable samples, never empty
	 */
	private static List<DocumentChoice> documentChoices() {
		return List.of(new DocumentChoice("Invoice", "INV", PdfGeneratorDemoView::sampleInvoice),
				new DocumentChoice("Quotation", "QUO", PdfGeneratorDemoView::sampleQuotation),
				new DocumentChoice("Credit note", "CRN", PdfGeneratorDemoView::sampleCreditNote),
				new DocumentChoice("Delivery note", "DN", PdfGeneratorDemoView::sampleDeliveryNote),
				new DocumentChoice("Purchase order", "PO", PdfGeneratorDemoView::samplePurchaseOrder),
				new DocumentChoice("Receipt", "RCP", PdfGeneratorDemoView::sampleReceipt),
				new DocumentChoice("Statement of account", "STM", PdfGeneratorDemoView::sampleStatement),
				new DocumentChoice("Journal voucher", "JV", PdfGeneratorDemoView::sampleVoucher),
				new DocumentChoice("Dunning letter", "DUN", PdfGeneratorDemoView::sampleDunningLetter),
				new DocumentChoice("Trial balance", "TB", PdfGeneratorDemoView::sampleTrialBalance),
				new DocumentChoice("Tax summary", "TAX", PdfGeneratorDemoView::sampleTaxSummary));
	}

	private static Party sampleCustomer() {
		return Party.of("Globex Corporation", "Attn: Accounts Payable", "500 Market Street, Suite 2200",
				"San Francisco, CA 94105", "United States").withTaxId("US-94-2317741");
	}

	private static PdfDocument sampleInvoice() {
		return pricedLines(BusinessDocument.invoice("INV-" + suffix())).payUpi("acme@upi", "Acme Logistics, Inc.")
				.build();
	}

	private static PdfDocument sampleQuotation() {
		return pricedLines(BusinessDocument.quotation("QUO-" + suffix())).note("Valid for 30 days.").build();
	}

	private static PdfDocument sampleCreditNote() {
		return BusinessDocument.creditNote("CRN-" + suffix()).billTo(sampleCustomer()).reference("INV-2026-0001")
				.item("Returned workshop day", 1, new BigDecimal("1250.00")).taxPercent(8.75).currency("USD")
				.note("Credited against the referenced invoice.").build();
	}

	private static PdfDocument sampleDeliveryNote() {
		return BusinessDocument.deliveryNote("DN-" + suffix()).billTo(sampleCustomer())
				.shipTo(Party.of("Globex Warehouse 4", "88 Dock Road", "Oakland, CA 94607"))
				.item("Server rack unit", 4, BigDecimal.ZERO).item("Patch cable, 2m", 40, BigDecimal.ZERO).build();
	}

	private static PdfDocument samplePurchaseOrder() {
		return BusinessDocument.purchaseOrder("PO-" + suffix())
				.billTo(Party.of("Initech Supplies", "4 Industrial Way", "Reno, NV 89501"))
				.item("Toner cartridge", 12, new BigDecimal("78.40")).taxPercent(7.5).currency("USD").build();
	}

	private static PdfDocument sampleReceipt() {
		return Receipt.number("RCP-" + suffix()).on(LocalDate.now()).from(sampleCustomer())
				.paid(new BigDecimal("4000.00"), PaymentMethod.BANK_TRANSFER).transactionReference("FT26101400291")
				.against("INV-2026-0001", LocalDate.now().minusDays(20), new BigDecimal("5248.82"),
						new BigDecimal("3500.00"))
				.against("INV-2026-0002", LocalDate.now().minusDays(18), new BigDecimal("900.00"),
						new BigDecimal("500.00"))
				.balanceRemaining(new BigDecimal("2148.82")).currency("USD").build();
	}

	private static PdfDocument sampleStatement() {
		LocalDate from = LocalDate.now().withDayOfMonth(1);
		return Statement.number("STM-" + suffix()).forCustomer(sampleCustomer())
				.period(from, from.plusMonths(1).minusDays(1)).openingBalance(new BigDecimal("1200.00"))
				.charge(from.plusDays(3), "INV-2026-0001", "September consulting", new BigDecimal("5248.82"))
				.charge(from.plusDays(8), "INV-2026-0002", "Support pack", new BigDecimal("900.00"))
				.credit(from.plusDays(13), "RCP-2026-0113", "Payment received", new BigDecimal("4000.00"))
				.credit(from.plusDays(19), "CRN-2026-0004", "Credit note", new BigDecimal("1250.00"))
				.ageing("Current", new BigDecimal("900.00")).ageing("31-60 days", new BigDecimal("1198.82"))
				.currency("USD").payUpi("acme@upi", "Acme Logistics, Inc.").build();
	}

	private static PdfDocument sampleVoucher() {
		return Voucher.number("JV-" + suffix(), VoucherType.JOURNAL).on(LocalDate.now())
				.narration("Accrual of consulting revenue")
				.debit("1200", "Accounts receivable", new BigDecimal("5248.82"))
				.credit("4000", "Consulting revenue", new BigDecimal("4826.50"))
				.credit("2200", "Sales tax payable", new BigDecimal("422.32")).approval("Prepared by")
				.approval("Approved by").currency("USD").build();
	}

	private static PdfDocument sampleDunningLetter() {
		return DunningLetter.reference("DUN-" + suffix(), DunningLevel.SECOND_NOTICE).on(LocalDate.now())
				.to(sampleCustomer())
				.overdue("INV-2026-0001", LocalDate.now().minusDays(42), new BigDecimal("1748.82"))
				.overdue("INV-2026-0002", LocalDate.now().minusDays(28), new BigDecimal("400.00"))
				.payWithinDays(14).currency("USD").payUpi("acme@upi", "Acme Logistics, Inc.").build();
	}

	private static PdfDocument sampleTrialBalance() {
		return TrialBalance.asAt(LocalDate.now()).debit("1000", "Cash at bank", new BigDecimal("18400.00"))
				.debit("1200", "Accounts receivable", new BigDecimal("6198.82"))
				.debit("5000", "Salaries and wages", new BigDecimal("24000.00"))
				.credit("2000", "Accounts payable", new BigDecimal("3172.50"))
				.credit("2200", "Sales tax payable", new BigDecimal("422.32"))
				.credit("3000", "Share capital", new BigDecimal("10000.00"))
				.credit("4000", "Consulting revenue", new BigDecimal("35004.00")).currency("USD").build();
	}

	private static PdfDocument sampleTaxSummary() {
		LocalDate to = LocalDate.now();
		return TaxSummary.period(to.minusMonths(3), to).registration("IE1234567AB")
				.entity(Party.of("Northwind Trading Ltd", "3 Clarendon Row", "Dublin 2", "Ireland"))
				.bucketPercent("Standard rate supplies", 23, new BigDecimal("48200.00"))
				.bucketPercent("Reduced rate supplies", 13.5, new BigDecimal("6400.00"))
				.bucketPercent("Zero rated exports", 0, new BigDecimal("12000.00")).currency("EUR").build();
	}

	private static BusinessDocument.Builder pricedLines(BusinessDocument.Builder builder) {
		return builder.billTo(sampleCustomer()).item("Onboarding & setup", 1, new BigDecimal("1500.00"))
				.item("Monthly subscription (Pro)", 3, new BigDecimal("249.00"))
				.item("Premium support pack", 1, new BigDecimal("79.50"))
				.item("On-site workshop (2 days)", 2, new BigDecimal("1250.00")).taxPercent(8.75).currency("USD");
	}

	private static String suffix() {
		return LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
	}

	private record TenantChoice(String id, String label) implements Serializable {
	}

	private record DocumentChoice(String label, String prefix, Supplier<PdfDocument> factory)
			implements Serializable {
	}

	private record TemplateChoice(String id, String label, String description, String previewUri)
			implements Serializable {
	}
}
