package com.iyensoft.vaadin.flow.internal.components.masterdetail;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Footer;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;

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
        screen.addClassName(CssClasses.CLASS_MDL_PUSH_SCREEN);
        body.addClassName(CssClasses.CLASS_MDL_PUSH_BODY);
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
        bar.addClassName(CssClasses.CLASS_MDL_PUSH_BAR);
        return bar;
    }

    private Button backButton() {
        Button back = new Button(LucideIcon.ARROW_LEFT.create());
        back.addThemeVariants(ButtonVariant.TERTIARY);
        back.addClassName(CssClasses.CLASS_MDL_PUSH_BACK);
        back.setAriaLabel(LocalizationProvider.localize("Back", "utils.back_aria"));
        back.addClickListener(event -> back());
        return back;
    }
}
