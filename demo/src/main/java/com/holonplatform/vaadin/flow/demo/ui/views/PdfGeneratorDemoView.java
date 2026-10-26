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

import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.InvoicePdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.PaymentInfo;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTemplatePreference;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;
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
 * The same {@link Invoice} is rendered through every template, which is the point of the module:
 * the billing data is fixed, only the visual design changes. Tenant branding and the per-tenant
 * allow-list both come from {@link TenantThemeService}.
 */
@PageTitle("PDF Generator – Holon Demo")
@Route(value = "pdf-generator", layout = DemoMainLayout.class)
public class PdfGeneratorDemoView extends VerticalLayout {

	private static final long serialVersionUID = 1L;

	/** Rendered when a template's preview asset cannot be found, so the gallery still lays out. */
	private static final byte[] EMPTY_SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>"
			.getBytes(StandardCharsets.UTF_8);

	private static final BigDecimal TAX_8_75 = new BigDecimal("0.0875");

	private final transient TenantThemeService themes;
	private final transient InvoicePdfGenerator generator;

	private final Select<TenantChoice> tenantSelect = new Select<>();
	private final RadioButtonGroup<String> documentType = new RadioButtonGroup<>();
	private final RadioButtonGroup<TemplateChoice> templateGallery = new RadioButtonGroup<>();

	/**
	 * Constructor.
	 * @param themes the tenant theme service, not <code>null</code>
	 * @param generator the PDF generator, not <code>null</code>
	 */
	public PdfGeneratorDemoView(TenantThemeService themes, InvoicePdfGenerator generator) {
		this.themes = themes;
		this.generator = generator;

		setSizeFull();
		setPadding(true);
		setSpacing(true);
		setAlignItems(FlexComponent.Alignment.STRETCH);

		add(new H3("Generate a sample invoice"));
		add(new Paragraph("Pick a tenant and a template, then download. Rendering runs off the UI thread, "
				+ "so the page stays responsive. Switching template changes the layout only — the billing "
				+ "data is identical in every case."));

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
		tenantSelect.setItems(new TenantChoice("acme", "ACME Logistics (Bold default)"),
				new TenantChoice("lumen", "Lumen Studio (Minimal default)"),
				new TenantChoice("default", "Default tenant (Modern default)"));
		tenantSelect.setItemLabelGenerator(TenantChoice::label);
	}

	private void configureDocumentType() {
		documentType.setLabel("Document type");
		documentType.setItems("Invoice", "Quotation");
		documentType.setValue("Invoice");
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
		List<TemplateChoice> choices = themes.templatesFor(tenantId).stream()
				.map(t -> new TemplateChoice(t.id(), t.displayName(), t.description(), t.previewAsset())).toList();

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

		Image preview = new Image(previewDataUri(choice.previewAsset()), choice.label());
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

	/** Inlines the packaged SVG preview as a data URI, so no extra resource route is needed. */
	private String previewDataUri(String classpathLocation) {
		byte[] svg = EMPTY_SVG;
		try (InputStream is = InvoiceTemplate.class.getResourceAsStream(classpathLocation)) {
			if (is != null) {
				svg = is.readAllBytes();
			}
		} catch (IOException e) {
			// fall through to the placeholder
		}
		return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg);
	}

	private void onDownload() {
		TemplateChoice template = templateGallery.getValue();
		TenantChoice tenant = tenantSelect.getValue();
		if (template == null || tenant == null) {
			Notification.show("Pick a tenant and a template first.");
			return;
		}

		Invoice invoice = sampleInvoice(documentType.getValue());
		TenantTheme theme = themes.forTenant(tenant.id());
		String templateId = template.id();
		String filename = invoice.number() + ".pdf";
		UI ui = UI.getCurrent();

		CompletableFuture.supplyAsync(() -> generator.generate(invoice, theme, templateId))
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

	private static Invoice sampleInvoice(String kind) {
		boolean quotation = "Quotation".equals(kind);
		String number = (quotation ? "QUO" : "INV") + "-" + LocalDate.now().getYear() + "-"
				+ UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);

		return new Invoice(number, LocalDate.now(), quotation ? null : LocalDate.now().plusDays(30),
				"Globex Corporation",
				List.of("Attn: Accounts Payable", "500 Market Street, Suite 2200", "San Francisco, CA 94105",
						"United States"),
				List.of(new Invoice.LineItem("Onboarding & setup", 1, new BigDecimal("1500.00")),
						new Invoice.LineItem("Monthly subscription (Pro)", 3, new BigDecimal("249.00")),
						new Invoice.LineItem("Premium support pack", 1, new BigDecimal("79.50")),
						new Invoice.LineItem("On-site workshop (2 days)", 2, new BigDecimal("1250.00"))),
				TAX_8_75, "USD", quotation,
				PaymentInfo.upi(BarcodeService.UpiParams.of("acme@upi", "Acme Logistics, Inc.", "5248.82", number)));
	}

	private record TenantChoice(String id, String label) implements Serializable {
	}

	private record TemplateChoice(String id, String label, String description, String previewAsset)
			implements Serializable {
	}
}
