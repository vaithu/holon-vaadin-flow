package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for the {@code withPostProcessor} support on
 * {@link LayoutBuilder}.
 */
class LayoutBuilderPostProcessorTest {

    // -----------------------------------------------------------------------
    // Horizontal layouts
    // -----------------------------------------------------------------------

    @Test
    void horizontalLayout_singlePostProcessor_isApplied() {
        Layout layout = LayoutBuilder.create().horizontal()
                .withBuildPostProcessor(l -> l.getElement().setAttribute("data-testid", "h-toolbar"))
                .build();

        assertThat(layout.getElement().getAttribute("data-testid")).isEqualTo("h-toolbar");
    }

    @Test
    void horizontalLayout_multiplePostProcessors_appliedInOrder() {
        List<String> order = new ArrayList<>();

        Layout layout = LayoutBuilder.create().horizontal()
                .withBuildPostProcessor(l -> { order.add("first");  l.addClassName(CssClasses.CLASS_CLASS_A); })
                .withBuildPostProcessor(l -> { order.add("second"); l.addClassName(CssClasses.CLASS_CLASS_B); })
                .build();

        assertThat(order).containsExactly("first", "second");
        assertThat(layout.hasClassName(CssClasses.CLASS_CLASS_A)).isTrue();
        assertThat(layout.hasClassName(CssClasses.CLASS_CLASS_B)).isTrue();
    }

    @Test
    void horizontalLayout_postProcessor_stacksWithBuilderConfig() {
        Layout layout = LayoutBuilder.create().horizontal()
                .spacing()
                .padding()
                .withBuildPostProcessor(l -> l.addClassName(CssClasses.CLASS_AUDIT_TRACKED))
                .build();

        // Builder-configured properties intact
        assertThat(layout.hasClassName(Gap.MEDIUM.getColumnGap().getClassName())).isTrue();
        assertThat(layout.hasClassName(CssClasses.CLASS_PADDING_MEDIUM)).isTrue();
        // Post-processor applied
        assertThat(layout.hasClassName(CssClasses.CLASS_AUDIT_TRACKED)).isTrue();
    }

    @Test
    void horizontalLayout_buildWithoutPostProcessors_worksUnchanged() {
        Layout layout = LayoutBuilder.create().horizontal()
                .spacing()
                .build();

        assertThat(layout.hasClassName(Gap.MEDIUM.getColumnGap().getClassName())).isTrue();
        assertThat(layout.hasClassName(CssClasses.CLASS_PADDING_MEDIUM)).isFalse();
    }

    // -----------------------------------------------------------------------
    // Vertical layouts
    // -----------------------------------------------------------------------

    @Test
    void verticalLayout_singlePostProcessor_isApplied() {
        Layout layout = LayoutBuilder.create().vertical()
                .withBuildPostProcessor(l -> l.getElement().setAttribute("data-testid", "v-panel"))
                .build();

        assertThat(layout.getElement().getAttribute("data-testid")).isEqualTo("v-panel");
    }

    @Test
    void verticalLayout_multiplePostProcessors_appliedInOrder() {
        List<String> order = new ArrayList<>();

        Layout layout = LayoutBuilder.create().vertical()
                .withBuildPostProcessor(l -> { order.add("first");  l.addClassName(CssClasses.CLASS_CLASS_X); })
                .withBuildPostProcessor(l -> { order.add("second"); l.addClassName(CssClasses.CLASS_CLASS_Y); })
                .build();

        assertThat(order).containsExactly("first", "second");
        assertThat(layout.hasClassName(CssClasses.CLASS_CLASS_X)).isTrue();
        assertThat(layout.hasClassName(CssClasses.CLASS_CLASS_Y)).isTrue();
    }

    @Test
    void verticalLayout_postProcessor_stacksWithBuilderConfig() {
        Layout layout = LayoutBuilder.create().vertical()
                .padding()
                .withBuildPostProcessor(l -> l.setId("main-panel"))
                .build();

        assertThat(layout.hasClassName(CssClasses.CLASS_PADDING_MEDIUM)).isTrue();
        assertThat(layout.getId()).isPresent().hasValue("main-panel");
    }

    @Test
    void verticalLayout_buildWithoutPostProcessors_worksUnchanged() {
        Layout layout = LayoutBuilder.create().vertical()
                .padding()
                .build();

        assertThat(layout.hasClassName(CssClasses.CLASS_PADDING_MEDIUM)).isTrue();
        assertThat(layout.hasClassName(Gap.MEDIUM.getRowGap().getClassName())).isFalse();
    }

    // -----------------------------------------------------------------------
    // Negative tests — both builders
    // -----------------------------------------------------------------------

    @Test
    void horizontalLayout_withPostProcessor_null_throwsNPE() {
        assertThatNullPointerException()
                .isThrownBy(() -> LayoutBuilder.create().horizontal().withBuildPostProcessor(null));
    }

    @Test
    void verticalLayout_withPostProcessor_null_throwsNPE() {
        assertThatNullPointerException()
                .isThrownBy(() -> LayoutBuilder.create().vertical().withBuildPostProcessor(null));
    }
}

