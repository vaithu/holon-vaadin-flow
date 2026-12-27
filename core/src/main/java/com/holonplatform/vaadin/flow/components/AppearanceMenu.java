package com.holonplatform.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.components.builders.ContextMenuBuilder;
import com.holonplatform.vaadin.flow.components.utils.ColorSchemeSupport;
import com.holonplatform.vaadin.flow.components.utils.CoreUIUtils;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import java.util.jar.JarEntry;
import java.util.stream.Collectors;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Runtime colour-scheme switcher and theme gallery for an application shell.
 * <p>
 * Presets load their complete stylesheet; generated themes set CSS custom properties on {@code <html>}. The
 * gallery offers two sources, neither of which holds per-theme data in code:
 * <ul>
 * <li><b>Presets</b>: every {@code brand-aura-*.css} file on the classpath is discovered and its {@code --aura-*}
 * inputs are read from the file itself. Drop in a new file and it appears.</li>
 * <li><b>Random</b>: generated on demand and reshuffled with a button.</li>
 * </ul>
 * Picking a swatch only previews it; "Apply" persists it in {@code localStorage}, "Revert" or Esc goes back. The
 * default brand is Lime on desktop and Acme on mobile.
 */
public final class AppearanceMenu {

	private static final String DEFAULT_BRAND = "lime";
	private static final String MOBILE_DEFAULT_BRAND = "acme";
	private static final String DEFAULT_BRAND_STYLESHEET = "brand-aura-" + DEFAULT_BRAND + ".css";
	private static final String MOBILE_DEFAULT_BRAND_STYLESHEET = "brand-aura-" + MOBILE_DEFAULT_BRAND + ".css";
	private static final String SCHEME_KEY = "vaadin-theme";
	private static final String THEME_KEY = "vaadin-aura-theme";
	private static final String TEXT_SIZE_KEY = "vaadin-text-size";
	private static final int RANDOM_COUNT = 6;

	private static final Pattern DECLARATION = Pattern
			.compile("(--(?:aura|vaadin|font|sidebar)-[\\w-]+)\\s*:\\s*([^;{}]+);");
	private static final Pattern FONT_IMPORT = Pattern.compile("@import\\s+url\\(['\"]?([^'\")]+)['\"]?\\)");

	/** Scheme-pinning inputs: copying them from a file would stop the content following Light/Dark. */
	private static final java.util.Set<String> SKIPPED = java.util.Set.of("--aura-content-color-scheme",
			"--aura-notification-color-scheme");

	private static final String[][] FONTS = {
			{ "Inter", "Inter:wght@100..900" },
			{ "Inter", "Inter:wght@100..900" },
			{ "Outfit", "Outfit:wght@100..900" },
			{ "Arial", "" },
			{ "Roboto", "Roboto:wght@100..900" },
			{ "Poppins", "Poppins:wght@300;400;500;600;700" },
			{ "DM Sans", "DM+Sans:wght@100..1000" },
			{ "Nunito", "Nunito:wght@200..1000" },
			{ "IBM Plex Sans", "IBM+Plex+Sans:wght@100..700" } };

	/** A theme: the properties to set, the font stylesheet to load and a short summary. */
	private record Theme(String label, Map<String, String> properties, String fontUrl, String summary,
			String stylesheet) {

		String accent() {
			return "light-dark(" + properties.getOrDefault("--aura-accent-color-light", "var(--aura-accent-color)")
					+ ", " + properties.getOrDefault("--aura-accent-color-dark", "var(--aura-accent-color)") + ")";
		}

		String background() {
			return "light-dark(" + properties.getOrDefault("--aura-background-color-light", "Canvas") + ", "
					+ properties.getOrDefault("--aura-background-color-dark", "Canvas") + ")";
		}
	}

