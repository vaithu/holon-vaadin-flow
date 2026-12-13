package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ValidatableInput;

/**
 * Validatable {@link Boolean} type {@link Input} builder rendered as a Vaadin Switch.
 */
public interface ValidatableSwitchInputBuilder extends SwitchInputConfigurator<ValidatableSwitchInputBuilder>,
		BaseValidatableInputBuilder<Boolean, ValidatableInput<Boolean>, ValidatableSwitchInputBuilder> {

}
