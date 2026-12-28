package com.iyensoft.vaadin.flow.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.signals.local.ValueSignal;

class TestReactiveDetailBindings {

    record Fact(String id, String label, String value) {}
    private UI ui;

    @BeforeEach
    void setUp() {
        ui = new UI();
        UI.setCurrent(ui);
    }

    @AfterEach
    void tearDown() {
        ui.removeAll();
        UI.setCurrent(null);
    }

    private void flush() {
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
    }

    @Test
    void keyedFactsPreserveRetainedRowsAndValueNodesWhileReordering() {
        var items = new ValueSignal<>(List.of(new Fact("a", "Alpha", "1"), new Fact("b", "Beta", "2")));
        var list = Components.keyValueList().bindItems(items, Fact::id, Fact::label, Fact::value);
        ui.add(list);
        flush();
        var first = (KeyValueItem) list.getChildren().findFirst().orElseThrow().getChildren().findFirst().orElseThrow();
        var valueNode = first.getValueContainer().getChildren().findFirst().orElseThrow();
        items.set(List.of(new Fact("b", "Beta", "3"), new Fact("a", "Renamed", "4")));
        flush();
        var rows = list.getChildren().findFirst().orElseThrow().getChildren().toList();
        assertSame(first, rows.get(1));
        assertSame(valueNode, first.getValueContainer().getChildren().findFirst().orElseThrow());
        assertEquals("Renamed", first.getKeyComponent().getText());
        assertEquals("4", valueNode.getElement().getText());
        items.set(List.of());
        flush();
        assertEquals(0, list.getChildren().findFirst().orElseThrow().getChildren().count());
    }

    @Test
    void highlightBindingUpdatesAndResumesAfterDetach() {
        var amount = new ValueSignal<>("10");
        var tile = Components.highlight("Amount", "").bindValue(amount).build();
        ui.add(tile);
        flush();
        assertTrue(tile.getElement().getTextRecursively().contains("10"));
        amount.set("20");
        flush();
        assertTrue(tile.getElement().getTextRecursively().contains("20"));
        ui.remove(tile);
        amount.set("30");
        ui.add(tile);
        flush();
        assertTrue(tile.getElement().getTextRecursively().contains("30"));
    }
}
