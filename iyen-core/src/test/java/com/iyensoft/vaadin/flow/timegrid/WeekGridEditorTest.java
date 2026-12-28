package com.iyensoft.vaadin.flow.timegrid;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.NativeButton;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class WeekGridEditorTest {

    @Test
    void dayButtonsExposeNamesAndPressedState() {
        WeekGridEditor editor = WeekGridEditor.create(LocalDate.of(2020, 1, 6));

        List<NativeButton> dayButtons = descendants(editor)
                .filter(NativeButton.class::isInstance)
                .map(NativeButton.class::cast)
                .toList();

        assertThat(dayButtons).hasSize(WeekGridEditor.DAYS);
        assertThat(dayButtons).allSatisfy(button ->
                assertThat(button.getElement().getAttribute("aria-label")).isNotBlank());
        assertThat(dayButtons).extracting(button -> button.getElement().getAttribute("aria-pressed"))
                .containsExactly("true", "false", "false", "false", "false", "false", "false");
    }

    private static Stream<Component> descendants(Component component) {
        return component.getChildren().flatMap(child -> Stream.concat(Stream.of(child), descendants(child)));
    }
}
