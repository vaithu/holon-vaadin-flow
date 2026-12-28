package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ValueHolder.ValueChangeEvent;
import com.holonplatform.vaadin.flow.components.events.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.checkbox.Switch;

/**
 * {@link Boolean} type {@link Input} configurator using a Vaadin {@link Switch} as concrete component.
 *
 * @param <C> Concrete configurator type
 */
public interface SwitchInputConfigurator<C extends SwitchInputConfigurator<C>>
		extends InputValueConfigurator<Boolean, ValueChangeEvent<Boolean>, C>, HasSizeConfigurator<C>,
		HasStyleConfigurator<C>, HasEnabledConfigurator<C>, HasAutofocusConfigurator<C>,
		FocusableConfigurator<Component, C>, HasLabelConfigurator<C>, HasAriaLabelConfigurator<C>,
		HasTooltipConfigurator<C>, HasHelperTextConfigurator<C>, DeferrableLocalizationConfigurator<C>,
		ClickNotifierConfigurator<Switch, ClickEvent<Switch>, C> {

}
