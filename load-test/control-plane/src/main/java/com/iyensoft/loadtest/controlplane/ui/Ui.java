package com.iyensoft.loadtest.controlplane.ui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Pre;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.TextArea;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Small helpers shared by the admin views: error notifications, JSON text and timestamps. */
final class Ui {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
			.withZone(ZoneId.systemDefault());

	private Ui() {
	}

	/** Runs an action and shows domain errors as a notification; returns true on success. */
	static boolean attempt(Runnable action) {
		return attempt(() -> {
			action.run();
			return Boolean.TRUE;
		}) != null;
	}

	static <T> T attempt(Supplier<T> action) {
		try {
			return action.get();
		} catch (ValidationException e) {
			error(String.join("\n", e.errors()));
		} catch (ConflictException | NotFoundException e) {
			error(e.getMessage());
		} catch (org.springframework.dao.DataIntegrityViolationException e) {
			error("The change conflicts with existing data or a database constraint.");
		}
		return null;
	}

	static void error(String message) {
		Notification n = Notification.show(message, 8000, Notification.Position.TOP_CENTER);
		n.addThemeVariants(NotificationVariant.LUMO_ERROR);
	}

	static void success(String message) {
		Notification n = Notification.show(message, 3000, Notification.Position.BOTTOM_START);
		n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
	}

	static String time(Instant instant) {
		return instant == null ? "" : TIME.format(instant);
	}

	static JsonNode parse(JsonMapper json, String text) {
		if (text == null || text.isBlank()) {
			throw new ValidationException("JSON is required");
		}
		try {
			return json.readTree(text);
		} catch (JacksonException e) {
			throw new ValidationException("not valid JSON: " + e.getOriginalMessage());
		}
	}

	static String pretty(JsonMapper json, JsonNode node) {
		return node == null ? "" : json.writerWithDefaultPrettyPrinter().writeValueAsString(node);
	}

	static Pre pre(String text) {
		Pre pre = new Pre(text);
		pre.getStyle().set("white-space", "pre-wrap").set("font-size", "var(--lumo-font-size-s)")
				.set("max-height", "40em").set("overflow", "auto").set("margin", "0");
		return pre;
	}

	static TextArea jsonArea(String label) {
		TextArea area = new TextArea(label);
		area.setWidthFull();
		area.setMinHeight("20em");
		area.getStyle().set("font-family", "monospace");
		return area;
	}

	static Button primary(String text, Runnable action) {
		Button b = new Button(text, e -> action.run());
		b.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		return b;
	}

	/** Dialog with Save/Cancel; Save closes the dialog only when {@code save} reports success. */
	static Dialog formDialog(String title, Component content, Supplier<Boolean> save) {
		Dialog dialog = new Dialog(title);
		dialog.add(content);
		dialog.setWidth("min(48em, 95vw)");
		Button cancel = new Button("Cancel", e -> dialog.close());
		Button ok = primary("Save", () -> {
			if (Boolean.TRUE.equals(save.get())) {
				dialog.close();
			}
		});
		dialog.getFooter().add(cancel, ok);
		return dialog;
	}

	static Button danger(String text, Runnable action) {
		Button b = new Button(text, e -> action.run());
		b.addThemeVariants(ButtonVariant.LUMO_ERROR);
		return b;
	}

	static String nullIfBlank(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}
}
