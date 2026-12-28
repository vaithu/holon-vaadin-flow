package com.holonplatform.vaadin.flow.components.quill;

import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * HTML sanitiser for {@link QuillEditor} values (and for text produced by an AI model). It keeps the formatting the
 * editor can produce (headings, inline styles, links, lists, quotes, code, Base64 images, alignment and text/background
 * colors) and removes everything else, including scripts, event handlers and arbitrary styles.
 */
public final class QuillHtml {

	private static final Pattern SAFE_COLOR = Pattern
			.compile("^(#[0-9a-fA-F]{3,8}|rgba?\\([0-9., %]+\\)|[a-zA-Z]+)$");
	private static final Pattern SAFE_ALIGN = Pattern.compile("^(left|right|center|justify)$");

	private QuillHtml() {
	}

	/**
	 * Sanitise editor HTML.
	 * @param html untrusted HTML, may be {@code null}
	 * @return safe HTML
	 */
	public static String sanitize(String html) {
		var safelist = Safelist.relaxed().addTags("s", "sub", "sup").addAttributes(":all", "class", "style")
				.addProtocols("img", "src", "data");
		var doc = Jsoup.parseBodyFragment(Jsoup.clean(html == null ? "" : html, safelist));
		// Quill's stylesheet draws list markers from data-list, which getSemanticHTML() does not emit
		doc.select("ol > li").attr("data-list", "ordered");
		doc.select("ul > li").attr("data-list", "bullet");
		doc.select("[style]").forEach(el -> {
			var kept = new StringBuilder();
			for (String decl : el.attr("style").split(";")) {
				var parts = decl.split(":", 2);
				if (parts.length != 2) {
					continue;
				}
				var name = parts[0].trim();
				var value = parts[1].trim();
				if ((name.equals("color") || name.equals("background-color")) && SAFE_COLOR.matcher(value).matches()
						|| name.equals("text-align") && SAFE_ALIGN.matcher(value).matches()) {
					kept.append(name).append(": ").append(value).append("; ");
				}
			}
			if (kept.length() == 0) {
				el.removeAttr("style");
			} else {
				el.attr("style", kept.toString().trim());
			}
		});
		return doc.body().html();
	}

}
