/*
 * Copyright 2016-2018 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.builders.ShortcutConfigurator;
import com.holonplatform.vaadin.flow.components.events.ClickEvent;
import com.holonplatform.vaadin.flow.components.events.ClickEventListener;
import com.holonplatform.vaadin.flow.components.support.ButtonPreset;
import com.holonplatform.vaadin.flow.components.support.ButtonSize;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.internal.components.support.ComponentClickListenerAdapter;
import com.vaadin.flow.component.BlurNotifier.BlurEvent;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.FocusNotifier.FocusEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.icon.Icon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import tools.jackson.databind.JsonNode;

import java.util.Optional;

/**
 * Base {@link ButtonConfigurator} implementation.
 *
 * @param <C> Concrete configurator type
 *
 * @since 5.2.0
 */
public abstract class AbstractButtonConfigurator<C extends ButtonConfigurator<C>>
		extends AbstractLocalizableComponentConfigurator<Button, C> implements ButtonConfigurator<C> {

	protected final DefaultHasTextConfigurator textConfigurator;
	protected final DefaultHasTitleConfigurator<Button> titleConfigurator;
	protected final DefaultHasTooltipConfigurator<Button> tooltipConfigurator;

	public AbstractButtonConfigurator(Button component) {
		super(component);
		StyleSheetSupport.require(component, "buttons.css", "chip.css");
		this.textConfigurator = new DefaultHasTextConfigurator(component, this);
		this.titleConfigurator = new DefaultHasTitleConfigurator<>(component, title -> {
			component.getElement().setAttribute("title", (title != null) ? title : "");
		}, this);
		this.tooltipConfigurator = new DefaultHasTooltipConfigurator<>(component, component::setTooltipText, this);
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
	public C icon(Component icon) {
		getComponent().setIcon(icon);
		return getConfigurator();
	}

	@Override
	public C icon() {
		getComponent().addThemeName("icon");
		return getConfigurator();
	}

	@Override
	public C iconRounded() {
		icon();
		getComponent().addClassNames(CssClasses.CLASS_BTN_ICON, CssClasses.CLASS_BTN_ICON_ROUNDED);
		return getConfigurator();
	}

	@Override
	public C image(Image image) {
		getComponent().setIcon(image);
		return getConfigurator();
	}

	@Override
	public C marginInlineEndAuto() {
		getComponent().addClassName(CssClasses.CLASS_BTN_PUSH_END);
		return getConfigurator();
	}

	@Override
	public C marginInlineStartAuto() {
		getComponent().addClassName(CssClasses.CLASS_BTN_PUSH_START);
		return getConfigurator();
	}

	private C border(String border) {
		// btn--outlined-border  → buttons.css: vaadin-button::part(base) { border: 1px solid; }
		// btn--tertiary         → buttons.css: background: transparent; box-shadow: none
		// <border>              → utilities.css: the specific border-color class
		getComponent().addClassNames(CssClasses.CLASS_BTN_OUTLINED_BORDER, CssClasses.CLASS_BTN_TERTIARY, border);
		return getConfigurator();
	}

	@Override
	public C borderContrast() {
		return border(CssClasses.CLASS_BORDER_COLOR_CONTRAST);
	}

	@Override
	public C borderPrimary() {
		return border(CssClasses.CLASS_BORDER_COLOR_PRIMARY_50);
	}

	@Override
	public C borderError() {
		return border(CssClasses.CLASS_BORDER_COLOR_ERROR_50);
	}

	@Override
	public C borderWarning() {
		return border(CssClasses.CLASS_BORDER_COLOR_WARNING);
	}

	@Override
	public C borderSuccess() {
		return border(CssClasses.CLASS_BORDER_COLOR_SUCCESS_50);
	}

	@Override
	public C borderRadius() {
		getComponent().addClassName(CssClasses.CLASS_BTN_ROUNDED);
		return getConfigurator();
	}

	@Override
	public Button getSource() {
		return getComponent();
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public IconConfigurator<C> iconConfigurator(Icon icon) {
		return iconConfigurator((Component) icon);
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public IconConfigurator<C> iconConfigurator(Component icon) {
		return new DefaultIconConfigurator(this, icon);
	}

	@Override
	public C withThemeVariants(ButtonVariant... variants) {
		getComponent().setThemeVariants(variants);
		return getConfigurator();
	}

	@Override
	public C text(Localizable text) {
		textConfigurator.text(text);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see
	 * com.holonplatform.vaadin.flow.components.builders.HasTitleConfigurator#title(
	 * com.holonplatform.core.i18n. Localizable)
	 */
	@Override
	public C title(Localizable title) {
		titleConfigurator.title(title);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 * @see com.holonplatform.vaadin.flow.components.builders.HasTooltipConfigurator#title(com.holonplatform.core.i18n.
	 * Localizable)
	 */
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

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator#
	 * disableOnClick()
	 */
	@Override
	public C disableOnClick() {
		getComponent().setDisableOnClick(true);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see
	 * com.holonplatform.vaadin.flow.components.builders.ClickNotifierConfigurator#
	 * withClickListener(com.holonplatform.
	 * vaadin.flow.components.events.ClickEventListener)
	 */
	@Override
	public C withClickListener(ClickEventListener<Button, ClickEvent<Button>> clickEventListener) {
		getComponent().addClickListener(new ComponentClickListenerAdapter<>(clickEventListener));
		return getConfigurator();
	}

	@Override
	public C withClickListener(ClickEventListener<Button, ClickEvent<Button>> clickEventListener, boolean avoidDoubleClick) {
		getComponent().getElement()
				.addEventListener(
						"click",
						e -> {
							JsonNode detail = e.getEventData().get("event.detail");
							if (!avoidDoubleClick || detail.asInt() <= 1) {
								getComponent().addClickListener(new ComponentClickListenerAdapter<>(clickEventListener));
							}
						}
				)
				.addEventData("event.detail");
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see
	 * com.holonplatform.vaadin.flow.components.builders.ClickNotifierConfigurator#
	 * withClickShortcut(com.vaadin.flow. component.Key,
	 * com.vaadin.flow.component.KeyModifier[])
	 */
	@Override
	public C withClickShortcutKey(Key key, KeyModifier... keyModifiers) {
		getComponent().addClickShortcut(key, keyModifiers);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see
	 * com.holonplatform.vaadin.flow.components.builders.ClickNotifierConfigurator#
	 * withClickShortcut(com.vaadin.flow. component.Key)
	 */
	@Override
	public ShortcutConfigurator<C> withClickShortcut(Key key) {
		return new DefaultShortcutConfigurator<>(getComponent().addClickShortcut(key), getConfigurator());
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.FocusableConfigurator#
	 * tabIndex(int)
	 */
	@Override
	public C tabIndex(int tabIndex) {
		getComponent().setTabIndex(tabIndex);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.FocusableConfigurator#
	 * withFocusListener(com.vaadin.flow. component.ComponentEventListener)
	 */
	@Override
	public C withFocusListener(ComponentEventListener<FocusEvent<Button>> listener) {
		getComponent().addFocusListener(listener);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.FocusableConfigurator#
	 * withBlurListener(com.vaadin.flow. component.ComponentEventListener)
	 */
	@Override
	public C withBlurListener(ComponentEventListener<BlurEvent<Button>> listener) {
		getComponent().addBlurListener(listener);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.FocusableConfigurator#
	 * withFocusShortcut(com.vaadin.flow. component.Key)
	 */
	@Override
	public ShortcutConfigurator<C> withFocusShortcut(Key key) {
		return new DefaultShortcutConfigurator<>(getComponent().addFocusShortcut(key), getConfigurator());
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator#
	 * iconAfterText(boolean)
	 */
	@Override
	public C iconAfterText(boolean iconAfterText) {
		getComponent().setIconAfterText(iconAfterText);
		return getConfigurator();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator#
	 * autofocus(boolean)
	 */
	@Override
	public C autofocus(boolean autofocus) {
		getComponent().setAutofocus(autofocus);
		return getConfigurator();
	}

	@Override
	public C primary() {
		getComponent().addThemeVariants(ButtonVariant.PRIMARY);
		return getConfigurator();
	}

	@Override
	public C secondary() {
		//this is the default button so no variant is required
		return getConfigurator();
	}

	@Override
	public C tertiary() {
		getComponent().addThemeVariants(ButtonVariant.TERTIARY);
		return getConfigurator();
	}

	@Override
	public C error() {
		getComponent().addThemeVariants(ButtonVariant.ERROR);
		return getConfigurator();
	}

	@Override
	public C large() {
		// btn--large in buttons.css: sets font-size, padding AND min-height on the whole button
		getComponent().addClassName(CssClasses.CLASS_BTN_LARGE);
		return getConfigurator();
	}

	@Override
	public C small() {
		// btn--small in buttons.css: sets font-size, padding AND min-height on the whole button
		// NOTE: ButtonVariant.SMALL only shrinks text — do NOT use it here
		getComponent().addClassName(CssClasses.CLASS_BTN_SMALL);
		return getConfigurator();
	}

	@Override
	public C normal() {
		// default size — remove size modifier classes if previously applied
		getComponent().removeClassNames(CssClasses.CLASS_BTN_SMALL, CssClasses.CLASS_BTN_LARGE);
		return getConfigurator();
	}

	@Override
	public C size(ButtonSize size) {
		// clear any existing size modifier first, then apply the requested one
		getComponent().removeClassNames(CssClasses.CLASS_BTN_SMALL, CssClasses.CLASS_BTN_LARGE);
		if (size.getCssClass() != null) {
			getComponent().addClassName(size.getCssClass());
		}
		return getConfigurator();
	}

	@Override
	public C tertiaryInline() {
		getComponent().addThemeName("tertiary-inline");
		return getConfigurator();
	}

	@Override
	public C link() {
		// btn--link in buttons.css: text-only, primary colour, no border or background
		getComponent().addClassName(CssClasses.CLASS_BTN_LINK);
		return getConfigurator();
	}

	@Override
	public C success() {
		getComponent().addThemeVariants(ButtonVariant.SUCCESS);
		return getConfigurator();
	}

	@Override
	public C contrast() {
		getComponent().addThemeName("contrast");
		return getConfigurator();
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

	@Override
	public C preset(ButtonPreset preset) {

		return switch (preset) {
			case SAVE -> save();
			case EDIT -> edit();
			case DELETE -> delete();
			case REFRESH -> refresh();
			case DUPLICATE -> duplicate();
			case EXPORT -> export();
			case IMPORT -> importt();
            case RESET -> reset();
            case CANCEL -> cancel();
            case CLOSE -> close();
            case NEW -> newButton();
		};
	}

	@Override
	public C chip() {
		getComponent().addThemeVariants(ButtonVariant.TERTIARY);
		getComponent().addClassName(CssClasses.CLASS_BTN_CHIP);
		return getConfigurator();
	}

	@Override
	public C chipActive(boolean active) {
		if (active) {
			getComponent().addClassName(CssClasses.CLASS_BTN_CHIP_ACTIVE);
		} else {
			getComponent().removeClassName(CssClasses.CLASS_BTN_CHIP_ACTIVE);
		}
		return getConfigurator();
	}

    private C close() {
		return icon(LucideIcon.X.create())
				.text("Close", "close.code")
				.iconAfterText(false)
				.tooltip("Close", "tooltip.close.code")
				.styleName(CssClasses.CLASS_BTN_CLOSE + " " + CssClasses.CLASS_H_DIALOG_CLOSE_BTN)
                .withFocusShortcutKey(Key.KEY_W, KeyModifier.CONTROL)
				;
    }

	private C cancel() {
		return icon(LucideIcon.X.create())
				.text("Cancel", "cancel.code")
				.iconAfterText(false)
				.tooltip("Cancel", "tooltip.cancel.code")
				;
    }

	private C reset() {
		return icon(LucideIcon.ERASER.create())
				.text("Reset", "reset.code")
				.iconAfterText(false)
				.tooltip("Reset", "tooltip.reset.code")
				;
    }

	/**
	 * Creates a preset "new record" button configuration.
	 *
	 * @return this configurator
	 */
	public C newButton() {
		return icon(LucideIcon.PLUS.create())
				.text("New", "new.code")
				.withFocusShortcutKey(Key.KEY_N, KeyModifier.CONTROL)
				.tooltip("Create New Record", "tooltip.new.code")
				.primary();
	}

	/**
	 * Creates a preset "edit" button configuration.
	 *
	 * @return this configurator
	 */
	public C edit() {
        return icon(LucideIcon.EDIT.create())
                .text("Edit", "edit.code")
                .iconAfterText(false)
                .tooltip("Edit Record", "tooltip.edit.code");
	}


	/**
	 * Creates a preset "duplicate" button configuration.
	 *
	 * @return this configurator
	 */
	public C duplicate() {
        return icon(LucideIcon.COPY)
                .text("Duplicate", "duplicate.code")
                .tooltip("Create Duplicate Record", "tooltip.duplicate.code");
	}

	/**
	 * Creates a preset "export" button configuration.
	 *
	 * @return this configurator
	 */
	public C export() {
		return icon(LucideIcon.DOWNLOAD.create())
				.text("Export", "export.code")
				.tooltip("Export Records", "tooltip.export.code")
				;
	}

	/**
	 * Creates a preset "import" button configuration.
	 *
	 * @return this configurator
	 */
	public C importt() {
		return icon(LucideIcon.UPLOAD.create())
				.text("Import", "import.code")
				.tooltip("Import Records", "tooltip.import.code")
				;
	}

	/**
	 * Creates a preset "refresh" button configuration.
	 *
	 * @return this configurator
	 */
	public C refresh() {
		return icon(LucideIcon.REFRESH_CW.create())
				.text("Refresh", "refresh.code")
				.tooltip("Refresh Records", "tooltip.refresh.code")
				;
	}

	public C delete() {
		return icon(LucideIcon.TRASH.create())
				.text("Delete", "delete.code")
				.tooltip("Delete Record(s)", "tooltip.delete.code")
				.error();
	}

	public C save() {
		return icon(LucideIcon.CHECK.create())
				.text("Save", "save.code")
				.tooltip("Save Record(s)", "tooltip.save.code")
				.primary();
	}




}
