package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.IconBadge;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestIconBadge {

    @Test
    void constructor_defaultVariant_doesNotAddModifierClass() {
        IconBadge badge = new IconBadge(LucideIcon.CIRCLE_HELP, Alert.Variant.DEFAULT);

        assertNull(badge.getVariant());
        assertTrue(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE));
        assertFalse(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_DEFAULT));
        assertFalse(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_INFO));
    }

    @Test
    void setVariant_replacesPreviousModifierClass() {
        IconBadge badge = new IconBadge(LucideIcon.CIRCLE_HELP, Alert.Variant.WARNING);

        badge.setVariant(Alert.Variant.SUCCESS);

        assertEquals(Alert.Variant.SUCCESS, badge.getVariant());
        assertFalse(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_WARNING));
        assertTrue(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_SUCCESS));
    }

    @Test
    void setVariant_null_clearsModifierClass() {
        IconBadge badge = new IconBadge(LucideIcon.CIRCLE_HELP, Alert.Variant.INFO);

        badge.setVariant(null);

        assertNull(badge.getVariant());
        assertFalse(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_INFO));
    }

    @Test
    void setText_addsTextSlotAndKeepsIconBadgeVisible() {
        IconBadge badge = IconBadge.builder(LucideIcon.CIRCLE_HELP.create(), Alert.Variant.INFO).build();

        badge.setText("Draft");

        assertEquals("Draft", badge.getText());
        assertTrue(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_HAS_TEXT));
        assertFalse(badge.getElement().hasAttribute("aria-hidden"));
    }

    @Test
    void setText_updatesText_andClearTextRestoresIconOnlyMode() {
        IconBadge badge = IconBadge.builder(LucideIcon.CIRCLE_HELP.create(), Alert.Variant.INFO).build();

        badge.setText("Draft");
        badge.setText("Published");
        badge.clearText();

        assertEquals("", badge.getText());
        assertFalse(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_HAS_TEXT));
        assertTrue(badge.getElement().hasAttribute("aria-hidden"));
    }

    @Test
    void builder_and_fluent_text_api_work_together() {
        IconBadge badge = IconBadge.builder(LucideIcon.CIRCLE_HELP.create(), Alert.Variant.INFO, IconBadge.Size.SM, "Draft").build();

        assertEquals("Draft", badge.getText());
        assertTrue(badge.hasText());
        assertTrue(badge.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_HAS_TEXT));

        badge.text("Published");

        assertEquals("Published", badge.getText());
        assertTrue(badge.hasText());
    }

    @Test
    void pill_text_mode_keeps_compact_and_spacious_size_presets() {
        IconBadge compact = IconBadge.builder(LucideIcon.CIRCLE_HELP.create(), Alert.Variant.INFO, IconBadge.Size.XS, "Draft").build();
        IconBadge spacious = IconBadge.builder(LucideIcon.CHECK_CIRCLE.create(), Alert.Variant.SUCCESS, IconBadge.Size.XL, "Published").build();

        assertEquals(IconBadge.Size.XS, compact.getBadgeSize());
        assertEquals(IconBadge.Size.XL, spacious.getBadgeSize());
        assertTrue(compact.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_HAS_TEXT));
        assertTrue(spacious.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_HAS_TEXT));
        assertTrue(compact.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_XS));
        assertTrue(spacious.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_XL));

        compact.clearText();
        spacious.text("Archived");

        assertFalse(compact.hasText());
        assertEquals("Archived", spacious.getText());
        assertTrue(spacious.hasText());
        assertEquals(IconBadge.Size.XL, spacious.getBadgeSize());
    }

    @Test
    void size_preset_roundTrips_for_new_variants() {
        IconBadge xs = IconBadge.builder(LucideIcon.CIRCLE_HELP.create(), Alert.Variant.INFO, IconBadge.Size.XS).build();
        IconBadge xl = IconBadge.builder(LucideIcon.CIRCLE_HELP.create(), Alert.Variant.INFO, IconBadge.Size.XL).build();

        assertEquals(IconBadge.Size.XS, xs.getBadgeSize());
        assertTrue(xs.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_XS));

        assertEquals(IconBadge.Size.XL, xl.getBadgeSize());
        assertTrue(xl.getClassNames().contains(CssClasses.CLASS_ICON_BADGE_XL));
    }
}



