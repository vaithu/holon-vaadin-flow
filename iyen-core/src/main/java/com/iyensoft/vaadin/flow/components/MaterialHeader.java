package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.HasTheme;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.holonplatform.vaadin.flow.components.support.ViewMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
/**
 * Material 3 content header with explicit leading, headline, subtitle, and
 * trailing action slots.
 */
@StyleSheet("context://material-header.css")
public class MaterialHeader extends Div implements HasTheme {

    /**
     * Material header sizes.
     */
    public enum Variant {
        SMALL("small"),
        MEDIUM("medium"),
        LARGE("large");

        private final String className;

        Variant(String className) {
            this.className = className;
        }

        String getClassName() {
            return className;
        }
    }

    private final Div leadingSlot = new Div();
    private final Div mediaSlot = new Div();
    private final Div contentSlot = new Div();
    private final Div trailingSlot = new Div();
    private final Div headlineSlot = new Div();
    private final Div bodySlot = new Div();
    private final Div breadcrumbSlot = new Div();
    private final Div detailsSlot = new Div();
    private final Div tagsSlot = new Div();
    private final List<Component> trailingComponents = new ArrayList<>();
    private final List<OverflowEntry> collapsedEntries = new ArrayList<>();
    private final List<OverflowEntry> declaredEntries = new ArrayList<>();
    private Variant variant = Variant.SMALL;
    private Button overflowButton;
    private ContextMenu overflowMenu;
    private ViewMode viewMode = ViewMode.DESKTOP;

    /**
     * One entry of the overflow menu. The menu itself is built only when it opens.
     *
     * @param label   the text of the entry
     * @param icon    creates the icon, or null; called each time the menu opens
     * @param action  runs when the entry is chosen
     * @param enabled whether the entry can be chosen when the menu opens
     */
    public record OverflowEntry(String label, Supplier<Component> icon, Runnable action, BooleanSupplier enabled) {
    }

