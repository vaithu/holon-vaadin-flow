package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Contacts: 5 fields, so "New contact" and "Edit" open in a sheet. */
@PageTitle("Contacts")
@Route(value = "form-mode-contacts", layout = DemoMainLayout.class)
public final class ContactsListView extends EntityListView<DemoContact> {

    public ContactsListView(DemoStore<DemoContact> store) {
        super(definition(store));
    }

    static EntityListBuilder<DemoContact> definition(DemoStore<DemoContact> store) {
        return Components.entityList(DemoContact.class, store)
                .route(ContactsListView.class)
                .detail(ContactDetailView.class)
                .title("Contacts")
                .filter("All", null)
                .columns("firstName", "lastName", "company", "email")
                .searchPrompt("Search contacts…")
                .phoneRow(c -> new PhoneRow(UIUtils.initials(c.fullName()), c.fullName(), c.getCompany(), "", null))
                .masterRow(c -> new MasterRow(c.fullName(), c.getCompany(), "", null, "", null))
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
