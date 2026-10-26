package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.config.DemoCurrentUser;
import com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.select.Select;

/**
 * Toolbar that lets the demo act as any of the three workflow users.
 *
 * <p>Shared by the three workflow views so that switching identity in one of
 * them is immediately reflected in the others — the selection lives in the
 * Vaadin session, see {@link DemoCurrentUser}.
 */
public class WorkflowUserSwitcher extends HorizontalLayout {

    /** Fired after the session user changed, so the hosting view can refresh. */
    public static class UserChangedEvent extends ComponentEvent<WorkflowUserSwitcher> {
        public UserChangedEvent(WorkflowUserSwitcher source) {
            super(source, false);
        }
    }

    public WorkflowUserSwitcher() {
        Select<String> select = new Select<>();
        select.setLabel("Acting as");
        select.setItems(WorkflowDemoConfig.DEMO_USERS);
        select.setValue(DemoCurrentUser.username());
        select.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                DemoCurrentUser.setUsername(e.getValue());
                fireEvent(new UserChangedEvent(this));
            }
        });

        Span hint = new Span("alice raises orders · manager approves stage 1 · director approves stage 2");
        hint.getElement().getStyle()
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");

        setAlignItems(FlexComponent.Alignment.BASELINE);
        setSpacing(true);
        add(select, hint);
    }

    public void addUserChangedListener(ComponentEventListener<UserChangedEvent> listener) {
        addListener(UserChangedEvent.class, listener);
    }
}
