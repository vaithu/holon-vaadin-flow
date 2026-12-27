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
package com.holonplatform.vaadin.flow.examples;

import java.util.Optional;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Components;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.formlayout.FormLayout.ResponsiveStep;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.H5;
import com.vaadin.flow.component.html.H6;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;

@SuppressWarnings("unused")
public class ExampleComponents {

	public void builders1() {
		// tag::builders1[]
		Div label = Components.label() // <1>
				.text("Label text") // <2>
				.width("200px") // <3>
				.build();

		Button button = Components.button() // <4>
				.text("Button text") // <5>
				.width("200px") // <6>
				.build();
		// end::builders1[]
	}

	public void button() {
		// tag::button[]
		Button button = Components.button() // <1>
				.text("Button text") // <2>
				.text("Default text", "message.code") // <3>
				.description("The description") // <4>
				.fullWidth() // <5>
				.styleName("my-style") // <6>
				.withThemeVariants(ButtonVariant.PRIMARY) // <7>
				.icon(LucideIcon.CHECK) // <8>
				.disableOnClick() // <9>
				.onClick(event -> { // <10>
					// do something
				}).build();

		button = Components.button("Button text", e -> {
			/* do something */ }); // <11>
		// end::button[]
	}

	public void label1() {
		// tag::label1[]
		Div label = Components.label() // <1>
				.text("Label text") // <2>
				.text("Default text", "message.code") // <3>
				.description("The description") // <4>
				.fullWidth() // <5>
				.styleName("my-style") // <6>
				.build();
		// end::label1[]
	}

	public void label2() {
		// tag::label2[]
		Paragraph p = Components.paragraph().text("text").build(); // <1>
		Span span = Components.span().text("text").build(); // <2>
		H1 h1 = Components.h1().text("text").build(); // <3>
		H2 h2 = Components.h2().text("text").build(); // <4>
		H3 h3 = Components.h3().text("text").build(); // <5>
		H4 h4 = Components.h4().text("text").build(); // <6>
		H5 h5 = Components.h5().text("text").build(); // <7>
		H6 h6 = Components.h6().text("text").build(); // <8>
		// end::label2[]
	}

	public void layouts() {
		final Div myComponent1 = Components.label().build();
		// tag::layouts[]
		Layout verticalLayout = Components.layout() // <1>
				.vertical() // <2>
				.spacing() // <3>
				.styleName(CssClasses.CLASS_UI_WIDTH_FULL)
				.add(myComponent1) // <4>
				.build();

		Layout horizontalLayout = Components.layout() // <5>
				.horizontal() // <6>
				.add(myComponent1) // <7>
				.build();

		FormLayout formLayout = Components.formLayout() // <8>
				.add(myComponent1) // <9>
				.withFormItem(myComponent1, "Label 1") // <10>
				.responsiveSteps(new ResponsiveStep("100px", 2)) // <11>
				.build();
		// end::layouts[]
	}

	public void ctxmenu() {
		final Div myComponent = Components.label().build();
		final Div itemComponent = Components.label().build();
		// tag::ctxmenu[]
		Components.contextMenu() // <1>
				.withItem("Item 1").onClick(e -> {
					// do something
				}).add() // <2>
				.withItem("Item 2", "message.code").disabled().add() // <3>
				.withItem(itemComponent).add() // <4>
				.withOpenedChangeListener(e -> { // <5>
					e.isOpened();
				}).build(myComponent); // <6>
		// end::ctxmenu[]
	}

	public void configurators() {
		final Div myComponent = Components.label().build();
		// tag::configurators[]
		Button btn = new Button();

		Components.configure(btn).text("Default text", "message.code"); // <1>

		Layout vl = Components.layout().vertical().styleName(CssClasses.CLASS_UI_WIDTH_FULL)
				.add(myComponent).build(); // <2>
		// end::configurators[]
	}

	public void hascomponent() {
		// tag::hascomponent[]
		Input<String> input = Input.string().build(); // <1>

		Layout layout = Components.layout().vertical().styleName(CssClasses.CLASS_UI_WIDTH_FULL).build();
		layout.add(input.getComponent()); // <2>
		// end::hascomponent[]
	}

	public void hascomponent2() {
		// tag::hascomponent2[]
		Input<String> input = Input.string().build(); // <1>

		input.hasEnabled().ifPresent(e -> e.setEnabled(false)); // <2>
		input.hasSize().ifPresent(s -> s.setSizeFull()); // <3>
		input.hasStyle().ifPresent(s -> s.addClassName("my-style")); // <4>
		input.hasLabel().ifPresent(l -> l.setLabel("My label")); // <5>
		// end::hascomponent2[]
	}

	public void valueholder1() {
		// tag::valueholder1[]
		Input<String> input = Input.string().build(); // <1>

		input.setValue("String value"); // <2>
		String value = input.getValue(); // <3>
		Optional<String> optionalValue = input.getValueIfPresent(); // <4>

		boolean empty = input.isEmpty(); // <5>
		input.clear(); // <6>
		// end::valueholder1[]
	}

	public void valueholder2() {
		// tag::valueholder2[]
		Input<String> input = Input.string().build(); // <1>

		input.addValueChangeListener(event -> { // <2>
			String oldValue = event.getOldValue(); // <3>
			String newValue = event.getValue(); // <4>
			boolean byUser = event.isUserOriginated(); // <5>
		});
		// end::valueholder2[]
	}

}
