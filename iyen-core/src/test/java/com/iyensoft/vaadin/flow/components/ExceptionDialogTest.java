package com.iyensoft.vaadin.flow.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Code;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.server.VaadinSession;

class ExceptionDialogTest {

    private UI ui;

    @BeforeEach
    void setUp() {
        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        VaadinSession.setCurrent(session);
        ui = new UI();
        ui.getInternals().setSession(session);
        UI.setCurrent(ui);
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
        VaadinSession.setCurrent(null);
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(ExceptionDialogTest::descendants));
    }

    private static Stream<Component> all(ExceptionDialog dialog) {
        return Stream.concat(descendants(dialog), dialog.getFooter().getElement().getChildren()
                .flatMap(element -> element.getComponent().stream()).flatMap(ExceptionDialogTest::descendants));
    }

    private static List<Component> withClass(ExceptionDialog dialog, String className) {
        List<Component> found = new ArrayList<>();
        all(dialog).filter(component -> component.hasClassName(className)).forEach(found::add);
        return found;
    }

    private static Button button(ExceptionDialog dialog, String className) {
        return all(dialog).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.hasClassName(className)).findFirst().orElseThrow();
    }

    @Test
    void detailsAreNotRenderedWithoutExplicitPermission() {
        ExceptionDialog dialog = ExceptionDialog.builder(
                new RuntimeException("outer", new IllegalArgumentException("root cause"))).build();
        dialog.open();

        assertThat(withClass(dialog, "exception-dialog__message")).hasSize(1);
        assertThat(withClass(dialog, "exception-dialog__stacktrace")).isEmpty();
        assertThat(withClass(dialog, "exception-dialog__details-btn")).isEmpty();
        assertThat(((TextArea) withClass(dialog, "exception-dialog__message").get(0)).getValue())
                .isEqualTo("root cause");
    }

    @Test
    void permittedDetailsCanBeExpandedAndCollapsed() {
        ExceptionDialog dialog = ExceptionDialog.builder(new RuntimeException("failure"))
                .detailsPermitted(true).build();
        dialog.open();

        assertThat(withClass(dialog, "exception-dialog__stacktrace")).isEmpty();
        button(dialog, "exception-dialog__details-btn").click();

        assertThat(withClass(dialog, "exception-dialog__stacktrace")).hasSize(1);
        assertThat(all(dialog).filter(Code.class::isInstance).map(Code.class::cast).findFirst().orElseThrow().getText())
                .contains("java.lang.RuntimeException: failure");
        assertThat(withClass(dialog, "exception-dialog__copy-btn")).hasSize(1);

        button(dialog, "exception-dialog__details-btn").click();
        assertThat(withClass(dialog, "exception-dialog__stacktrace")).isEmpty();
        assertThat(withClass(dialog, "exception-dialog__copy-btn")).isEmpty();
    }
}