    public MaterialHeader() {

        leadingSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_LEADING);
        mediaSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_MEDIA);
        contentSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_CONTENT);
        trailingSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_TRAILING);
        headlineSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_HEADLINE_SLOT);
        bodySlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_BODY);
        breadcrumbSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_BREADCRUMB);
        detailsSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_DETAILS);
        tagsSlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_TAGS);

        addClassNames(CssClasses.CLASS_MATERIAL_HEADER, CssClasses.CLASS_MATERIAL_HEADER_SMALL);
        getElement().setAttribute("role", "region");
        contentSlot.add(headlineSlot, bodySlot);
        updateBodySpacing();
    }

    /** Details and tags join the body only while they hold something, so empty slots never reach the DOM. */
    private void syncBodySlots() {
        mountOrUnmountIn(bodySlot, tagsSlot, tagsSlot.getComponentCount() > 0, bodySlot.getComponentCount());
        mountOrUnmountIn(bodySlot, detailsSlot, detailsSlot.getComponentCount() > 0,
                tagsSlot.getParent().isPresent() ? bodySlot.indexOf(tagsSlot) : bodySlot.getComponentCount());
        updateBodySpacing();
    }

    /**
     * The empty details and tags slots used to sit in the body grid and each added a row gap. Absent slots now
     * leave that spacing as bottom padding so the header keeps its height.
     */
    private void updateBodySpacing() {
        int subtitle = bodySlot.getChildren()
                .anyMatch(c -> c.getClassNames().contains(CssClasses.CLASS_MATERIAL_HEADER_SUBTITLE)) ? 1 : 0;
        int mounted = (detailsSlot.getParent().isPresent() ? 1 : 0) + (tagsSlot.getParent().isPresent() ? 1 : 0);
        int extra = (subtitle + 1) - Math.max(subtitle + mounted - 1, 0);
        bodySlot.getClassNames().remove(CssClasses.CLASS_MATERIAL_HEADER_BODY_GAP_1);
        bodySlot.getClassNames().remove(CssClasses.CLASS_MATERIAL_HEADER_BODY_GAP_2);
        if (extra > 0) {
            bodySlot.addClassName(CssClasses.CLASS_MATERIAL_HEADER_BODY_GAP + Math.min(extra, 2));
        }
    }

    private static void mountOrUnmountIn(Div parent, Div slot, boolean mounted, int index) {
        if (mounted) {
            if (slot.getParent().isEmpty()) {
                parent.addComponentAtIndex(index, slot);
            }
        } else if (slot.getParent().isPresent()) {
            parent.remove(slot);
        }
    }

    public void setVariant(Variant variant) {
        this.variant = Objects.requireNonNull(variant, "variant must not be null");
        getClassNames().remove(CssClasses.CLASS_MATERIAL_HEADER_SMALL);
        getClassNames().remove(CssClasses.CLASS_MATERIAL_HEADER_MEDIUM);
        getClassNames().remove(CssClasses.CLASS_MATERIAL_HEADER_LARGE);
        addClassName(CssClasses.CLASS_MATERIAL_HEADER_2 + variant.getClassName());
    }

    public Variant getVariant() {
        return variant;
    }

    /**
     * Sets the view mode of this header. The component does not inspect browser dimensions; applications can
     * update this value from their existing responsive layout infrastructure.
     */
    public void setViewMode(ViewMode viewMode) {
        this.viewMode = Objects.requireNonNull(viewMode, "viewMode must not be null");
        renderTrailing();
    }

    public void setSticky(boolean sticky) {
        getElement().getClassList().set(CssClasses.CLASS_MATERIAL_HEADER_STICKY, sticky);
    }

    public ViewMode getViewMode() {
        return viewMode;
    }

    public void setHeadline(Component headline) {
        headlineSlot.removeAll();
        if (headline != null) {
            headline.addClassName(CssClasses.CLASS_MATERIAL_HEADER_HEADLINE);
            headlineSlot.add(headline);
            ensureContentMounted();
        } else {
            ensureTopLevelSlotsMounted();
        }
    }

    public void setHeadline(String headline) {
        headlineSlot.removeAll();
        if (headline != null) {
            H3 h3 = Components.h3()
                    .text(headline)
                    .build();
            headlineSlot.add(h3);
            ensureContentMounted();
        } else {
            ensureTopLevelSlotsMounted();
        }
    }

    public void setHeadline(String headline, Component badge) {
        headlineSlot.removeAll();
        if (headline != null) {
            H3 h3 = Components.h3()
                    .text(headline)
                    .build();
            headlineSlot.add(h3, badge);
            ensureContentMounted();
        } else {
            ensureTopLevelSlotsMounted();
        }
    }

    public void setHeadlineBadge(Component badge) {
        headlineSlot.add(badge);
        ensureContentMounted();
    }

    public void setSubtitle(Component subtitle) {
        bodySlot.getChildren()
                .filter(component -> component.getClassNames().contains(CssClasses.CLASS_MATERIAL_HEADER_SUBTITLE))
                .findFirst()
                .ifPresent(bodySlot::remove);
        if (subtitle != null) {
            subtitle.addClassName(CssClasses.CLASS_MATERIAL_HEADER_SUBTITLE);
            bodySlot.addComponentAtIndex(0, subtitle);
            updateBodySpacing();
            ensureContentMounted();
        } else {
            updateBodySpacing();
            ensureTopLevelSlotsMounted();
        }
    }

    public void setBreadcrumbs(Component breadcrumb) {
        breadcrumbSlot.removeAll();
        if (breadcrumb != null) {
            breadcrumb.addClassName(CssClasses.CLASS_MATERIAL_HEADER_BREADCRUMB_CONTENT);
            breadcrumbSlot.add(breadcrumb);
            ensureBreadcrumbMounted();
        } else {
            ensureTopLevelSlotsMounted();
        }
    }

    public void setBreadcrumbs(Breadcrumbs breadcrumb) {
        setBreadcrumbs((Component) breadcrumb);
    }

    public void setBreadcrumbs(BreadcrumbsItem... breadcrumbsItem) {
        Breadcrumbs breadcrumbs = com.holonplatform.vaadin.flow.components.utils.CoreUIUtils.localizeBreadcrumbs(new Breadcrumbs(Breadcrumbs.Mode.MANUAL));
        breadcrumbs.add(breadcrumbsItem);
        setBreadcrumbs(breadcrumbs);
    }

    public void setBreadcrumbs(ListItem... items) {
        if (items == null || items.length == 0) {
            setBreadcrumbs((Component) null);
            return;
        }
        Nav nav = new Nav();
        nav.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Breadcrumb", "breadcrumb.aria_label"));
        OrderedList list = new OrderedList();
        list.addClassName(CssClasses.CLASS_MATERIAL_HEADER_BREADCRUMB_LIST);
        for (ListItem item : items) {
            if (item != null) {
                list.add(item);
            }
        }
        nav.add(list);
        setBreadcrumbs(nav);
    }

    /**
     * Replaces the optional visual media shown before the header content.
     */
    public void setMedia(Component media) {
        mediaSlot.removeAll();
        if (media != null) {
            mediaSlot.add(media);
            if (mediaSlot.getParent().isEmpty()) {
                leadingSlot.addComponentAtIndex(0, mediaSlot);
            }
            ensureLeadingMounted();
        } else {
            mediaSlot.getParent().ifPresent(parent -> {
                if (parent == leadingSlot) {
                    leadingSlot.remove(mediaSlot);
                }
            });
            ensureTopLevelSlotsMounted();
        }
    }

    public void setDetails(Component... components) {
        detailsSlot.removeAll();
        if (components != null) {
            detailsSlot.add(components);
        }
        syncBodySlots();
        ensureContentMounted();
        if (components == null) {
            ensureTopLevelSlotsMounted();
        }
    }

    public void setTags(Component... components) {
        tagsSlot.removeAll();
        if (components != null) {
            tagsSlot.add(components);
        }
        syncBodySlots();
        ensureContentMounted();
        if (components == null) {
            ensureTopLevelSlotsMounted();
        }
    }

    public void addToLeading(Component... components) {
        leadingSlot.add(components);
        ensureLeadingMounted();
    }

    /**
     * Adds components to the trailing area. On a mobile {@link ViewMode} labelled
     * {@link Button}s collapse into the ⋮ menu (selecting an item fires the button's click); other
     * components and every component on desktop stay inline.
     */
    public void addToTrailing(Component... components) {
        trailingComponents.addAll(Arrays.asList(components));
        renderTrailing();
    }

    private void renderTrailing() {
        collapsedEntries.clear();
        trailingComponents.stream().filter(c -> c.getParent().filter(p -> p == trailingSlot).isPresent())
                .forEach(trailingSlot::remove);

        long buttons = trailingComponents.stream().filter(MaterialHeader::isCollapsible).count();
        boolean collapse = viewMode.isMobile() && buttons >= 1;
        if (collapse) {
            ensureOverflowMenu();
        }
        int index = 0;
        for (Component component : trailingComponents) {
            if (collapse && isCollapsible(component)) {
                Button button = (Button) component;
                collapsedEntries.add(new OverflowEntry(menuLabel(button), () -> menuIcon(button).orElse(null),
                        () -> fireClick(button), button::isEnabled));
            } else {
                trailingSlot.addComponentAtIndex(index++, component);
            }
        }
        if (overflowButton != null) {
            overflowButton.setVisible(hasOverflowEntries());
        }
        ensureTrailingMounted();
    }

    private boolean hasOverflowEntries() {
        return !collapsedEntries.isEmpty() || !declaredEntries.isEmpty();
    }

    private void fillOverflowMenu(ContextMenu menu) {
        List<OverflowEntry> entries = new ArrayList<>(collapsedEntries);
        entries.addAll(declaredEntries);
        for (OverflowEntry entry : entries) {
            MenuItem item = menu.addItem(entry.label(), event -> entry.action().run());
            Component icon = entry.icon() == null ? null : entry.icon().get();
            if (icon != null) {
                icon.addClassName(CssClasses.CLASS_MATERIAL_HEADER_OVERFLOW_ICON);
                item.addComponentAsFirst(icon);
            }
            item.setEnabled(entry.enabled().getAsBoolean());
        }
    }

    private static boolean isCollapsible(Component component) {
        return component instanceof Button button && menuLabel(button) != null;
    }

    /** A copy of the button's icon, since a component can only have one parent. */
    private static java.util.Optional<Component> menuIcon(Button button) {
        if (button.getIcon() instanceof SvgIcon source && source.getSrc() != null) {
            SvgIcon copy = new SvgIcon(source.getSrc());
            if (source.getSymbol() != null) {
                copy.setSymbol(source.getSymbol());
            }
            return java.util.Optional.of(copy);
        }
        if (button.getIcon() instanceof Icon source) {
            Icon copy = new Icon();
            String name = source.getElement().getAttribute("icon");
            if (name != null) {
                copy.getElement().setAttribute("icon", name);
                return java.util.Optional.of(copy);
            }
        }
        return java.util.Optional.empty();
    }

    private static String menuLabel(Button button) {
        String label = button.getText();
        if (label == null || label.isBlank()) {
            label = button.getAriaLabel().orElse(null);
        }
        return label == null || label.isBlank() ? null : label;
    }

    private static void fireClick(Button button) {
        ComponentUtil.fireEvent(button, new ClickEvent<>(button, true, 0, 0, 0, 0, 1, 0, false, false, false, false));
    }

    /**
     * Adds a command that is always available from the More actions menu.
     */
    public void addOverflowAction(String label, Runnable action) {
        addOverflowAction(null, label, action);
    }

    /**
     * Adds a command, with an icon, that is always available from the More actions menu.
     */
    public void addOverflowAction(LucideIcon icon, String label, Runnable action) {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(action, "action must not be null");
        ensureOverflowMenu();
        declaredEntries.add(new OverflowEntry(label, icon == null ? null : icon::create, action, () -> true));
        overflowButton.setVisible(true);
        ensureTrailingMounted();
    }

    /**
     * @return the entries the overflow menu shows when it opens, collapsed buttons first
     */
    public List<OverflowEntry> getOverflowEntries() {
        List<OverflowEntry> entries = new ArrayList<>(collapsedEntries);
        entries.addAll(declaredEntries);
        return List.copyOf(entries);
    }

    private void ensureOverflowMenu() {
        if (overflowMenu != null) {
            return;
        }
        overflowButton = new Button(LucideIcon.ELLIPSIS_VERTICAL.create());
        overflowButton.addThemeVariants(ButtonVariant.TERTIARY);
        overflowButton.addClassName(CssClasses.CLASS_MATERIAL_HEADER_OVERFLOW);
        overflowButton.setAriaLabel(LocalizationProvider.localize("More actions", "material_header.more_actions_aria"));
        trailingSlot.add(overflowButton);
        overflowMenu = Components.lazyContextMenu(overflowButton, this::fillOverflowMenu).openOnClick();
    }

    private void ensureBreadcrumbMounted() {
        mountOrUnmount(breadcrumbSlot, breadcrumbSlot.getComponentCount() > 0,
                       () -> addComponentAtIndex(0, breadcrumbSlot));
    }

    private void ensureLeadingMounted() {
        mountOrUnmount(leadingSlot, leadingSlot.getComponentCount() > 0, () -> {
            int index = breadcrumbSlot.getParent().isPresent() ? 1 : 0;
            addComponentAtIndex(index, leadingSlot);
        });
    }

    private void ensureContentMounted() {
        boolean hasContent = headlineSlot.getComponentCount() > 0 || bodySlot.getComponentCount() > 0;
        mountOrUnmount(contentSlot, hasContent, () -> {
            int index = 0;
            if (breadcrumbSlot.getParent().isPresent()) index++;
            if (leadingSlot.getParent().isPresent()) index++;
            addComponentAtIndex(index, contentSlot);
        });
    }

    private void ensureTrailingMounted() {
        mountOrUnmount(trailingSlot, trailingSlot.getComponentCount() > 0,
                       () -> addComponentAtIndex(getComponentCount(), trailingSlot));
    }

    /**
     * Mounts {@code slot} into this header only while it actually has content, detaching it
     * again once it becomes empty — so an empty slot never lingers in the DOM.
     */
    private void mountOrUnmount(Div slot, boolean shouldBeMounted, Runnable mountAction) {
        if (shouldBeMounted) {
            if (slot.getParent().isEmpty()) {
                mountAction.run();
            }
        } else if (slot.getParent().isPresent()) {
            remove(slot);
        }
    }

    private void ensureTopLevelSlotsMounted() {
        ensureBreadcrumbMounted();
        ensureLeadingMounted();
        ensureContentMounted();
        ensureTrailingMounted();
    }

    public Div getLeadingSlot() {
        return leadingSlot;
    }

    public Div getMediaSlot() {
        return mediaSlot;
    }

    public Div getBreadcrumbSlot() {
        return breadcrumbSlot;
    }

    public Div getContentSlot() {
        return contentSlot;
    }

    public Div getDetailsSlot() {
        mountOrUnmountIn(bodySlot, detailsSlot, true,
                tagsSlot.getParent().isPresent() ? bodySlot.indexOf(tagsSlot) : bodySlot.getComponentCount());
        updateBodySpacing();
        return detailsSlot;
    }

    public Div getTagsSlot() {
        mountOrUnmountIn(bodySlot, tagsSlot, true, bodySlot.getComponentCount());
        updateBodySpacing();
        return tagsSlot;
    }

    public Div getTrailingSlot() {
        return trailingSlot;
    }

    /**
     * Returns the overflow ("⋯") {@link Button}, visible when overflow actions have been added
     * (e.g. for per-user visibility/authorization control).
     *
     * @return the overflow button, or {@code null} if no overflow actions have been configured
     */
    public Button getOverflowButton() {
        return overflowButton;
    }

    /**
     * Returns the {@link ContextMenu} attached to the overflow button.
     *
     * @return the overflow menu, or {@code null} if no overflow actions have been configured
     */
    public ContextMenu getOverflowMenu() {
        return overflowMenu;
    }
}