	private static final String SCRIPT = """
			return (async () => {
			const root = document.documentElement.style;
			const version = window.__auraThemeVersion = (window.__auraThemeVersion || 0) + 1;
			const defaultTheme = () => ({ s: matchMedia('(max-width: 767px)').matches ? $7 : $6 });
			const apply = async t => {
				let sheet;
				const stylesheet = t ? (t.s || 'brand-aura-common.css') : '';
				if (stylesheet) {
					if (!/^brand-aura-[a-z0-9-]+\\.css$/.test(stylesheet)) throw new Error('Invalid brand stylesheet');
					sheet = [...document.querySelectorAll('link[data-aura-preset]')]
						.find(l => l.getAttribute('data-aura-preset') === stylesheet);
					if (!sheet) {
						sheet = document.createElement('link');
						sheet.rel = 'stylesheet'; sheet.href = new URL(stylesheet, document.baseURI).href;
						sheet.media = 'not all'; sheet.setAttribute('data-aura-preset', stylesheet);
						await new Promise((resolve, reject) => {
							sheet.onload = resolve;
							sheet.onerror = () => { sheet.remove(); reject(new Error('Cannot load ' + t.s)); };
							document.head.appendChild(sheet);
						});
					} else if (!sheet.sheet) {
						await new Promise((resolve, reject) => {
							sheet.addEventListener('load', resolve, { once: true });
							sheet.addEventListener('error', () => reject(new Error('Cannot load ' + t.s)), { once: true });
						});
					}
				}
				if (version !== window.__auraThemeVersion) return false;
				(window.__auraKeys || []).forEach(k => root.removeProperty(k));
				window.__auraKeys = [];
				document.querySelectorAll('link[data-aura-preset]').forEach(l => l.media = l === sheet ? 'all' : 'not all');
				if (!t) return true;
				const properties = {};
				// Read root declarations with the browser's CSS parser, not a regex that flattens selectors.
				const collectProperties = rules => {
					for (const rule of rules) {
						if (rule instanceof CSSImportRule && rule.styleSheet
								&& new URL(rule.href, document.baseURI).origin === location.origin) {
							collectProperties(rule.styleSheet.cssRules);
						} else if (rule instanceof CSSStyleRule && document.documentElement.matches(rule.selectorText)) {
							for (const k of rule.style) if (k.startsWith('--')) properties[k] = rule.style.getPropertyValue(k);
						}
					}
				};
				if (sheet) collectProperties(sheet.sheet.cssRules);
				if (!t.s) Object.assign(properties, t.p);
				Object.entries(properties).forEach(([k, v]) => {
					if (k === '--aura-content-color-scheme' || k === '--aura-notification-color-scheme') return;
					root.setProperty(k, v); window.__auraKeys.push(k);
				});
				if (!t.s && t.f && !document.querySelector('link[data-aura-font="' + t.f + '"]')) {
					const l = document.createElement('link');
					l.rel = 'stylesheet'; l.href = t.f; l.setAttribute('data-aura-font', t.f);
					document.head.appendChild(l);
				}
				return true;
			};
			const stored = () => { try { return JSON.parse(localStorage.getItem($0)); } catch (_) { return null; } };
			const given = () => {
				if (!$2 && !$5) return null;
				const keys = $2 ? $2.split('\\n') : [], values = $3.split('\\n'), p = {};
				keys.forEach((k, i) => p[k] = values[i]);
				return { p, f: $4, s: $5 };
			};
			const mode = $1;
			if (mode === 'preview') await apply(given());
			else if (mode === 'commit') {
				const t = given(); if (!await apply(t)) return;
				try { localStorage.setItem($0, JSON.stringify(t)); } catch (_) {}
			} else if (mode === 'reset') {
				await apply(defaultTheme());
				try { localStorage.removeItem($0); } catch (_) {}
			} else await apply(stored() || defaultTheme());
			})();
			""";

	private AppearanceMenu() {
	}

