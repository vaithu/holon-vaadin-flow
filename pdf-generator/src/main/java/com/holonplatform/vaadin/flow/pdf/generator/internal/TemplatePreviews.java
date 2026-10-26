/*
 * Copyright 2016-2017 Axioma srl.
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
package com.holonplatform.vaadin.flow.pdf.generator.internal;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.template.ThemePalette;

/**
 * Loads packaged template preview assets and re-tints them to match a {@link TenantTheme}.
 *
 * <p>
 * A gallery that shows a thumbnail drawn in whatever palette the asset was authored with, next to
 * a generator that renders in the tenant's brand colours, is actively misleading. Themed previews
 * keep the picker honest.
 *
 * @since 12.0.1
 */
public final class TemplatePreviews {

	private static final Logger LOGGER = LoggerFactory.getLogger(TemplatePreviews.class);

	/** Returned when an asset is missing or unreadable, so a gallery still lays out. */
	private static final byte[] EMPTY_SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>"
			.getBytes(StandardCharsets.UTF_8);

	/** Style rules a themeable SVG preview is expected to declare. */
	private static final String ACCENT_FILL = "accent-bg";
	private static final String ACCENT_STROKE = "accent-stroke";
	private static final String ACCENT_TEXT = "accent-fg";
	private static final String INK = "ink";
	private static final String MUTED = "muted";
	private static final String MUTED_STROKE = "muted-stroke";

	private TemplatePreviews() {
	}

	/**
	 * Loads the preview asset at the given classpath location and tints it with the theme.
	 * @param assetLocation the absolute classpath location, may be <code>null</code>
	 * @param theme the theme to preview under, or <code>null</code> to keep the asset's palette
	 * @return the preview bytes, never <code>null</code>
	 */
	public static byte[] render(String assetLocation, TenantTheme theme) {
		byte[] asset = load(assetLocation);
		if (theme == null || asset.length == 0 || !isSvg(asset)) {
			return asset;
		}
		return tint(new String(asset, StandardCharsets.UTF_8), theme).getBytes(StandardCharsets.UTF_8);
	}

	private static byte[] load(String assetLocation) {
		if (assetLocation == null || assetLocation.isBlank()) {
			return EMPTY_SVG;
		}
		try (InputStream is = PdfTemplate.class.getResourceAsStream(assetLocation)) {
			if (is == null) {
				LOGGER.warn("Template preview asset '{}' was not found on the classpath", assetLocation);
				return EMPTY_SVG;
			}
			return is.readAllBytes();
		} catch (IOException e) {
			LOGGER.warn("Failed to read template preview asset '{}'", assetLocation, e);
			return EMPTY_SVG;
		}
	}

	private static boolean isSvg(byte[] asset) {
		// cheap sniff: enough to tell a packaged SVG from a PNG, which cannot be re-tinted
		return new String(asset, 0, Math.min(asset.length, 256), StandardCharsets.UTF_8).contains("<svg");
	}

	private static String tint(String svg, TenantTheme theme) {
		Color accent = ThemePalette.asBase(theme.accentColor());

		String tinted = svg;
		tinted = replaceRule(tinted, ACCENT_FILL, "fill", accent);
		tinted = replaceRule(tinted, ACCENT_STROKE, "stroke", accent);
		tinted = replaceRule(tinted, ACCENT_TEXT, "fill", ThemePalette.contrastingText(accent));
		tinted = replaceRule(tinted, INK, "fill", ThemePalette.asBase(theme.textColor()));
		tinted = replaceRule(tinted, MUTED, "fill", ThemePalette.asBase(theme.mutedColor()));
		tinted = replaceRule(tinted, MUTED_STROKE, "stroke", ThemePalette.asBase(theme.mutedColor()));
		return tinted;
	}

	/** Rewrites the colour in a {@code .name { property: #rrggbb; }} rule, if the asset has one. */
	private static String replaceRule(String svg, String styleClass, String property, Color color) {
		Pattern rule = Pattern.compile("(\\." + Pattern.quote(styleClass) + "\\s*\\{\\s*" + property
				+ "\\s*:\\s*)#[0-9A-Fa-f]{3,8}(\\s*;?\\s*\\})");
		// the hex replacement carries no '$' or '\', so it needs no quoting
		return rule.matcher(svg).replaceAll("$1" + hex(color) + "$2");
	}

	private static String hex(Color color) {
		return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
	}
}
