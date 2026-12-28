package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.ArrayList;
import java.util.List;

import org.jsoup.Jsoup;

import com.holonplatform.vaadin.flow.components.quill.QuillAiPanel;
import com.holonplatform.vaadin.flow.components.quill.QuillEditor;
import com.holonplatform.vaadin.flow.components.quill.QuillHtml;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Demo page for the {@link QuillEditor} component (Quill 2, BSD-3-Clause, bundled, no CDN).
 *
 * <ol>
 * <li>Live editor: every pause in typing reaches the server, which re-renders a sanitised preview and statistics</li>
 * <li>Toolbar presets and read-only mode</li>
 * <li>Binder integration with validation, saving rich notes</li>
 * </ol>
 */
@PageTitle("Quill - Holon Demo")
@Route(value = "quill", layout = DemoMainLayout.class)
public class QuillDemoView extends Div {

	private static final String MEETING = "<h2>Weekly sync</h2><p>Attendees: <strong>Ana</strong>, <em>Luis</em>, "
			+ "<u>Mei</u></p><ol><li>Review last week</li><li>Plan the release</li></ol>"
			+ "<blockquote>Ship small, ship often.</blockquote>";
	private static final String RELEASE = "<h1>Version 2.0</h1><p>We are happy to announce a <strong>new "
			+ "editor</strong> with:</p><ul><li>Headings and lists</li><li>Colors and alignment</li>"
			+ "<li>Server-side value binding</li></ul><p style=\"text-align: center\">Thank you!</p>";

	public QuillDemoView() {
		addClassName(CssClasses.CLASS_APP_VIEW);

		var desc = new Paragraph("QuillEditor is a regular Vaadin field: its value is an HTML string, so it works "
				+ "with value change listeners and Binder. Type below and watch the server react in real time. "
				+ "The HTML is produced by the browser, so the demo sanitises it before rendering it.");

		var examples = Responsive.flex().column().gapL().build();
		examples.add(featuresExample(), aiExample(), liveExample(), presetsExample(), binderExample());

		add(new H1("Quill rich text editor"), desc, examples);
	}

	// 0. AI email reply (local Ollama)

	private DemoExample aiExample() {
		var original = new Div();
		original.addClassName(CssClasses.CLASS_RDIV_CARD);
		original.getElement().setProperty("innerHTML",
				"<strong>From:</strong> Bob Smith<br><strong>Subject:</strong> Order #4821<br><br>"
						+ "Hi, when will my order arrive? We need it for the launch on Monday. Thanks, Bob");

		var editor = new QuillEditor(
				"<p><br></p><blockquote>Bob Smith wrote: Hi, when will my order arrive? We need it for the launch "
						+ "on Monday.</blockquote>");
		editor.setToolbar(QuillEditor.Toolbar.BASIC);
		editor.setWidthFull();
		editor.setHeight("260px");

		var panel = new QuillAiPanel(editor, new OllamaAiWriter());

		var grid = Responsive.grid().columns(1, 1, 2).gapM().build();
		var left = Responsive.flex().column().gapS().build();
		left.add(new H4("Incoming message"), original, new H4("Your reply"), editor);
		var right = Responsive.flex().column().gapS().build();
		right.add(new H4("Help me write (local Ollama model)"), panel);
		grid.add(left, right);

		return new DemoExample("AI reply assistant: type the gist, get a polished email", grid, """
				// AiWriter is provider neutral: implement it on any LLM
				AiWriter writer = (instruction, currentHtml, mode) -> llm.chat(instruction, currentHtml);

				var panel = new QuillAiPanel(editor, writer);   // preview, then Insert or Discard

				// Demo: OllamaAiWriter calls http://localhost:11434/api/chat
				// Run: ollama pull llama3.2  (override with OLLAMA_URL / OLLAMA_MODEL)
				""");
	}

	// Feature overview: everything Vaadin's Rich Text Editor offers

	private static final String ALL_FORMATS = "<h2>High quality rich text editor for the web</h2>"
			+ "<p>Handles <strong>bold</strong>, <em>italic</em>, <u>underline</u>, <s>strike-through</s>, "
			+ "H<sub>2</sub>O, x<sup>2</sup> and <a href=\"https://quilljs.com\">links</a>.</p>"
			+ "<h3>Lists</h3><ul><li>Bullet</li><li>Items</li></ul><ol><li>First</li><li>Second</li></ol>"
			+ "<p style=\"text-align: right\">Right aligned</p>"
			+ "<blockquote>Block quotes stand out.</blockquote><pre spellcheck=\"false\">&lt;holon-quill&gt;"
			+ "&lt;/holon-quill&gt;\n</pre>";

