package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ValidatableInput;
import com.holonplatform.vaadin.flow.components.ValueHolder.ValueChangeEvent;
import com.holonplatform.vaadin.flow.internal.components.builders.DefaultSwitchInputBuilder;

/**
 * Builder to create {@link Boolean} type {@link Input} components rendered as a Vaadin Switch.
 */
public interface SwitchInputBuilder extends SwitchInputConfigurator<SwitchInputBuilder>,
		InputBuilder<Boolean, ValueChangeEvent<Boolean>, Input<Boolean>, ValidatableInput<Boolean>, SwitchInputBuilder, ValidatableSwitchInputBuilder> {

	/**
	 * Get a new {@link SwitchInputBuilder}.
	 * @return A new {@link SwitchInputBuilder}
	 */
	static SwitchInputBuilder create() {
		return new DefaultSwitchInputBuilder();
	}

}
