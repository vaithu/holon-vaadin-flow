package com.holonplatform.vaadin.flow.components.utils;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.page.ColorScheme;

/**
 * Switches the UI between light, dark, system-following and mixed colour schemes.
 * <p>
 * Sets the CSS {@code color-scheme} (which Aura reacts to through {@code light-dark()}) and keeps the root
 * {@code theme} value only as the state read back by {@link #isDark(UI)}; no CSS selects on it.
 */
public final class ColorSchemeSupport {

	/** Value of the root {@code theme} attribute while the dark scheme is active. */
	public static final String DARK = ColorScheme.Value.DARK.getThemeValue();

	private ColorSchemeSupport() {
	}

	/**
	 * Check whether the dark scheme is active for the given UI.
	 * @param ui the UI
	 * @return <code>true</code> if dark
	 */
	public static boolean isDark(UI ui) {
		return ui.getElement().getThemeList().contains(DARK);
	}

	/**
	 * Activate the light or dark scheme for the given UI.
	 * @param ui the UI
	 * @param dark whether to use the dark scheme
	 */
	public static void setDark(UI ui, boolean dark) {
		setScheme(ui, dark ? "dark" : "light");
	}

	/** Apply an explicit, system-following, or dark-navigation/light-content scheme. */
	public static void setScheme(UI ui, String scheme) {
		if (!java.util.Set.of("light", "dark", "auto", "mixed").contains(scheme)) {
			throw new IllegalArgumentException("Unsupported color scheme: " + scheme);
		}
		boolean dark = "dark".equals(scheme) || "mixed".equals(scheme);
		if (dark) {
			ui.getElement().getThemeList().add(DARK);
		} else {
			ui.getElement().getThemeList().remove(DARK);
		}
		ui.getPage().setColorScheme(dark ? ColorScheme.Value.DARK : ColorScheme.Value.LIGHT);
		ui.getElement().setAttribute("data-color-scheme", scheme);
		ui.getPage().executeJs("""
				const root = document.documentElement;
				root.setAttribute('data-color-scheme', $0);
				root.style.setProperty('--aura-content-color-scheme', $0 === 'mixed' ? 'light' : 'inherit');
				const preference = matchMedia('(prefers-color-scheme: dark)');
				if (window.__colorSchemeListener) preference.removeEventListener('change', window.__colorSchemeListener);
				root.style.colorScheme = $0 === 'auto' ? 'light dark' : ($0 === 'mixed' ? 'dark' : $0);
				window.__colorSchemeListener = () => {
					root.toggleAttribute('data-system-dark', preference.matches);
				};
				window.__colorSchemeListener();
				if ($0 === 'auto') preference.addEventListener('change', window.__colorSchemeListener);
				""", scheme);
	}

}
