package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Contacts: 5 fields, so "New contact" and "Edit" open in a sheet. */
@PageTitle("Contacts")
@Route(value = "form-mode-contacts", layout = DemoMainLayout.class)
public final class ContactsListView extends EntityListView<DemoContact> {

    private final DemoStore<DemoContact> store;

    public ContactsListView(DemoStore<DemoContact> store) {
        this.store = store;
    }

    @Override
    protected EntityListBuilder<DemoContact> define() {
        return Components.entityList(DemoContact.class)
                .rows(store::fetch)
                .count(store::count)
                .positionOf(store::positionOf)
                .route(ContactsListView.class)
                .detail(ContactDetailView.class)
                .title("Contacts")
                .chips("All", null)
                .on(DesktopListPresentation.<DemoContact>builder()
                    .columns("firstName", "lastName", "company", "email")
                .build())
                .searchPrompt("Search contacts…")
                .on(PhoneListPresentation.<DemoContact>builder()
                    .row(c -> new PhoneRow(UIUtils.initials(c.fullName()), c.fullName(), c.getCompany(), "", null))
                .build())

                .idOf(DemoContact::getId)
                .layout(l -> l.title().add(() -> DemoAccess.roleBlock(() -> tryToSave(store))).search().filters()
                        .caption().rows())
                .create("New contact", FormModeDemoConfig.contactForm(store));
    }

    private static void tryToSave(DemoStore<DemoContact> store) {
        DemoContact contact = new DemoContact();
        contact.setFirstName("Bypass");
        contact.setLastName("Attempt");
        try {
            FormModeDemoConfig.saveContact(store, contact);
            Components.notification().text("Saved: the role holds contacts:CREATE").success().open();
        } catch (SecurityException e) {
            Components.notification().text("Refused by the save: " + e.getMessage()).error().open();
        }
    }
}
