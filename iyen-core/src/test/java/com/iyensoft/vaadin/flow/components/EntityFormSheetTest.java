package com.iyensoft.vaadin.flow.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.vaadin.flow.component.UI;

import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.holonplatform.vaadin.flow.HasUnsavedChanges;

class EntityFormSheetTest {

    private static final String[] TEN = { "a", "b", "c", "d", "e", "f", "g", "h", "i", "j" };

    private final List<Wide> saved = new ArrayList<>();

    @BeforeEach
    void ui() {
        UI.setCurrent(new UI());
    }

    @AfterEach
    void noUi() {
        UI.setCurrent(null);
        AccessPolicy.use(null);
    }

    private EntityFormDefinition<Wide> definition(int fields) {
        String[] names = java.util.Arrays.copyOf(TEN, fields);
        return EntityFormDefinition.of(Wide.class, Wide::new, form -> form.formStep("Details", "", s -> s.fields(names)))
                .save(entity -> {
                    saved.add(entity);
                    return null;
                });
    }

    @Test
    void nineFieldsOpenInSheetAndTenInPage() {
        assertEquals(9, definition(9).fieldCount());
        assertEquals(EntityFormMode.SHEET, definition(9).resolve(EntityFormMode.AUTO));
        assertEquals(10, definition(10).fieldCount());
        assertEquals(EntityFormMode.PAGE, definition(10).resolve(EntityFormMode.AUTO));
    }

    @Test
    void thresholdIsConfigurable() {
        assertEquals(EntityFormMode.PAGE, definition(9).sheetThreshold(5).resolve(EntityFormMode.AUTO));
        assertEquals(EntityFormMode.SHEET, definition(10).sheetThreshold(11).resolve(EntityFormMode.AUTO));
    }

    @Test
    void explicitModeAndCountOverrideWin() {
        assertEquals(EntityFormMode.PAGE, definition(3).resolve(EntityFormMode.PAGE));
        assertEquals(EntityFormMode.SHEET, definition(12).resolve(EntityFormMode.SHEET));
        assertEquals(EntityFormMode.PAGE, definition(3).fieldCountOverride(40).resolve(EntityFormMode.AUTO));
        assertEquals(EntityFormMode.PAGE, definition(3).mode(EntityFormMode.PAGE).resolve(EntityFormMode.AUTO));
    }

