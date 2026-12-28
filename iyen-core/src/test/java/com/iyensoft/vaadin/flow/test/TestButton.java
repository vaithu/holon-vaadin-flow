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
package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator.BaseButtonConfigurator;
import com.holonplatform.vaadin.flow.components.support.Unit;
import com.holonplatform.vaadin.flow.test.util.LocalizationTestUtils;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

public class TestButton {

	@Test
	public void testConfigurator() {

		final Button button = new Button();

		BaseButtonConfigurator cfg = ButtonConfigurator.configure(button);
		assertNotNull(cfg);

		cfg.id("testid");
		assertTrue(button.getId().isPresent());
		assertEquals("testid", button.getId().get());

	}

	@Test
	public void testBuilder() {

		ButtonBuilder builder = ButtonBuilder.create();
		assertNotNull(builder);

		Button button = builder.build();
		assertNotNull(button);


	}

	@Test
	public void testComponent() {

		Button button = ButtonBuilder.create().id("testid").build();
		assertTrue(button.getId().isPresent());
		assertEquals("testid", button.getId().get());

		button = ButtonBuilder.create().build();
		assertTrue(button.isVisible());

		button = ButtonBuilder.create().visible(true).build();
		assertTrue(button.isVisible());

		button = ButtonBuilder.create().visible(false).build();
		assertFalse(button.isVisible());

		button = ButtonBuilder.create().hidden().build();
		assertFalse(button.isVisible());

		final AtomicBoolean attached = new AtomicBoolean(false);

		button = ButtonBuilder.create().withAttachListener(e -> {
			attached.set(true);
		}).build();

		ComponentUtil.onComponentAttach(button, true);
		assertTrue(attached.get());

		final AtomicBoolean detached = new AtomicBoolean(false);

		button = ButtonBuilder.create().withDetachListener(e -> {
			detached.set(true);
		}).build();

		ComponentUtil.onComponentDetach(button);
		assertTrue(detached.get());
	}

	@Test
	public void testStyles() {

		Button button = ButtonBuilder.create().styleName(CssClasses.CLASS_TEST).build();
		assertNotNull(button);

		assertTrue(button.getClassNames().contains(CssClasses.CLASS_TEST));

		button = ButtonBuilder.create().styleName(CssClasses.CLASS_TEST1).styleName(CssClasses.CLASS_TEST2).build();
		assertTrue(button.getClassNames().contains(CssClasses.CLASS_TEST1));
		assertTrue(button.getClassNames().contains(CssClasses.CLASS_TEST2));

		button = ButtonBuilder.create().styleNames(CssClasses.CLASS_TEST).build();
		assertTrue(button.getClassNames().contains(CssClasses.CLASS_TEST));

		button = ButtonBuilder.create().styleNames(CssClasses.CLASS_TEST1, CssClasses.CLASS_TEST2).build();
		assertTrue(button.getClassNames().contains(CssClasses.CLASS_TEST1));
		assertTrue(button.getClassNames().contains(CssClasses.CLASS_TEST2));

	}

