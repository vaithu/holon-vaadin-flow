package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Customers list, detail and New customer form on iOS, Android and desktop, from one component tree
 * ({@link CustomersMobileView}). Each frame is an iframe onto {@link CustomersMobilePreviewView}, so the viewport media
 * queries and the platform apply exactly as on a real device. The theme switch reloads the frames.
 */
@PageTitle("Customers – mobile and desktop")
@Route(value = "customers-mobile", layout = DemoMainLayout.class)
public class CustomersMobileDemoView extends Div {

    private static final String PREVIEW = "customers-mobile-preview?platform=%s&theme=%s&screen=%s";

    private final Div examples = Responsive.flex().column().gapL().build();

    public CustomersMobileDemoView() {
        super();
        addClassName(CssClasses.CLASS_APP_VIEW);

        Input<String> theme = Input.singleOptionSelect(String.class).items("light", "dark").label("Theme").build();
        theme.addValueChangeListener(e -> build(e.getValue()));
        theme.setValue("light");

        add(new H1("Customers: native mobile look, one component tree"),
                new Paragraph("The same MobileDetail blocks render as grouped inset lists on iOS, flat lists on Android and "
                        + "as master-detail cards on a desktop. Frames are real viewports, so the breakpoint switches the tree, "
                        + "not a CSS hide."),
                theme.getComponent(), examples);
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        StyleSheetSupport.require(this, MobileDetail.STYLESHEET);
    }

    private void build(String theme) {
        examples.removeAll();
        examples.add(phones("iOS", "ios", theme), phones("Android", "android", theme), desktop(theme));
    }

    private static Component phones(String title, String platform, String theme) {
        Div row = Responsive.flex().row().wrap().gapL().build();
        for (String screen : new String[] { "list", "detail", "form" }) {
            row.add(MobileDetail.deviceFrame(PREVIEW.formatted(platform, theme, screen), 390, 844, true));
        }
        return new DemoExample(title + " – list, detail, new customer", row, """
                MobileDetail.root(true).add(
                        MobileDetail.screen(MobileDetail.title("Customers"), MobileDetail.filter(...), MobileDetail.list(rows)),
                        MobileDetail.tabBar().tab(LucideIcon.USERS, "Customers", true, null).build());
                """);
    }

    private static Component desktop(String theme) {
        return new DemoExample("Desktop – master and detail",
                MobileDetail.deviceFrame(PREVIEW.formatted("ios", theme, "detail"), 1100, 700, false), """
                        MobileDetail.root(false).add(
                                MobileDetail.master(head, MobileDetail.caption("7 customers"), MobileDetail.list(rows)),
                                MobileDetail.detail(MobileDetail.stack(hero, tiles, MobileDetail.sections(account, orders))));
                        """);
    }
}