	public static Button create() {
		String appearance = LocalizationProvider.localize("Appearance", "appearance.title");
		var button = ButtonBuilder.create().icon(LucideIcon.PALETTE).tertiary().tooltipText(appearance)
				.ariaLabel(appearance).build();

		var menu = ContextMenuBuilder.create().openOnClick(true)
				.withItem(LocalizationProvider.localize("Light", "appearance.light")).checkable().add()
				.withItem(LocalizationProvider.localize("Dark", "appearance.dark")).checkable().add()
				.withItem(LocalizationProvider.localize("Auto", "appearance.auto")).checkable().add()
				.withItem(LocalizationProvider.localize("Mixed", "appearance.mixed")).checkable().add()
				.withItem(appearance).add()
				.withItem(LocalizationProvider.localize("Reset to default", "appearance.reset_default")).add()
				.build(button);

		var items = menu.getItems();
		var light = items.get(0);
		var dark = items.get(1);
		var dialog = new Dialog[1];

		for (int i = 0; i < 4; i++) {
			String scheme = List.of("light", "dark", "auto", "mixed").get(i);
			items.get(i).addClickListener(e -> {
				applyScheme(UI.getCurrentOrThrow(), scheme);
				for (int j = 0; j < 4; j++) items.get(j).setChecked(items.get(j) == e.getSource());
			});
		}
		items.get(4).addClickListener(e -> {
			if (dialog[0] != null && dialog[0].isOpened()) {
				dialog[0].close();
			}
			dialog[0] = openGallery(UI.getCurrentOrThrow());
		});
		items.get(5).addClickListener(e -> run(UI.getCurrentOrThrow(), "reset", null));

		button.addAttachListener(e -> {
			var ui = e.getUI();
			(ColorSchemeSupport.isDark(ui) ? dark : light).setChecked(true);
			ui.getPage().executeJs("try{return localStorage.getItem($0)||''}catch(_){return ''}", SCHEME_KEY)
					.then(String.class, scheme -> {
						String restored = List.of("light", "dark", "auto", "mixed").contains(scheme) ? scheme : "mixed";
						ColorSchemeSupport.setScheme(ui, restored);
						for (int i = 0; i < 4; i++) items.get(i).setChecked(
								List.of("light", "dark", "auto", "mixed").get(i).equals(restored));
					});
			run(ui, "restore", null);
			textSize(ui, null, null);
		});
		return button;
	}

	/** Sets the global text size to {@code percent} (70-150) and persists it. */
	private static void setTextSize(UI ui, int percent) {
		ui.getPage().executeJs("""
				try {
					const v = Math.min(150, Math.max(70, $1));
					localStorage.setItem($0, String(v));
					if (v === 100) document.documentElement.style.removeProperty('--text-scale');
					else document.documentElement.style.setProperty('--text-scale', String(v / 100));
				} catch (_) {}
				""", TEXT_SIZE_KEY, percent);
	}

	/** Steps the global text size by {@code step} percent (0 = default, null = only restore); reports the new value. */
	private static void textSize(UI ui, Integer step, java.util.function.IntConsumer onValue) {
		ui.getPage().executeJs("""
				try {
					let v = parseInt(localStorage.getItem($0) || '100', 10) || 100;
					if ($1 === 0) v = 100; else if ($1 !== null) v = Math.min(150, Math.max(70, v + $1));
					localStorage.setItem($0, String(v));
					if (v === 100) document.documentElement.style.removeProperty('--text-scale');
					else document.documentElement.style.setProperty('--text-scale', String(v / 100));
					return v;
				} catch (_) { return 100; }
				""", TEXT_SIZE_KEY, step).then(Integer.class, v -> {
					if (onValue != null) {
						onValue.accept(v);
					}
				});
	}

	private static void applyScheme(UI ui, String scheme) {
		ColorSchemeSupport.setScheme(ui, scheme);
		ui.getPage().executeJs("localStorage.setItem($0,$1)", SCHEME_KEY, scheme);
	}

