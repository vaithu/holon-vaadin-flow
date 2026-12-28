package com.iyensoft.vaadin.flow.internal.components.builders;

import java.io.Serializable;
import java.util.List;

import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.shared.Registration;

/**
 * Creates the children of a {@link SideNavItem} group only when they are needed, so a collapsed group costs one server
 * side component instead of one per child (and per icon) for every open UI.
 * <p>
 * The children are created when the group is expanded, when a navigation lands on one of them (so the active item is
 * highlighted and its group opened) and when a search needs to look inside the group.
 */
final class LazySideNavItems implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final String KEY = LazySideNavItems.class.getName();

    private final SideNavItem group;
    private final SerializableSupplier<List<SideNavItem>> supplier;
    private final SideNavItem placeholder = new SideNavItem("");
    private boolean loaded;
    private List<String> labels;

    private LazySideNavItems(SideNavItem group, SerializableSupplier<List<SideNavItem>> supplier) {
        this.group = group;
        this.supplier = supplier;
    }

    static void install(SideNavItem group, SerializableSupplier<List<SideNavItem>> supplier) {
        LazySideNavItems lazy = new LazySideNavItems(group, supplier);
        ComponentUtil.setData(group, KEY, lazy);
        // a group without children renders no expand toggle; the hidden placeholder keeps it until the real items load
        lazy.placeholder.getElement().setAttribute("hidden", true);
        group.addItem(lazy.placeholder);
        group.getElement().addPropertyChangeListener("expanded", "expanded-changed", e -> {
            if (group.isExpanded()) {
                lazy.load();
            }
        });
        group.addAttachListener(attach -> {
            UI ui = attach.getUI();
            lazy.openIfActive(ui);
            Registration registration = ui.addAfterNavigationListener(nav -> lazy.openIfActive(ui));
            group.addDetachListener(detach -> registration.remove());
        });
    }

    /** Creates the children of the given item, if it is a lazy group not yet loaded. */
    static void ensureLoaded(SideNavItem item) {
        Object lazy = ComponentUtil.getData(item, KEY);
        if (lazy instanceof LazySideNavItems) {
            ((LazySideNavItems) lazy).load();
        }
    }

    /**
     * Creates the children of a lazy group only if one of them (at any depth) has a label containing the given
     * lowercase text. The labels are kept as plain strings, so a search does not build components for groups without a
     * match.
     */
    static void ensureLoadedIfMatches(SideNavItem item, String filter) {
        Object lazy = ComponentUtil.getData(item, KEY);
        if (lazy instanceof LazySideNavItems) {
            LazySideNavItems l = (LazySideNavItems) lazy;
            if (!l.loaded && l.labels().stream().anyMatch(label -> label.contains(filter))) {
                l.load();
            }
        }
    }

    /**
     * Undoes what a search did to a group: a group the search expanded is collapsed again and, if it is lazy and does
     * not hold the active page, its children are released.
     */
    static void restoreAfterFilter(SideNavItem item) {
        String key = AbstractSideNavConfigurator.class.getName() + ".filterExpanded";
        if (ComponentUtil.getData(item, key) == null) {
            return;
        }
        ComponentUtil.setData(item, key, null);
        Object data = ComponentUtil.getData(item, KEY);
        if (data instanceof LazySideNavItems) {
            LazySideNavItems lazy = (LazySideNavItems) data;
            String path = item.getUI().map(ui -> ui.getInternals().getActiveViewLocation().getPath()).orElse("");
            if (lazy.loaded && item.getItems().stream().anyMatch(child -> matches(child, path))) {
                return;
            }
            item.setExpanded(false);
            if (lazy.loaded) {
                item.removeAll();
                item.addItem(lazy.placeholder);
                lazy.loaded = false;
            }
        } else {
            item.setExpanded(false);
        }
    }

    private List<String> labels() {
        if (labels == null) {
            labels = new java.util.ArrayList<>();
            supplier.get().forEach(child -> collectLabels(child, labels));
        }
        return labels;
    }

    private static void collectLabels(SideNavItem item, List<String> target) {
        if (item.getLabel() != null) {
            target.add(item.getLabel().toLowerCase());
        }
        item.getItems().forEach(child -> collectLabels(child, target));
    }

    private void load() {
        if (!loaded) {
            loaded = true;
            group.remove(placeholder);
            supplier.get().forEach(group::addItem);
        }
    }

    private void openIfActive(UI ui) {
        if (loaded) {
            return;
        }
        List<SideNavItem> children = supplier.get();
        String path = ui.getInternals().getActiveViewLocation().getPath();
        if (children.stream().anyMatch(child -> matches(child, path))) {
            loaded = true;
            group.remove(placeholder);
            children.forEach(group::addItem);
            group.setExpanded(true);
        }
    }

    private static boolean matches(SideNavItem item, String path) {
        String itemPath = item.getPath();
        if (itemPath != null && !itemPath.isEmpty()
                && (itemPath.equals(path) || (item.isMatchNested() && path.startsWith(itemPath + "/")))) {
            return true;
        }
        return item.getItems().stream().anyMatch(child -> matches(child, path));
    }
}
