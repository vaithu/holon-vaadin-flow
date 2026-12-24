package com.iyensoft.vaadin.flow.test;

import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.icon.SvgIcon;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestMaterialHeaderBuilder {

    @Test
    void build_configuresIndependentMaterialHeaderSlots() {
        MaterialHeader header = Components.materialHeader()
                .variant(MaterialHeader.Variant.MEDIUM)
                .headline("Orders")
                .subtitle(new Span("12 open orders"))
                .leading(new Button("Back"))
                .trailing(new Button("Sign out"))
                .build();

        assertEquals(MaterialHeader.Variant.MEDIUM, header.getVariant());
        assertEquals("region", header.getElement().getAttribute("role"));
        assertEquals(1, header.getLeadingSlot().getComponentCount());
        assertEquals(2, header.getContentSlot().getComponentCount());
        assertEquals(1, header.getTrailingSlot().getComponentCount());
    }

    @Test
    void responsiveAction_isInlineBeforeMobileLayoutIsDetected() {
        Button themeButton = new Button("Theme");
        MaterialHeader header = Components.materialHeader()
                .trailing(themeButton)
                .build();

        assertSame(header.getTrailingSlot(), themeButton.getParent().orElseThrow());
    }

    @Test
    void trailing_collapsesButtonsIntoMenuOnMobileOnly() {
        Button export = new Button("Export");
        Button review = new Button("Review");
        MaterialHeader header = Components.materialHeader()
                .viewMode(ViewMode.MOBILE)
                .trailing(export, review)
                .build();

        assertTrue(export.getParent().isEmpty());
        assertEquals(2, header.getOverflowMenu().getItems().size());
        assertEquals(1, header.getTrailingSlot().getComponentCount());

        header.setViewMode(ViewMode.DESKTOP);
        assertSame(header.getTrailingSlot(), export.getParent().orElseThrow());
        assertSame(header.getTrailingSlot(), review.getParent().orElseThrow());
        assertTrue(header.getOverflowMenu().getItems().isEmpty());
        assertFalse(header.getOverflowButton().isVisible());
    }

    @Test
    void trailing_singleButtonCollapsesAndNonButtonsStayInlineOnMobile() {
        Button only = new Button("Edit");
        Span badge = new Span("Draft");
        MaterialHeader header = Components.materialHeader()
                .viewMode(ViewMode.MOBILE)
                .trailing(only, badge)
                .build();

        assertTrue(only.getParent().isEmpty());
        assertEquals(1, header.getOverflowMenu().getItems().size());
        assertSame(header.getTrailingSlot(), badge.getParent().orElseThrow());
    }

    @Test
    void trailing_copiesSvgIconsIntoMobileMenuWithoutReparentingTheOriginal() {
        SvgIcon source = LucideIcon.DOWNLOAD.create();
        source.setSymbol("download");
        Button export = new Button("Export", source);
        MaterialHeader header = Components.materialHeader()
                .viewMode(ViewMode.MOBILE)
                .trailing(export)
                .build();

        SvgIcon copy = (SvgIcon) header.getOverflowMenu().getItems().get(0)
                .getChildren().filter(SvgIcon.class::isInstance).findFirst().orElseThrow();
        assertNotSame(source, copy);
        assertEquals(source.getSrc(), copy.getSrc());
        assertEquals(source.getSymbol(), copy.getSymbol());
        assertSame(export, source.getParent().orElseThrow());

        header.setViewMode(ViewMode.DESKTOP);
        assertSame(source, export.getIcon());
        assertSame(header.getTrailingSlot(), export.getParent().orElseThrow());
    }

    @Test
    void trailing_menuItemFiresTheButtonClick() {
        java.util.concurrent.atomic.AtomicInteger clicks = new java.util.concurrent.atomic.AtomicInteger();
        Button export = new Button("Export", e -> clicks.incrementAndGet());
        MaterialHeader header = Components.materialHeader()
                .viewMode(ViewMode.MOBILE)
                .trailing(export, new Button("Review"))
                .build();

        MenuItem item = header.getOverflowMenu().getItems().get(0);
        ComponentUtil.fireEvent(item, new ClickEvent<>(item, true, 0, 0, 0, 0, 1, 0, false, false, false, false));
        assertEquals(1, clicks.get());
    }

    @Test
    void viewMode_isControlledByTheDeveloper() {
        MaterialHeader header = Components.materialHeader()
                .viewMode(ViewMode.MOBILE)
                .build();

        assertEquals(ViewMode.MOBILE, header.getViewMode());
        header.setViewMode(ViewMode.TABLET);
        assertEquals(ViewMode.TABLET, header.getViewMode());
    }

    @Test
    void overflowAction_addsAccessibleOverflowTrigger() {
        MaterialHeader header = Components.materialHeader()
                .overflowAction("Change language", () -> { })
                .build();

        Component overflowButton = header.getTrailingSlot().getChildren().findFirst().orElseThrow();
        assertTrue(overflowButton.getClassNames().contains("material-header__overflow"));
        assertEquals(LocalizationProvider.localize("More actions", "material_header.more_actions_aria"),
                overflowButton.getElement().getAttribute("aria-label"));
    }

    @Test
    void detailRegions_areAvailableForCrmHeaders() {
        MaterialHeader header = Components.materialHeader()
                .breadcrumb(new Span("CRM > Customers > Helix Robotics"))
                .headline("Helix Robotics SE")
                .details(new Span("C-2026-0023 · owner Elena Lindqvist"))
                .tags(new Span("Active"), new Span("VIP"))
                .trailing(new Button("Re-send dunning"),new Button("Print"))
                .build();

        assertEquals(1, header.getBreadcrumbSlot().getComponentCount());
        assertEquals(1, header.getDetailsSlot().getComponentCount());
        assertEquals(2, header.getTagsSlot().getComponentCount());
        assertEquals(2, header.getTrailingSlot().getComponentCount());
    }

    @Test
    void genericMediaAndStructuredBreadcrumb_areSupported() {
        MaterialHeader header = Components.materialHeader()
                .media(new Span("Media"))
                .breadcrumb(new com.vaadin.flow.component.html.Nav(new Span("Home"), new Span("Current")))
                .headline("Details")
                .build();

        assertEquals(1, header.getMediaSlot().getComponentCount());
        assertEquals(1, header.getBreadcrumbSlot().getComponentCount());
        assertEquals(header.getLeadingSlot(), header.getMediaSlot().getParent().orElseThrow());
    }
}
