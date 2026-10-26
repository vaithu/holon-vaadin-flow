package com.iyensoft.vaadin.flow.test;

import com.iyensoft.vaadin.flow.components.builders.SideNavBuilder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.dom.DomEvent;
import com.vaadin.flow.internal.nodefeature.ElementListenerMap;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.JsonNodeFactory;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SideNavBuilder}.
 */
class TestSideNavBuilder {

    @Test
    void create_returnsNonNull() {
        assertNotNull(SideNavBuilder.create());
    }

    @Test
    void build_default_returnsSideNav() {
        SideNav nav = SideNavBuilder.create().build();
        assertNotNull(nav);
    }

    @Test
    void configure_existingSideNav() {
        SideNav existing = new SideNav();
        SideNavBuilder builder = SideNavBuilder.configure(existing);
        assertNotNull(builder);
        assertSame(existing, builder.build());
    }

    @Test
    void withItem_addsSideNavItem() {
        SideNavItem item = new SideNavItem("Home");
        SideNav nav = SideNavBuilder.create()
                .withItem(item)
                .build();
        assertFalse(nav.getItems().isEmpty());
    }

    @Test
    void label_setsLabel() {
        SideNav nav = SideNavBuilder.create()
                .label("Navigation")
                .build();
        assertEquals("Navigation", nav.getLabel());
    }

    @Test
    void collapsible_true() {
        SideNav nav = SideNavBuilder.create()
                .label("Nav")
                .collapsible(true)
                .build();
        assertNotNull(nav);
    }

    @Test
    void expanded_false() {
        SideNav nav = SideNavBuilder.create()
                .label("Nav")
                .expanded(false)
                .build();
        assertNotNull(nav);
    }

    @Test
    void withNavItem_string_returnsItemBuilder() {
        SideNavBuilder builder = SideNavBuilder.create();
        assertNotNull(builder.withNavItem("Dashboard"));
    }

    @Test
    void withNavItem_stringAndPath_returnsItemBuilder() {
        SideNavBuilder builder = SideNavBuilder.create();
        assertNotNull(builder.withNavItem("Reports", "/reports"));
    }

    @Test
    void withSearch_enablesSearch() {
        SideNavBuilder builder = SideNavBuilder.create()
                .withItem(new SideNavItem("Home"))
                .withSearch();
        assertNotNull(builder);
    }

    @Test
    void withCollapse_enablesCollapse() {
        SideNavBuilder builder = SideNavBuilder.create()
                .withItem(new SideNavItem("Home"))
                .withCollapse();
        assertNotNull(builder);
    }

    @Test
    void buildWrapper_returnsDiv() {
        Div wrapper = SideNavBuilder.create()
                .withItem(new SideNavItem("Home"))
                .withSearch()
                .withCollapse()
                .buildWrapper();
        assertNotNull(wrapper);
        assertTrue(wrapper.getClassNames().contains("sidenav-host"));
    }

    @Test
    void getItems_returnsAddedItems() {
        SideNavItem item1 = new SideNavItem("A");
        SideNavItem item2 = new SideNavItem("B");
        SideNavBuilder builder = SideNavBuilder.create()
                .withItem(item1, item2);
        assertEquals(2, builder.getItems().size());
    }

    @Test
    void fluent_chain() {
        Div wrapper = SideNavBuilder.create()
                .label("Main Menu")
                .collapsible(true)
                .expanded(true)
                .withItem(new SideNavItem("Home"))
                .withItem(new SideNavItem("Settings"))
                .withSearch("Filter...")
                .withCollapse()
                .buildWrapper();
        assertNotNull(wrapper);
    }

    /**
     * Verifies that {@code withNavItem(...).add()} preserves the concrete {@link SideNavBuilder}
     * type so that {@code buildWrapper()} is reachable without a cast.
     * Before the fix, {@code add()} returned {@code SideNavConfigurator<?>} and the chain broke.
     */
    @Test
    void withNavItem_add_preservesSideNavBuilderType() {
        // Must compile and run without a cast — that is the regression guard.
        Div wrapper = SideNavBuilder.create()
                .withSearch("Filter components…")
                .withCollapse()
                .withNavItem("Products", "/products").add()
                .withNavItem("Customers", "/customers").add()
                .buildWrapper();
        assertNotNull(wrapper);
        assertEquals(2, wrapper.getChildren()
                .filter(c -> c instanceof com.vaadin.flow.component.sidenav.SideNav)
                .findFirst()
                .map(c -> ((com.vaadin.flow.component.sidenav.SideNav) c).getItems().size())
                .orElse(0));
    }

    /**
     * Verifies that multiple {@code withSubNavItem} calls on the same item builder add
     * siblings under the root item — not nested children of each other.
     * Before the fix, each call mutated {@code this.item} to the last child, so subsequent
     * calls went ever deeper and {@code add()} registered the wrong (leaf) item.
     */
    @Test
    void withSubNavItem_addsSiblings_notNested() {
        SideNav nav = SideNavBuilder.create()
                .withNavItem("Catalog", "/catalog")
                .withSubNavItem("Books", "/catalog/books")
                .withSubNavItem("Music", "/catalog/music")
                .withSubNavItem("Movies", "/catalog/movies")
                .add()
                .build();

        assertEquals(1, nav.getItems().size(), "One root item expected");
        SideNavItem root = nav.getItems().get(0);
        assertEquals("Catalog", root.getLabel());
        assertEquals(3, root.getItems().size(), "Three sibling children expected under Catalog");
    }

    // ── withLazyItems() ───────────────────────────────────────────────────────

