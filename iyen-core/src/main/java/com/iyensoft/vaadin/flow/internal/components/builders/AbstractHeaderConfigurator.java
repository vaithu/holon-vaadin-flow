package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;

import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.iyensoft.vaadin.flow.components.builders.HeaderConfigurator;
import com.holonplatform.vaadin.flow.components.css.CSSUtility;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.Layout;
import com.iyensoft.vaadin.flow.components.Breadcrumb;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.Header;
import com.iyensoft.vaadin.flow.enums.HeaderVariant;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.theme.lumo.LumoIcon;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public abstract class AbstractHeaderConfigurator<C extends HeaderConfigurator<C>>
        extends AbstractComponentConfigurator<Header,C>
        implements HeaderConfigurator<C> {


    /**
     * Constructor.
     *
     * @param component The component instance (not null)
     */
    public AbstractHeaderConfigurator(Header component) {
        super(component);
    }

    @Override
    public C prefix(Component... components) {
        getComponent().setPrefix(components);
        return getConfigurator();
    }

    @Override
    public C heading(Component component, HeadingLevel headingLevel) {
        if (headingLevel == null || headingLevel == HeadingLevel.NONE) {
            getComponent().setHeading(component);
        } else if (component != null) {
            getComponent().setHeading(component);
        }
        return getConfigurator();
    }

    @Override
    public C heading(String title, HeadingLevel headingLevel) {
        getComponent().setHeading(title, headingLevel != null ? headingLevel : HeadingLevel.H2);
        return getConfigurator();
    }

    @Override
    public C hidePrefixOnDesktop(boolean hidePrefixOnDesktop) {
        if (hidePrefixOnDesktop && getComponent().getPrefixComponents() != null) {
            Arrays.stream(getComponent().getPrefixComponents()).filter(Objects::nonNull)
                    .forEach(component -> component.addClassName(CSSUtility.Bootstrap.D_MD_NONE));
        }
        return getConfigurator();
    }

    @Override
    public C sticky(boolean sticky) {
        getComponent().setSticky(sticky);
        return getConfigurator();
    }

    @Override
    public C withThemeVariants(HeaderVariant... variants) {
        getComponent().addThemeVariants(variants);
        return getConfigurator();
    }

    @Override
    public C breadcrumb(BreadcrumbItem... items) {
        getComponent().setBreadcrumb(items);
        return getConfigurator();
    }

    @Override
    public C breadcrumb(Breadcrumb breadcrumb) {
        getComponent().setBreadcrumb(breadcrumb);
        return getConfigurator();
    }

    @Override
    public C details(Component... components) {
        getComponent().setDetails(components);
        return getConfigurator();
    }

    @Override
    public C actions(Component... components) {
        getComponent().setActions(components);
        return getConfigurator();
    }

    @Override
    public C suffix(Component... components) {
        getComponent().setHeadingSuffix(components);
        return getConfigurator();
    }

    @Override
    public C primaryAction(String text, VaadinIcon icon, Runnable onClick) {
        return addAction(Components.button().text(text).primary().build(), icon, onClick, "iyen-header__cta");
    }

    @Override
    public C secondaryAction(String text, VaadinIcon icon, Runnable onClick) {
        return addAction(Components.button().text(text).secondary().build(), icon, onClick, "iyen-header__secondary");
    }

    private C addAction(Button button, VaadinIcon icon, Runnable onClick, String className) {
        if (icon != null) button.setIcon(icon.create());
        if (onClick != null) button.addClickListener(e -> onClick.run());
        button.addClassName(className);
        getComponent().addActions(button);
        return getConfigurator();
    }

    @Override
    public C back(Runnable onBack) {
        String label = LocalizationProvider.localize("Back", "header.back");
        Button back = Components.button().icon(VaadinIcon.ANGLE_LEFT).icon().tertiary()
                .ariaLabel(label).withClickListener(e -> onBack.run()).build();
        back.setTooltipText(label);
        back.addClassName("iyen-header__back");
        getComponent().setPrefix(back);
        return getConfigurator();
    }

    @Override
    public C link(String text, Runnable onClick) {
        Button link = Components.button().text(text).tertiary().build();
        link.addThemeVariants(ButtonVariant.LUMO_SMALL);
        link.addClassName("iyen-header__link");
        if (onClick != null) link.addClickListener(e -> onClick.run());
        getComponent().addActions(link);
        return getConfigurator();
    }

    @Override
    public C iconAction(VaadinIcon icon, String label, Runnable onClick) {
        Button button = Components.button().icon(icon).icon().tertiary().ariaLabel(label).build();
        button.setTooltipText(label);
        button.addClassName("iyen-header__icon");
        if (onClick != null) button.addClickListener(e -> onClick.run());
        getComponent().addActions(button);
        return getConfigurator();
    }

    @Override
    public Layout getColumnLayout() {
        return getComponent().getColumnLayout();
    }

    @Override
    public Layout getRowLayout() {
        return getComponent().getRowLayout();
    }

    @Override
    public C edit(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        Button editBtn = Components.button()
                .icon(LumoIcon.EDIT.create())
                .title(LocalizationProvider.localize("Edit", "header.edit_title"))
                .text("Edit", "header.edit")
                .build();

        return addActions(configurator,editBtn);
    }

    private C addActions(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator,Button button) {
        configurator.accept(ButtonConfigurator.configure(button));
        getComponent().addActions(button);
        return getConfigurator();
    }

    @Override
    public C options(MenuBar menuBar) {
        getComponent().addActions(menuBar);
        return getConfigurator();
    }

    @Override
    public C options(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        Button moreBtn = Components.button()
                .icon(VaadinIcon.ELLIPSIS_V)
                .title("Options")
                .build();
        return addActions(configurator, moreBtn);
    }

    @Override
    public C newBtn(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        Button moreBtn = Components.button()
                .icon(LumoIcon.PLUS.create())
                .withThemeVariants(ButtonVariant.LUMO_PRIMARY)
                .title("New")
                .build();
        return addActions(configurator, moreBtn);

    }

    @Override
    public C refresh(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        Button moreBtn = Components.button()
                .icon(VaadinIcon.REFRESH)
                .title("Refresh")
                .build();
        return addActions(configurator, moreBtn);
    }

    @Override
    public C close(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        Button discardBtn = Components.button()
                .icon(LumoIcon.CROSS.create())
                .withThemeVariants(ButtonVariant.LUMO_TERTIARY)
                .title("Close")
                .build();
        return addActions(configurator, discardBtn);
    }

    @Override
    public Optional<Tabs> getTabs() {
        return getComponent().getTabs();
    }

    @Override
    public C tabs(Tab... tabs) {
        getComponent().setTabs(tabs);
        return getConfigurator();
    }

    @Override
    public C tabs(Tabs tabs) {
        getComponent().setTabs(tabs);
        return getConfigurator();
    }

    @Override
    public C withoutBorder() {
        // Inline CSS forbidden — use a CSS class instead (see layout.css)
        getComponent().addClassName("header--no-border");
        return getConfigurator();
    }

    @Override
    public C withoutColumnGap() {
       getComponent().withoutColumnGap();
       return getConfigurator();
    }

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
}
