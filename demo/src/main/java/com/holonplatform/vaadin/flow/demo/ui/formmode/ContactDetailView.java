package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Contact detail: Edit opens the shared form in a sheet, because it has fewer than 10 fields. */
@PageTitle("Contact")
@Route(value = "form-mode-contact-detail", layout = DemoMainLayout.class)
public final class ContactDetailView extends EntityDetailView<DemoContact> {

    private final DemoStore<DemoContact> store;

    public ContactDetailView(DemoStore<DemoContact> store) {
        this.store = store;
    }

    @Override
    protected EntityDetailBuilder<DemoContact> define() {
        return Components.entityDetail(new ContactsListView(store).define())
                .entityLookup(store::findById)
                .initialEntity(store::first)
                .masterHeading("Contacts")
                .masterRowContent(c -> new MasterRow(c.fullName(), c.getCompany(), "", null, "", null))
                .header(c -> Components.materialHeader()
                        .media(Components.avatar(c.fullName()).build())
                        .headline(c.fullName())
                        .build())
                .panel("Contact", c -> Components.keyValueList().asFields()
                        .addItem("Email", String.valueOf(c.getEmail()))
                        .addItem("Phone", String.valueOf(c.getPhone()))
                        .addItem("Company", String.valueOf(c.getCompany())))
                .editFormDefinition(FormModeDemoConfig.contactForm(store));
    }
}