	private DemoExample featuresExample() {
		var editor = new QuillEditor(ALL_FORMATS);
		editor.setWidthFull();
		editor.setHeight("340px");

		var html = new TextArea("HTML value");
		var delta = new TextArea("Delta value (asDelta())");
		for (var area : new TextArea[] { html, delta }) {
			area.setWidthFull();
			area.setMinHeight("120px");
			area.setMaxHeight("200px");
			area.setValueChangeMode(ValueChangeMode.LAZY);
		}
		var inSync = new boolean[1];
		var deltaValue = editor.asDelta();
		editor.addValueChangeListener(e -> {
			inSync[0] = true;
			html.setValue(e.getValue());
			inSync[0] = false;
		});
		deltaValue.addValueChangeListener(e -> {
			inSync[0] = true;
			delta.setValue(e.getValue());
			inSync[0] = false;
		});
		html.setValue(editor.getValue());
		delta.setValue(deltaValue.getValue());
		html.addValueChangeListener(e -> {
			if (e.isFromClient() && !inSync[0]) {
				editor.setValue(e.getValue());
			}
		});
		delta.addValueChangeListener(e -> {
			if (e.isFromClient() && !inSync[0]) {
				try {
					deltaValue.setValue(e.getValue());
				} catch (RuntimeException ex) {
					Notification.show("Invalid Delta JSON");
				}
			}
		});

		var mode = new Select<ValueChangeMode>();
		mode.setLabel("Value change mode");
		mode.setItems(ValueChangeMode.values());
		mode.setValue(editor.getValueChangeMode());
		mode.addValueChangeListener(e -> editor.setValueChangeMode(e.getValue()));

		var noBorder = new Checkbox("No border");
		noBorder.addValueChangeListener(
				e -> editor.setThemeVariants(e.getValue(), QuillEditor.Variant.NO_BORDER));
		var compact = new Checkbox("Compact");
		compact.addValueChangeListener(e -> editor.setThemeVariants(e.getValue(), QuillEditor.Variant.COMPACT));
		var colors = new Checkbox("Custom color palette");
		colors.addValueChangeListener(e -> editor.setColorOptions(e.getValue()
				? List.of("#000000", "#e60000", "#ff9900", "#ffff00", "#008a00", "#0066cc", "#9933ff", "#ffffff")
				: List.of()));
		var german = new Checkbox("German tooltips");
		german.addValueChangeListener(e -> editor.setI18n(e.getValue() ? new QuillEditor.QuillI18n().setUndo("Rueckgaengig")
				.setRedo("Wiederholen").setBold("Fett").setItalic("Kursiv").setUnderline("Unterstrichen")
				.setStrike("Durchgestrichen").setLink("Link").setClean("Formatierung entfernen") : null));
		var readOnly = new Checkbox("Read-only");
		readOnly.addValueChangeListener(e -> editor.setReadOnly(e.getValue()));

		var options = LayoutBuilder.create(mode, noBorder, compact, colors, german, readOnly)
                .wrap().alignItems(AlignItems.END).gap(Gap.MEDIUM).build();

		var grid = Responsive.grid().columns(1, 1, 2).gapM().build();
		var left = Responsive.flex().column().gapS().build();
		left.add(options, editor);
		var right = Responsive.flex().column().gapS().build();
		right.add(html, delta);
		grid.add(left, right);

		return new DemoExample("Full feature set: HTML and Delta values, toolbar, options", grid, """
				var editor = new QuillEditor(html);          // HTML value (default, used by Binder)
				var delta = editor.asDelta();                // same content as Quill Delta JSON
				delta.setValue("[{\\"insert\\":\\"Hello\\\\n\\"}]");

				editor.setValueChangeMode(ValueChangeMode.ON_BLUR);
				editor.setThemeVariants(QuillEditor.Variant.NO_BORDER, QuillEditor.Variant.COMPACT);
				editor.setColorOptions(List.of("#000000", "#e60000", "#0066cc"));
				editor.setI18n(new QuillEditor.QuillI18n().setBold("Fett").setItalic("Kursiv"));
				editor.setReadOnly(true);

				// Binder: an empty editor has the empty value, so asRequired works
				binder.forField(editor).asRequired("Required").bind(...);
				""");
	}

	// 1. Live editor

	private DemoExample liveExample() {
		var editor = new QuillEditor(MEETING);
		editor.setPlaceholder("Start typing...");
		editor.setWidthFull();
		editor.setHeight("320px");

		var preview = new Div();
		preview.addClassName(CssClasses.CLASS_QL_EDITOR);
		var stats = new Span();
		var updates = new int[1];

		Runnable refresh = () -> {
			var html = editor.getValue();
			var text = Jsoup.parse(html).text();
			preview.getElement().setProperty("innerHTML", QuillHtml.sanitize(html));
			var words = text.isBlank() ? 0 : text.trim().split("\\s+").length;
			stats.setText(words + " words, " + text.length() + " characters, " + html.length()
					+ " bytes of HTML, " + updates[0] + " server updates");
		};
		editor.addValueChangeListener(e -> {
			if (e.isFromClient()) {
				updates[0]++;
			}
			refresh.run();
		});
		refresh.run();

		var meeting = new Button("Meeting notes", e -> editor.setValue(MEETING));
		var release = new Button("Release announcement", e -> editor.setValue(RELEASE));
		var clear = new Button("Clear", e -> editor.clear());
		clear.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
		var actions = LayoutBuilder.create(meeting, release, clear)
                .horizontal().alignItems(AlignItems.CENTER).gap(Gap.MEDIUM).build();

		var grid = Responsive.grid().columns(1, 1, 2).gapM().build();
		var left = Responsive.flex().column().gapS().build();
		left.add(actions, editor);
		var right = Responsive.flex().column().gapS().build();
		right.add(new H4("Live sanitised preview (server-rendered)"), preview, stats);
		grid.add(left, right);

		return new DemoExample("Live editor with realtime server-side preview", grid, """
				var editor = new QuillEditor("<p>Hello</p>");
				editor.setPlaceholder("Start typing...");
				editor.setHeight("320px");

				editor.addValueChangeListener(e -> {
				    preview.getElement().setProperty("innerHTML", sanitize(e.getValue()));
				});

				editor.setValue("<h2>Loaded from the server</h2>");  // programmatic update
				editor.clear();
				""");
	}

