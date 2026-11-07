package com.iyensoft.vaadin.flow.internal.components.masterdetail;

import com.iyensoft.vaadin.flow.components.Footer;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;

import java.util.List;

/**
 * Shows the mobile detail as a full screen that <em>replaces</em> the master (push navigation).
 *
 * <p>Nothing is hidden: opening removes the master from the layout and adds the detail screen,
 * going back does the opposite and clears the selection so the same row can be tapped again.
 * The master component instances are kept, so the listing keeps its data provider and filters.</p>
 */
public final class PushMobileDetailHost implements MobileDetailHost {

    private final Div screen = new Div();
    private final Div body = new Div();
    private MasterDetailLayout<?> layout;
    private List<Component> master;
    private MaterialHeader header;

    public PushMobileDetailHost() {
        screen.addClassName("mdl-push-screen");
        body.addClassName("mdl-push-body");
        screen.add(body);
    }

    @Override
    public void attach(MasterDetailLayout<?> layout) {
        this.layout = layout;
    }

    @Override
    public void decorateHeader(MaterialHeader header) {
        header.addToLeading(backButton());
    }

    @Override
    public void setHeader(MaterialHeader header) {
        this.header = header;
        screen.addComponentAsFirst(header);
    }

    @Override
    public void setContent(Component... content) {
        body.removeAll();
        body.add(content);
    }

    @Override
    public void setFooter(Footer footer) {
        screen.add(footer);
    }

    @Override
    public void open() {
        if (screen.getParent().isPresent()) {
            return;
        }
        if (header == null) {
            screen.addComponentAsFirst(backBar());
        }
        master = layout.getChildren().toList();
        layout.removeAll();
        layout.add(screen);
    }

    private void back() {
        if (screen.getParent().isEmpty()) {
            return;
        }
        layout.remove(screen);
        layout.add(master.toArray(new Component[0]));
        layout.clearSelection();
    }

    private Div backBar() {
        Div bar = new Div(backButton());
        bar.addClassName("mdl-push-bar");
        return bar;
    }

    private Button backButton() {
        Button back = new Button(VaadinIcon.ARROW_LEFT.create());
        back.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
        back.addClassName("mdl-push-back");
        back.getElement().setAttribute("aria-label", "Back");
        back.addClickListener(event -> back());
        return back;
    }
}
