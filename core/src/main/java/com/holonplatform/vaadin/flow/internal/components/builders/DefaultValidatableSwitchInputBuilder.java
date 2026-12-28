package com.holonplatform.vaadin.flow.internal.components.builders;

import java.util.List;

import com.holonplatform.core.Validator;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.ValidatableInput;
import com.holonplatform.vaadin.flow.components.ValidationStatusHandler;
import com.holonplatform.vaadin.flow.components.ValueHolder.ValueChangeEvent;
import com.holonplatform.vaadin.flow.components.ValueHolder.ValueChangeListener;
import com.holonplatform.vaadin.flow.components.builders.ValidatableSwitchInputBuilder;
import com.holonplatform.vaadin.flow.components.events.ReadonlyChangeListener;
import com.holonplatform.vaadin.flow.components.support.InputAdaptersContainer;
import com.vaadin.flow.component.checkbox.Switch;

/**
 * Default {@link ValidatableSwitchInputBuilder} implementation.
 */
public class DefaultValidatableSwitchInputBuilder extends AbstractSwitchInputBuilder<ValidatableSwitchInputBuilder>
		implements ValidatableSwitchInputBuilder {

	private final DefaultValidatableInputConfigurator<Boolean> validatableInputConfigurator;

	public DefaultValidatableSwitchInputBuilder(Switch component,
			List<ValueChangeListener<Boolean, ValueChangeEvent<Boolean>>> valueChangeListeners,
			List<ReadonlyChangeListener> readonlyChangeListeners, InputAdaptersContainer<Boolean> adapters) {
		super(component, valueChangeListeners, readonlyChangeListeners, adapters);
		this.validatableInputConfigurator = new DefaultValidatableInputConfigurator<>();
	}

	@Override
	protected ValidatableSwitchInputBuilder getConfigurator() {
		return this;
	}

	@Override
	public ValidatableInput<Boolean> build() {
		return validatableInputConfigurator.configure(buildAsValidatableInput());
	}

	@Override
	public ValidatableSwitchInputBuilder withValidator(Validator<Boolean> validator) {
		validatableInputConfigurator.withValidator(validator);
		return this;
	}

	@Override
	public ValidatableSwitchInputBuilder validationStatusHandler(
			ValidationStatusHandler<ValidatableInput<Boolean>> validationStatusHandler) {
		validatableInputConfigurator.validationStatusHandler(validationStatusHandler);
		return this;
	}

	@Override
	public ValidatableSwitchInputBuilder validateOnValueChange(boolean validateOnValueChange) {
		validatableInputConfigurator.validateOnValueChange(validateOnValueChange);
		return this;
	}

	@Override
	public ValidatableSwitchInputBuilder required(Validator<Boolean> validator) {
		validatableInputConfigurator.required(validator);
		return this;
	}

	@Override
	public ValidatableSwitchInputBuilder required(Localizable message) {
		validatableInputConfigurator.required(message);
		return this;
	}

	@Override
	public ValidatableSwitchInputBuilder required(boolean required) {
		validatableInputConfigurator.required(required);
		return this;
	}

}
