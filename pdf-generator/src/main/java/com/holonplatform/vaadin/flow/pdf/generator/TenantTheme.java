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
package com.holonplatform.vaadin.flow.pdf.generator;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

/**
 * Per-tenant visual identity applied to a generated PDF: display name, tagline, brand colors,
 * optional logo and optional embedded font pair.
 *
 * <p>
 * Instances are immutable; the logo byte array is defensively copied on both construction and
 * access.
 *
 * @param tenantId the owning tenant identifier, not <code>null</code> and not blank
 * @param displayName the company name printed on the document, not <code>null</code>
 * @param tagline an optional strapline printed under the company name, not <code>null</code>
 * @param primaryColor the primary brand color, not <code>null</code>
 * @param accentColor the accent color used for rules, bands and table headers, not
 *        <code>null</code>
 * @param textColor the body text color, not <code>null</code>
 * @param mutedColor the secondary text color, not <code>null</code>
 * @param logoBytes the raw logo image bytes, may be <code>null</code> for no logo
 * @param logoMime the logo MIME type, may be <code>null</code>
 * @param fonts the embedded font pair, not <code>null</code>
 *
 * @since 12.0.1
 */
public record TenantTheme(String tenantId, String displayName, String tagline, Color primaryColor, Color accentColor,
		Color textColor, Color mutedColor, byte[] logoBytes, String logoMime, FontPair fonts) implements Serializable {

	private static final Color DEFAULT_PRIMARY = new Color(33, 37, 41);
	private static final Color DEFAULT_ACCENT = new Color(13, 110, 253);
	private static final Color DEFAULT_MUTED = new Color(115, 115, 115);

	public TenantTheme {
		if (tenantId == null || tenantId.isBlank()) {
			throw new IllegalArgumentException("Tenant id must not be null or blank");
		}
		displayName = (displayName == null) ? "" : displayName;
		tagline = (tagline == null) ? "" : tagline;
		primaryColor = (primaryColor == null) ? DEFAULT_PRIMARY : primaryColor;
		accentColor = (accentColor == null) ? DEFAULT_ACCENT : accentColor;
		textColor = (textColor == null) ? DEFAULT_PRIMARY : textColor;
		mutedColor = (mutedColor == null) ? DEFAULT_MUTED : mutedColor;
		fonts = (fonts == null) ? FontPair.DEFAULT : fonts;
		logoBytes = (logoBytes == null) ? null : logoBytes.clone();
	}

	/**
	 * An embedded font pair. When a path is <code>null</code>, the corresponding built-in
	 * Helvetica face is used instead.
	 * @param regularFont file system or classpath path to the regular TTF, may be <code>null</code>
	 * @param boldFont file system or classpath path to the bold TTF, may be <code>null</code>
	 */
	public record FontPair(String regularFont, String boldFont) implements Serializable {

		/** No embedded fonts: fall back to the built-in Helvetica faces. */
		public static final FontPair DEFAULT = new FontPair(null, null);
	}

	/**
	 * Gets a copy of the logo bytes, preserving immutability.
	 * @return a defensive copy of the logo bytes, or <code>null</code> when no logo is set
	 */
	@Override
	public byte[] logoBytes() {
		return (logoBytes == null) ? null : logoBytes.clone();
	}

	/**
	 * Gets whether a logo image is available for rendering.
	 * @return <code>true</code> when logo bytes are present
	 */
	public boolean hasLogo() {
		return logoBytes != null && logoBytes.length > 0;
	}

	/**
	 * Creates a neutral theme with no logo and no custom fonts.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return a default theme for the given tenant
	 */
	public static TenantTheme defaultTheme(String tenantId) {
		return builder(tenantId).build();
	}

	/** Tenant id used by {@link #defaultTheme()} when an application is not multi-tenant. */
	public static final String DEFAULT_TENANT_ID = "default";

	/**
	 * Creates the neutral theme applied when a caller does not supply one.
	 * @return the default theme, never <code>null</code>
	 */
	public static TenantTheme defaultTheme() {
		return defaultTheme(DEFAULT_TENANT_ID);
	}

	/**
	 * Creates a theme carrying nothing but a company name.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @param displayName the company name printed on the document, not <code>null</code>
	 * @return a new theme
	 */
	public static TenantTheme of(String tenantId, String displayName) {
		return builder(tenantId).displayName(displayName).build();
	}

	/**
	 * Parses a CSS hex color such as {@code "#F58220"}, {@code "F58220"} or {@code "#f82"}.
	 * @param hex the hex string, not <code>null</code>
	 * @return the parsed color, never <code>null</code>
	 * @throws IllegalArgumentException if the string is not a valid 3 or 6 digit hex color
	 */
	public static Color color(String hex) {
		Objects.requireNonNull(hex, "Hex color must not be null");
		String value = hex.startsWith("#") ? hex.substring(1) : hex;
		if (value.length() == 3) {
			// expand the CSS shorthand: "f82" means "ff8822"
			StringBuilder expanded = new StringBuilder(6);
			for (int i = 0; i < 3; i++) {
				expanded.append(value.charAt(i)).append(value.charAt(i));
			}
			value = expanded.toString();
		}
		if (value.length() != 6) {
			throw new IllegalArgumentException("Not a 3 or 6 digit hex color: '" + hex + "'");
		}
		try {
			return new Color(Integer.parseInt(value, 16));
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("Not a valid hex color: '" + hex + "'", e);
		}
	}

	/**
	 * Gets a builder for a new theme.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return a new builder
	 */
	public static Builder builder(String tenantId) {
		return new Builder(tenantId);
	}

	/**
	 * Gets a builder for a new theme, loading the logo from the classpath.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @param classpathLogo absolute classpath location of the logo, not <code>null</code>
	 * @return a new builder, with the logo set when the resource could be found
	 */
	public static Builder builder(String tenantId, String classpathLogo) {
		return new Builder(tenantId).logoFromClasspath(classpathLogo);
	}

	private static String guessMime(String path) {
		String lower = path.toLowerCase(Locale.ROOT);
		if (lower.endsWith(".png")) {
			return "image/png";
		}
		if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
			return "image/jpeg";
		}
		if (lower.endsWith(".gif")) {
			return "image/gif";
		}
		return "application/octet-stream";
	}

	/*
	 * Records derive equals/hashCode from reference identity for array components, which makes two
	 * themes carrying identical logos unequal. Both are overridden to compare the bytes instead.
	 */

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof TenantTheme other)) {
			return false;
		}
		return Objects.equals(tenantId, other.tenantId) && Objects.equals(displayName, other.displayName)
				&& Objects.equals(tagline, other.tagline) && Objects.equals(primaryColor, other.primaryColor)
				&& Objects.equals(accentColor, other.accentColor) && Objects.equals(textColor, other.textColor)
				&& Objects.equals(mutedColor, other.mutedColor) && Arrays.equals(logoBytes, other.logoBytes)
				&& Objects.equals(logoMime, other.logoMime) && Objects.equals(fonts, other.fonts);
	}

	@Override
	public int hashCode() {
		return 31 * Objects.hash(tenantId, displayName, tagline, primaryColor, accentColor, textColor, mutedColor,
				logoMime, fonts) + Arrays.hashCode(logoBytes);
	}

	@Override
	public String toString() {
		return "TenantTheme[tenantId=" + tenantId + ", displayName=" + displayName + ", hasLogo=" + hasLogo() + "]";
	}

	/**
	 * Fluent builder for {@link TenantTheme} instances.
	 *
	 * @since 12.0.1
	 */
	public static final class Builder {

		private final String tenantId;
		private String displayName = "My Company";
		private String tagline = "";
		private Color primaryColor = DEFAULT_PRIMARY;
		private Color accentColor = DEFAULT_ACCENT;
		private Color textColor = DEFAULT_PRIMARY;
		private Color mutedColor = DEFAULT_MUTED;
		private byte[] logoBytes;
		private String logoMime;
		private FontPair fonts = FontPair.DEFAULT;

		private Builder(String tenantId) {
			if (tenantId == null || tenantId.isBlank()) {
				throw new IllegalArgumentException("Tenant id must not be null or blank");
			}
			this.tenantId = tenantId;
		}

		/**
		 * Sets the company name printed on the document.
		 * @param displayName the display name
		 * @return this builder
		 */
		public Builder displayName(String displayName) {
			this.displayName = displayName;
			return this;
		}

		/**
		 * Sets the strapline printed under the company name.
		 * @param tagline the tagline
		 * @return this builder
		 */
		public Builder tagline(String tagline) {
			this.tagline = tagline;
			return this;
		}

		/**
		 * Sets the primary brand color.
		 * @param primaryColor the primary color
		 * @return this builder
		 */
		public Builder primaryColor(Color primaryColor) {
			this.primaryColor = primaryColor;
			return this;
		}

		/**
		 * Sets the primary brand color from a CSS hex string.
		 * @param hex the color as {@code "#RRGGBB"} or {@code "RGB"}, not <code>null</code>
		 * @return this builder
		 */
		public Builder primaryColor(String hex) {
			return primaryColor(color(hex));
		}

		/**
		 * Sets the accent color used for rules, bands and table headers.
		 * @param accentColor the accent color
		 * @return this builder
		 */
		public Builder accentColor(Color accentColor) {
			this.accentColor = accentColor;
			return this;
		}

		/**
		 * Sets the accent color from a CSS hex string.
		 * @param hex the color as {@code "#RRGGBB"} or {@code "RGB"}, not <code>null</code>
		 * @return this builder
		 */
		public Builder accentColor(String hex) {
			return accentColor(color(hex));
		}

		/**
		 * Sets the primary and accent colors in one call, from CSS hex strings.
		 * @param primaryHex the primary color as {@code "#RRGGBB"}, not <code>null</code>
		 * @param accentHex the accent color as {@code "#RRGGBB"}, not <code>null</code>
		 * @return this builder
		 */
		public Builder brandColors(String primaryHex, String accentHex) {
			return primaryColor(primaryHex).accentColor(accentHex);
		}

		/**
		 * Sets the body text color.
		 * @param textColor the text color
		 * @return this builder
		 */
		public Builder textColor(Color textColor) {
			this.textColor = textColor;
			return this;
		}

		/**
		 * Sets the body text color from a CSS hex string.
		 * @param hex the color as {@code "#RRGGBB"} or {@code "RGB"}, not <code>null</code>
		 * @return this builder
		 */
		public Builder textColor(String hex) {
			return textColor(color(hex));
		}

		/**
		 * Sets the secondary text color.
		 * @param mutedColor the muted color
		 * @return this builder
		 */
		public Builder mutedColor(Color mutedColor) {
			this.mutedColor = mutedColor;
			return this;
		}

		/**
		 * Sets the secondary text color from a CSS hex string.
		 * @param hex the color as {@code "#RRGGBB"} or {@code "RGB"}, not <code>null</code>
		 * @return this builder
		 */
		public Builder mutedColor(String hex) {
			return mutedColor(color(hex));
		}

		/**
		 * Sets the embedded font pair.
		 * @param fonts the font pair
		 * @return this builder
		 */
		public Builder fonts(FontPair fonts) {
			this.fonts = fonts;
			return this;
		}

		/**
		 * Sets the embedded font pair from two TTF locations.
		 * @param regularFont the regular face location, may be <code>null</code> for Helvetica
		 * @param boldFont the bold face location, may be <code>null</code> for Helvetica
		 * @return this builder
		 */
		public Builder fonts(String regularFont, String boldFont) {
			return fonts(new FontPair(regularFont, boldFont));
		}

		/**
		 * Sets the logo from raw image bytes.
		 * @param logoBytes the logo image bytes, may be <code>null</code> for no logo
		 * @param mime the logo MIME type, may be <code>null</code>
		 * @return this builder
		 */
		public Builder logo(byte[] logoBytes, String mime) {
			this.logoBytes = (logoBytes == null) ? null : logoBytes.clone();
			this.logoMime = mime;
			return this;
		}

		/**
		 * Sets the logo by reading an absolute classpath resource. Does nothing when the resource
		 * cannot be found, so that a missing asset never breaks a render.
		 * @param classpathLocation the absolute classpath location, not <code>null</code>
		 * @return this builder
		 */
		public Builder logoFromClasspath(String classpathLocation) {
			Objects.requireNonNull(classpathLocation, "Classpath logo location must not be null");
			try (InputStream is = TenantTheme.class.getResourceAsStream(classpathLocation)) {
				if (is != null) {
					logoFromStream(is, guessMime(classpathLocation));
				}
			} catch (IOException e) {
				throw new UncheckedIOException("Failed to load logo: " + classpathLocation, e);
			}
			return this;
		}

		/**
		 * Sets the logo by fully reading the given stream. The stream is always closed.
		 * @param is the logo image stream, not <code>null</code>
		 * @param mime the logo MIME type
		 * @return this builder
		 */
		public Builder logoFromStream(InputStream is, String mime) {
			Objects.requireNonNull(is, "Logo stream must not be null");
			try (InputStream input = is) {
				this.logoBytes = input.readAllBytes();
				this.logoMime = mime;
			} catch (IOException e) {
				throw new UncheckedIOException("Failed to read logo stream", e);
			}
			return this;
		}

		/**
		 * Builds the theme.
		 * @return a new immutable {@link TenantTheme}
		 */
		public TenantTheme build() {
			return new TenantTheme(tenantId, displayName, tagline, primaryColor, accentColor, textColor, mutedColor,
					logoBytes, logoMime, fonts);
		}
	}
}
