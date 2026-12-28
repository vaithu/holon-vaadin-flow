package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.Layout;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.test.AbstractSessionTest;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator.HierarchicalDataSource;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.HierarchicalMaster;
import com.vaadin.flow.data.provider.hierarchy.HierarchicalQuery;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.signals.local.ValueSignal;

class TestHierarchicalMaster extends AbstractSessionTest {

    record Node(String id, String parent, String label) {}

    private static final Node ROOT = new Node("root", null, "Root");
    private static final Node BRANCH = new Node("branch", "root", "Branch");
    private static final Node LEAF = new Node("leaf", "branch", "Leaf");
    private static final List<Node> NODES = List.of(ROOT, BRANCH, LEAF, new Node("other", "root", "Other"));
    private MasterDetailLayout<Node> layout;

    private static HierarchicalDataSource<Node> source() {
        return new HierarchicalDataSource<>() {
            public Stream<Node> fetch(Node parent, int offset, int limit) {
                return children(parent).skip(offset).limit(limit);
            }
            public int count(Node parent) { return (int) children(parent).count(); }
            public Object id(Node node) { return node.id(); }
            public Optional<Node> parent(Node node) {
                return NODES.stream().filter(n -> n.id().equals(node.parent())).findFirst();
            }
            private Stream<Node> children(Node parent) {
                return NODES.stream().filter(n -> Objects.equals(n.parent(), parent == null ? null : parent.id()));
            }
        };
    }

    @BeforeEach
    void setUp() {
        layout = Components.masterDetail(Node.class).build();
    }

    @AfterEach
    void tearDown() {
        ui.removeAll();
    }

    private void flush() {
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
    }

    @Test
    void providerHonoursParentOffsetLimitAndStableIdentity() {
        var adapter = new HierarchicalMaster<>(layout, source());
        adapter.label(Node::label);
        var tree = adapter.build();
        var query = new HierarchicalQuery<Node, SerializablePredicate<Node>>(1, 1, List.of(), null, null, ROOT);
        assertEquals(2, tree.getDataProvider().getChildCount(query));
        assertEquals(List.of(NODES.get(3)), tree.getDataProvider().fetch(query).toList());
        assertEquals("leaf", tree.getDataProvider().getId(new Node("leaf", "branch", "Renamed")));
        assertFalse(tree.getDataProvider().hasChildren(LEAF));
    }

    @Test
    void programmaticSelectionExpandsAndHighlightsAllAncestorsAndClears() {
        var adapter = new HierarchicalMaster<>(layout, source());
        adapter.label(Node::label);
        var tree = adapter.build();
        ui.add(layout, tree);
        layout.selectItem(LEAF);
        flush();
        assertEquals(LEAF, tree.asSingleSelect().getValue());
        assertTrue(tree.isExpanded(ROOT));
        assertTrue(tree.isExpanded(BRANCH));
        assertEquals("mdl-ancestor", tree.getPartNameGenerator().apply(ROOT));
        assertEquals("mdl-ancestor", tree.getPartNameGenerator().apply(BRANCH));
        assertNull(tree.getPartNameGenerator().apply(LEAF));
        layout.clearSelectionAndUrl();
        flush();
        assertNull(tree.asSingleSelect().getValue());
        assertNull(tree.getPartNameGenerator().apply(ROOT));
    }

    @Test
    void criteriaRefreshRetainsMatchingSelectionAndClearsIncompatibleSelection() {
        var criteria = new ValueSignal<>(true);
        var adapter = new HierarchicalMaster<>(layout, source());
        adapter.label(Node::label).refreshOn(criteria, node -> criteria.peek());
        var tree = adapter.build();
        var refreshed = new AtomicInteger();
        tree.getDataProvider().addDataProviderListener(event -> refreshed.incrementAndGet());
        ui.add(layout, tree);
        layout.selectItem(LEAF);
        flush();
        assertEquals(LEAF, layout.selectionSignal().peek());
        int initialRefreshes = refreshed.get();
        criteria.set(false);
        flush();
        assertTrue(refreshed.get() > initialRefreshes);
        assertNull(layout.selectionSignal().peek());
        assertNull(tree.asSingleSelect().getValue());
    }

    @Test
    void builderRejectsTwoMastersAndMissingLabel() {
        assertThrows(IllegalStateException.class, () -> Components.masterDetail(Node.class)
                .master(m -> m.tree(source(), t -> t.label(Node::label)).listing(l -> l.columns("id"))));
        assertThrows(IllegalStateException.class, () -> Components.masterDetail(Node.class)
                .master(m -> m.listing(l -> l.columns("id")).tree(source(), t -> t.label(Node::label))));
        assertThrows(NullPointerException.class, () -> Components.masterDetail(Node.class)
                .master(m -> m.tree(source(), t -> {})));
    }
}
