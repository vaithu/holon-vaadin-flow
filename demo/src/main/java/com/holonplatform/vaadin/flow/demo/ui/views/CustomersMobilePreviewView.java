package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Platform;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Standalone page (no main layout) rendering {@link CustomersMobileView}. Query parameters:
 * {@code screen=list|detail|form}, {@code platform=ios|android}, {@code theme=light|dark}. Loaded in the
 * frames of {@link CustomersMobileDemoView} so the viewport media queries apply.
 */
@PageTitle("Customers mobile preview")
@Route("customers-mobile-preview")
public class CustomersMobilePreviewView extends Div implements BeforeEnterObserver {

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        var params = event.getLocation().getQueryParameters().getParameters();
        String platform = params.getOrDefault("platform", List.of("ios")).get(0);
        String theme = params.getOrDefault("theme", List.of("light")).get(0);
        String screen = params.getOrDefault("screen", List.of("list")).get(0);

        UI ui = UI.getCurrent();
        boolean ios = !"android".equals(platform);
        MobileDetail.platformOverride(ui, ios ? Platform.IOS : Platform.ANDROID);
        StyleSheetSupport.require(this, "native-look.css");
        ui.getPage().executeJs("var d=document.documentElement;d.dataset.platform=$0;"
                + "if($1==='dark'){d.setAttribute('theme','dark');}else{d.removeAttribute('theme');}"
                + "document.body.style.margin='0';document.body.style.background='var(--native-page,var(--lumo-base-color))';",
                ios ? "ios" : "android", theme);

        CustomersMobileView.Screen initial = switch (screen) {
        case "detail" -> CustomersMobileView.Screen.DETAIL;
        case "form" -> CustomersMobileView.Screen.FORM;
        default -> CustomersMobileView.Screen.LIST;
        };
        add(new CustomersMobileView(initial));
    }
}