	// 2. Presets and read-only

	private DemoExample presetsExample() {
		var minimal = new QuillEditor("<p>Bold, italic, underline only.</p>");
		minimal.setToolbar(QuillEditor.Toolbar.MINIMAL);
		minimal.setHeight("160px");

		var basic = new QuillEditor("<p>Basic toolbar with <strong>lists</strong> and links.</p>");
		basic.setToolbar(QuillEditor.Toolbar.BASIC);
		basic.setHeight("160px");

		var readOnly = new Checkbox("Read-only", true);
		readOnly.addValueChangeListener(e -> basic.setReadOnly(e.getValue()));
		basic.setReadOnly(true);

		var grid = Responsive.grid().columns(1, 2).gapM().build();
		var a = Responsive.flex().column().gapS().build();
		a.add(new H4("MINIMAL"), minimal);
		var b = Responsive.flex().column().gapS().build();
		b.add(new H4("BASIC"), readOnly, basic);
		grid.add(a, b);

		return new DemoExample("Toolbar presets and read-only mode", grid, """
				var minimal = new QuillEditor();
				minimal.setToolbar(QuillEditor.Toolbar.MINIMAL);

				var basic = new QuillEditor();
				basic.setToolbar(QuillEditor.Toolbar.BASIC);
				basic.setReadOnly(true);   // toolbar is hidden, content not editable
				""");
	}

	// 3. Binder

	private DemoExample binderExample() {
		var title = new TextField("Title");
		title.setWidthFull();
		var body = new QuillEditor();
		body.setPlaceholder("Write your note...");
		body.setToolbar(QuillEditor.Toolbar.BASIC);
		body.setWidthFull();
		body.setHeight("200px");

		var binder = new Binder<Note>(Note.class);
		binder.forField(title).asRequired("Title is required").bind(Note::getTitle, Note::setTitle);
		binder.forField(body)
				.withValidator(html -> !Jsoup.parse(html).text().isBlank(), "The note body must not be empty")
				.bind(Note::getBody, Note::setBody);
		binder.setBean(new Note());

		var notes = Responsive.flex().column().gapS().build();
		var saved = new ArrayList<Note>();

		var save = new Button("Save note", e -> {
			var note = new Note();
			if (binder.writeBeanIfValid(note)) {
				saved.add(0, note);
				renderNotes(notes, saved);
				binder.setBean(new Note());
				Notification.show("Note saved");
			}
		});
		save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

		var form = Responsive.flex().column().gapS().build();
		form.add(title, body, save);

		var grid = Responsive.grid().columns(1, 1, 2).gapM().build();
		var list = Responsive.flex().column().gapS().build();
		list.add(new H4("Saved notes"), notes);
		grid.add(form, list);
		renderNotes(notes, saved);

		return new DemoExample("Binder integration with validation", grid, """
				var binder = new Binder<>(Note.class);
				binder.forField(title).asRequired("Title is required")
				    .bind(Note::getTitle, Note::setTitle);
				binder.forField(body)
				    .withValidator(html -> !Jsoup.parse(html).text().isBlank(), "Body must not be empty")
				    .bind(Note::getBody, Note::setBody);

				// sanitise the HTML before storing or rendering it
				""");
	}

	private static void renderNotes(Div container, List<Note> notes) {
		container.removeAll();
		if (notes.isEmpty()) {
			container.add(new Span("No notes yet. Write one and press Save."));
			return;
		}
		for (Note note : notes) {
			var card = new Div();
			card.addClassName(CssClasses.CLASS_RDIV_CARD);
			var content = new Div();
			content.addClassName(CssClasses.CLASS_QL_EDITOR);
			content.getElement().setProperty("innerHTML", QuillHtml.sanitize(note.getBody()));
			card.add(new H4(note.getTitle()), content);
			container.add(card);
		}
	}

	/** Simple note bean for the Binder example. */
	public static class Note {

		private String title = "";
		private String body = "";

		public String getTitle() {
			return title;
		}

		public void setTitle(String title) {
			this.title = title;
		}

		public String getBody() {
			return body;
		}

		public void setBody(String body) {
			this.body = body;
		}
	}

}
