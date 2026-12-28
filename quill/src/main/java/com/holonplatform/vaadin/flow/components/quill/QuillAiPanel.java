package com.holonplatform.vaadin.flow.components.quill;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.jsoup.Jsoup;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;

/**
 * "Help me write" panel for a {@link QuillEditor}. The user types what they want to say, the {@link AiWriter}
 * produces polished text, shown as a preview that can be inserted into the editor or discarded. The model output
 * is never put in the editor without the user's confirmation, and it is sanitised before it is displayed.
 */
public class QuillAiPanel extends Layout {

	private final QuillEditor target;
	private final AiWriter writer;
	private final TextArea instruction = new TextArea("What do you want to say?");
	private final Select<AiWriter.Mode> mode = new Select<>();
	private final Button generate = new Button("Write with AI");
	private final Span status = new Span();
	private final Div preview = new Div();
	private final Button insert = new Button("Insert");
	private final Button discard = new Button("Discard");
	private final Layout resultActions = LayoutBuilder.create(insert, discard).horizontal().spacing().build();
	private String generated = "";

	public QuillAiPanel(QuillEditor target, AiWriter writer) {
		this.target = Objects.requireNonNull(target);
		this.writer = Objects.requireNonNull(writer);
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(CssClasses.CLASS_UI_WIDTH_FULL);

		instruction.setWidthFull();
		instruction.setMinHeight("90px");
		instruction.setPlaceholder("Rough notes are fine, e.g. tell Bob the delivery slips to Friday and apologise");

		mode.setLabel("Action");
		mode.setItems(AiWriter.Mode.values());
		mode.setItemLabelGenerator(AiWriter.Mode::getLabel);
		mode.setValue(AiWriter.Mode.DRAFT);

		generate.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		generate.addClickListener(e -> generate());
		var actions = LayoutBuilder.create(mode, generate).horizontal().spacing().alignItems(AlignItems.END).build();

		preview.addClassName("ql-editor");
		preview.setWidthFull();
		insert.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		insert.addClickListener(e -> {
			target.setValue(generated);
			clearResult();
		});
		discard.addClickListener(e -> clearResult());
		clearResult();

		add(instruction, actions, status, preview, resultActions);
	}

	private void generate() {
		var ui = getUI().orElse(null);
		if (ui == null) {
			return;
		}
		var op = mode.getValue();
		var text = instruction.getValue();
		if (op == AiWriter.Mode.DRAFT && text.isBlank()) {
			instruction.setInvalid(true);
			instruction.setErrorMessage("Tell the assistant what to write");
			return;
		}
		instruction.setInvalid(false);
		var current = target.getValue();
		generate.setEnabled(false);
		status.setText("Writing...");
		clearPreviewOnly();

		CompletableFuture.supplyAsync(() -> {
			try {
				return writer.write(text, current, op);
			} catch (Exception ex) {
				throw new IllegalStateException(ex.getMessage() == null ? ex.toString() : ex.getMessage(), ex);
			}
		}).whenComplete((html, error) -> ui.access(() -> {
			generate.setEnabled(true);
			if (error != null) {
				var cause = error.getCause() != null ? error.getCause() : error;
				status.setText("AI request failed: " + cause.getMessage());
				return;
			}
			generated = QuillHtml.sanitize(html);
			if (Jsoup.parse(generated).text().isBlank()) {
				status.setText("The model returned nothing. Try again.");
				return;
			}
			status.setText("Review the suggestion, then insert it into the editor.");
			preview.getElement().setProperty("innerHTML", generated);
			preview.setVisible(true);
			resultActions.setVisible(true);
		}));
	}

	private void clearPreviewOnly() {
		preview.setVisible(false);
		resultActions.setVisible(false);
	}

	private void clearResult() {
		generated = "";
		clearPreviewOnly();
		status.setText("");
	}

}
