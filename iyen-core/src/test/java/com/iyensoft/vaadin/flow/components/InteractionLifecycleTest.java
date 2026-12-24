package com.iyensoft.vaadin.flow.components;

import org.junit.jupiter.api.Test;
import com.vaadin.flow.component.upload.Upload;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.server.streams.UploadMetadata;

import static org.junit.jupiter.api.Assertions.*;

class InteractionLifecycleTest {
    @Test
    void actionBarCreatesAndDiscardsOnlyDeclaredStatusAndProgress() throws Exception {
        StickyActionBar bar = new StickyActionBar();
        var status = StickyActionBar.class.getDeclaredField("statusBlock");
        var progress = StickyActionBar.class.getDeclaredField("progressBlock");
        var left = StickyActionBar.class.getDeclaredField("left");
        status.setAccessible(true);
        progress.setAccessible(true);
        left.setAccessible(true);
        assertNull(status.get(bar));
        assertNull(progress.get(bar));
        assertNull(left.get(bar));
        bar.setProgress("Profile", 120);
        var block = (com.vaadin.flow.component.html.Div) progress.get(bar);
        assertEquals("100", block.getElement().getAttribute("aria-valuenow"));
        bar.setStatus("Save failed", StickyActionBar.Variant.ERROR);
        assertEquals("alert", ((com.vaadin.flow.component.html.Div) status.get(bar)).getElement().getAttribute("role"));
        bar.hideProgress();
        assertNull(progress.get(bar));
        assertNotNull(left.get(bar));
        bar.setStatus((String) null, null);
        assertNull(status.get(bar));
        assertNull(left.get(bar));
        assertEquals(1, bar.getChildren().count());
    }
    @Test
    void builderMenuCreatesOnlyItsTriggerUntilOpenedAndDiscardsItemsOnClose() throws Exception {
        FabMenu menu = FabMenu.builder().item(LucideIcon.EDIT, "Compose", e -> {}).build();
        var buttons = FabMenu.class.getDeclaredField("itemButtons");
        buttons.setAccessible(true);
        assertTrue(((java.util.List<?>) buttons.get(menu)).isEmpty());
        assertEquals(1, menu.getChildren().count());
        assertEquals("false", menu.getTrigger().getElement().getAttribute("aria-expanded"));
        menu.open();
        assertEquals(3, menu.getChildren().count());
        Object first = ((java.util.List<?>) buttons.get(menu)).getFirst();
        menu.close();
        assertEquals(1, menu.getChildren().count());
        assertTrue(((java.util.List<?>) buttons.get(menu)).isEmpty());
        menu.setBackdrop(false);
        menu.open();
        assertEquals(2, menu.getChildren().count());
        assertNotSame(first, ((java.util.List<?>) buttons.get(menu)).getFirst());
        menu.close();
    }

    @Test
    void explicitMenuButtonAccessPreservesCustomizationWithoutMountingClosedItems() {
        FabMenu menu = new FabMenu();
        Fab button = menu.addItem(FabMenuItem.of(LucideIcon.EDIT, "Compose", e -> {}));
        button.setEnabled(false);
        assertEquals(1, menu.getChildren().count());
        menu.open();
        assertSame(button, menu.getItemButtons().getFirst());
        menu.close();
        menu.open();
        assertSame(button, menu.getItemButtons().getFirst());
        assertFalse(button.isEnabled());
        menu.clearItems();
        assertTrue(menu.getItemButtons().isEmpty());
        menu.close();
    }

    @Test
    void collapsedFabRetainsItsAccessibleActionName() {
        Fab button = new Fab(LucideIcon.EDIT).extended("Compose");
        button.collapse();
        assertEquals("", button.getText());
        assertEquals("Compose", button.getElement().getAttribute("aria-label"));
    }

    @Test
    void avatarOptionalContentIsRemovedRatherThanHidden() throws Exception {
        AvatarPicker picker = new AvatarPicker("Customer", null);
        var subtitle = AvatarPicker.class.getDeclaredField("subtitleSpan");
        var initials = AvatarPicker.class.getDeclaredField("initialsButton");
        var feedback = AvatarPicker.class.getDeclaredField("feedback");
        subtitle.setAccessible(true);
        initials.setAccessible(true);
        feedback.setAccessible(true);
        assertNull(subtitle.get(picker));
        assertNull(feedback.get(picker));
        picker.setSubtitle("Choose a logo");
        assertNotNull(subtitle.get(picker));
        picker.setSubtitle("");
        assertNull(subtitle.get(picker));
        picker.hideInitialsButton();
        assertNull(initials.get(picker));
        picker.setInitialsButtonText("Reset");
        assertNull(initials.get(picker));
    }