    @Test
    void saveClosesTheSheetAndRunsTheCallback() {
        AtomicInteger refreshed = new AtomicInteger();
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3)).onSaved(refreshed::incrementAndGet);
        sheet.open();
        assertTrue(sheet.sheet().isOpen());
        sheet.markDirty();
        assertTrue(sheet.hasUnsavedChanges());

        assertTrue(sheet.save());

        assertEquals(1, saved.size());
        assertEquals(1, refreshed.get());
        assertFalse(sheet.sheet().isOpen());
        assertFalse(sheet.isDirty());
        assertFalse(sheet.hasUnsavedChanges());
    }

    @Test
    void editBindsTheExistingEntity() {
        Wide existing = new Wide();
        existing.setA("kept");
        EntityFormSheet<Wide> sheet = EntityFormSheet.edit(definition(3), existing);
        sheet.open();

        assertTrue(sheet.save());

        assertEquals(1, saved.size());
        assertEquals("kept", saved.get(0).getA());
    }

    @Test
    void cleanCancelClosesWithoutAsking() {
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3));
        sheet.open();

        sheet.cancel();

        assertFalse(sheet.sheet().isOpen());
        assertTrue(saved.isEmpty());
    }

    @Test
    void dirtyCancelKeepsTheSheetOpenUntilConfirmed() {
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3));
        sheet.open();
        sheet.markDirty();

        sheet.cancel();

        assertTrue(sheet.sheet().isOpen(), "the discard dialog is shown instead of closing");
        assertTrue(sheet.hasUnsavedChanges());
        assertTrue(saved.isEmpty());
    }

    @Test
    void failedSaveKeepsTheSheetOpen() {
        EntityFormDefinition<Wide> failing = EntityFormDefinition
                .of(Wide.class, Wide::new, form -> form.formStep("Details", "", s -> s.fields("a")))
                .save(entity -> "nope");
        AtomicInteger refreshed = new AtomicInteger();
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(failing).onSaved(refreshed::incrementAndGet);
        sheet.open();
        sheet.markDirty();

        assertFalse(sheet.save());

        assertTrue(sheet.sheet().isOpen());
        assertTrue(sheet.hasUnsavedChanges());
        assertEquals(0, refreshed.get());
        assertNull(null);
    }

    @Test
    void sharedContractReportsOnlyOpenDirtySheets() {
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3));
        HasUnsavedChanges source = sheet;
        assertFalse(source.hasUnsavedChanges());
        sheet.open();
        assertFalse(source.hasUnsavedChanges());
        sheet.markDirty();
        assertTrue(source.hasUnsavedChanges());
    }

    @Test
    void reopeningAfterSaveDoesNotBypassTheCloseGuard() {
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3));
        sheet.open();
        sheet.markDirty();
        assertTrue(sheet.save());

        sheet.open();
        sheet.markDirty();
        sheet.cancel();

        assertTrue(sheet.sheet().isOpen());
        assertTrue(sheet.hasUnsavedChanges());
    }

    @Test
    void deniedCreateAndEditNeverOpenTheSheet() {
        AccessPolicy.use(AccessPolicy.none());
        EntityFormSheet<Wide> create = EntityFormSheet.create(definition(3));
        create.open();
        assertFalse(create.sheet().isOpen());

        EntityFormSheet<Wide> edit = EntityFormSheet.edit(definition(3), new Wide());
        edit.open();
        assertFalse(edit.sheet().isOpen());
    }

    @Test
    void createAndEditPermissionsAreIndependent() {
        AccessPolicy.use(AccessPolicy.of("wide:UPDATE"::equals));
        EntityFormDefinition<Wide> def = definition(3);
        assertFalse(def.mayCreate());
        assertTrue(def.mayEdit());
        EntityFormSheet<Wide> edit = EntityFormSheet.edit(def, new Wide());
        edit.open();
        assertTrue(edit.sheet().isOpen());
    }

    @Test
    void resourceNameOverridesTheConvention() {
        AccessPolicy.use(AccessPolicy.of("people:CREATE"::equals));
        assertFalse(definition(3).mayCreate());
        assertTrue(definition(3).resource("people").mayCreate());
    }

    @Test
    void serviceRefusalKeepsTheSheetOpen() {
        AtomicInteger refreshed = new AtomicInteger();
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3).save(w -> {
            throw new SecurityException("Missing permission: wide:CREATE");
        })).onSaved(refreshed::incrementAndGet);
        sheet.open();

        assertFalse(sheet.save());

        assertTrue(sheet.sheet().isOpen());
        assertEquals(0, refreshed.get());
    }

    @Test
    void unrestrictedByDefault() {
        assertTrue(definition(3).mayCreate());
        assertTrue(definition(3).mayEdit());
    }

    @Test
    void permissionRevokedWhileOpenBlocksSave() {
        boolean[] allowed = { true };
        AccessPolicy.use(AccessPolicy.of(p -> allowed[0]));
        EntityFormSheet<Wide> sheet = EntityFormSheet.create(definition(3));
        sheet.open();
        allowed[0] = false;

        assertFalse(sheet.save());
        assertTrue(saved.isEmpty());
    }

    @SuppressWarnings("unused")
    private static void typeCheck(EntityFormBuilder.Saver<Wide> saver) {
    }

    public static class Wide {
        private String a, b, c, d, e, f, g, h, i, j;

        public String getA() { return a; }
        public void setA(String v) { a = v; }
        public String getB() { return b; }
        public void setB(String v) { b = v; }
        public String getC() { return c; }
        public void setC(String v) { c = v; }
        public String getD() { return d; }
        public void setD(String v) { d = v; }
        public String getE() { return e; }
        public void setE(String v) { e = v; }
        public String getF() { return f; }
        public void setF(String v) { f = v; }
        public String getG() { return g; }
        public void setG(String v) { g = v; }
        public String getH() { return h; }
        public void setH(String v) { h = v; }
        public String getI() { return i; }
        public void setI(String v) { i = v; }
        public String getJ() { return j; }
        public void setJ(String v) { j = v; }
    }
}
