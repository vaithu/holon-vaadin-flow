package com.holonplatform.vaadin.flow.components.quill;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.vaadin.flow.component.AbstractField.ComponentValueChangeEvent;
import com.vaadin.flow.component.AbstractSinglePropertyField;
import com.vaadin.flow.component.CompositionNotifier;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.InputNotifier;
import com.vaadin.flow.component.KeyNotifier;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JavaScript;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.shared.HasThemeVariant;
import com.vaadin.flow.component.shared.ThemeVariant;
import com.vaadin.flow.data.value.HasValueChangeMode;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.shared.Registration;

/**
 * Rich text editor field based on <a href="https://quilljs.com">Quill 2</a> (BSD-3-Clause, bundled with this module,
 * no CDN access required). It offers the feature set of Vaadin's Rich Text Editor: HTML and Quill Delta values,
 * the same toolbar (undo/redo, inline styles, headings, sub/superscript, lists, indent, text and background colors,
 * alignment, image, link, blockquote, code block, clear formatting), configurable color options, translatable
 * tooltips, value change modes, theme variants, read-only mode and Binder support.
 *
 * <p>
 * The value is an HTML string; an empty editor has the empty string value. Alignment is written as
 * {@code text-align} styles and images as Base64 data URLs. Use {@link #asDelta()} to read or write the Quill Delta
 * JSON instead.
 * </p>
 *
 * <p>
 * <b>Security:</b> the HTML value is produced by the browser and must be treated as untrusted input. Sanitize it
 * with {@link QuillHtml#sanitize(String)} before storing it or rendering it as HTML elsewhere.
 * </p>
 */
