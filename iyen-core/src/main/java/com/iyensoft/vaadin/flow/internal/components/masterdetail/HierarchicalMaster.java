package com.iyensoft.vaadin.flow.internal.components.masterdetail;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator.HierarchicalDataSource;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator.TreeOptions;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.treegrid.TreeGrid;
import com.vaadin.flow.data.provider.hierarchy.AbstractBackEndHierarchicalDataProvider;
import com.vaadin.flow.data.provider.hierarchy.HierarchicalQuery;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.signals.Signal;

/** Build-time adapter for a TreeGrid used as the existing master-detail layout's master. */
public final class HierarchicalMaster<T> implements TreeOptions<T> {

    private final TreeGrid<T> tree = new TreeGrid<>();
    private final MasterDetailLayout<T> layout;
    private final HierarchicalDataSource<T> source;
    private final List<Signal<?>> dependencies = new ArrayList<>();
    private final List<SerializablePredicate<T>> retainSelection = new ArrayList<>();
    private final List<T> expanded = new ArrayList<>();
    private SerializableFunction<T, String> label;
    private SerializableFunction<T, Component> trailing;
    private String trailingWidth;

    public HierarchicalMaster(MasterDetailLayout<T> layout, HierarchicalDataSource<T> source) {
        this.layout = Objects.requireNonNull(layout);
        this.source = Objects.requireNonNull(source);
    }

    @Override
    public TreeOptions<T> label(SerializableFunction<T, String> label) {
        this.label = Objects.requireNonNull(label);
        return this;
    }

    @Override
    public TreeOptions<T> trailing(SerializableFunction<T, Component> content, String width) {
        trailing = Objects.requireNonNull(content);
        trailingWidth = Objects.requireNonNull(width);
        return this;
    }

    @Override
    public TreeOptions<T> ariaLabel(String label) {
        tree.setAriaLabel(Objects.requireNonNull(label));
        return this;
    }

    @Override
    public TreeOptions<T> styleName(String... names) {
        tree.addClassNames(names);
        return this;
    }

    @Override
    public TreeOptions<T> expanded(Collection<T> items) {
        expanded.addAll(List.copyOf(items));
        return this;
    }

    @Override
    public TreeOptions<T> refreshOn(Signal<?> dependency) {
        dependencies.add(Objects.requireNonNull(dependency));
        return this;
    }

    @Override
    public TreeOptions<T> refreshOn(Signal<?> dependency, SerializablePredicate<T> retain) {
        retainSelection.add(Objects.requireNonNull(retain));
        return refreshOn(dependency);
    }

    public TreeGrid<T> build() {
        Objects.requireNonNull(label, "A hierarchical master requires a label");
        tree.addClassName(CssClasses.CLASS_MDL_MASTER_TREE);
        com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport.require(tree, "utilities.css");
        tree.addClassName(CssClasses.CLASS_UI_WIDTH_FULL);
        tree.addHierarchyColumn(label::apply).setFlexGrow(1).setWidth("var(--app-master-tree-column-width)");
        if (trailing != null) {
            tree.addComponentColumn(trailing::apply).setWidth(trailingWidth).setFlexGrow(0)
                    .setTextAlign(ColumnTextAlign.END);
        }
        tree.setDataProvider(new AbstractBackEndHierarchicalDataProvider<T, Void>() {
            @Override
            public int getChildCount(HierarchicalQuery<T, Void> query) {
                return source.count(query.getParent());
            }

            @Override
            public boolean hasChildren(T item) {
                return source.count(item) > 0;
            }

            @Override
            protected java.util.stream.Stream<T> fetchChildrenFromBackEnd(HierarchicalQuery<T, Void> query) {
                return source.fetch(query.getParent(), query.getOffset(), query.getLimit());
            }

            @Override
            public Object getId(T item) {
                return source.id(item);
            }
        });
        tree.asSingleSelect().addValueChangeListener(event -> {
            if (event.isFromClient()) {
                if (event.getValue() == null) {
                    layout.clearSelectionAndUrl();
                } else {
                    layout.selectItem(event.getValue());
                }
            }
        });
        Signal.effect(tree, () -> synchronizeSelection(layout.selectionSignal().get()));
        if (!dependencies.isEmpty()) {
            Signal.effect(tree, () -> {
                dependencies.forEach(Signal::get);
                tree.getDataProvider().refreshAll();
                T selected = layout.selectionSignal().peek();
                if (selected != null && retainSelection.stream().anyMatch(test -> !test.test(selected))) {
                    layout.clearSelectionAndUrl();
                }
            });
        }
        tree.expand(expanded);
        return tree;
    }

    private void synchronizeSelection(T selected) {
        if (selected == null) {
            tree.setPartNameGenerator(item -> null);
            tree.deselectAll();
            return;
        }
        List<T> ancestors = new ArrayList<>();
        Set<Object> path = new HashSet<>();
        path.add(source.id(selected));
        T item = selected;
        while (true) {
            var parent = source.parent(item);
            if (parent.isEmpty()) {
                break;
            }
            item = parent.orElseThrow();
            if (!path.add(source.id(item))) {
                throw new IllegalStateException("Cycle in hierarchical master at id " + source.id(item));
            }
            ancestors.add(item);
        }
        Set<Object> ancestorIds = new HashSet<>();
        ancestors.forEach(ancestor -> ancestorIds.add(source.id(ancestor)));
        tree.setPartNameGenerator(row -> ancestorIds.contains(source.id(row)) ? "mdl-ancestor" : null);
        for (int i = ancestors.size() - 1; i >= 0; i--) {
            tree.expand(ancestors.get(i));
        }
        tree.select(selected);
    }
}
