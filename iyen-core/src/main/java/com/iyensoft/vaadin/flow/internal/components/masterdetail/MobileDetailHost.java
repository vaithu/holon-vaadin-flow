package com.iyensoft.vaadin.flow.internal.components.masterdetail;

import com.holonplatform.vaadin.flow.components.Layout;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.Footer;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.vaadin.flow.component.Component;

/**
 * Where the detail of the selected item is shown on a mobile viewport.
 *
 * <p>Implementations replace the master with the detail screen ({@link PushMobileDetailHost}).
 * The configurator talks to this abstraction only.</p>
 */
public interface MobileDetailHost {

    /** Attaches the host to the layout, if it needs to live in the DOM. */
    void attach(MasterDetailLayout<?> layout);

    /** Header customisation hook: adds the close/back affordance to the detail header. */
    void decorateHeader(MaterialHeader header);

    void setHeader(MaterialHeader header);

    void setContent(Component... content);

    void setFooter(Footer footer);

    void open();
}