	@Test
	public void testSize() {

		Button button = ButtonBuilder.create().build();
		assertNull(button.getWidth());
		assertNull(button.getHeight());

		button = ButtonBuilder.create().width("50em").build();
		assertEquals("50em", button.getWidth());

		button = ButtonBuilder.create().width(50, Unit.EM).build();
		assertEquals("50em", button.getWidth());

		button = ButtonBuilder.create().width(50.7f, Unit.EM).build();
		assertEquals("50.7em", button.getWidth());

		button = ButtonBuilder.create().height("50em").build();
		assertEquals("50em", button.getHeight());

		button = ButtonBuilder.create().height(50, Unit.EM).build();
		assertEquals("50em", button.getHeight());

		button = ButtonBuilder.create().height(50.7f, Unit.EM).build();
		assertEquals("50.7em", button.getHeight());

		button = ButtonBuilder.create().width("50%").height("100%").build();
		assertEquals("50%", button.getWidth());
		assertEquals("100%", button.getHeight());

		button = ButtonBuilder.create().width("100px").widthUndefined().build();
		assertNull(button.getWidth());

		button = ButtonBuilder.create().height("100px").heightUndefined().build();
		assertNull(button.getHeight());

		button = ButtonBuilder.create().width("100px").height("100px").sizeUndefined().build();
		assertNull(button.getWidth());
		assertNull(button.getHeight());

		button = ButtonBuilder.create().fullWidth().build();
		assertEquals("100%", button.getWidth());
		assertNull(button.getHeight());

		button = ButtonBuilder.create().fullHeight().build();
		assertEquals("100%", button.getHeight());
		assertNull(button.getWidth());

		button = ButtonBuilder.create().fullWidth().fullHeight().build();
		assertEquals("100%", button.getWidth());
		assertEquals("100%", button.getHeight());

		button = ButtonBuilder.create().fullSize().build();
		assertEquals("100%", button.getWidth());
		assertEquals("100%", button.getHeight());

	}

	@Test
	public void testEnabled() {

		Button button = ButtonBuilder.create().build();
		assertTrue(button.isEnabled());

		button = ButtonBuilder.create().enabled(true).build();
		assertTrue(button.isEnabled());

		button = ButtonBuilder.create().enabled(false).build();
		assertFalse(button.isEnabled());

		button = ButtonBuilder.create().disabled().build();
		assertFalse(button.isEnabled());
	}

	@Test
	public void testIcon() {

		Button button = ButtonBuilder.create().icon(LucideIcon.ASTERISK).build();
		assertNotNull(button.getIcon());
		assertTrue(button.getIcon() instanceof SvgIcon);

		button = ButtonBuilder.create().icon(LucideIcon.ASTERISK.create()).build();
		assertNotNull(button.getIcon());
		assertTrue(button.getIcon() instanceof SvgIcon);

		button = ButtonBuilder.create().icon("custom", "asterisk").build();
		assertNotNull(button.getIcon());
		assertTrue(button.getIcon() instanceof Icon);

		button = ButtonBuilder.create().icon(new Icon("custom", "asterisk")).build();
		assertNotNull(button.getIcon());
		assertTrue(button.getIcon() instanceof Icon);

		button = ButtonBuilder.create().iconConfigurator(LucideIcon.ASTERISK).size("20px").styleName(CssClasses.CLASS_TEST)
				.color("green").add().build();
		assertNotNull(button.getIcon());
		assertTrue(button.getIcon() instanceof SvgIcon);

		SvgIcon icon = (SvgIcon) button.getIcon();
		assertEquals("20px", icon.getStyle().get("--configured-icon-size"));
		assertTrue(icon.getClassNames().contains(CssClasses.CLASS_CONFIGURED_ICON));
//		assertEquals("green", icon.getStyle().get("fill"));
		assertTrue(icon.getClassNames().contains(CssClasses.CLASS_TEST));

		button = ButtonBuilder.create().iconConfigurator(new Icon("custom", "asterisk")).size("20px")
				.styleName(CssClasses.CLASS_TEST).color("green").add().build();
		assertNotNull(button.getIcon());
		assertTrue(button.getIcon() instanceof Icon);

		Icon iicon = (Icon) button.getIcon();
		assertEquals("20px", iicon.getStyle().get("--configured-icon-size"));
		assertTrue(iicon.getClassNames().contains(CssClasses.CLASS_CONFIGURED_ICON));
//		assertEquals("green", iicon.getStyle().get(ElementConstants.STYLE_COLOR));
		assertTrue(iicon.getClassNames().contains(CssClasses.CLASS_TEST));

		button = ButtonBuilder.create().icon(LucideIcon.ASTERISK).build();
		assertFalse(button.isIconAfterText());

		button = ButtonBuilder.create().icon(LucideIcon.ASTERISK).iconAfterText(false).build();
		assertFalse(button.isIconAfterText());

		button = ButtonBuilder.create().icon(LucideIcon.ASTERISK).iconAfterText(true).build();
		assertTrue(button.isIconAfterText());

	}

