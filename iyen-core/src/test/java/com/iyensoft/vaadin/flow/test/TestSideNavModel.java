package com.iyensoft.vaadin.flow.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.iyensoft.vaadin.flow.components.AppSideNav;
import com.iyensoft.vaadin.flow.components.SideNavModel;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.RouteConfiguration;
import org.junit.jupiter.api.Test;

class TestSideNavModel {

    @Test
    void toMenuBarPreservesNavigationHierarchy() {
        var model = SideNavModel.builder()
                .item("Home", "/home", LucideIcon.HOUSE.path())
                .group("Reports", null, group -> group
                        .item("Monthly", "/reports/monthly", null))
                .build();

        var menuBar = model.toMenuBar();

        assertEquals(2, menuBar.getItems().size());
        assertEquals(1, menuBar.getItems().get(1).getSubMenu().getItems().size());
    }

    @Test
    void lucideEnumsAreSerializedAsSvgSources() {
        try (var scope = mockStatic(RouteConfiguration.class)) {
            RouteConfiguration routes = mock(RouteConfiguration.class);
            scope.when(RouteConfiguration::forApplicationScope).thenReturn(routes);
            when(routes.getUrl(Span.class)).thenReturn("home");
            var model = SideNavModel.builder()
                    .item("Home", Span.class, LucideIcon.HOUSE)
                    .build();

            assertEquals("[{\"label\":\"Home\",\"path\":\"home\",\"src\":\"assets/lucide/house.svg\"}]",
                    new AppSideNav(model).getElement().getProperty("model"));
        }
    }

    @Test
    void svgUrlsAndCustomIconSetsKeepTheirDistinctAttributes() {
        var model = SideNavModel.builder()
                .item("Custom", "/custom", "custom:home")
                .item("Asset", "/asset", LucideIcon.PENCIL.path())
                .item("Remote", "/remote", "https://example.com/icon.svg")
                .build();
        String json = new AppSideNav(model).getElement().getProperty("model");

        assertTrue(json.contains("\"icon\":\"custom:home\""));
        assertTrue(json.contains("\"src\":\"assets/lucide/pencil.svg\""));
        assertTrue(json.contains("\"src\":\"https://example.com/icon.svg\""));
    }
}
