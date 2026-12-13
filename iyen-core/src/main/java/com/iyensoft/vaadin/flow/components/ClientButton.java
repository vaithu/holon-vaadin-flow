package com.iyensoft.vaadin.flow.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.HasTheme;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;

/**
 * A {@code <vaadin-button>} that only the browser handles. Vaadin's {@code Button} always listens for clicks on the
 * server (for its disable-on-click option), so every click costs a round trip even when a client script does all the
 * work. Use this for toggles that run in the browser.
 */
@Tag("vaadin-button")
@JsModule("@vaadin/button/src/vaadin-button.js")
final class ClientButton extends Component implements HasStyle, HasTheme {

    ClientButton(Component... content) {
        for (Component c : content) {
            getElement().appendChild(c.getElement());
        }
    }
}