@Tag("holon-quill")
@StyleSheet("context://quill/quill.snow.css")
@JavaScript("context://quill/quill.js")
@JavaScript("context://quill/holon-quill.js")
public class QuillEditor extends AbstractSinglePropertyField<QuillEditor, String>
		implements HasSize, HasStyle, HasValueChangeMode, HasThemeVariant<QuillEditor.Variant>, KeyNotifier,
		InputNotifier, CompositionNotifier {

	private static final long serialVersionUID = 1L;

	private static final String EMPTY_DELTA = "[{\"insert\":\"\\n\"}]";

	private ValueChangeMode valueChangeMode = ValueChangeMode.LAZY;
	private int valueChangeTimeout = 250;
	private List<String> colorOptions = Collections.emptyList();
	private QuillI18n i18n;
	private HasValue<HasValue.ValueChangeEvent<String>, String> deltaValue;

	/** Theme variants. */
	public enum Variant implements ThemeVariant {

		/** Removes the border around the toolbar and the editing area. */
		NO_BORDER("no-border"),
		/** Smaller toolbar buttons, padding and font. */
		COMPACT("compact");

		private final String variantName;

		Variant(String variantName) {
			this.variantName = variantName;
		}

		@Override
		public String getVariantName() {
			return variantName;
		}
	}

	/**
	 * Tooltips of the toolbar controls. Property names match Vaadin's {@code RichTextEditorI18n}. A {@code null}
	 * value keeps the English default.
	 */
	public static class QuillI18n implements Serializable {

		private static final long serialVersionUID = 1L;

		private final Map<String, String> texts = new LinkedHashMap<>();

		private QuillI18n put(String key, String text) {
			texts.put(key, text);
			return this;
		}

		public QuillI18n setUndo(String t) {
			return put("undo", t);
		}

		public QuillI18n setRedo(String t) {
			return put("redo", t);
		}

		public QuillI18n setBold(String t) {
			return put("bold", t);
		}

		public QuillI18n setItalic(String t) {
			return put("italic", t);
		}

		public QuillI18n setUnderline(String t) {
			return put("underline", t);
		}

		public QuillI18n setStrike(String t) {
			return put("strike", t);
		}

		public QuillI18n setH1(String t) {
			return put("h1", t);
		}

		public QuillI18n setH2(String t) {
			return put("h2", t);
		}

		public QuillI18n setH3(String t) {
			return put("h3", t);
		}

		public QuillI18n setSubscript(String t) {
			return put("subscript", t);
		}

		public QuillI18n setSuperscript(String t) {
			return put("superscript", t);
		}

		public QuillI18n setListOrdered(String t) {
			return put("listOrdered", t);
		}

		public QuillI18n setListBullet(String t) {
			return put("listBullet", t);
		}

		public QuillI18n setOutdent(String t) {
			return put("outdent", t);
		}

		public QuillI18n setIndent(String t) {
			return put("indent", t);
		}

		public QuillI18n setColor(String t) {
			return put("color", t);
		}

		public QuillI18n setBackground(String t) {
			return put("background", t);
		}

		public QuillI18n setAlignLeft(String t) {
			return put("alignLeft", t);
		}

		public QuillI18n setAlignCenter(String t) {
			return put("alignCenter", t);
		}

		public QuillI18n setAlignRight(String t) {
			return put("alignRight", t);
		}

		public QuillI18n setImage(String t) {
			return put("image", t);
		}

		public QuillI18n setLink(String t) {
			return put("link", t);
		}

		public QuillI18n setBlockquote(String t) {
			return put("blockquote", t);
		}

		public QuillI18n setCodeBlock(String t) {
			return put("codeBlock", t);
		}

		public QuillI18n setClean(String t) {
			return put("clean", t);
		}

		String toJson() {
			var sb = new StringBuilder("{");
			texts.forEach((k, v) -> {
				if (v != null) {
					if (sb.length() > 1) {
						sb.append(',');
					}
					sb.append(jsonString(k)).append(':').append(jsonString(v));
				}
			});
			return sb.append('}').toString();
		}
	}

	/**
	 * Toolbar presets.
	 */
	public enum Toolbar {

		/** Undo/redo, inline styles, headings, sub/superscript, lists, colors, alignment, image, link, quote, code. */
		FULL,
		/** Bold, italic, underline, lists, link, clean. */
		BASIC,
		/** Bold, italic, underline. */
		MINIMAL;

		String clientValue() {
			return name().toLowerCase();
		}
	}

	/**
	 * Constructor.
	 */
	public QuillEditor() {
		super("value", "", false);
	}

	/**
	 * Constructor with initial value.
	 * @param value initial HTML value
	 */
	public QuillEditor(String value) {
		this();
		setValue(value);
	}

	/**
	 * Set the placeholder text shown when the editor is empty.
	 * @param placeholder placeholder text, may be {@code null}
	 */
	public void setPlaceholder(String placeholder) {
		getElement().setProperty("placeholder", placeholder == null ? "" : placeholder);
	}

	/**
	 * Get the placeholder text.
	 * @return placeholder text, empty if not set
	 */
	public String getPlaceholder() {
		return getElement().getProperty("placeholder", "");
	}

	/**
	 * Set the toolbar preset.
	 * @param toolbar toolbar preset, {@link Toolbar#FULL} if {@code null}
	 */
	public void setToolbar(Toolbar toolbar) {
		getElement().setProperty("toolbar", (toolbar == null ? Toolbar.FULL : toolbar).clientValue());
	}

	/**
	 * Get the toolbar preset.
	 * @return toolbar preset
	 */
	public Toolbar getToolbar() {
		return Toolbar.valueOf(getElement().getProperty("toolbar", "full").toUpperCase());
	}

	@Override
	public void setValue(String value) {
		super.setValue(value == null ? "" : value);
	}

	@Override
	public void setReadOnly(boolean readOnly) {
		super.setReadOnly(readOnly);
		getElement().setProperty("readonly", readOnly);
	}

	@Override
	public ValueChangeMode getValueChangeMode() {
		return valueChangeMode;
	}

	/**
	 * {@inheritDoc} {@code EAGER} sends every change, {@code LAZY} and {@code TIMEOUT} send after the configured
	 * timeout, {@code ON_BLUR} and {@code ON_CHANGE} send when the editor loses focus. The default is
	 * {@code LAZY} with a 250 ms timeout.
	 */
	@Override
	public void setValueChangeMode(ValueChangeMode valueChangeMode) {
		this.valueChangeMode = Objects.requireNonNull(valueChangeMode);
		getElement().setProperty("valueChangeMode", valueChangeMode.name().toLowerCase());
	}

	@Override
	public int getValueChangeTimeout() {
		return valueChangeTimeout;
	}

	@Override
	public void setValueChangeTimeout(int valueChangeTimeout) {
		this.valueChangeTimeout = valueChangeTimeout;
		getElement().setProperty("valueChangeTimeout", valueChangeTimeout);
	}

	/**
	 * Set the colors offered by the text color and background color pickers.
	 * @param colorOptions colors in HEX format, empty or {@code null} for the default palette
	 */
	public void setColorOptions(List<String> colorOptions) {
		this.colorOptions = colorOptions == null ? Collections.emptyList() : new ArrayList<>(colorOptions);
		var sb = new StringBuilder("[");
		for (var color : this.colorOptions) {
			if (sb.length() > 1) {
				sb.append(',');
			}
			sb.append(jsonString(color));
		}
		getElement().setProperty("colorOptions", sb.append(']').toString());
	}

	/**
	 * Get the color picker options.
	 * @return unmodifiable list of HEX colors, empty when the default palette is used
	 */
	public List<String> getColorOptions() {
		return Collections.unmodifiableList(colorOptions);
	}

	/**
	 * Set the translated toolbar tooltips.
	 * @param i18n translations, {@code null} for the English defaults
	 */
	public void setI18n(QuillI18n i18n) {
		this.i18n = i18n;
		getElement().setProperty("i18n", i18n == null ? "{}" : i18n.toJson());
	}

	/**
	 * Get the translated toolbar tooltips.
	 * @return translations, {@code null} if none were set
	 */
	public QuillI18n getI18n() {
		return i18n;
	}

	/**
	 * Get a {@link HasValue} that reads and writes the content as Quill Delta JSON (an array of insert operations),
	 * for example {@code [{"insert":"Hello\n"}]}. Both views stay in sync with the HTML value.
	 * @return the Delta value wrapper
	 */
	public HasValue<HasValue.ValueChangeEvent<String>, String> asDelta() {
		if (deltaValue == null) {
			getElement().setProperty("delta", EMPTY_DELTA);
			getElement().setProperty("deltaSync", true);
			deltaValue = new DeltaValue();
		}
		return deltaValue;
	}

	private static String jsonString(String s) {
		var sb = new StringBuilder("\"");
		for (char c : s.toCharArray()) {
			switch (c) {
			case '"' -> sb.append("\\\"");
			case '\\' -> sb.append("\\\\");
			case '\n' -> sb.append("\\n");
			case '\r' -> sb.append("\\r");
			case '\t' -> sb.append("\\t");
			default -> {
				if (c < 0x20) {
					sb.append(String.format("\\u%04x", (int) c));
				} else {
					sb.append(c);
				}
			}
			}
		}
		return sb.append('"').toString();
	}

	private final class DeltaValue implements HasValue<HasValue.ValueChangeEvent<String>, String> {

		@Override
		public void setValue(String value) {
			getElement().setProperty("delta", value == null || value.isBlank() ? EMPTY_DELTA : value);
		}

		@Override
		public String getValue() {
			return getElement().getProperty("delta", EMPTY_DELTA);
		}

		@Override
		public Registration addValueChangeListener(
				HasValue.ValueChangeListener<? super HasValue.ValueChangeEvent<String>> listener) {
			return getElement().addPropertyChangeListener("delta", "delta-changed", e -> listener.valueChanged(
					new ComponentValueChangeEvent<QuillEditor, String>(QuillEditor.this, this, (String) e.getOldValue(),
							e.isUserOriginated()) {
						private static final long serialVersionUID = 1L;

						@Override
						public String getValue() {
							return QuillEditor.this.asDelta().getValue();
						}
					}));
		}

		@Override
		public void setReadOnly(boolean readOnly) {
			QuillEditor.this.setReadOnly(readOnly);
		}

		@Override
		public boolean isReadOnly() {
			return QuillEditor.this.isReadOnly();
		}

		@Override
		public void setRequiredIndicatorVisible(boolean requiredIndicatorVisible) {
			QuillEditor.this.setRequiredIndicatorVisible(requiredIndicatorVisible);
		}

		@Override
		public boolean isRequiredIndicatorVisible() {
			return QuillEditor.this.isRequiredIndicatorVisible();
		}

		@Override
		public boolean isEmpty() {
			return QuillEditor.this.isEmpty();
		}

		@Override
		public String getEmptyValue() {
			return EMPTY_DELTA;
		}

	}

}
