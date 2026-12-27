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
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.DivConfigurator;
import com.holonplatform.vaadin.flow.components.builders.LabelBuilder;
import com.holonplatform.vaadin.flow.components.builders.LabelConfigurator;
import com.holonplatform.vaadin.flow.components.builders.LabelConfigurator.BaseLabelConfigurator;
import com.holonplatform.vaadin.flow.components.support.Unit;
import com.holonplatform.vaadin.flow.test.util.LocalizationTestUtils;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.HtmlComponent;
import com.vaadin.flow.component.html.*;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

public class TestLabel {

	@Test
	public void testConfigurator() {

		final Div div = new Div();

		BaseLabelConfigurator<Div> cfg = LabelConfigurator.configure(div);
		assertNotNull(cfg);

		cfg.id("testid");
		assertTrue(div.getId().isPresent());
		assertEquals("testid", div.getId().get());

		@SuppressWarnings("rawtypes")
		DivConfigurator divConfigurator = Components.configure(div);
		assertNotNull(divConfigurator);

		divConfigurator.id("testid");
		assertTrue(div.getId().isPresent());
		assertEquals("testid", div.getId().get());
	}

	@Test
	public void testBuilder() {

		LabelBuilder<?> builder = LabelBuilder.span();
		assertNotNull(builder);
		HtmlComponent label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof Span);

