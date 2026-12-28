package com.holonplatform.vaadin.flow.internal.components.builders;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ValidatableInput;
import com.holonplatform.vaadin.flow.components.ValueHolder.ValueChangeEvent;
import com.holonplatform.vaadin.flow.components.ValueHolder.ValueChangeListener;
import com.holonplatform.vaadin.flow.components.builders.ShortcutConfigurator;
import com.holonplatform.vaadin.flow.components.builders.SwitchInputConfigurator;
import com.holonplatform.vaadin.flow.components.events.ClickEvent;
import com.holonplatform.vaadin.flow.components.events.ClickEventListener;
import com.holonplatform.vaadin.flow.components.events.ReadonlyChangeListener;
import com.holonplatform.vaadin.flow.components.support.InputAdaptersContainer;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.internal.components.support.ComponentClickListenerAdapter;
import com.vaadin.flow.component.BlurNotifier;
import com.vaadin.flow.component.BlurNotifier.BlurEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.FocusNotifier;
import com.vaadin.flow.component.FocusNotifier.FocusEvent;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.checkbox.Switch;
import com.vaadin.flow.component.shared.HasTooltip;

/**
 * Base {@link SwitchInputConfigurator} implementation using a {@link Switch} as concrete component.
 *
 * @param <C> Concrete configurator type
 */
public abstract class AbstractSwitchInputBuilder<C extends SwitchInputConfigurator<C>>
		extends AbstractInputConfigurator<Boolean, ValueChangeEvent<Boolean>, Switch, C>
		implements SwitchInputConfigurator<C> {

	protected final DefaultHasLabelConfigurator<Switch> labelConfigurator;
	protected final DefaultHasTooltipConfigurator<Switch> tooltipConfigurator;
	protected final DefaultHasHelperTextConfigurator<Switch> helperTextConfigurator;

	public AbstractSwitchInputBuilder() {
		this(new Switch(), Collections.emptyList(), Collections.emptyList(), InputAdaptersContainer.create());
	}

	public AbstractSwitchInputBuilder(Switch component,
			List<ValueChangeListener<Boolean, ValueChangeEvent<Boolean>>> valueChangeListeners,
			List<ReadonlyChangeListener> readonlyChangeListeners, InputAdaptersContainer<Boolean> adapters) {
		super(component, adapters);
		initValueChangeListeners(valueChangeListeners);
		initReadonlyChangeListeners(readonlyChangeListeners);
		labelConfigurator = new DefaultHasLabelConfigurator<>(getComponent(), label -> {
			getComponent().setLabel(label);
		}, this);
		tooltipConfigurator = new DefaultHasTooltipConfigurator<>(getComponent(), getComponent()::setTooltipText, this);
		helperTextConfigurator = new DefaultHasHelperTextConfigurator<>(getComponent(), getComponent()::setHelperText,
				this);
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
		return Optional.of(getComponent());
	}

	protected Input<Boolean> buildAsInput() {
		return Input.builder(getComponent()).labelPropertyHandler((f, c) -> c.getLabel(), (f, c, v) -> c.setLabel(v))
				.withValueChangeListeners(getValueChangeListeners())
				.withReadonlyChangeListeners(getReadonlyChangeListeners()).withAdapters(getAdapters())
				.focusOperation(f -> f.focus()).hasEnabledSupplier(f -> f).build();
	}

	protected ValidatableInput<Boolean> buildAsValidatableInput() {
		return ValidatableInput.from(buildAsInput());
	}

	@Override
	public C readOnly(boolean readOnly) {
		getComponent().setReadOnly(readOnly);
		return getConfigurator();
	}

	@Override
	public C withValue(Boolean value) {
		getComponent().setValue(value);
		return getConfigurator();
	}

	@Override
	public C autofocus(boolean autofocus) {
		getComponent().setAutofocus(autofocus);
		return getConfigurator();
	}

	@Override
	public C tabIndex(int tabIndex) {
		getComponent().setTabIndex(tabIndex);
		return getConfigurator();
	}

	@SuppressWarnings("serial")
	@Override
	public C withFocusListener(ComponentEventListener<FocusEvent<Component>> listener) {
		getComponent().addFocusListener(new ComponentEventListener<FocusNotifier.FocusEvent<Switch>>() {

			@Override
			public void onComponentEvent(FocusEvent<Switch> event) {
				listener.onComponentEvent(new FocusEvent<Component>(event.getSource(), event.isFromClient()));
			}

		});
		return getConfigurator();
	}

	@SuppressWarnings("serial")
	@Override
	public C withBlurListener(ComponentEventListener<BlurEvent<Component>> listener) {
		getComponent().addBlurListener(new ComponentEventListener<BlurNotifier.BlurEvent<Switch>>() {

			@Override
			public void onComponentEvent(BlurEvent<Switch> event) {
				listener.onComponentEvent(new BlurEvent<Component>(event.getSource(), event.isFromClient()));
			}

		});
		return getConfigurator();
	}

	@Override
	public ShortcutConfigurator<C> withFocusShortcut(Key key) {
		return new DefaultShortcutConfigurator<>(getComponent().addFocusShortcut(key), getConfigurator());
	}

	@Override
	public C label(Localizable label) {
		labelConfigurator.label(label);
		return getConfigurator();
	}

	@Override
	public C tooltip(Localizable tooltip) {
		tooltipConfigurator.tooltip(tooltip);
		return getConfigurator();
	}

	@Override
	public C tooltipText(String text) {
		tooltipConfigurator.tooltipText(text);
		return getConfigurator();
	}

	@Override
	public C helperText(Localizable helperText) {
		helperTextConfigurator.helperText(helperText);
		return getConfigurator();
	}

	@Override
	public C helperText(String helperText) {
		helperTextConfigurator.helperText(helperText);
		return getConfigurator();
	}

	@Override
	public C helperComponent(Component component) {
		helperTextConfigurator.helperComponent(component);
		return getConfigurator();
	}

	@Override
	public C withClickListener(ClickEventListener<Switch, ClickEvent<Switch>> clickEventListener) {
		getComponent().addClickListener(new ComponentClickListenerAdapter<>(clickEventListener));
		return getConfigurator();
	}

	@Override
	public C withClickShortcutKey(Key key, KeyModifier... keyModifiers) {
		getComponent().addClickShortcut(key, keyModifiers);
		return getConfigurator();
	}

	@Override
	public ShortcutConfigurator<C> withClickShortcut(Key key) {
		return new DefaultShortcutConfigurator<>(getComponent().addClickShortcut(key), getConfigurator());
	}

	@Override
	public C required() {
		return required(true);
	}

	@Override
	public C ariaLabel(String ariaLabel) {
		getComponent().setAriaLabel(ariaLabel);
		return getConfigurator();
	}

	@Override
	public C ariaLabelledBy(String ariaLabelledBy) {
		getComponent().setAriaLabelledBy(ariaLabelledBy);
		return getConfigurator();
	}

	@Override
	public C ariaLabel(Localizable ariaLabel) {
		final String defaultAriaLabel = (ariaLabel != null && ariaLabel.getMessage() != null) ? ariaLabel.getMessage()
				: "";
		if (ariaLabel == null) {
			return ariaLabel(defaultAriaLabel);
		}
		if (isDeferredLocalizationEnabled()) {
			ariaLabel(defaultAriaLabel);
			return withAttachListener(event -> {
				if (event.isInitialAttach()) {
					LocalizationProvider.localize(ariaLabel).ifPresent(this::ariaLabel);
				}
			});
		}
		return ariaLabel(LocalizationProvider.localize(ariaLabel).orElse(defaultAriaLabel));
	}

}
