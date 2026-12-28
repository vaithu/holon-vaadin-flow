package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.builders.SwitchInputBuilder;
import com.holonplatform.vaadin.flow.components.builders.ValidatableSwitchInputBuilder;
import com.vaadin.flow.component.checkbox.Switch;

/**
 * Default {@link SwitchInputBuilder} implementation using a {@link Switch} as concrete component.
 */
public class DefaultSwitchInputBuilder extends AbstractSwitchInputBuilder<SwitchInputBuilder>
		implements SwitchInputBuilder {

	public DefaultSwitchInputBuilder() {
		super();
	}

	@Override
	protected SwitchInputBuilder getConfigurator() {
		return this;
	}

	@Override
	public SwitchInputBuilder required(boolean required) {
		getComponent().setRequiredIndicatorVisible(required);
		return getConfigurator();
	}

	@Override
	public Input<Boolean> build() {
		return buildAsInput();
	}

	@Override
	public ValidatableSwitchInputBuilder validatable() {
		return new DefaultValidatableSwitchInputBuilder(getComponent(), getValueChangeListeners(),
				getReadonlyChangeListeners(), getAdapters());
	}

}
