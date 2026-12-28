package com.holonplatform.vaadin.flow.demo.ui.formmode;

import org.springframework.stereotype.Component;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;

/**
 * Reads the demo CRM user ({@code ?as=viewer|manager|admin}) from the request that opens the page, so that the
 * {@link DemoAccess application policy} can answer later, whichever request builds the screen.
 */
@Component
public class DemoAccessInit implements VaadinServiceInitListener {

    private static final long serialVersionUID = 1L;

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(e -> e.getUI().addBeforeEnterListener(
                enter -> DemoAccess.useCrmUser(
                        enter.getLocation().getQueryParameters().getSingleParameter("as").orElse(null))));
    }
}