	/** Opens the non-modal appearance dialog: themes, colour scheme, text size, and Apply / Revert. */
	private static Dialog openGallery(UI ui) {
		var selected = new Theme[1];
		var cards = new LinkedHashMap<Theme, Div>();
		var randomCards = new ArrayList<Theme>();
		var summary = span(LocalizationProvider.localize(
				"Changes take effect when you click Apply.", "appearance.changes_summary"), "apr__summary");

		var dialog = new AppearanceDialog();
		var title = new H3(LocalizationProvider.localize("Appearance", "appearance.title"));
		title.addClassName(CssClasses.CLASS_H_DIALOG_TITLE);
		var subtitle = span(LocalizationProvider.localize(
				"Theme, colour scheme and text size", "appearance.subtitle"), CssClasses.CLASS_H_DIALOG_DESCRIPTION);
		var close = CoreUIUtils.createCloseButton();
		close.addClassName(CssClasses.CLASS_H_DIALOG_CLOSE_BTN_ALIGN_END);
		close.addClickListener(e -> dialog.close());

		dialog.getHeader().add(div(CssClasses.CLASS_H_DIALOG_HEADER_TEXT, title, subtitle), close);

		Runnable refresh = () -> cards.forEach((t, c) -> {
			boolean on = t == selected[0];
			c.getClassNames().set("apr__card--selected", on);
			c.getElement().setAttribute("aria-checked", String.valueOf(on));
		});
		java.util.function.Function<Theme, Div> themeCard = theme -> {
			var swatch = div("apr__swatch");
			swatch.getStyle().set("--apr-swatch-background", "linear-gradient(135deg, " + theme.accent() + " 50%, "
					+ theme.background() + " 50%)");
			var card = card(swatch, theme.label(), theme.stylesheet().isEmpty() ? theme.summary()
					: LocalizationProvider.localize("Brand file", "appearance.brand_file"));
			Runnable selectTheme = () -> {
				selected[0] = theme;
				summary.setText(theme.summary());
				refresh.run();
			};
			card.addClickListener(e -> selectTheme.run());
			activateByKeyboard(card, selectTheme);
			cards.put(theme, card);
			return card;
		};

		var presetRow = cardGrid(LocalizationProvider.localize("Themes", "appearance.themes_aria"));
		presets().forEach(t -> presetRow.add(themeCard.apply(t)));
		ui.getPage().executeJs("""
				const stored = localStorage.getItem($0);
				return stored ? (JSON.parse(stored)?.s || '')
						: (matchMedia('(max-width: 767px)').matches ? $2 : $1);
				""", THEME_KEY, DEFAULT_BRAND_STYLESHEET, MOBILE_DEFAULT_BRAND_STYLESHEET)
				.then(String.class, stylesheet -> {
					if (selected[0] == null) {
						cards.keySet().stream().filter(t -> t.stylesheet().equals(stylesheet)).findFirst()
								.ifPresent(t -> selected[0] = t);
						refresh.run();
					}
				});
		var randomRow = cardGrid(LocalizationProvider.localize("Random themes", "appearance.random_themes_aria"));
		Runnable shuffle = () -> {
			randomCards.forEach(cards::remove);
			randomCards.clear();
			randomRow.removeAll();
			for (int i = 0; i < RANDOM_COUNT; i++) {
				var theme = randomTheme();
				randomCards.add(theme);
				randomRow.add(themeCard.apply(theme));
			}
			refresh.run();
		};
		shuffle.run();
		var shuffleButton = ButtonBuilder.create()
				.text(LocalizationProvider.localize("Shuffle", "appearance.shuffle")).icon(LucideIcon.SHUFFLE).link()
				.styleName(CssClasses.CLASS_APPEARANCE_PICKER_ACTION).onClick(e -> shuffle.run()).build();

		var pendingScheme = new String[1];
		var pendingSize = new int[] { 100 };
		var schemeCards = new LinkedHashMap<String, Div>();
		var schemeRow = cardGrid(LocalizationProvider.localize("Color scheme", "appearance.color_scheme"));
		schemeRow.addClassName(CssClasses.CLASS_APR_CARDS_SCHEMES);
		Runnable refreshSchemes = () -> schemeCards.forEach((s, c) -> {
			boolean on = s.equals(pendingScheme[0]);
			c.getClassNames().set("apr__card--selected", on);
			c.getElement().setAttribute("aria-checked", String.valueOf(on));
		});
		var schemeIcons = Map.of("light", LucideIcon.SUN, "dark", LucideIcon.MOON, "auto", LucideIcon.SLIDERS,
				"mixed", LucideIcon.SPLIT);
		for (String scheme : List.of("light", "dark", "auto", "mixed")) {
			var label = LocalizationProvider.localize(Character.toUpperCase(scheme.charAt(0)) + scheme.substring(1),
					"appearance.scheme." + scheme);
			var icon = div("apr__icon");
			icon.add(schemeIcons.get(scheme).create());
			var card = card(icon, label, null);
			Runnable selectScheme = () -> {
				pendingScheme[0] = scheme;
				refreshSchemes.run();
			};
			card.addClickListener(e -> selectScheme.run());
			activateByKeyboard(card, selectScheme);
			schemeCards.put(scheme, card);
			schemeRow.add(card);
		}
		ui.getPage().executeJs("return localStorage.getItem($0) || 'mixed'", SCHEME_KEY)
				.then(String.class, scheme -> {
					pendingScheme[0] = scheme;
					refreshSchemes.run();
				});

		var sizeValue = span("100%", "apr__size-value");
		Runnable showSize = () -> sizeValue.setText(pendingSize[0] + "%");
		String smallerText = LocalizationProvider.localize("Smaller text", "appearance.smaller_text");
		var smaller = ButtonBuilder.create().icon(LucideIcon.MINUS).tooltipText(smallerText).ariaLabel(smallerText)
				.onClick(e -> {
			pendingSize[0] = Math.max(70, pendingSize[0] - 10);
			showSize.run();
		}).build();
		String largerText = LocalizationProvider.localize("Larger text", "appearance.larger_text");
		var larger = ButtonBuilder.create().icon(LucideIcon.PLUS).tooltipText(largerText).ariaLabel(largerText)
				.onClick(e -> {
			pendingSize[0] = Math.min(150, pendingSize[0] + 10);
			showSize.run();
		}).build();
		var reset = ButtonBuilder.create().text(LocalizationProvider.localize("Reset", "appearance.reset"))
				.link().styleName(CssClasses.CLASS_APPEARANCE_PICKER_ACTION).onClick(e -> {
			pendingSize[0] = 100;
			showSize.run();
		}).build();
		var sizeRow = div("apr__size", smaller, sizeValue, larger, reset);
		textSize(ui, null, v -> {
			pendingSize[0] = v;
			showSize.run();
		});

		var body = div("appearance-picker",
				section(LocalizationProvider.localize("Theme", "appearance.theme"), null, presetRow),
				section(LocalizationProvider.localize("Random", "appearance.random"), shuffleButton, randomRow),
				section(LocalizationProvider.localize("Color scheme", "appearance.color_scheme"), null, schemeRow),
				section(LocalizationProvider.localize("Text size", "appearance.text_size"), null, sizeRow));
		dialog.add(body);

		var revert = ButtonBuilder.create().text(LocalizationProvider.localize("Revert", "appearance.revert"))
				.link().styleName(CssClasses.CLASS_H_DIALOG_CANCEL_BTN)
				.onClick(e -> dialog.close()).build();
		var apply = ButtonBuilder.create().text(LocalizationProvider.localize("Apply", "appearance.apply"))
				.primary().styleName(CssClasses.CLASS_H_DIALOG_ACTION_BTN).onClick(e -> {
			if (selected[0] != null) {
				run(ui, "commit", selected[0]);
			}
			if (pendingScheme[0] != null) {
				applyScheme(ui, pendingScheme[0]);
			}
			setTextSize(ui, pendingSize[0]);
			dialog.close();
		}).build();
		dialog.getFooter().add(summary, revert, apply);
		dialog.open();
		return dialog;
	}

