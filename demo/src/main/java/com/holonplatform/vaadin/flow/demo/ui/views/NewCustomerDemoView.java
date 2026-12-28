package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.*;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import jakarta.persistence.Column;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import com.vaadin.flow.component.HasValidation;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.LocalDate;
import java.util.Set;

/**
 * Full-page "New Customer" CRM form demo — refactored to use {@link EntityCreationForm}
 * as the page scaffold and {@link EntityFormPanel} for each step's form body.
 *
 * <h3>Component mapping</h3>
 * <ul>
 *   <li>Page scaffold      → {@link EntityCreationForm} via {@code Components.entityCreationForm()}</li>
 *   <li>6 step cards       → {@link FormStepCard} via {@code Components.formStepCard()} — step
 *                            number / total-steps counters are assigned automatically by the
 *                            form, no {@code .stepNumber()}/{@code .totalSteps()} needed</li>
 *   <li>Step form bodies   → {@link EntityFormPanel} per step (bean-mode, {@code .noFooter()})</li>
 *   <li>Custom inputs      → {@code Input.*} passed via {@code .bind(fieldName, input)}</li>
 *   <li>Toggle rows        → {@code Input.switch_()} in extra step content</li>
 *   <li>Chip pickers       → {@link ChipGroup} in extra step content</li>
 *   <li>Assignment rows    → {@link AssignmentPickerRow} in extra step content</li>
 *   <li>Multi-select tags  → Vaadin {@code MultiSelectComboBox} in extra step content</li>
 *   <li>Sticky save bar    → wired through {@link EntityCreationForm#setStatus} /
 *                            {@link EntityCreationForm#setProgress} via {@code withPostProcessor}</li>
 * </ul>
 *
 * <p>Progress tracking, the draft badge, and step-state transitions (PENDING → CURRENT → DONE)
 * are all wired via {@link FormViewUtils} without the view having to separately track a
 * {@code List<EntityFormPanel<?>>} — the panels are found automatically by walking the form's
 * steps (see {@link FormStepCard#findContentPanels()}).</p>
 */
@PageTitle("New Customer — CRM Demo")
@Route(value = "new-customer-crm", layout = DemoMainLayout.class)
@StyleSheet("context://new-customer-demo.css")
@StyleSheet("context://form-utils.css")
public class NewCustomerDemoView extends Div implements BeforeLeaveObserver {

    /** Flipped to {@code true} once the form is successfully saved. */
    private boolean saved = false;

