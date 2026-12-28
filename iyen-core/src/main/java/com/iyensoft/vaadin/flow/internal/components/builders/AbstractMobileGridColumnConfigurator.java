package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;

import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;

import com.holonplatform.core.internal.utils.ObjectUtils;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.components.Layout;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.shared.HasTooltip;
import org.apache.commons.lang3.math.NumberUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.function.Consumer;

public abstract class AbstractMobileGridColumnConfigurator<
        C extends MobileGridColumnConfigurator<C>>
        extends AbstractComponentConfigurator<Layout, C>
        implements MobileGridColumnConfigurator<C> {

    private final FlexLayout primary = new FlexLayout();
    private final FlexLayout secondary = new FlexLayout();
    private final FlexLayout tertiary = new FlexLayout();

    protected AbstractMobileGridColumnConfigurator(Layout layout) {
        super(layout);
        StyleSheetSupport.require(layout, "mobile-grid.css", "utilities.css");

        // Root container
        getComponent().addClassName(CssClasses.CLASS_MOBILE_GRID_COLUMN);
        getComponent().setFlexDirection(FlexDirection.COLUMN);

        // Sections
        primary.addClassName(CssClasses.CLASS_MOBILE_GRID_PRIMARY);
        secondary.addClassName(CssClasses.CLASS_MOBILE_GRID_SECONDARY);
        tertiary.addClassName(CssClasses.CLASS_MOBILE_GRID_TERTIARY);

        // Initially hidden
        primary.setVisible(false);
        secondary.setVisible(false);
        tertiary.setVisible(false);

        // Attach eagerly
        getComponent().add(primary, secondary, tertiary);
    }

    /* -------------------------------------------------
     * Helpers
     * ------------------------------------------------- */

    private void show(FlexLayout layout) {
        if (!layout.isVisible()) {
            layout.setVisible(true);
        }
    }

    private Span createText(String text) {
        Span span = Components.span().text(text).build();
        span.getElement().setAttribute("title", text);
        return span;
    }

    /* -------------------------------------------------
     * Component capabilities
     * ------------------------------------------------- */

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }

    /* -------------------------------------------------
     * Layout direction
     * ------------------------------------------------- */

    @Override
    public C flexDirection(FlexDirection direction) {
        getComponent().setFlexDirection(direction);

        if (direction == FlexDirection.ROW) {
            primary.addClassName(CssClasses.CLASS_MOBILE_GRID_COLUMN_LAYOUT);
            secondary.addClassName(CssClasses.CLASS_MOBILE_GRID_COLUMN_LAYOUT);
            tertiary.addClassName(CssClasses.CLASS_MOBILE_GRID_COLUMN_LAYOUT);

            secondary.addClassName(CssClasses.CLASS_MOBILE_GRID_GROW);
        }

        return getConfigurator();
    }

    /* -------------------------------------------------
     * Media
     * ------------------------------------------------- */

    @Override
    public C withImageAsPrimary(String imagePath, String altText) {
        Image image = new Image(imagePath, altText);
        image.addClassName(CssClasses.CLASS_MOBILE_GRID_IMAGE);
        getComponent().addComponentAsFirst(image);
        return getConfigurator();
    }

    /* -------------------------------------------------
     * Actions
     * ------------------------------------------------- */

    @Override
    public C withContextMenuAsPrimary(
            ContextMenu contextMenu,
            Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {

        ObjectUtils.argumentNotNull(configurator, "Configurator must not be null");

        Button actionButton = Components.button()
                .tertiaryInline()
                .iconConfigurator(LucideIcon.ELLIPSIS_VERTICAL)
                .add()
                .tooltipText(LocalizationProvider.localize("Action", "mobile_grid.action_tooltip"))
                .ariaLabel(LocalizationProvider.localize("Action", "mobile_grid.action_tooltip"))
                .build();

        contextMenu.setOpenOnClick(true);
        contextMenu.setTarget(actionButton);
        configurator.accept(ButtonConfigurator.configure(actionButton));

        primary.add(actionButton);
        show(primary);
        return getConfigurator();
    }

    @Override
    public C withMenuBarAsPrimary(MenuBar menuBar) {
        ObjectUtils.argumentNotNull(menuBar, "MenuBar must not be null");
        primary.add(menuBar);
        show(primary);
        return getConfigurator();
    }

    /* -------------------------------------------------
     * Badges
     * ------------------------------------------------- */

    @Override
    public C withBadgeAsPrimary(String text) {
        Badge badge = new Badge(text);
        badge.addThemeVariants(BadgeVariant.SMALL);
        return withBadgeAsPrimary(badge);
    }

    @Override
    public C withBadgeAsPrimary(Badge badge) {
        badge.addClassName(CssClasses.CLASS_MOBILE_GRID_BADGE);
        primary.add(badge);
        show(primary);
        return getConfigurator();
    }

    /* -------------------------------------------------
     * Text sections (Span-based)
     * ------------------------------------------------- */

    @Override
    public C withPrimaryText(String text) {
        Span label = createText(text);
        label.addClassName(CssClasses.CLASS_MOBILE_GRID_PRIMARY_TEXT);

        primary.add(label);
        if (primary.getComponentCount() == 1) {
            label.addClassName(CssClasses.CLASS_MOBILE_GRID_PRIMARY_TEXT_GROW);
        }
        show(primary);
        return getConfigurator();
    }

    @Override
    public C withSecondaryText(String text) {
        Span label = createText(text);
        label.addClassName(CssClasses.CLASS_MOBILE_GRID_SECONDARY_TEXT);

        secondary.add(label);
        show(secondary);
        return getConfigurator();
    }

    @Override
    public C withTertiaryText(String text) {
        Span label = createText(text);
        label.setId("tertiary-text");
        label.addClassName(CssClasses.CLASS_MOBILE_GRID_TERTIARY_VALUE);

        if (NumberUtils.isCreatable(text)) {
            label.setText(UIUtils.getCurrencySymbol() + text);
            label.addClassName(CssClasses.CLASS_MOBILE_GRID_CURRENCY);

            double value = NumberUtils.createNumber(text).doubleValue();
            label.addClassName(value > 0
                    ? CssClasses.CLASS_MOBILE_GRID_POSITIVE
                    : CssClasses.CLASS_MOBILE_GRID_NEGATIVE);
        }

        tertiary.add(label);
        show(tertiary);
        return getConfigurator();
    }

    @Override
    public C withTertiaryText(String text, String textClassName) {
        Span label = createText(text);
        label.setId("tertiary-text");
        label.addClassName(CssClasses.CLASS_MOBILE_GRID_TERTIARY_VALUE);

        if (NumberUtils.isCreatable(text)) {
            label.setText(UIUtils.getCurrencySymbol() + text);
            label.addClassName(CssClasses.CLASS_MOBILE_GRID_CURRENCY);
        }

        if (textClassName != null && !textClassName.isBlank()) {
            label.addClassName(textClassName);
        }

        tertiary.add(label);
        show(tertiary);
        return getConfigurator();
    }

    @Override
    public C withTertiaryCurrencyValueAndDate(String currencyValue, LocalDate date) {
        withTertiaryText(currencyValue);

        Span dateLabel = createText(date.format(DateTimeFormatter.ISO_LOCAL_DATE));
        dateLabel.addClassName(CssClasses.CLASS_MOBILE_GRID_TERTIARY_DATE);

        tertiary.add(dateLabel);
        show(tertiary);
        return getConfigurator();
    }

    /* -------------------------------------------------
     * Generic component helpers
     * ------------------------------------------------- */

    private void add(FlexLayout layout, Component... components) {
        layout.add(components);
        show(layout);
    }

    @Override
    public C withPrimaryComponents(Component... components) {
        add(primary, components);
        return getConfigurator();
    }

    @Override
    public C withSecondaryComponents(Component... components) {
        add(secondary, components);
        return getConfigurator();
    }

    @Override
    public C withTertiaryComponents(Component... components) {
        add(tertiary, components);
        return getConfigurator();
    }

    @Override
    public C withAvatarAsPrimary(String name) {
        add(primary, new Avatar(name));
        return getConfigurator();
    }

    /* -------------------------------------------------
     * Convenience
     * ------------------------------------------------- */

    @Override
    public C withPrimaryTextAndBadge(String text, Badge badge) {
        return withPrimaryText(text).withBadgeAsPrimary(badge);
    }
}
