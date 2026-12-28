package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.io.Serial;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;

import com.iyensoft.vaadin.flow.components.builders.ExceptionDialogBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.clipboard.Clipboard;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Code;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Pre;
import com.vaadin.flow.component.textfield.TextArea;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import org.apache.commons.lang3.exception.ExceptionUtils;

/**
 * Dialog for presenting an exception message and, when explicitly permitted, its stack trace.
 *
 * <p>Detailed information is disabled by default because stack traces can contain sensitive
 * implementation details. Enable it only when appropriate for the application.</p>
 *
 * <pre>{@code
 * ExceptionDialog.builder(exception)
 *     .detailsPermitted(true)
 *     .build()
 *     .open();
 * }</pre>
 *
 * @see ExceptionDialogBuilder
 */
@StyleSheet("context://h-dialog.css")
@StyleSheet("context://exception-dialog.css")
public class ExceptionDialog extends Dialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Throwable throwable;
    private final H3 titleHeading;
    private final Div body = new Div();
    private final Button closeButton;
    private String title;
    private boolean detailsPermitted;
    private boolean detailsVisible;

    /**
     * Creates a dialog for the given exception.
     *
     * @param throwable exception to display (not null)
     */
    public ExceptionDialog(Throwable throwable) {
        this.throwable = Objects.requireNonNull(throwable, "throwable must not be null");
        getElement().getThemeList().add(CssClasses.CLASS_H_DIALOG);
        getElement().getThemeList().add("exception-dialog");
        setDraggable(false);
        setResizable(false);
        setCloseOnEsc(true);
        setCloseOnOutsideClick(false);

        titleHeading = Components.h3()
                .text(LocalizationProvider.localize("An error occurred", "exception_dialog.title"))
                .styleName(CssClasses.CLASS_H_DIALOG_TITLE).build();
        Div headerText = Components.div().add(titleHeading).styleName(CssClasses.CLASS_H_DIALOG_HEADER_TEXT).build();
        Button headerClose = UIUtils.Buttons.createCloseButton();
        headerClose.addClickListener(event -> close());
        getHeader().add(headerText, headerClose);

        body.addClassName(CssClasses.CLASS_EXCEPTION_DIALOG);
        add(body);
        closeButton = Components.button()
                .text(LocalizationProvider.localize("Close", "exception_dialog.close_btn"))
                .styleName(CssClasses.CLASS_H_DIALOG_ACTION_BTN)
                .primary()
                .withClickListener(event -> close())
                .build();

        addDialogCloseActionListener(event -> close());
    }

    /**
     * Returns a new fluent builder for the given exception.
     *
     * @param throwable exception to display (not null)
     * @return a new builder
     */
    public static ExceptionDialogBuilder builder(Throwable throwable) {
        return ExceptionDialogBuilder.create(throwable);
    }

    /**
     * Sets the header title.
     *
     * @param title title (not null)
     */
    public void setTitle(String title) {
        titleHeading.setText(Objects.requireNonNull(title, "title must not be null"));
    }

    /**
     * Enables the stack-trace details and copy action. Defaults to {@code false}.
     *
     * @param permitted true to permit detailed exception information
     */
    public void setDetailsPermitted(boolean permitted) {
        this.detailsPermitted = permitted;
        if (!permitted) {
            detailsVisible = false;
        }
    }

    @Override
    public void open() {
        detailsVisible = false;
        render();
        super.open();
    }

    private void render() {
        body.removeAll();
        TextArea message = new TextArea(LocalizationProvider.localize("Message", "exception_dialog.message"));
        message.setValue(exceptionMessage(throwable));
        message.setReadOnly(true);
        com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport.require(message, "utilities.css");
        message.addClassName(CssClasses.CLASS_UI_WIDTH_FULL);
        message.addClassName(CssClasses.CLASS_EXCEPTION_DIALOG_MESSAGE);
        body.add(message);

        if (detailsPermitted && detailsVisible) {
            Pre stackTrace = new Pre(new Code(stackTrace(throwable)));
            stackTrace.addClassName(CssClasses.CLASS_EXCEPTION_DIALOG_STACKTRACE);
            body.add(stackTrace);
        }

        getFooter().removeAll();
        if (detailsPermitted) {
            Button detailsButton = Components.button()
                    .text(LocalizationProvider.localize(detailsVisible ? "Hide details" : "Show details",
                            detailsVisible ? "exception_dialog.hide_details" : "exception_dialog.show_details"))
                    .styleName(CssClasses.CLASS_EXCEPTION_DIALOG_DETAILS_BTN)
                    .link()
                    .withClickListener(event -> {
                        detailsVisible = !detailsVisible;
                        render();
                    })
                    .build();
            getFooter().add(detailsButton);
            if (detailsVisible) {
                Button copyButton = Components.button()
                        .icon(LucideIcon.COPY)
                        .text(LocalizationProvider.localize("Copy stack trace", "exception_dialog.copy_btn"))
                        .styleName(CssClasses.CLASS_EXCEPTION_DIALOG_COPY_BTN)
                        .build();
                Clipboard.onClick(copyButton).writeText(stackTrace(throwable),
                        copied -> UIUtils.showNotification(LocalizationProvider.localize(
                                "Stack trace copied", "exception_dialog.copy_success")),
                        error -> UIUtils.showNotification(LocalizationProvider.localize(
                                "Could not copy stack trace", "exception_dialog.copy_failed")));
                getFooter().add(copyButton);
            }
        }
        getFooter().add(closeButton);
    }

    private static String exceptionMessage(Throwable throwable) {
        Throwable rootCause = rootCause(throwable);
        String message = rootCause.getMessage();
        if (message == null || message.isBlank()) {
            return rootCause.getClass().getName();
        }
        return message;
    }

    private static Throwable rootCause(Throwable throwable) {
        Set<Throwable> visited = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = throwable;
        while (current.getCause() != null && visited.add(current)) {
            current = current.getCause();
        }
        return current;
    }

    private static String stackTrace(Throwable throwable) {
        return ExceptionUtils.getStackTrace(throwable);
    }
}