    private static SideNavBuilder lazyCatalog() {
        return SideNavBuilder.create()
                .withLazyItems()
                .withNavItem("Catalog")
                .withItems(new SideNavItem("Books", "catalog/books"),
                           new SideNavItem("Music", "catalog/music"),
                           new SideNavItem("Movies", "catalog/movies"))
                .add();
    }

    /**
     * Simulates what {@code vaadin-side-nav-item} does when its toggle is clicked: the element
     * flips {@code expanded} and dispatches {@code expanded-changed}. The server listener is
     * client-filtered on {@code element.expanded}, and a filtered listener only runs when the
     * client reports the expression as true — so the result has to be supplied as event data,
     * exactly as the browser sends it.
     */
    private static void fireExpanded(SideNavItem group, boolean expanded) {
        group.getElement().setProperty("expanded", expanded);
        if (!expanded) {
            // The client-side filter suppresses collapse events before they ever leave the browser.
            return;
        }
        var data = JsonNodeFactory.instance.objectNode();
        data.put("element.expanded", true);
        group.getElement().getNode()
                .getFeature(ElementListenerMap.class)
                .fireEvent(new DomEvent(group.getElement(), "expanded-changed", data));
    }

    private static Set<String> expandedExpressions(SideNavItem item) {
        return item.getElement().getNode()
                .getFeature(ElementListenerMap.class)
                .getExpressions("expanded-changed");
    }

    /** The same group built without {@code withLazyItems()} — the baseline Vaadin installs itself. */
    private static SideNavItem eagerCatalogGroup() {
        return SideNavBuilder.create()
                .withNavItem("Catalog")
                .withItems(new SideNavItem("Books", "catalog/books"),
                           new SideNavItem("Music", "catalog/music"),
                           new SideNavItem("Movies", "catalog/movies"))
                .add()
                .build()
                .getItems().get(0);
    }

    @Test
    void withLazyItems_replacesChildrenWithSinglePlaceholder() {
        SideNav nav = lazyCatalog().build();

        SideNavItem group = nav.getItems().get(0);
        assertEquals(1, group.getItems().size(),
                "A deferred group must ship exactly one placeholder child");
        SideNavItem placeholder = group.getItems().get(0);
        assertTrue(placeholder.getElement().getClassList().contains("sidenav-lazy-placeholder"));
        assertNull(placeholder.getPath(), "Placeholder must not be navigable");
    }

    @Test
    void withLazyItems_expandListenerIsFilteredClientSide() {
        SideNavItem group = lazyCatalog().build().getItems().get(0);

        assertTrue(expandedExpressions(group).contains("element.expanded"),
                "Collapse events must be filtered out on the client, got: "
                        + expandedExpressions(group));
    }

    @Test
    void withLazyItems_expandingMaterialisesRealChildren() {
        SideNav nav = lazyCatalog().build();
        SideNavItem group = nav.getItems().get(0);

        fireExpanded(group, true);

        assertEquals(3, group.getItems().size(), "Real children expected after expand");
        assertEquals(List.of("Books", "Music", "Movies"),
                group.getItems().stream().map(SideNavItem::getLabel).toList());
        assertTrue(group.getItems().stream()
                        .noneMatch(i -> i.getElement().getClassList().contains("sidenav-lazy-placeholder")),
                "Placeholder must be removed once materialised");
    }

    /**
     * Once a group has nothing left to defer it must stop costing anything extra: its listener
     * footprint has to fall back to exactly what a plain, non-lazy group carries. (Vaadin's own
     * SideNavItem synchronizes `expanded` regardless — that baseline is not ours to remove, but we
     * must not add to it permanently.)
     */
    @Test
    void withLazyItems_listenerFootprintReturnsToBaselineOnceMaterialised() {
        SideNavItem group = lazyCatalog().build().getItems().get(0);
        Set<String> baseline = expandedExpressions(eagerCatalogGroup());

        assertNotEquals(baseline, expandedExpressions(group),
                "While deferred the group carries an extra filtered listener");

        fireExpanded(group, true);

        assertEquals(baseline, expandedExpressions(group),
                "A materialised group must not keep any listener a plain group would not have");
    }

    @Test
    void withLazyItems_isIdempotentOnRepeatedExpand() {
        SideNav nav = lazyCatalog().build();
        SideNavItem group = nav.getItems().get(0);

        fireExpanded(group, true);
        fireExpanded(group, false);
        fireExpanded(group, true);

        assertEquals(3, group.getItems().size(), "Children must not be added twice");
    }

    @Test
    void withLazyItems_searchMaterialisesWholeTree() {
        SideNavBuilder builder = lazyCatalog();
        SideNav nav = builder.build();
        SideNavItem group = nav.getItems().get(0);

        builder.filter("mus");

        assertEquals(3, group.getItems().size(), "Filtering must see the full tree");
    }

    @Test
    void withLazyItems_leavesChildlessItemsUntouched() {
        SideNav nav = SideNavBuilder.create()
                .withLazyItems()
                .withNavItem("Home", "home")
                .add()
                .build();

        SideNavItem item = nav.getItems().get(0);
        assertTrue(item.getItems().isEmpty(), "A plain link must not gain a placeholder");
        assertEquals("home", item.getPath());
    }

    @Test
    void withoutLazyItems_childrenStayEager() {
        SideNav nav = SideNavBuilder.create()
                .withNavItem("Catalog")
                .withItems(new SideNavItem("Books", "catalog/books"),
                           new SideNavItem("Music", "catalog/music"))
                .add()
                .build();

        assertEquals(2, nav.getItems().get(0).getItems().size(),
                "Default behaviour must remain eager");
    }
}