		builder = LabelBuilder.div();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof Div);

		builder = LabelBuilder.paragraph();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof Paragraph);

		builder = LabelBuilder.h1();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof H1);

		builder = LabelBuilder.h2();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof H2);

		builder = LabelBuilder.h3();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof H3);

		builder = LabelBuilder.h4();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof H4);

		builder = LabelBuilder.h5();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof H5);

		builder = LabelBuilder.h6();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);
		assertTrue(label instanceof H6);

		builder = Components.label();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.divLabel();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.paragraph();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.h1();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.h2();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.h3();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.h4();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.h5();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

		builder = Components.h6();
		assertNotNull(builder);
		label = builder.build();
		assertNotNull(label);

	}

	@Test
	public void testComponent() {

		Div label = LabelBuilder.div().id("testid").build();
		assertTrue(label.getId().isPresent());
		assertEquals("testid", label.getId().get());

		label = LabelBuilder.div().build();
		assertTrue(label.isVisible());

		label = LabelBuilder.div().visible(true).build();
		assertTrue(label.isVisible());

		label = LabelBuilder.div().visible(false).build();
		assertFalse(label.isVisible());

		label = LabelBuilder.div().hidden().build();
		assertFalse(label.isVisible());

		final AtomicBoolean attached = new AtomicBoolean(false);

		label = LabelBuilder.div().withAttachListener(e -> {
			attached.set(true);
		}).build();

		ComponentUtil.onComponentAttach(label, true);
		assertTrue(attached.get());

		final AtomicBoolean detached = new AtomicBoolean(false);

		label = LabelBuilder.div().withDetachListener(e -> {
			detached.set(true);
		}).build();

		ComponentUtil.onComponentDetach(label);
		assertTrue(detached.get());
	}

	@Test
	public void testStyles() {

		Div label = LabelBuilder.div().styleName(CssClasses.CLASS_TEST).build();
		assertNotNull(label);

		assertTrue(label.getClassNames().contains(CssClasses.CLASS_TEST));

		label = LabelBuilder.div().styleName(CssClasses.CLASS_TEST1).styleName(CssClasses.CLASS_TEST2).build();
		assertTrue(label.getClassNames().contains(CssClasses.CLASS_TEST1));
		assertTrue(label.getClassNames().contains(CssClasses.CLASS_TEST2));

		label = LabelBuilder.div().styleNames(CssClasses.CLASS_TEST).build();
		assertTrue(label.getClassNames().contains(CssClasses.CLASS_TEST));

		label = LabelBuilder.div().styleNames(CssClasses.CLASS_TEST1, CssClasses.CLASS_TEST2).build();
		assertTrue(label.getClassNames().contains(CssClasses.CLASS_TEST1));
		assertTrue(label.getClassNames().contains(CssClasses.CLASS_TEST2));

	}

	@Test
	public void testSize() {

		Div label = LabelBuilder.div().build();
		assertNull(label.getWidth());
		assertNull(label.getHeight());

		label = LabelBuilder.div().width("50em").build();
		assertEquals("50em", label.getWidth());

		label = LabelBuilder.div().width(50, Unit.EM).build();
		assertEquals("50em", label.getWidth());

		label = LabelBuilder.div().width(50.7f, Unit.EM).build();
		assertEquals("50.7em", label.getWidth());

		label = LabelBuilder.div().height("50em").build();
		assertEquals("50em", label.getHeight());

		label = LabelBuilder.div().height(50, Unit.EM).build();
		assertEquals("50em", label.getHeight());

		label = LabelBuilder.div().height(50.7f, Unit.EM).build();
		assertEquals("50.7em", label.getHeight());

		label = LabelBuilder.div().width("50%").height("100%").build();
		assertEquals("50%", label.getWidth());
		assertEquals("100%", label.getHeight());

		label = LabelBuilder.div().width("100px").widthUndefined().build();
		assertNull(label.getWidth());

		label = LabelBuilder.div().height("100px").heightUndefined().build();
		assertNull(label.getHeight());

		label = LabelBuilder.div().width("100px").height("100px").sizeUndefined().build();
		assertNull(label.getWidth());
		assertNull(label.getHeight());

		label = LabelBuilder.div().fullWidth().build();
		assertEquals("100%", label.getWidth());
		assertNull(label.getHeight());

		label = LabelBuilder.div().fullHeight().build();
		assertEquals("100%", label.getHeight());
		assertNull(label.getWidth());

		label = LabelBuilder.div().fullWidth().fullHeight().build();
		assertEquals("100%", label.getWidth());
		assertEquals("100%", label.getHeight());

		label = LabelBuilder.div().fullSize().build();
		assertEquals("100%", label.getWidth());
		assertEquals("100%", label.getHeight());

	}

	@Test
	public void testEnabled() {

		Div label = LabelBuilder.div().build();
		assertTrue(label.isEnabled());

		label = LabelBuilder.div().enabled(true).build();
		assertTrue(label.isEnabled());

		label = LabelBuilder.div().enabled(false).build();
		assertFalse(label.isEnabled());

		label = LabelBuilder.div().disabled().build();
		assertFalse(label.isEnabled());
	}

	@Test
	public void testText() {

		Div label = LabelBuilder.div().text(Localizable.builder().message("test").build()).build();
		assertEquals("test", label.getText());

		label = LabelBuilder.div().text("test").build();
		assertEquals("test", label.getText());

		label = LabelBuilder.div().text("test", "test.code").build();
		assertEquals("test", label.getText());

		label = LabelBuilder.div().text("test", "test.code", "arg").build();
		assertEquals("test", label.getText());

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().text(Localizable.builder().message("test").messageCode("test.code").build())
					.build();
			assertEquals("TestUS", label2.getText());
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().text("test", "test.code").build();
			assertEquals("TestUS", label2.getText());
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().deferLocalization().text("test", "test.code").build();
			assertEquals("test", label2.getText());
			ComponentUtil.onComponentAttach(label2, true);
			assertEquals("TestUS", label2.getText());
		});

	}

	@Test
	public void testDescription() {

		Div label = LabelBuilder.div().title(Localizable.builder().message("test").build()).build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().title("test").build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().title("test", "test.code").build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().title("test", "test.code", "arg").build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().description(Localizable.builder().message("test").build()).build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().description("test").build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().description("test", "test.code").build();
		assertEquals("test", label.getElement().getAttribute("title"));

		label = LabelBuilder.div().description("test", "test.code", "arg").build();
		assertEquals("test", label.getElement().getAttribute("title"));

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div()
					.title(Localizable.builder().message("test").messageCode("test.code").build()).build();
			assertEquals("TestUS", label2.getElement().getAttribute("title"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().title("test", "test.code").build();
			assertEquals("TestUS", label2.getElement().getAttribute("title"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().deferLocalization().title("test", "test.code").build();
			assertEquals("test", label2.getElement().getAttribute("title"));
			ComponentUtil.onComponentAttach(label2, true);
			assertEquals("TestUS", label2.getElement().getAttribute("title"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().withDeferredLocalization(true).text("test", "test.code")
					.title("test", "test.code").build();
			assertEquals("test", label2.getText());
			assertEquals("test", label2.getElement().getAttribute("title"));
			ComponentUtil.onComponentAttach(label2, true);
			assertEquals("TestUS", label2.getText());
			assertEquals("TestUS", label2.getElement().getAttribute("title"));
		});

	}

	@Test
	public void testHtmlText() {

		Div label = LabelBuilder.div().htmlText(Localizable.builder().message("test").build()).build();
		assertEquals("test", label.getElement().getProperty("innerHTML"));

		label = LabelBuilder.div().htmlText("test").build();
		assertEquals("test", label.getElement().getProperty("innerHTML"));

		label = LabelBuilder.div().htmlText("test", "test.code").build();
		assertEquals("test", label.getElement().getProperty("innerHTML"));

		label = LabelBuilder.div().htmlText("test", "test.code", "arg").build();
		assertEquals("test", label.getElement().getProperty("innerHTML"));

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div()
					.htmlText(Localizable.builder().message("test").messageCode("test.code").build()).build();
			assertEquals("TestUS", label2.getElement().getProperty("innerHTML"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().htmlText("test", "test.code").build();
			assertEquals("TestUS", label2.getElement().getProperty("innerHTML"));
		});

		LocalizationTestUtils.withTestLocalizationContext(() -> {
			Div label2 = LabelBuilder.div().deferLocalization().htmlText("test", "test.code").build();
			assertEquals("test", label2.getElement().getProperty("innerHTML"));
			ComponentUtil.onComponentAttach(label2, true);
			assertEquals("TestUS", label2.getElement().getProperty("innerHTML"));
		});

	}

}
