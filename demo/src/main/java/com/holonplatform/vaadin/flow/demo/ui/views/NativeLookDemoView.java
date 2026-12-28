package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@PageTitle("Native Look")
@Route(value = "native-look-demo", layout = DemoMainLayout.class)
@StyleSheet("context://customer-master-detail.css")
public class NativeLookDemoView extends Div {

    public NativeLookDemoView() {
        addClassNames(CssClasses.CLASS_APP_VIEW, CssClasses.CLASS_CUSTOMER_MASTER_DETAIL, CssClasses.CLASS_NATIVE_LOOK_DEMO);
        add(pageHeader(), breadcrumb(), customerListSection(), customerDetailSection(), customerFormSection());
    }

    private Div pageHeader() {
        var header = new Div();
        header.addClassName(CssClasses.CLASS_APP_PAGE_HEADER);

        var title = new H1("Customers");
        title.addClassName(CssClasses.CLASS_APP_PAGE_TITLE);

        var subtitle = new Paragraph(
                "Native iOS and Android surfaces, grouped rows, and touch-friendly controls using the shared mobile tokens.");
        subtitle.addClassName(CssClasses.CLASS_APP_PAGE_SUBTITLE);

        header.add(title, subtitle);
        return header;
    }

    private Breadcrumbs breadcrumb() {
        var breadcrumbs = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
        breadcrumbs.add(
                new BreadcrumbsItem("CRM", IndexView.class),
                new BreadcrumbsItem("Customers", NativeLookDemoView.class),
                new BreadcrumbsItem("Native look demo"));
        return breadcrumbs;
    }

    private Div customerListSection() {
        var section = new Div();
        section.addClassName(CssClasses.CLASS_CUSTOMER_SECTION);

        section.add(sectionHeading("Customer list"));
        section.add(sectionSubheading("The master pattern from the references: compact rows, two-line labels, and right-aligned status chips."));

        var group = new Div();
        group.addClassName(CssClasses.CLASS_NATIVE_GROUP);
        group.add(customerRow("C-2026-0142", "updated 2h ago", "Acme Manufacturing", "Berlin · VAT DE 123 456 78 · 6 contacts", "€148.20K", "Active", CssClasses.CLASS_ST_ACTIVE));
        group.add(customerRow("C-2026-0189", "updated 4h ago", "Northwind Labs", "Prague · VAT CZ 480 322 11 · 3 contacts", "€42.80K", "Trial", CssClasses.CLASS_ST_TRIAL));
        group.add(customerRow("C-2026-0104", "updated yesterday", "Bluebird Retail", "Vienna · VAT AT 730 120 88 · 9 contacts", "€19.60K", "Overdue", CssClasses.CLASS_ST_OVERDUE));
        group.add(customerRow("C-2026-0091", "updated 3d ago", "Cloud Nine Studio", "Remote · VAT EU 998 114 09 · 4 contacts", "€9.30K", "Paused", CssClasses.CLASS_ST_VOID));

        section.add(group);
        return section;
    }

    private Div customerDetailSection() {
        var section = new Div();
        section.addClassName(CssClasses.CLASS_CUSTOMER_SECTION);

        section.add(sectionHeading("Customer detail"));

        var header = new Div();
        header.addClassName(CssClasses.CLASS_CUSTOMER_DETAIL_HEADER);

        var avatar = new Avatar("AC");
        avatar.setName("Acme Manufacturing");

        var identity = new Div();
        identity.addClassName(CssClasses.CLASS_CUSTOMER_DETAIL_IDENTITY);
        var headline = new H2("Acme Manufacturing");
        headline.addClassName(CssClasses.CLASS_CUSTOMER_DETAIL_HEADLINE);
        var subtitle = new Paragraph("C-2026-0142 · created 2024-09-12 · since 3.4 yr · 6 contacts · owner Elena Lindqvist");
        subtitle.addClassName(CssClasses.CLASS_CUSTOMER_DETAIL_SUBTITLE);
        identity.add(headline, subtitle);

        var tags = new Div();
        tags.addClassName(CssClasses.CLASS_CUSTOMER_DETAIL_TAGS);
        tags.add(
                tag("Active", CssClasses.CLASS_ST_ACTIVE),
                tag("T1 Strategic", CssClasses.CLASS_ST_TRIAL),
                tag("EMEA", CssClasses.CLASS_ST_ONBOARD),
                tag("VIP", CssClasses.CLASS_ST_PAID));

        var actions = new Div();
        actions.addClassName(CssClasses.CLASS_CUSTOMER_NATIVE_ACTIONS);
        var print = new Button("Print");
        print.addThemeVariants(ButtonVariant.TERTIARY);
        var send = new Button("Send update");
        send.addThemeVariants(ButtonVariant.PRIMARY);
        actions.add(print, send);

        header.add(avatar, identity, tags, actions);

        var addresses = new Div();
        addresses.addClassName(CssClasses.CLASS_CUSTOMER_ADDRESSES);
        addresses.add(addressBlock("Billing address", "Blue Tower\nMain Street 14\nBerlin, DE 10115"));
        addresses.add(addressBlock("Shipping address", "Warehouse 8\nDockside Park\nHamburg, DE 20457"));

        var contacts = new Div();
        contacts.addClassName(CssClasses.CLASS_CUSTOMER_CONTACTS);
        contacts.add(contactBlock("Elena Lindqvist", "Account owner", "EL"));
        contacts.add(contactBlock("Marcus Reiner", "Finance lead", "MR"));
        contacts.add(contactBlock("Priya Shah", "Operations", "PS"));

        section.add(header, addresses, contacts);
        return section;
    }

