package com.holonplatform.vaadin.flow.components;

import java.io.Serial;

import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;

/**
 * Dialog shell for the appearance gallery. Same frame as the export dialog (header, sectioned body, footer); the look
 * lives in {@code appearance-dialog.css}.
 */
@StyleSheet("context://h-dialog.css")
@StyleSheet("context://appearance-dialog.css")
class AppearanceDialog extends Dialog {

	@Serial
	private static final long serialVersionUID = 1L;

	AppearanceDialog() {
		getElement().getThemeList().add(CssClasses.CLASS_H_DIALOG);
		getElement().getThemeList().add("appearance-dialog");
		setModality(ModalityMode.STRICT);
		setDraggable(true);
		setResizable(false);
		setCloseOnEsc(true);
		setCloseOnOutsideClick(false);
	}
}
