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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Document;

import com.holonplatform.vaadin.flow.pdf.generator.document.BusinessDocument;
import com.holonplatform.vaadin.flow.pdf.generator.layout.Documents;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * Tests that gallery previews are recoloured to match the tenant theme, so a picker never shows a
 * palette the generator will not actually produce.
 */
class TemplatePreviewTest {

	private static final String LUMEN_INDIGO = "#6366F1";
	private static final String PACKAGED_ORANGE = "#f58220";

	private static String preview(String templateId, TenantTheme theme) {
		PdfTemplate<BusinessDocument> template = Documents.<BusinessDocument>templates().resolve(templateId).orElseThrow();
		return new String(template.preview(theme), StandardCharsets.UTF_8);
	}

	private static TenantTheme themeWithAccent(String accentHex) {
		return TenantTheme.builder("lumen", "Lumen").accentColor(accentHex).build();
	}

	@Test
	@DisplayName("a themed preview adopts the tenant accent colour")
	void themedPreviewUsesTenantAccent() {
		String svg = preview("modern", themeWithAccent(LUMEN_INDIGO));

		assertTrue(svg.contains(".accent-bg { fill: #6366f1; }"), "accent fill should follow the theme");
		assertTrue(svg.contains(".accent-stroke { stroke: #6366f1; }"), "accent stroke should follow the theme");
		assertFalse(svg.contains(PACKAGED_ORANGE), "the packaged accent should be gone");
	}

	@Test
	@DisplayName("every themeable layout follows the tenant accent")
	void allThemeableLayoutsFollowTheAccent() {
		TenantTheme theme = themeWithAccent(LUMEN_INDIGO);
		for (String id : new String[] { "modern", "bold", "classic" }) {
			assertTrue(preview(id, theme).contains("#6366f1"), id + " preview should be re-tinted");
		}
	}

	@Test
	@DisplayName("text drawn on the accent stays legible")
	void accentTextContrastsWithTheAccent() {
		assertTrue(preview("bold", themeWithAccent("#111111")).contains(".accent-fg { fill: #ffffff; }"),
				"a dark accent needs light text");
		assertTrue(preview("bold", themeWithAccent("#FFEE88")).contains(".accent-fg { fill: #141414; }"),
				"a light accent needs dark text");
	}

	@Test
	@DisplayName("a theme-independent layout is left exactly as packaged")
	void monochromeLayoutIsNotRetinted() {
		assertEquals(preview("minimal", null), preview("minimal", themeWithAccent(LUMEN_INDIGO)),
				"the monochrome layout renders the same for every tenant");
	}

	@Test
	@DisplayName("a null theme returns the packaged palette")
	void nullThemeReturnsPackagedAsset() {
		assertTrue(preview("modern", null).contains(PACKAGED_ORANGE));
	}

	@Test
	@DisplayName("a missing preview asset degrades to an empty image")
	void missingAssetDegradesGracefully() {
		PdfTemplate<BusinessDocument> broken = new PdfTemplate<>() {

			@Override
			public String id() {
				return "broken";
			}

			@Override
			public String displayName() {
				return "Broken";
			}

			@Override
			public String description() {
				return "No packaged preview";
			}

			@Override
			public String previewAsset() {
				return "/does/not/exist.svg";
			}

			@Override
			public void render(Document document, RenderContext<BusinessDocument> context) {
				// not exercised
			}
		};

		String svg = new String(broken.preview(themeWithAccent(LUMEN_INDIGO)), StandardCharsets.UTF_8);
		assertTrue(svg.contains("<svg"), "a placeholder image keeps the gallery laid out");
	}
}
