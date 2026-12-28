package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasAccordionHeaderConfigurator;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.components.builders.LabelBuilder;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.orderedlayout.FlexLayout;

import java.util.function.Consumer;

public class DefaultAccordionHeaderBuilder
        extends AbstractLayoutConfigurator<Layout, DefaultAccordionHeaderBuilder>
        implements HasAccordionHeaderConfigurator<DefaultAccordionHeaderBuilder> {


    private final Button addNewButton;
    private final Button statusButton;
    private final FlexLayout rightSide;

    public DefaultAccordionHeaderBuilder() {
        super(LayoutBuilder.create().horizontal().build());

        addNewButton = ButtonBuilder.create()
                .iconConfigurator(LucideIcon.PLUS)
                .styleNames(CssClasses.CLASS_ICON_SIZE_SMALL)
                .add()
                .text(LocalizationProvider.localize("Add New ", "accordion.add_new"))
                .iconAfterText(false)
                .build();

        statusButton = ButtonBuilder.create()
                .iconAfterText(true)
                .icon(LucideIcon.CHEVRON_DOWN)
                .text(LocalizationProvider.localize("Status: All", "accordion.status_all"))
                .build();

        StyleSheetSupport.require(getComponent(), "utilities.css", "layout.css");
        getComponent().addClassNames(CssClasses.CLASS_COLOR_BG_CONTRAST, CssClasses.CLASS_UI_WIDTH_FULL);

        rightSide = new FlexLayout(statusButton, addNewButton);
        rightSide.addClassNames(CssClasses.CLASS_JUSTIFY_END, CssClasses.CLASS_FLEX_GROW_1, CssClasses.CLASS_GAP_M);
        rightSide.setFlexDirection(FlexLayout.FlexDirection.ROW);
        rightSide.addClassName(CssClasses.CLASS_UI_WIDTH_FULL);

        getComponent().add(rightSide);
        alignItems(AlignItems.CENTER);

    }

    @Override
    protected DefaultAccordionHeaderBuilder getConfigurator() {
        return this;
    }

    @Override
    public Layout build() {
        applyPostProcessors();
        return getComponent();
    }

    @Override
    public DefaultAccordionHeaderBuilder title(String title) {
        getComponent().addComponentAsFirst(
                LabelBuilder.h4().text(title).title(title).build()
        );
        return this;
    }

    @Override
    public DefaultAccordionHeaderBuilder menuBar(ContextMenu contextMenu) {
        contextMenu.setOpenOnClick(true);
        contextMenu.setTarget(statusButton);
        return this;
    }

    @Override
    public DefaultAccordionHeaderBuilder addNewButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        ObjectUtils.argumentNotNull(configurator, "Configurator must be not null");
        configurator.accept(ButtonConfigurator.configure(addNewButton));
        return this;
    }

    @Override
    public DefaultAccordionHeaderBuilder statusButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
        ObjectUtils.argumentNotNull(configurator, "Configurator must be not null");
        configurator.accept(ButtonConfigurator.configure(statusButton));
        return this;
    }
}
