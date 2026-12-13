package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Contact detail: Edit opens the shared form in a sheet, because it has fewer than 10 fields. */
@PageTitle("Contact")
@Route(value = "form-mode-contact-detail", layout = DemoMainLayout.class)
public final class ContactDetailView extends EntityDetailView<DemoContact> {

    public ContactDetailView(DemoStore<DemoContact> store) {
        super(definition(store));
    }

    static EntityDetailBuilder<DemoContact> definition(DemoStore<DemoContact> store) {
        return Components.entityDetail(ContactsListView.definition(store))
                .lookup(store::findById)
                .initial(store::first)
                .backLabel("Contacts")
                .header(c -> Components.materialHeader()
                        .media(Components.avatar(c.fullName()).build())
                        .headline(c.fullName())
                        .build())
                .panel("Contact", c -> Components.keyValueList().asFields()
                        .addItem("Email", String.valueOf(c.getEmail()))
                        .addItem("Phone", String.valueOf(c.getPhone()))
                        .addItem("Company", String.valueOf(c.getCompany())))
                .editForm(FormModeDemoConfig.contactForm(store));
    }
}