    @Test
    void avatarUploadsHaveABoundedDefaultAndInvalidDataDoesNotReplaceTheImage() throws Exception {
        AvatarPicker picker = new AvatarPicker("Customer");
        var uploadField = AvatarPicker.class.getDeclaredField("upload");
        uploadField.setAccessible(true);
        Upload upload = (Upload) uploadField.get(picker);
        assertEquals(5 * 1024 * 1024, upload.getMaxFileSize());
        picker.setMaxFileSize(10);
        picker.getAvatar().setImage("original.png");
        var handler = AvatarPicker.class.getDeclaredMethod("handleUpload", UploadMetadata.class, byte[].class);
        handler.setAccessible(true);
        handler.invoke(picker, new UploadMetadata("logo.png", "image/png", 11), new byte[11]);
        assertEquals("original.png", picker.getAvatar().getImage());
        assertEquals(1, picker.getChildren().filter(c -> "alert".equals(c.getElement().getAttribute("role"))).count());
        handler.invoke(picker, new UploadMetadata("logo.png", "image/png", 1), new byte[] {1});
        assertEquals("data:image/png;base64,AQ==", picker.getAvatar().getImage());
        assertEquals(1, picker.getChildren().filter(c -> "status".equals(c.getElement().getAttribute("role"))).count());
        picker.resetToInitials();
        assertNull(picker.getAvatar().getImage());
        assertEquals(3, picker.getChildren().count());
    }

    @Test
    void sheetControlsAreCreatedOnlyForEnabledFeatures() throws Exception {
        Sheet sheet = new Sheet(Sheet.Side.RIGHT);
        var close = Sheet.class.getDeclaredField("closeButton");
        var back = Sheet.class.getDeclaredField("backButton");
        var resize = Sheet.class.getDeclaredField("resizeHandle");
        var handle = Sheet.class.getDeclaredField("handle");
        back.setAccessible(true);
        resize.setAccessible(true);
        handle.setAccessible(true);
        close.setAccessible(true);
        assertNull(close.get(sheet));
        assertNull(back.get(sheet));
        assertNotNull(resize.get(sheet));
        assertNull(handle.get(sheet));
        sheet.setShowBackButton(true);
        assertNotNull(back.get(sheet));
        assertTrue(sheet.isShowBackButton());
        sheet.setShowBackButton(false);
        assertNull(back.get(sheet));
        sheet.setMode(Sheet.Mode.STANDARD);
        assertNotNull(resize.get(sheet));
        sheet.setSide(Sheet.Side.BOTTOM);
        assertNull(resize.get(sheet));
        assertNotNull(handle.get(sheet));
        sheet.setSide(Sheet.Side.RIGHT);
        assertNull(handle.get(sheet));
        assertNotNull(resize.get(sheet));
        sheet.setMode(Sheet.Mode.MODAL);
        assertNotNull(resize.get(sheet));
        sheet.setResizable(false);
        assertNull(resize.get(sheet));
        sheet.setMode(Sheet.Mode.STANDARD);
        assertNull(resize.get(sheet));
        sheet.setResizable(true);
        assertNotNull(resize.get(sheet));
        sheet.setShowCloseButton(true);
        assertNotNull(close.get(sheet));
        sheet.setShowCloseButton(false);
        assertNull(close.get(sheet));
    }

    @Test
    void countBadgeIsNotCreatedUntilRequested() throws Exception {
        Chip chip = Chip.of("All");
        var count = Chip.class.getDeclaredField("countSpan");
        count.setAccessible(true);
        assertNull(count.get(chip));
        assertEquals(1, chip.getChildren().count());
        chip.withCount(12);
        Object badge = count.get(chip);
        assertNotNull(badge);
        chip.withCount(24);
        assertSame(badge, count.get(chip));
        assertEquals(2, chip.getChildren().count());
    }

    @Test
    void clickableRowsRegisterKeyboardActivationOnlyWhileInteractive() throws Exception {
        KeyValueItem row = new KeyValueItem("Invoice", "INV-001");
        var registration = KeyValueItem.class.getDeclaredField("keyboardActivation");
        registration.setAccessible(true);
        assertNull(registration.get(row));
        row.setClickable(true);
        Object listener = registration.get(row);
        assertNotNull(listener);
        assertEquals("button", row.getElement().getAttribute("role"));
        assertEquals("0", row.getElement().getAttribute("tabindex"));
        row.setClickable(true);
        assertSame(listener, registration.get(row));
        row.setClickable(false);
        assertNull(registration.get(row));
        assertEquals("listitem", row.getElement().getAttribute("role"));
        assertFalse(row.getElement().hasAttribute("tabindex"));
    }
}