    public NewCustomerDemoView() {

        ViewMode viewMode = ViewModeContext.getCurrent();


        // Only extract the inputs that genuinely need to be accessible outside their panel:
        //   accountNameInput — drives the page title and avatar name reactively
        var accountNameInput = Input.string()
                .label("Account name")
                .withValue("Atelier Tremblay")
                .helperText("Available · no duplicate")
                .build();

        // Avatar picker — reusable component, reactive name sync wired via bindNameSource
        AvatarPicker avatarPicker = Components.avatarPicker("Atelier Tremblay")
                .setColorIndex(1)
                .bindNameSource(accountNameInput);

        // ── One EntityFormPanel per step (noFooter — save lives in the bar) ─
        EntityFormPanel<OrganizationBean> orgPanel     = buildOrgPanel(accountNameInput);
        EntityFormPanel<ContactBean>      contactPanel = buildContactPanel();
        EntityFormPanel<AddressBean>      addrPanel    = buildAddressPanel();
        EntityFormPanel<FinancialBean>    finPanel     = buildFinancialPanel();
        EntityFormPanel<TagsBean>         tagsPanel    = buildTagsPanel();

        // ── FormStepCards — step number / total are assigned automatically once added
        //    to the EntityCreationForm below, so no .stepNumber()/.totalSteps() here ─
        FormStepCard step1 = Components.formStepCard()
                .title("Organization").subtitle("The legal entity you're adding")
                .helpText("Account ID is system-generated and immutable. "
                        + "Legal name is used on invoices and tax documents.")
                .content(avatarPicker, orgPanel)
                .build();

        FormStepCard step2 = Components.formStepCard()
                .title("Primary contact").subtitle("The main person we communicate with")
                .content(
                        contactPanel,
                        FormViewUtils.labeledField("Role", buildRoleChipGroup()),
                        FormViewUtils.toggleRow("Sync with LinkedIn", "Auto-pull profile updates & profile photo", true))
                .build();

        FormStepCard step3 = Components.formStepCard()
                .title("Address").subtitle("Billing & shipping addresses")
                .content(
                        addrPanel,
                        FormViewUtils.toggleRow("Shipping address is different", "For goods receipt & deliveries", false))
                .build();

        FormStepCard step4 = Components.formStepCard()
                .title("Financial & tax").subtitle("Invoicing setup · required for bill generation")
                .content(finPanel)
                .build();

        FormStepCard step5 = Components.formStepCard()
                .title("Assignment & plan").subtitle("Who's responsible and what tier")
                .content(buildAssignmentContent())
                .build();

        FormStepCard step6 = Components.formStepCard()
                .title("Tags, source & notes").subtitle("Optional but helps with segmentation")
                .content(buildTagsComboBox(), tagsPanel)
                .build();

        // ── Header/bar twin buttons — one declaration + one onClick wires both places ─
        var save           = FormViewUtils.mirroredButton("Save customer", true);
        var discard         = FormViewUtils.mirroredButton("Discard", false);
        var saveAddAnother  = FormViewUtils.mirroredButton("Save & add another", false);
        var saveAsTemplate  = Components.button().text("Save as template").build();

        // ── EntityCreationForm — single declarative chain ─────────────────
        var breadcrumbPage = new BreadcrumbsItem("New customer");

        EntityCreationForm form = Components.entityCreationForm()
                .viewMode(viewMode)
                .breadcrumb(
                        new BreadcrumbsItem("Customers", IndexView.class),
                        breadcrumbPage
                )
                .sticky(true)
                .sectioned(true)
                .title("New customer")
                .subtitle(FormViewUtils.requiredFieldsHint())
                .badge("Unsaved draft")
                .headerAction(discard, saveAsTemplate, saveAddAnother, save)
                .steps(step1, step2, step3, step4, step5, step6)
                .status("Draft — not saved yet", StickyActionBar.Variant.WARNING)
                .progress("Profile", 0)
                .barAction(discard, saveAddAnother, save)
                .withBuildPostProcessor(f -> {

                    Runnable syncHeader = () -> {
                        String v = accountNameInput.getValue();
                        String display = (v != null && !v.isBlank()) ? v : "New customer";
                        f.setHeader(display);
                        breadcrumbPage.setText(display);
                    };
                    accountNameInput.addValueChangeListener(e -> syncHeader.run());
                    syncHeader.run();

                    // ── Progress + reactive draft badge — panels auto-discovered from steps ─
                    FormViewUtils.wireProgressTracking(f, "Profile", "Unsaved changes");

                    // ── Step transitions (focus-tracking) — auto-wired from each step's
                    //    own panel content; step5 has no EntityFormPanel so it's automatically
                    //    treated as a click-only step ────────────────────────────────────────
                    var transitions = FormViewUtils.autoWireStepTransitions(f);

                    // Init: sync progress bar with pre-filled field values
                    FormViewUtils.updateProgress(f, "Profile");

                    // ── Save ───────────────────────────────────────────────
                    Runnable handleSave = () -> {
                        if (transitions.validateAll()) {
                            saved = true;
                            f.setDraftBadge("Saved", EntityCreationForm.DraftBadgeVariant.SUCCESS);
                            f.setStatus("Saved · just now", StickyActionBar.Variant.SUCCESS);
                            Components.notification().success().duration(3000).topEnd().closeButton(true)
                                    .text("Customer saved!").open();
                        } else {
                            f.setDraftBadge("Save failed", EntityCreationForm.DraftBadgeVariant.ERROR);
                            f.setStatus("Please fix validation errors before saving",
                                    StickyActionBar.Variant.ERROR);
                            focusFirstInvalidInput(f);
                        }
                    };
                    save.onClick(handleSave);

                    // ── Discard ─────────────────────────────────────────────
                    discard.onClick(() -> AlertDialog.builder()
                            .title("Discard changes?")
                            .description("All unsaved changes will be lost. This cannot be undone.")
                            .headerIcon(LucideIcon.TRASH.create(), Alert.Variant.DESTRUCTIVE)
                            .cancelText("Keep editing")
                            .confirmText("Discard")
                            .variant(Alert.Variant.DESTRUCTIVE)
                            .onConfirm(() -> {
                                saved = true; // suppress beforeLeave guard
                                f.getUI().ifPresent(ui -> ui.getPage().getHistory().go(-1));
                            })
                            .build()
                            .open());
                })
                .build();

        if (viewMode == ViewMode.DESKTOP) {
            add(form,UIUtils.addDummyDiv());
        } else {
            add(form);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // BeforeLeaveObserver — warn user if they navigate away without saving
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        if (!saved) {
            BeforeLeaveEvent.ContinueNavigationAction action = event.postpone();
            AlertDialog.builder()
                    .title("Leave without saving?")
                    .description("You have unsaved changes. If you leave now, all changes will be lost.")
                    .headerIcon(LucideIcon.TRIANGLE_ALERT.create(), Alert.Variant.WARNING)
                    .cancelText("Keep editing")
                    .confirmText("Leave anyway")
                    .variant(Alert.Variant.DESTRUCTIVE)
                    .onConfirm(action::proceed)
                    .build()
                    .open();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // EntityFormPanel builders — one per step
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Focuses the first invalid input found across every panel in the form's steps —
     * panels are auto-discovered via {@link FormStepCard#findContentPanels()}, so the
     * caller doesn't need to separately track a panel list.
     */
    private static void focusFirstInvalidInput(EntityCreationForm form) {
        for (FormStepCard step : form.getSteps()) {
            for (EntityFormPanel<?> panel : step.findContentPanels()) {
                var firstInvalid = panel.getForm().getElements()
                        .filter(input -> input.hasValidation().map(HasValidation::isInvalid).orElse(false))
                        .findFirst();
                if (firstInvalid.isPresent()) {
                    var input = firstInvalid.get();
                    input.focus();
                    input.getComponent().getElement().executeJs("this.scrollIntoView({behavior:'smooth', block:'center'})");
                    return;
                }
            }
        }
    }


    private EntityFormPanel<OrganizationBean> buildOrgPanel(Input<String> accountNameInput) {
        return EntityFormPanel.bean(OrganizationBean.class).columnLengthAwareWidth(true)
                .properties("accountName", "accountId", "legalName",
                             "type", "industry", "segment",
                             "phone", "website", "employees")
                .autoLabels(true)
                .bind("accountName", accountNameInput)
                .bind("legalName", Input.string().label("Legal name")
                        .withValue("Atelier Tremblay GmbH")
                        .placeholder("If different from account name").build())
                .bind("accountId", Input.string().label("Account ID")
                        .withValue("AT-00287").readOnly()
                        .helperText("Auto-assigned · cannot be changed").build())
                .bind("type", Input.singleSelect(String.class).label("Type")
                        .items("Company", "Person", "Government", "Non-profit").build())
                .bind("industry", Input.singleSelect(String.class).label("Industry")
                        .items("Design & Creative", "Healthcare", "Logistics",
                               "Manufacturing", "Retail", "Technology").build())
                .bind("segment", Input.singleSelect(String.class).label("Segment")
                        .items("SMB", "Mid-market", "Enterprise").build())
                .bind("website", Input.string().label("Website")
                        .prefixComponent(LucideIcon.GLOBE.create())
                        .withValue("atelier-tremblay.de").build())
                .bind("phone", Input.string().label("Phone")
                        .prefixComponent(LucideIcon.PHONE.create())
                        .withValue("+43 1 532 1840").build())
                .responsiveSteps(steps -> steps.mobile(1).tablet(2).desktop(3))
                .required("accountName", "Account name is required")
                .required("industry",    "Industry is required")
                .noFooter()
                .build();
    }

    private EntityFormPanel<ContactBean> buildContactPanel() {
        return EntityFormPanel.bean(ContactBean.class).columnLengthAwareWidth(true)
                .properties("firstName", "lastName", "jobTitle",
                             "emailWork", "language", "emailPersonal",
                             "phoneMobile", "timezone")
                .autoLabels(true)
                .bind("firstName", Input.string().label("First name").withValue("Klaus").build())
                .bind("lastName",  Input.string().label("Last name").withValue("Weber").build())
                .bind("jobTitle",  Input.string().label("Job title").withValue("Managing Director").build())
                .bind("emailWork", Input.string().label("Email (work)")
                        .prefixComponent(LucideIcon.MAIL.create())
                        .withValue("k.weber@atelier-tremblay.de")
                        .helperText("Domain verified · deliverability 98%").build())
                .bind("emailPersonal", Input.string().label("Email (personal)")
                        .prefixComponent(LucideIcon.MAIL.create())
                        .placeholder("optional").build())
                .bind("phoneMobile", Input.string().label("Phone (mobile)")
                        .prefixComponent(LucideIcon.SMARTPHONE.create())
                        .withValue("+43 664 123 4567").build())
                .bind("language", Input.singleSelect(String.class).label("Language")
                        .items("German", "English", "French").build())
                .bind("timezone", Input.singleSelect(String.class).label("Timezone")
                        .items("Europe/Vienna (CET, UTC+1)",
                               "Europe/Berlin (CET, UTC+1)",
                               "Europe/London (GMT, UTC+0)").build())
                .responsiveSteps(steps -> steps.mobile(1).tablet(2).desktop(3))
                .required("firstName", "First name is required")
                .required("lastName",  "Last name is required")
                .required("emailWork", "Work email is required")
                .noFooter()
                .build();
    }

    private EntityFormPanel<AddressBean> buildAddressPanel() {
        return EntityFormPanel.bean(AddressBean.class).columnLengthAwareWidth(true)
                .properties("street", "postalCode", "city", "country")
                .autoLabels(true)
                .bind("street",     Input.string().label("Street").withValue("Maximilianstraße 14").build())
                .bind("postalCode", Input.string().label("Postal code").withValue("80539").build())
                .bind("city",       Input.string().label("City").withValue("München").build())
                .bind("country",    Input.singleSelect(String.class).label("Country")
                        .items(" Germany", " Austria", " Czechia", " France", " Italy").build())
                .<FormLayout>withPostProcessor((layout, property, input) -> {
                    if ("street".equals(property.getName())) layout.setColspan(input.getComponent(), 3);
                })
                .responsiveSteps(steps -> steps.mobile(1).tablet(2).desktop(3))
                .required("street",     "Street is required")
                .required("postalCode", "Postal code is required")
                .required("city",       "City is required")
                .required("country",    "Country is required")
                .noFooter()
                .build();
    }

    private EntityFormPanel<FinancialBean> buildFinancialPanel() {
        return EntityFormPanel.bean(FinancialBean.class).columnLengthAwareWidth(true)
                .properties("taxId", "taxExemption", "currency",
                             "creditLimit", "paymentTerms", "paymentMethod",
                             "billingEmail")
                .autoLabels(true)
                .bind("taxId", Input.string().label("Tax ID / VAT")
                        .withValue("DE 287 442 091")
                        .helperText("VIES-validated · EU format ✓").build())
                .bind("currency", Input.singleSelect(String.class).label("Currency")
                        .items("EUR · €", "USD · $", "GBP · £", "CZK · Kč").build())
                .bind("paymentTerms", Input.singleSelect(String.class).label("Payment terms")
                        .items("Due on receipt", "Net 14", "Net 30", "Net 45", "Net 60").build())
                .bind("paymentMethod", Input.singleSelect(String.class).label("Payment method")
                        .items("SEPA direct debit", "Bank transfer", "Credit card", "Check").build())
                .bind("creditLimit", Input.string().label("Credit limit")
                        .prefixComponent(new Span("€")).withValue("50,000").build())
                .bind("taxExemption", Input.singleSelect(String.class).label("Tax exemption")
                        .items("None", "Small business (§19 UStG)",
                               "Reverse charge (B2B EU)", "Export (outside EU)").build())
                .bind("billingEmail", Input.string().label("Billing email")
                        .prefixComponent(LucideIcon.MAIL.create())
                        .withValue("invoicing@atelier-tremblay.de")
                        .helperText("Invoices & payment reminders will be sent here").build())
                .<FormLayout>withPostProcessor((layout, property, input) -> {
                    if ("billingEmail".equals(property.getName())) layout.setColspan(input.getComponent(), 3);
                })
                .responsiveSteps(steps -> steps.mobile(1).tablet(2).desktop(3))
                .required("taxId",        "Tax ID / VAT is required")
                .required("billingEmail", "Billing email is required")
                .noFooter()
                .build();
    }

    private EntityFormPanel<TagsBean> buildTagsPanel() {
        return EntityFormPanel.<TagsBean>bean(TagsBean.class).columnLengthAwareWidth(true)
                .properties("leadSource", "campaign", "firstContactDate", "notes")
                .autoLabels(true)
                .bind("leadSource", Input.singleSelect(String.class).label("Lead source")
                        .items("Referral · Aisha Patel", "Website · contact form",
                               "Inbound · webinar", "Outbound · cold call").build())
                .bind("campaign", Input.singleSelect(String.class).label("Original campaign")
                        .items("Q1-2026 referral program", "None").build())
                .bind("firstContactDate", Input.localDate().label("First contact date")
                        .withValue(LocalDate.of(2026, 3, 12)).build())
                .bind("notes", Input.stringArea().label("Internal notes")
                        .placeholder("Anything your team should know about this customer…")
                        .withValue("Referred by Aisha Patel (Lumen Health). Worth a 1:1 with Tom B. before the QBR.")
                        .helperText("Visible to your team only. Customers never see these notes.").build())
                .<FormLayout>withPostProcessor((layout, property, input) -> {
                    if ("notes".equals(property.getName())) layout.setColspan(input.getComponent(), 3);
                })
                .responsiveSteps(steps -> steps.mobile(1).tablet(2).desktop(3))
                .noFooter()
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Custom step content (components that don't map to EntityFormPanel fields)
    // ─────────────────────────────────────────────────────────────────────────


    private ChipGroup buildRoleChipGroup() {
        // .wrap() is required: without it the group's flex row never breaks onto a
        // second line, so on narrow (mobile) viewports these 5 chips are wider than the
        // screen and — because a flex container's overflowing content still expands the
        // nearest scrolling ancestor — the entire page gained horizontal scroll, which is
        // what made it look like the view was shifting/jumping while scrolling on mobile.
        return ChipGroup.create()
                .wrap()
                .addChip("★ Decision-maker", true)
                .addChip("Influencer")
                .addChip("End user")
                .addChip("Champion")
                .addChip("Gatekeeper");
    }

    private Component buildAssignmentContent() {
        AssignmentPickerRow ownerRow = Components.assignmentPickerRow("Maria Schmidt", "Account Executive · me");
        ownerRow.setColorIndex(1);
        ownerRow.addActionClickListener(ignored -> Components.notification().warning().autoClose(false).topEnd()
                .text("Open person picker for Account Owner").open());

        AssignmentPickerRow csmRow = Components.assignmentPickerRow("Tom Bergmann", "Senior CSM");
        csmRow.setColorIndex(4);
        csmRow.addActionClickListener(ignored -> Components.notification().warning().autoClose(false).topEnd()
                .text("Open person picker for CSM").open());

        ChipGroup tierGroup = ChipGroup.create().wrap()
                .addChip("Free").addChip("Starter").addChip("★ Gold", true).addChip("Platinum");

        FormLayout form = Components.formLayout().build();
        form.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0",     1),
                new FormLayout.ResponsiveStep("480px", 2),
                new FormLayout.ResponsiveStep("700px", 3));
        form.add(
                FormViewUtils.labeledField("Account owner",        ownerRow),
                FormViewUtils.labeledField("Customer success mgr", csmRow),
                FormViewUtils.labeledField("Tier",                 tierGroup));
        return form;
    }

    private Component buildTagsComboBox() {
        MultiSelectComboBox<String> tags = new MultiSelectComboBox<>("Tags");
        tags.setItems("Mid-market", "Design", "EU-based", "High-touch", "Renewal", "E-commerce", "SMB");
        tags.setValue(Set.of("Mid-market", "Design", "EU-based", "High-touch", "Renewal"));
        tags.setWidthFull();
        return tags;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Step focus wiring
    // ─────────────────────────────────────────────────────────────────────────

    // ─────────────────────────────────────────────────────────────────────────
    // Inner bean classes (one per step — mutable for BeanPropertyInputForm)
    // ─────────────────────────────────────────────────────────────────────────

    public static class OrganizationBean {
        @Size(max = 60) private String accountName;
        @Size(max = 80) private String legalName;
        @Size(max = 12) private String accountId;
        @Size(max = 20) private String type;
        @Size(max = 30) private String industry;
        @Size(max = 20) private String segment;
        @Size(max = 100) private String website;
        @Size(max = 20) private String phone;
        @Max(99999) private Integer employees;
        public String getAccountName()          { return accountName; }
        public void setAccountName(String v)    { this.accountName = v; }
        public String getLegalName()            { return legalName; }
        public void setLegalName(String v)      { this.legalName = v; }
        public String getAccountId()            { return accountId; }
        public void setAccountId(String v)      { this.accountId = v; }
        public String getType()                 { return type; }
        public void setType(String v)           { this.type = v; }
        public String getIndustry()             { return industry; }
        public void setIndustry(String v)       { this.industry = v; }
        public String getSegment()              { return segment; }
        public void setSegment(String v)        { this.segment = v; }
        public String getWebsite()              { return website; }
        public void setWebsite(String v)        { this.website = v; }
        public String getPhone()                { return phone; }
        public void setPhone(String v)          { this.phone = v; }
        public Integer getEmployees()           { return employees; }
        public void setEmployees(Integer v)     { this.employees = v; }
    }

    public static class ContactBean {
        @Size(max = 30) private String firstName;
        @Size(max = 30) private String lastName;
        @Size(max = 30) private String jobTitle;
        @Size(max = 100) private String emailWork;
        @Size(max = 100) private String emailPersonal;
        @Size(max = 20) private String phoneMobile;
        @Size(max = 20) private String language;
        @Size(max = 30) private String timezone;
        public String getFirstName()            { return firstName; }
        public void setFirstName(String v)      { this.firstName = v; }
        public String getLastName()             { return lastName; }
        public void setLastName(String v)       { this.lastName = v; }
        public String getJobTitle()             { return jobTitle; }
        public void setJobTitle(String v)       { this.jobTitle = v; }
        public String getEmailWork()            { return emailWork; }
        public void setEmailWork(String v)      { this.emailWork = v; }
        public String getEmailPersonal()        { return emailPersonal; }
        public void setEmailPersonal(String v)  { this.emailPersonal = v; }
        public String getPhoneMobile()          { return phoneMobile; }
        public void setPhoneMobile(String v)    { this.phoneMobile = v; }
        public String getLanguage()             { return language; }
        public void setLanguage(String v)       { this.language = v; }
        public String getTimezone()             { return timezone; }
        public void setTimezone(String v)       { this.timezone = v; }
    }

    public static class AddressBean {
        @Size(max = 120) private String street;
        @Size(max = 10) private String postalCode;
        @Size(max = 30) private String city;
        @Size(max = 30) private String country;
        public String getStreet()               { return street; }
        public void setStreet(String v)         { this.street = v; }
        public String getPostalCode()           { return postalCode; }
        public void setPostalCode(String v)     { this.postalCode = v; }
        public String getCity()                 { return city; }
        public void setCity(String v)           { this.city = v; }
        public String getCountry()              { return country; }
        public void setCountry(String v)        { this.country = v; }
    }

    public static class FinancialBean {
        @Size(max = 20) private String taxId;
        @Size(max = 10) private String currency;
        @Size(max = 20) private String paymentTerms;
        @Size(max = 30) private String paymentMethod;
        @Size(max = 15) private String creditLimit;
        @Size(max = 40) private String taxExemption;
        @Size(max = 120) private String billingEmail;
        public String getTaxId()                { return taxId; }
        public void setTaxId(String v)          { this.taxId = v; }
        public String getCurrency()             { return currency; }
        public void setCurrency(String v)       { this.currency = v; }
        public String getPaymentTerms()         { return paymentTerms; }
        public void setPaymentTerms(String v)   { this.paymentTerms = v; }
        public String getPaymentMethod()        { return paymentMethod; }
        public void setPaymentMethod(String v)  { this.paymentMethod = v; }
        public String getCreditLimit()          { return creditLimit; }
        public void setCreditLimit(String v)    { this.creditLimit = v; }
        public String getTaxExemption()         { return taxExemption; }
        public void setTaxExemption(String v)   { this.taxExemption = v; }
        public String getBillingEmail()         { return billingEmail; }
        public void setBillingEmail(String v)   { this.billingEmail = v; }
    }

    public static class TagsBean {
        @Size(max = 40) private String leadSource;
        @Size(max = 30) private String campaign;
        @Size(max = 500) private String notes;
        // Only read by the width-tier resolver: a date needs one column, not a full row.
        @Column(length = 10) private LocalDate firstContactDate;
        public String getLeadSource()               { return leadSource; }
        public void setLeadSource(String v)         { this.leadSource = v; }
        public String getCampaign()                 { return campaign; }
        public void setCampaign(String v)           { this.campaign = v; }
        public LocalDate getFirstContactDate()      { return firstContactDate; }
        public void setFirstContactDate(LocalDate v){ this.firstContactDate = v; }
        public String getNotes()                    { return notes; }
        public void setNotes(String v)              { this.notes = v; }
    }
}