	@Test
	public void testText() {

		Button button = ButtonBuilder.create().text(Localizable.builder().message("test").build()).build();
		assertEquals("test", button.getText());

		button = ButtonBuilder.create().text("test").build();
		assertEquals("test", button.getText());

		button = ButtonBuilder.create().text("test", "test.code").build();
		assertEquals("test", button.getText());

		button = ButtonBuilder.create().text("test", "test.code", "arg").build();
		assertEquals("test", button.getText());

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create()
					.text(Localizable.builder().message("test").messageCode("test.code").build()).build();
			assertEquals("TestUS", button2.getText());
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create().text("test", "test.code").build();
			assertEquals("TestUS", button2.getText());
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create().deferLocalization().text("test", "test.code").build();
			assertEquals("test", button2.getText());
			ComponentUtil.onComponentAttach(button2, true);
			assertEquals("TestUS", button2.getText());
		});

	}

	@Test
	public void testDescription() {

		Button button = ButtonBuilder.create().title(Localizable.builder().message("test").build()).build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().title("test").build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().title("test", "test.code").build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().title("test", "test.code", "arg").build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().description(Localizable.builder().message("test").build()).build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().description("test").build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().description("test", "test.code").build();
		assertEquals("test", button.getElement().getAttribute("title"));

		button = ButtonBuilder.create().description("test", "test.code", "arg").build();
		assertEquals("test", button.getElement().getAttribute("title"));

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create()
					.title(Localizable.builder().message("test").messageCode("test.code").build()).build();
			assertEquals("TestUS", button2.getElement().getAttribute("title"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create().title("test", "test.code").build();
			assertEquals("TestUS", button2.getElement().getAttribute("title"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create().deferLocalization().title("test", "test.code").build();
			assertEquals("test", button2.getElement().getAttribute("title"));
			ComponentUtil.onComponentAttach(button2, true);
			assertEquals("TestUS", button2.getElement().getAttribute("title"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button button2 = ButtonBuilder.create().withDeferredLocalization(true).text("test", "test.code")
					.title("test", "test.code").build();
			assertEquals("test", button2.getText());
			assertEquals("test", button2.getElement().getAttribute("title"));
			ComponentUtil.onComponentAttach(button2, true);
			assertEquals("TestUS", button2.getText());
			assertEquals("TestUS", button2.getElement().getAttribute("title"));
		});

	}

	@Test
	public void testAriaLabel() {

		Button button = ButtonBuilder.create().ariaLabel("Action button").build();
		assertEquals("Action button", button.getElement().getAttribute("aria-label"));

		button = ButtonBuilder.create().ariaLabelledBy("action-button-label").build();
		assertEquals("action-button-label", button.getElement().getAttribute("aria-labelledby"));

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button localized = ButtonBuilder.create()
					.ariaLabel(Localizable.builder().message("test").messageCode("test.code").build()).build();
			assertEquals("TestUS", localized.getElement().getAttribute("aria-label"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Button localized = ButtonBuilder.create().deferLocalization()
					.ariaLabel(Localizable.builder().message("test").messageCode("test.code").build()).build();
			assertEquals("test", localized.getElement().getAttribute("aria-label"));
			ComponentUtil.onComponentAttach(localized, true);
			assertEquals("TestUS", localized.getElement().getAttribute("aria-label"));
		});

	}

	@Test
	public void testFocus() {

		Button button = ButtonBuilder.create().tabIndex(77).build();
		assertEquals(77, button.getTabIndex());

		button = ButtonBuilder.create().autofocus(false).build();
		assertFalse(button.isAutofocus());

		button = ButtonBuilder.create().autofocus(true).build();
		assertTrue(button.isAutofocus());

		button = ButtonBuilder.create().autofocus().build();
		assertTrue(button.isAutofocus());

	}

}
