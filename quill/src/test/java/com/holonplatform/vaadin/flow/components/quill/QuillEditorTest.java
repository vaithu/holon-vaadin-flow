package com.holonplatform.vaadin.flow.components.quill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JavaScript;

class QuillEditorTest {

	@Test
	void defaultsAndValue() {
		QuillEditor editor = new QuillEditor();
		assertEquals("", editor.getValue());
		editor.setValue("<p>Hello</p>");
		assertEquals("<p>Hello</p>", editor.getElement().getProperty("value"));
		editor.setValue(null);
		assertEquals("", editor.getValue());
	}

	@Test
	void options() {
		QuillEditor editor = new QuillEditor();
		assertEquals(QuillEditor.Toolbar.FULL, editor.getToolbar());
		editor.setToolbar(QuillEditor.Toolbar.MINIMAL);
		assertEquals("minimal", editor.getElement().getProperty("toolbar"));
		editor.setPlaceholder("Type");
		assertEquals("Type", editor.getPlaceholder());
		editor.setReadOnly(true);
		assertTrue(editor.getElement().getProperty("readonly", false));
	}

	@Test
	void resourcesExist() {
		assertEquals("holon-quill", QuillEditor.class.getAnnotation(Tag.class).value());
		for (JavaScript js : QuillEditor.class.getAnnotationsByType(JavaScript.class)) {
			String path = "/META-INF/resources/" + js.value().substring("context://".length());
			assertTrue(QuillEditor.class.getResource(path) != null, path);
		}
		assertTrue(QuillEditor.class.getResource("/META-INF/resources/quill/quill.snow.css") != null);
	}

}
