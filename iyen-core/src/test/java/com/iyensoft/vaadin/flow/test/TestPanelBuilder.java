package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Empty;
import com.iyensoft.vaadin.flow.components.Footer;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.Panel;
import com.iyensoft.vaadin.flow.components.PanelVariant;
import com.iyensoft.vaadin.flow.components.builders.PanelBuilder;
import com.iyensoft.vaadin.flow.components.builders.PanelConfigurator;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link PanelBuilder}, {@link Components#panel(Panel)}, and the
 * minimal widget-style {@link Panel} API.
 */
class TestPanelBuilder {

    @Test
    void create_empty_returnsNonNull() {
        assertNotNull(PanelBuilder.create());
    }

    @Test
    void create_withPanel_returnsSameInstance() {
        Panel panel = new Panel();

        assertSame(panel, PanelBuilder.create(panel).build());
    }

    @Test
    void build_default_returnsPanel() {
        Panel panel = PanelBuilder.create().build();

        assertNotNull(panel);
        assertTrue(panel.getClassNames().contains(CssClasses.CLASS_IYEN_PANEL));
        assertEquals("group", panel.getElement().getAttribute("role"));
    }

    @Test
    void styleName_addsClassName() {
        Panel panel = PanelBuilder.create()
                .styleName(CssClasses.CLASS_MY_PANEL)
                .build();

        assertTrue(panel.getClassNames().contains(CssClasses.CLASS_MY_PANEL));
    }

    @Test
    void backgroundVariant_setsAndReplacesPanelBackground() {
        Panel panel = PanelBuilder.create()
                .withThemeVariants(PanelVariant.Background.PRIMARY)
                .build();

        assertEquals(PanelVariant.Background.PRIMARY, panel.getBackground());
        assertTrue(panel.getClassNames().contains(CssClasses.CLASS_IYEN_PANEL_BG_PRIMARY));

        PanelConfigurator.configure(panel).background(PanelVariant.Background.SUCCESS_SOFT);

        assertEquals(PanelVariant.Background.SUCCESS_SOFT, panel.getBackground());
        assertFalse(panel.getClassNames().contains(CssClasses.CLASS_IYEN_PANEL_BG_PRIMARY));
        assertTrue(panel.getClassNames().contains(CssClasses.CLASS_IYEN_PANEL_BG_SUCCESS_SOFT));
    }

    @Test
    void builder_header_content_footer_composesPanel() {
        Button primary = new Button("Primary");
        primary.addThemeVariants(ButtonVariant.PRIMARY);
        Button secondary = new Button("Secondary");

        Footer footer = new Footer();
        footer.setMeta(new Span("Footer"));
        footer.setLegal(new Span("Legal"));

        Panel panel = PanelBuilder.create()
                .styleName(CssClasses.CLASS_CARD_PANEL)
                .header()
                    .headline("Header")
                    .details(new Span("Live details"))
                    .trailing(primary, secondary)
                    .add()
                .content(new Div(new Span("Body")))
                .footer(footer)
                .build();

        List<com.vaadin.flow.component.Component> children = panel.getChildren().toList();
        assertEquals(3, children.size());
        assertTrue(panel.getClassNames().contains(CssClasses.CLASS_CARD_PANEL));

        MaterialHeader header = (MaterialHeader) children.get(0);
        List<com.vaadin.flow.component.Component> actions = header.getTrailingSlot().getChildren().toList();
        assertEquals(2, actions.size());
        assertSame(primary, actions.get(0));
        assertSame(secondary, actions.get(1));
        assertEquals(1, footer.getMetaComponents().length);
        assertEquals(1, footer.getLegalComponents().length);
    }

    @Test
    void components_factory_configures_panel() {
        Panel panel = new Panel();

        Components.panel(panel)
                .styleName(CssClasses.CLASS_FACTORY_PANEL)
                .header()
                    .headline("Factory header")
                    .add()
                .content(new Div(new Span("Body")))
                .footer()
                    .meta(new Span("Footer"))
                    .add();

        assertEquals(3, panel.getChildren().count());
        assertTrue(panel.getClassNames().contains(CssClasses.CLASS_FACTORY_PANEL));
    }

    @Test
    void direct_setters_attachComponents() {
        Panel panel = new Panel();
        MaterialHeader header = new MaterialHeader();
        header.setHeadline("Direct header");
        Footer footer = new Footer();
        footer.setMeta(new Span("Direct footer"));

        panel.setHeader(header);
        panel.setContent(new Div(new Span("Body")));
        panel.setFooter(footer);

        List<com.vaadin.flow.component.Component> children = panel.getChildren().toList();
        assertEquals(3, children.size());
        assertSame(header, children.get(0));
        assertSame(footer, children.get(2));
    }

    @Test
    void emptyState_isAddedOnlyWhenContentIsEmpty() {
        Panel panel = new Panel();
        MaterialHeader header = new MaterialHeader();
        header.setHeadline("Header");
        Footer footer = new Footer();
        footer.setMeta(new Span("Footer"));

        panel.setHeader(header);
        panel.setFooter(footer);
        assertFalse(panel.getChildren().anyMatch(Empty.class::isInstance));

        panel.setEmptyState("No panel content");

        List<com.vaadin.flow.component.Component> children = panel.getChildren().toList();
        assertEquals(3, children.size());
        assertSame(header, children.get(0));
        assertTrue(children.get(1) instanceof Empty);
        assertSame(footer, children.get(2));
        assertEquals("No panel content", ((Empty) children.get(1)).getEmptyTitle().getText());
    }

    @Test
    void setContent_removesPreviouslyRenderedEmptyState() {
        Panel panel = new Panel();
        panel.setEmptyState("No panel content");

        panel.setContent(new Div(new Span("Body")));

        assertFalse(panel.getChildren().anyMatch(Empty.class::isInstance));
    }

    @Test
    void builder_emptyState_addsPlaceholderBetweenHeaderAndFooterWhenContentMissing() {
        Footer footer = new Footer();
        footer.setMeta(new Span("Footer"));

        Panel panel = PanelBuilder.create()
                .header()
                    .headline("Header")
                    .add()
                .emptyState("No panel content")
                .footer(footer)
                .build();

        List<com.vaadin.flow.component.Component> children = panel.getChildren().toList();
        assertEquals(3, children.size());
        assertTrue(children.get(0) instanceof MaterialHeader);
        assertTrue(children.get(1) instanceof Empty);
        assertSame(footer, children.get(2));
        assertEquals("No panel content", ((Empty) children.get(1)).getEmptyTitle().getText());
    }
}
