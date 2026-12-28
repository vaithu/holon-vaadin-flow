package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.components.utils.CoreUIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.vaadin.flow.router.RouteConfiguration;

/**
 * The menu of an application, as data: labels, targets and icons, with no component tree.
 * <p>
 * An {@link AppSideNav} renders it in the browser. The model is the same for every user, so declare it <b>once</b>
 * (a {@code static final} field, or a bean) and give the same instance to every UI: the JSON the browser receives is
 * built the first time it is needed and then shared, so the server holds one copy for all users. If the menu differs
 * per role or language, keep one model per variant, not one per user.
 * A server-side menu-bar projection is available through {@link #toMenuBar()} when needed.
 * <pre>{@code
 * static final NavModel MENU = NavModel.builder()
 *         .item("Home", IndexView.class, LucideIcon.HOME)
 *         .group("CRM", "icons/nav/users.svg", g -> g
 *                 .item("Customers", CustomersListView.class, LucideIcon.BRIEFCASE)
 *                 .item("Quotations", QuotationsListView.class, LucideIcon.FILE_TEXT))
 *         .build();
 * }</pre>
 * An icon is a {@link LucideIcon}, a custom icon-set name, or the path of an
 * image ({@code "icons/nav/users.svg"}).
 *
 * @since 12.0.1
 */
public final class SideNavModel implements Serializable {

    private static final long serialVersionUID = 1L;

    private record Node(Localizable label, Localizable ariaLabel, Class<? extends Component> view, String path,
            String icon, List<Node> children) implements Serializable {
    }

    private final List<Node> nodes;

    // One JSON per language: labels are resolved when it is built, then shared by every UI using that language.
    private final Map<Locale, String> json = new ConcurrentHashMap<>();

    private SideNavModel(List<Node> nodes) {
        this.nodes = nodes;
    }

    /**
     * @return a builder for a menu
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * The JSON the browser renders, in the current locale. Built on first use, because resolving a route needs the
     * application's routes, and then kept: every UI of that locale shares the one string.
     * @return the model as JSON
     */
    String json() {
        Locale locale = LocalizationProvider.getCurrentLocale().orElse(null);
        return json.computeIfAbsent(locale != null ? locale : Locale.ROOT, k -> {
            StringBuilder out = new StringBuilder(4096);
            write(nodes, locale, out);
            return out.toString();
        });
    }

    /**
     * Builds a Vaadin {@link MenuBar} from this model, preserving its hierarchy and route targets.
     * Use this when the same navigation needs a server-rendered desktop menu-bar presentation.
     *
     * @return a menu bar for this navigation model
     */
    public MenuBar toMenuBar() {
        Locale locale = LocalizationProvider.getCurrentLocale().orElse(null);
        MenuBar menuBar = CoreUIUtils.localizeMenuBar(new MenuBar());
        menuBar.addThemeVariants(MenuBarVariant.TERTIARY);
        nodes.forEach(node -> addMenuItem(menuBar, node, locale));
        return menuBar;
    }

    private static void addMenuItem(MenuBar menuBar, Node node, Locale locale) {
        boolean hasChildren = !node.children().isEmpty();
        MenuItem menuItem = menuBar.addItem(menuItemLabel(text(node.label(), locale), hasChildren));
        if (hasChildren) {
            addSubMenuItems(menuItem.getSubMenu(), node.children(), locale);
        } else {
            addNavigationListener(menuItem, node, locale);
        }
    }

    private static void addSubMenuItems(SubMenu subMenu, List<Node> nodes, Locale locale) {
        for (Node node : nodes) {
            boolean hasChildren = !node.children().isEmpty();
            MenuItem menuItem = subMenu.addItem(menuItemLabel(text(node.label(), locale), hasChildren));
            if (hasChildren) {
                addSubMenuItems(menuItem.getSubMenu(), node.children(), locale);
            } else {
                addNavigationListener(menuItem, node, locale);
            }
        }
    }

    private static void addNavigationListener(MenuItem menuItem, Node node, Locale locale) {
        String path = node.view() != null ? route(node.view()) : node.path();
        if (path != null && !path.isBlank()) {
            menuItem.addClickListener(event -> event.getSource().getUI().ifPresent(ui -> ui.navigate(path)));
        }
    }

    private static Span menuItemLabel(String label, boolean hasChildren) {
        Span wrap = new Span();
        wrap.addClassName(CssClasses.CLASS_APP_BAR_NAV_ITEM_LABEL);
        wrap.setText(label);
        // MenuBar already draws its own submenu indicator
        return wrap;
    }

    private static String text(Localizable value, Locale locale) {
        if (locale != null) {
            var localized = LocalizationProvider.getLocalization(locale, value);
            if (localized.isPresent()) {
                return localized.get();
            }
        }
        return value.getMessage() != null ? value.getMessage() : value.getMessageCode();
    }

