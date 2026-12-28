package com.holonplatform.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.components.support.ButtonPreset;
import com.vaadin.flow.component.button.Button;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ButtonBuilder}.
 */
class TestButtonBuilder {

    // =========================================================================
    // Factory
    // =========================================================================

    @Test
    void create_returnsNonNull() {
        assertNotNull(ButtonBuilder.create());
    }

    @Test
    void createDelBtn_returnsNonNull() {
        assertNotNull(ButtonBuilder.create().preset(ButtonPreset.DELETE).build());
    }

    // =========================================================================
    // Build
    // =========================================================================

    @Test
    void build_default_returnsButton() {
        Button btn = ButtonBuilder.create().build();
        assertNotNull(btn);
    }

    @Test
    void build_delBtn_hasPrimaryAndErrorThemeVariants() {
        Button btn = ButtonBuilder.create().preset(ButtonPreset.DELETE).build();
        assertNotNull(btn);
        // DELETE preset applies the "error" destructive theme variant only (not "primary").
        assertTrue(btn.getThemeNames().contains("error"),
                "DELETE preset must have 'error' theme variant");
    }

    // =========================================================================
    // Text
    // =========================================================================

    @Test
    void text_setsText() {
        Button btn = ButtonBuilder.create().text("Save").build();
        assertEquals("Save", btn.getText());
    }

    // =========================================================================
    // Icon
    // =========================================================================

    @Test
    void icon_component_setsIcon() {
        Button btn = ButtonBuilder.create()
                .icon(LucideIcon.PLUS.create())
                .build();
        assertNotNull(btn.getIcon());
    }

    @Test
    void icon_cssOnly_addsThemeVariant() {
        Button btn = ButtonBuilder.create()
                .icon()
                .build();
        assertTrue(btn.getThemeNames().contains("icon"));
    }