    private Div customerFormSection() {
        var section = new Div();
        section.addClassName(CssClasses.CLASS_CUSTOMER_SECTION);

        section.add(sectionHeading("New customer form"));
        section.add(sectionSubheading("The form mockup from the references, laid out as a native grouped sheet instead of a desktop form."));

        var form = new Div();
        form.addClassName(CssClasses.CLASS_CUSTOMER_FORM_GRID);

        form.add(field("Company name", "Acme Manufacturing"));
        form.add(field("Industry", "Industrial equipment"));
        form.add(field("Owner", "Elena Lindqvist"));
        form.add(field("Phone", "+1 (555) 018-2034"));
        form.add(field("Email", "sales@acme.example"));
        form.add(textAreaField("Notes", "High-touch account. Uses annual billing and needs native mobile updates."));

        var actions = new Div();
        actions.addClassName(CssClasses.CLASS_CUSTOMER_NATIVE_ACTIONS);
        var cancel = new Button("Cancel");
        cancel.addThemeVariants(ButtonVariant.TERTIARY);
        var create = new Button("Create customer");
        create.addThemeVariants(ButtonVariant.PRIMARY);
        actions.add(cancel, create);

        section.add(form, actions);
        return section;
    }

    private Span sectionHeading(String text) {
        var heading = new Span(text);
        heading.addClassName(CssClasses.CLASS_CUSTOMER_SECTION_HEADING);
        return heading;
    }

    private Paragraph sectionSubheading(String text) {
        var subheading = new Paragraph(text);
        subheading.addClassName(CssClasses.CLASS_APP_PAGE_SUBTITLE);
        return subheading;
    }

    private Span tag(String text, String theme) {
        var tag = new Span(text);
        tag.addClassNames(CssClasses.CLASS_CUSTOMER_TAG, theme);
        return tag;
    }

    private Div addressBlock(String caption, String value) {
        var block = new Div();
        block.addClassName(CssClasses.CLASS_CUSTOMER_ADDRESS);

        var cap = new Span(caption);
        cap.addClassName(CssClasses.CLASS_CUSTOMER_ADDRESS_CAPTION);
        var val = new Span(value);
        val.addClassName(CssClasses.CLASS_CUSTOMER_ADDRESS_VALUE);

        block.add(cap, val);
        return block;
    }

    private Div contactBlock(String name, String role, String initials) {
        var block = new Div();
        block.addClassName(CssClasses.CLASS_CUSTOMER_CONTACT);

        var avatar = new Avatar(initials);
        avatar.setName(name);

        var nameSpan = new Span(name);
        var roleSpan = new Span(role);

        block.add(avatar, nameSpan, roleSpan);
        return block;
    }

    private TextField field(String label, String value) {
        var field = new TextField(label);
        field.setValue(value);
        field.setReadOnly(true);
        return field;
    }

    private TextArea textAreaField(String label, String value) {
        var field = new TextArea(label);
        field.setValue(value);
        field.setReadOnly(true);
        field.setHeight("120px");
        return field;
    }

    private Div customerRow(String number, String when, String vendor, String meta, String amount, String status, String statusTheme) {
        var row = new Div();
        row.addClassName(CssClasses.CLASS_MLI);

        var numberLabel = new Span(number);
        numberLabel.addClassName(CssClasses.CLASS_MLI_NUM);

        var whenLabel = new Span(when);
        whenLabel.addClassName(CssClasses.CLASS_MLI_WHEN);

        var vendorLabel = new Span(vendor);
        vendorLabel.addClassName(CssClasses.CLASS_MLI_VENDOR);

        var metaLabel = new Span(meta);
        metaLabel.addClassName(CssClasses.CLASS_MLI_META);

        var amountLabel = new Span(amount);
        amountLabel.addClassName(CssClasses.CLASS_MLI_AMT);

        var statusLabel = new Span(status);
        statusLabel.addClassNames(CssClasses.CLASS_MLI_STATUS, statusTheme);

        row.add(numberLabel, whenLabel, vendorLabel, metaLabel, amountLabel, statusLabel);
        return row;
    }
}




