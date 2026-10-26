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
package com.holonplatform.vaadin.flow.pdf.generator.template;

import java.awt.Color;

/**
 * Color helpers shared by the bundled templates.
 *
 * @since 12.0.1
 */
public final class ThemePalette {

	private ThemePalette() {
	}

	/**
	 * Normalises a theme color to a plain opaque RGB color.
	 * <p>
	 * {@link com.holonplatform.vaadin.flow.pdf.generator.TenantTheme} colors may be OpenPDF
	 * subclasses such as {@code GrayColor} or {@code CMYKColor}; converting them to a plain
	 * {@link Color} keeps template output consistent regardless of the color space they came from.
	 * @param color the color to normalise, not <code>null</code>
	 * @return an equivalent plain RGB color
	 */
	public static Color asBase(Color color) {
		return new Color(color.getRed(), color.getGreen(), color.getBlue());
	}

	/**
	 * Normalises a theme color, substituting a fallback when it is absent.
	 * @param color the color to normalise, may be <code>null</code>
	 * @param fallback the color to use when {@code color} is <code>null</code>
	 * @return the normalised color, or the fallback
	 */
	public static Color orElse(Color color, Color fallback) {
		return (color == null) ? fallback : asBase(color);
	}

	/**
	 * Gets a readable foreground color for the given background, using the ITU-R BT.601 luma
	 * approximation. Used by templates that print text over a tenant's accent color.
	 * @param background the background color, not <code>null</code>
	 * @return {@link Color#WHITE} over dark backgrounds, near-black over light ones
	 */
	public static Color contrastingText(Color background) {
		double luma = (0.299 * background.getRed() + 0.587 * background.getGreen() + 0.114 * background.getBlue())
				/ 255d;
		return (luma > 0.6) ? new Color(20, 20, 20) : Color.WHITE;
	}
}