	private static Div section(String caption, com.vaadin.flow.component.Component action,
			com.vaadin.flow.component.Component content) {
		var head = div("apr__section-head", span(caption, "apr__label"));
		if (action != null) {
			head.add(action);
		}
		return div("apr__section", head, content);
	}

	private static Div cardGrid(String ariaLabel) {
		var grid = div("apr__cards");
		grid.getElement().setAttribute("role", "radiogroup");
		grid.getElement().setAttribute("aria-label", ariaLabel);
		return grid;
	}

	private static void activateByKeyboard(Div card, Runnable action) {
		card.getElement().addEventListener("keydown", event -> action.run())
				.setFilter("event.key === 'Enter' || event.key === ' '");
	}

	private static Div card(Component visual, String name, String description) {
		var card = div("apr__card");
		card.getElement().setAttribute("role", "radio");
		card.getElement().setAttribute("tabindex", "0");
		card.getElement().setAttribute("aria-checked", "false");
		var top = div("apr__card-top", visual, div("apr__radio"));
		card.add(top, span(name, "apr__card-name"));
		if (description != null) {
			card.add(span(description, "apr__card-desc"));
		}
		return card;
	}

	private static Div div(String className, Component... children) {
		var div = new Div(children);
		div.addClassName(className);
		return div;
	}