    private static void write(List<Node> nodes, Locale locale, StringBuilder out) {
        out.append('[');
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            if (i > 0) {
                out.append(',');
            }
            out.append("""
                    {"label":
                    """.strip());
            quote(text(node.label(), locale), out);
            if (node.ariaLabel() != null) {
                out.append("""
                        ,"aria":
                        """.strip());
                quote(text(node.ariaLabel(), locale), out);
            }
            String path = node.view() != null ? route(node.view()) : node.path();
            if (path != null) {
                out.append("""
                        ,"path":
                        """.strip());
                quote(path, out);
            }
            if (node.icon() != null) {
                out.append(node.icon().matches("[\\w-]+:[\\w-]+")
                        ? """
                                ,"icon":
                                """.strip()
                        : """
                                ,"src":
                                """.strip());
                quote(node.icon(), out);
            }
            if (!node.children().isEmpty()) {
                out.append("""
                        ,"children":
                        """.strip());
                write(node.children(), locale, out);
            }
            out.append('}');
        }
        out.append(']');
    }

    private static String route(Class<? extends Component> view) {
        try {
            return RouteConfiguration.forApplicationScope().getUrl(view);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Navigation target is not a route: " + view.getName(), e);
        }
    }

    private static void quote(String text, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
            case '"' -> out.append("\\\"");
            case '\\' -> out.append("\\\\");
            case '\n' -> out.append("\\n");
            case '\r' -> out.append("\\r");
            case '\t' -> out.append("\\t");
            case '<' -> out.append("\\u003c");   // never closes a script block if the JSON is ever inlined in HTML
            default -> {
                if (c < 0x20) {
                    out.append(String.format("\\u%04x", (int) c));
                } else {
                    out.append(c);
                }
            }
            }
        }
        out.append('"');
    }

    /** Declares the entries of a menu, or of one group of it. */
    public static class Builder {

        private final List<Node> nodes = new ArrayList<>();

        private Builder() {
        }

        /**
         * Adds an entry that navigates to a view.
         * @param label the text (not null)
         * @param view  the routed view (not null)
         * @param icon  the icon, or null for none
         * @return this
         */
        public Builder item(String label, Class<? extends Component> view, LucideIcon icon) {
            return item(Localizable.of(Objects.requireNonNull(label, "label")), view, icon);
        }

        /**
         * Adds an entry that navigates to a view, with a translatable label.
         * @param label the text, translated per language (not null)
         * @param view  the routed view (not null)
         * @param icon  the icon, or null for none
         * @return this
         */
        public Builder item(Localizable label, Class<? extends Component> view, LucideIcon icon) {
            return item(label, view, icon == null ? null : iconName(icon));
        }

        /**
         * Adds an entry that navigates to a view.
         * @param label the text (not null)
         * @param view  the routed view (not null)
         * @param icon  an icon-set name or an image path, or null for none
         * @return this
         */
        public Builder item(String label, Class<? extends Component> view, String icon) {
            return item(Localizable.of(Objects.requireNonNull(label, "label")), view, icon);
        }

        /**
         * Adds an entry that navigates to a view, with a translatable label.
         * @param label the text, translated per language (not null)
         * @param view  the routed view (not null)
         * @param icon  an icon-set name or an image path, or null for none
         * @return this
         */
        public Builder item(Localizable label, Class<? extends Component> view, String icon) {
            nodes.add(new Node(Objects.requireNonNull(label, "label"), null, Objects.requireNonNull(view, "view"),
                    null, icon, List.of()));
            return this;
        }

        /**
         * Adds an entry that navigates to a path.
         * @param label the text (not null)
         * @param path  the path or URL (not null)
         * @param icon  an icon-set name or an image path, or null for none
         * @return this
         */
        public Builder item(String label, String path, String icon) {
            return item(Localizable.of(Objects.requireNonNull(label, "label")), path, icon);
        }

        /**
         * Adds an entry that navigates to a path, with a translatable label.
         * @param label the text, translated per language (not null)
         * @param path  the path or URL (not null)
         * @param icon  an icon-set name or an image path, or null for none
         * @return this
         */
        public Builder item(Localizable label, String path, String icon) {
            nodes.add(new Node(Objects.requireNonNull(label, "label"), null, null,
                    Objects.requireNonNull(path, "path"), icon, List.of()));
            return this;
        }

        /**
         * Adds a group: an entry with no target of its own that expands to show its children.
         * @param label    the text (not null)
         * @param icon     an icon-set name or an image path, or null for none
         * @param children declares the children (not null)
         * @return this
         */
        public Builder group(String label, String icon, Consumer<Builder> children) {
            return group(Localizable.of(Objects.requireNonNull(label, "label")), icon, children);
        }

        /**
         * Adds a group with a translatable label.
         * @param label    the text, translated per language (not null)
         * @param icon     an icon-set name or an image path, or null for none
         * @param children declares the children (not null)
         * @return this
         */
        public Builder group(Localizable label, String icon, Consumer<Builder> children) {
            Builder inner = new Builder();
            Objects.requireNonNull(children, "children").accept(inner);
            nodes.add(new Node(Objects.requireNonNull(label, "label"), null, null, null, icon,
                    List.copyOf(inner.nodes)));
            return this;
        }

        /**
         * Sets the accessible name of the entry added last, for when it should differ from its visible label.
         * Without it the label is the accessible name.
         * @param ariaLabel the accessible name, translated per language (not null)
         * @return this
         */
        public Builder ariaLabel(Localizable ariaLabel) {
            if (nodes.isEmpty()) {
                throw new IllegalStateException("ariaLabel() applies to the entry added before it");
            }
            Node last = nodes.remove(nodes.size() - 1);
            nodes.add(new Node(last.label(), Objects.requireNonNull(ariaLabel, "ariaLabel"), last.view(),
                    last.path(), last.icon(), last.children()));
            return this;
        }

        /**
         * Sets the accessible name of the entry added last.
         * @param ariaLabel the accessible name (not null)
         * @return this
         * @see #ariaLabel(Localizable)
         */
        public Builder ariaLabel(String ariaLabel) {
            return ariaLabel(Localizable.of(Objects.requireNonNull(ariaLabel, "ariaLabel")));
        }

        /**
         * @return the menu
         */
        public SideNavModel build() {
            return new SideNavModel(List.copyOf(nodes));
        }

        /** The SVG asset path a {@link LucideIcon} has in the browser. */
        private static String iconName(LucideIcon icon) {
            return icon.path();
        }
    }

}
