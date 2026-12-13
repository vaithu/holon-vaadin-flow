package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Customers route: {@link CustomersPhone} screens on a phone, {@link CustomersDesktop} master-detail otherwise. The
 * tree is rebuilt when the view mode crosses the phone boundary.
 */
@PageTitle("Customers — CRM")
@Route(value = "crm-customers-md", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class CustomersView extends Div {

    private final transient CustomerService service;
    private boolean mobile;

    public CustomersView(CustomerService service) {
        this.service = service;
        setSizeFull();
        build(ViewModeContext.getCurrent().isMobile());
        ViewModeContext.bind(this, mode -> {
            if (mode.isMobile() != mobile) {
                build(mode.isMobile());
            }
        });
    }

    private void build(boolean phone) {
        mobile = phone;
        removeAll();
        add(phone ? new CustomersPhone(service) : new CustomersDesktop(service));
    }
}