	private static Span span(String text, String className) {
		var span = new Span(text);
		span.addClassName(className);
		return span;
	}

	private static void run(UI ui, String mode, Theme theme) {
		var generated = theme != null && theme.stylesheet().isEmpty();
		var keys = generated ? String.join("\n", theme.properties().keySet()) : "";
		var values = generated ? String.join("\n", theme.properties().values()) : "";
		var font = theme == null ? "" : theme.fontUrl();
		var stylesheet = theme == null ? "" : theme.stylesheet();
		ui.getPage().executeJs(SCRIPT, THEME_KEY, mode, keys, values, font, stylesheet, DEFAULT_BRAND_STYLESHEET,
				MOBILE_DEFAULT_BRAND_STYLESHEET);
	}

	/** Discovers {@code brand-aura-*.css} on the classpath, the default brand first. */
	private static List<Theme> presets() {
		var themes = new ArrayList<Theme>();
		try {
			var classLoader = AppearanceMenu.class.getClassLoader();
			for (var name : presetStylesheets(classLoader)) {
				var id = name.substring("brand-aura-".length(), name.length() - ".css".length());
				if (id.equals("common")) {
					continue;
				}
				var path = "META-INF/resources/" + name;
				try (var stream = classLoader.getResourceAsStream(path)) {
					if (stream == null) {
						throw new IOException("Cannot read appearance preset " + path);
					}
					var css = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
					var properties = new LinkedHashMap<String, String>();
					var matcher = DECLARATION.matcher(css);
					while (matcher.find()) {
						if (!SKIPPED.contains(matcher.group(1))) {
							properties.putIfAbsent(matcher.group(1), matcher.group(2).trim());
						}
					}
					var font = FONT_IMPORT.matcher(css);
					var label = Arrays.stream(id.split("-"))
							.map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1))
							.collect(Collectors.joining(" "));
					themes.add(new Theme(label, properties, font.find() ? font.group(1) : "",
							label + " brand file", name));
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		themes.sort(Comparator.comparing((Theme t) -> !t.label().equalsIgnoreCase(DEFAULT_BRAND))
				.thenComparing(Theme::label));
		return themes;
	}

	private static List<String> presetStylesheets(ClassLoader classLoader) throws IOException {
		var stylesheets = new java.util.LinkedHashSet<String>();
		Enumeration<java.net.URL> roots = classLoader.getResources("META-INF/resources");
		while (roots.hasMoreElements()) {
			var root = roots.nextElement();
			if ("file".equals(root.getProtocol())) {
				try {
					try (var entries = Files.list(Path.of(root.toURI()))) {
						entries.map(path -> path.getFileName().toString())
								.filter(name -> name.startsWith("brand-aura-") && name.endsWith(".css"))
								.forEach(stylesheets::add);
					}
				} catch (URISyntaxException e) {
					throw new IOException("Invalid appearance resource location: " + root, e);
				}
			} else {
				var connection = root.openConnection();
				if (!(connection instanceof JarURLConnection jarConnection)) {
					throw new IOException("Unsupported appearance resource location: " + root);
				}
				var prefix = jarConnection.getEntryName();
				prefix = prefix == null ? "META-INF/resources/" : prefix.endsWith("/") ? prefix : prefix + "/";
				for (Enumeration<JarEntry> entries = jarConnection.getJarFile().entries(); entries.hasMoreElements();) {
					var entry = entries.nextElement();
					var name = entry.getName();
					if (!entry.isDirectory() && name.startsWith(prefix) && name.indexOf('/', prefix.length()) < 0) {
						var filename = name.substring(prefix.length());
						if (filename.startsWith("brand-aura-") && filename.endsWith(".css")) {
							stylesheets.add(filename);
						}
					}
				}
			}
		}
		return stylesheets.stream().sorted().toList();
	}

	/**
	 * Generates a theme following the pattern of the brand files: a single hue drives a vivid accent (deep in light
	 * mode, pale in dark mode), a faintly tinted light page and a deep, saturated dark page; corners are one of the
	 * three shapes used by the presets, and the font is Inter, Arial or another family.
	 */
	private static Theme randomTheme() {
		var r = ThreadLocalRandom.current();
		int hue = r.nextInt(360);
		int[] radii = { 4, 9, 12 };
		int radius = radii[r.nextInt(radii.length)];
		int fontSize = radius == 4 ? 14 : 15;
		var font = FONTS[r.nextInt(FONTS.length)];
		var family = font[1].isEmpty() ? font[0] : "'" + font[0] + "'";

		var p = new LinkedHashMap<String, String>();
		p.put("--aura-accent-color-light", "oklch(" + String.format("%.2f", r.nextDouble(0.45, 0.58)) + " 0.2 " + hue + ")");
		p.put("--aura-accent-color-dark", "oklch(" + String.format("%.2f", r.nextDouble(0.74, 0.84)) + " 0.14 " + hue + ")");
		p.put("--aura-background-color-light", "oklch(0.97 " + String.format("%.3f", r.nextDouble(0.008, 0.02)) + " " + hue + ")");
		p.put("--aura-background-color-dark", "oklch(" + String.format("%.2f", r.nextDouble(0.17, 0.25)) + " "
				+ String.format("%.3f", r.nextDouble(0.03, 0.07)) + " " + hue + ")");
		p.put("--aura-base-radius", String.valueOf(radius));
		p.put("--aura-base-font-size", String.valueOf(fontSize));
		p.put("--aura-font-family", family + ", var(--aura-font-family-system)");
		p.put("--font-display", family + ", system-ui, sans-serif");
		p.put("--font-body", "var(--font-display)");
		p.put("--font-sans", "var(--font-display)");
		p.put("--btn-primary-bg", "var(--aura-accent-color)");
		p.put("--btn-primary-bg-hover", "color-mix(in oklch, var(--aura-accent-color) 88%, CanvasText)");
		p.put("--on-brand", "light-dark(#ffffff, #171717)");
		p.put("--surface-0", "light-dark(#ffffff, color-mix(in oklch, var(--aura-background-color) 92%, white))");
		p.put("--surface-2", "color-mix(in oklch, var(--aura-background-color) 94%, CanvasText)");
		p.put("--text-primary", "light-dark(#171717, #f5f5f5)");
		p.put("--text-secondary", "color-mix(in oklch, var(--text-primary) 70%, var(--surface-0))");
		p.put("--text-tertiary", "var(--text-secondary)");
		p.put("--radius", radius + "px");
		p.put("--radius-sm", "var(--radius)");
		p.put("--radius-md", "var(--radius)");
		p.put("--radius-lg", "var(--radius)");
		p.put("--vaadin-button-border-radius", "var(--radius)");
		p.put("--sidebar-scheme", "themed");
		p.put("--sidebar-background", "var(--aura-background-color)");
		p.put("--sidebar-fg", "var(--text-secondary)");
		p.put("--sidebar-active-bg", "var(--surface-2)");
		p.put("--sidebar-active-fg", "var(--text-primary)");
		p.put("--sidebar-brand-fg", "var(--text-primary)");
		p.put("--sidebar-icon-color", "var(--text-secondary)");
		p.put("--sidebar-muted", "var(--text-secondary)");
		if (r.nextBoolean()) {
			int hue2 = (hue + r.nextInt(30, 70)) % 360;
			p.put("--sidebar-bg", "linear-gradient(160deg, oklch(0.32 0.12 " + hue + "), oklch(0.27 0.14 " + hue2 + "))");
			p.put("--sidebar-scheme", "dark");
			p.put("--sidebar-surface", "oklch(0.3 0.12 " + hue + ")");
			p.put("--sidebar-fg", "oklch(0.92 0.03 " + hue + ")");
		}
		var url = font[1].isEmpty() ? "" : "https://fonts.googleapis.com/css2?family=" + font[1] + "&display=swap";
		var summary = font[0] + ", hue " + hue + ", radius " + radius + ", " + fontSize + "px";
		return new Theme(font[0] + " " + hue + "\u00b0", p, url, summary, "");
	}


}