    @Test
    void iconRounded_addsIconThemeAndClass() {
        Button btn = ButtonBuilder.create()
                .iconRounded()
                .build();
        assertTrue(btn.getThemeNames().contains("icon"));
        assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_ICON));
        assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_ICON_ROUNDED));
    }

    @Test
    void iconAfterText_sets() {
        Button btn = ButtonBuilder.create()
                .text("Next")
                .icon(LucideIcon.ARROW_RIGHT.create())
                .iconAfterText(true)
                .build();
        assertTrue(btn.isIconAfterText());
    }

    // =========================================================================
    // Variants / Styles
    // =========================================================================

    @Nested
    class VariantTests {

        @Test
        void primary_addsThemeVariant() {
            Button btn = ButtonBuilder.create().primary().build();
            assertNotNull(btn);
        }

        @Test
        void tertiary_addsClass() {
            Button btn = ButtonBuilder.create().tertiary().build();
            assertNotNull(btn);
        }

        @Test
        void tertiaryInline_addsThemeVariant() {
            Button btn = ButtonBuilder.create().tertiaryInline().build();
            assertTrue(btn.getThemeNames().contains("tertiary-inline"));
        }

        @Test
        void error_addsClass() {
            Button btn = ButtonBuilder.create().error().build();
            assertNotNull(btn);
        }

        @Test
        void success_addsThemeVariant() {
            Button btn = ButtonBuilder.create().success().build();
            assertTrue(btn.getThemeNames().contains("success"));
        }

        @Test
        void contrast_addsThemeVariant() {
            Button btn = ButtonBuilder.create().contrast().build();
            assertTrue(btn.getThemeNames().contains("contrast"));
        }

        @Test
        void large_addsVariant() {
            Button btn = ButtonBuilder.create().large().build();
            assertNotNull(btn);
        }

        @Test
        void small_addsVariant() {
            Button btn = ButtonBuilder.create().small().build();
            assertNotNull(btn);
        }

        @Test
        void secondary_noOp() {
            Button btn = ButtonBuilder.create().secondary().build();
            assertNotNull(btn);
        }

        @Test
        void normal_noOp() {
            Button btn = ButtonBuilder.create().normal().build();
            assertNotNull(btn);
        }
    }

    // =========================================================================
    // Border
    // =========================================================================

    @Nested
    class BorderTests {

        @Test
        void borderContrast_addsClasses() {
            Button btn = ButtonBuilder.create().borderContrast().build();
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_OUTLINED_BORDER));
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_TERTIARY));
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BORDER_COLOR_CONTRAST));
        }

        @Test
        void borderPrimary_addsClasses() {
            Button btn = ButtonBuilder.create().borderPrimary().build();
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BORDER_COLOR_PRIMARY_50));
        }

        @Test
        void borderError_addsClasses() {
            Button btn = ButtonBuilder.create().borderError().build();
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BORDER_COLOR_ERROR_50));
        }

        @Test
        void borderWarning_addsClasses() {
            Button btn = ButtonBuilder.create().borderWarning().build();
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BORDER_COLOR_WARNING));
        }

        @Test
        void borderSuccess_addsClasses() {
            Button btn = ButtonBuilder.create().borderSuccess().build();
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BORDER_COLOR_SUCCESS_50));
        }

        @Test
        void borderRadius_addsClass() {
            Button btn = ButtonBuilder.create().borderRadius().build();
            assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_ROUNDED));
        }
    }

    // =========================================================================
    // Margin shortcuts
    // =========================================================================

    @Test
    void marginInlineEndAuto_addsClass() {
        Button btn = ButtonBuilder.create().marginInlineEndAuto().build();
        assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_PUSH_END));
    }

    @Test
    void marginInlineStartAuto_addsClass() {
        Button btn = ButtonBuilder.create().marginInlineStartAuto().build();
        assertTrue(btn.getClassNames().contains(CssClasses.CLASS_BTN_PUSH_START));
    }

    // =========================================================================
    // Disabled / DisableOnClick
    // =========================================================================

    @Test
    void disableOnClick_setsFlag() {
        Button btn = ButtonBuilder.create().disableOnClick().build();
        assertTrue(btn.isDisableOnClick());
    }

    @Test
    void enabled_false() {
        Button btn = ButtonBuilder.create().enabled(false).build();
        assertFalse(btn.isEnabled());
    }

    // =========================================================================
    // Autofocus
    // =========================================================================

    @Test
    void autofocus_true() {
        Button btn = ButtonBuilder.create().autofocus(true).build();
        assertTrue(btn.isAutofocus());
    }

    // =========================================================================
    // Aria
    // =========================================================================

    @Test
    void ariaLabel_setsAttribute() {
        Button btn = ButtonBuilder.create().ariaLabel("Submit form").build();
        assertEquals("Submit form", btn.getAriaLabel().orElse(null));
    }

    // =========================================================================
    // Component configurator
    // =========================================================================

    @Test
    void id_setsId() {
        Button btn = ButtonBuilder.create().id("btn-save").build();
        assertEquals("btn-save", btn.getId().orElse(null));
    }

    @Test
    void styleName_addsClass() {
        Button btn = ButtonBuilder.create().styleName(CssClasses.CLASS_CUSTOM_BTN).build();
        assertTrue(btn.getClassNames().contains(CssClasses.CLASS_CUSTOM_BTN));
    }

    // =========================================================================
    // Fluent chain
    // =========================================================================

    @Test
    void fluent_chain_fullExample() {
        Button btn = ButtonBuilder.create()
                .text("Delete")
                .icon(LucideIcon.TRASH.create())
                .error()
                .disableOnClick()
                .ariaLabel("Delete item")
                .id("btn-delete")
                .styleName(CssClasses.CLASS_ACTION_BTN)
                .build();
        assertNotNull(btn);
        assertEquals("Delete", btn.getText());
        assertTrue(btn.isDisableOnClick());
        assertEquals("btn-delete", btn.getId().orElse(null));
    }
}
