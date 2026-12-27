package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.AccessControlEditor;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Capability;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Definition;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Grant;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.PermissionMatrix;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Role;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.RoleGroup;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Action;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Scope;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.SaveRequest;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.SaveResult;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.EditingPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityFormPanel;
import com.iyensoft.vaadin.flow.components.ComparisonMatrix;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Foundation;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Plan;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.ScopeDefinition;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.RoleScopes;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.SeatRule;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.iyensoft.vaadin.flow.components.Panel;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.select.Select;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestAccessControlEditorBuilder {

    @Test
    void arrangesEditorFieldsInEntityFormPanelsWithoutNestedSaveButtons() {
        AccessControlEditor editor = Components.accessControlEditor().definition(definition()).build();

        assertFalse(find(editor, EntityFormPanel.class).isEmpty());
        assertEquals(1, find(editor, StickyActionBar.class).size());
        assertEquals(3, find(editor, ComparisonMatrix.class).size());
        for (TextField field : find(editor, TextField.class)) {
            assertTrue(hasFormPanelAncestor(field)
                    || field.getLabel().startsWith("Scope label for "), field.getLabel());
        }
        for (Select<?> field : find(editor, Select.class)) {
            assertTrue(hasFormPanelAncestor(field)
                    || field.getClassNames().contains(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_GRANT_SELECT), field.getLabel());
        }
        assertEquals(1, find(editor, Button.class).stream()
                .filter(button -> button.getText().startsWith("Save")).count());
        assertFalse(editor.isDirty());
        assertFalse(find(editor, Panel.class).isEmpty());
        for (Button button : find(editor, Button.class).stream()
                .filter(item -> item.getText().equals("Edit")).toList()) {
            Component ancestor = button;
            while (!(ancestor instanceof MaterialHeader) && ancestor.getParent().isPresent()) {
                ancestor = ancestor.getParent().orElseThrow();
            }
            assertTrue(ancestor instanceof MaterialHeader, "Edit belongs in a Panel header");
            assertTrue(ancestor.getParent().orElseThrow() instanceof Panel);
        }
    }

    private static boolean hasFormPanelAncestor(Component component) {
        return component.getParent().map(parent ->
                parent instanceof EntityFormPanel<?> || hasFormPanelAncestor(parent)).orElse(false);
    }

    @Test
    void buildsAnEditableRoleAndCapabilityDefinition() {
        Definition definition = definition();

        AccessControlEditor editor = Components.accessControlEditor().definition(definition).build();

        assertSame(definition, editor.getDefinition());
        assertTrue(editor.getClassNames().contains(CssClasses.CLASS_ACCESS_CONTROL_EDITOR));
        assertTrue(find(editor, TextField.class).stream()
                .anyMatch(field -> field.getLabel().equals("Role name") && field.getValue().equals("Owner")));
        assertTrue(find(editor, TextField.class).stream()
                .anyMatch(field -> field.getLabel().equals("Capability name")
                        && field.getValue().equals("View records")));
        assertEquals(1, find(editor, Button.class).stream()
                .filter(button -> button.getText().equals("Save changes")).count());
        assertFalse(find(editor, Button.class).stream()
                .filter(button -> button.getText().equals("Save changes"))
                .findFirst().orElseThrow().isEnabled());
    }

    @Test
    void rejectsCapabilitiesWithMissingRoleGrants() {
        RoleGroup group = new RoleGroup("workspace", "Workspace", "", List.of(
                new Role("owner", "Owner", "", 1), new Role("viewer", "Viewer", "", 2)));
        Capability capability = new Capability("view", "Records", "View records", "",
                Map.of("owner", Grant.full()));
        PermissionMatrix matrix = new PermissionMatrix("workspace-matrix", "workspace", "Workspace access", "",
                List.of(capability));

        assertThrows(IllegalArgumentException.class,
                () -> new Definition("Access", "", List.of(group), List.of(matrix)));
    }

    @Test
    void rejectsMatricesThatReferenceUnknownRoleGroups() {
        PermissionMatrix matrix = new PermissionMatrix("matrix", "missing", "Access", "", List.of());

        assertThrows(IllegalArgumentException.class,
                () -> new Definition("Access", "", List.of(), List.of(matrix)));
    }

    @Test
    void saveEmitsTheEditedImmutableDefinitionAndResetsTheDraft() {
        Definition definition = definition();
        AtomicReference<Definition> saved = new AtomicReference<>();
        AccessControlEditor editor = Components.accessControlEditor()
                .definition(definition)
                .onSave(saved::set)
                .build();

        find(editor, TextField.class).stream()
                .filter(field -> field.getLabel().equals("Role name"))
                .findFirst().orElseThrow().setValue("Workspace owner");
        findButton(editor, "Save changes").click();

        assertEquals("Workspace owner", saved.get().roleGroups().get(0).roles().get(0).name());
        assertEquals(saved.get(), editor.getDefinition());
        assertFalse(findButton(editor, "Save changes").isEnabled());
    }

    @Test
    void cancelRestoresTheSavedDefinitionAndNotifiesTheApplication() {
        Definition definition = definition();
        AtomicInteger cancelCalls = new AtomicInteger();
        AccessControlEditor editor = Components.accessControlEditor()
                .definition(definition)
                .onCancel(cancelCalls::incrementAndGet)
                .build();

        find(editor, TextField.class).stream()
                .filter(field -> field.getLabel().equals("Role name"))
                .findFirst().orElseThrow().setValue("Unsaved role name");
        findButton(editor, "Cancel").click();

        assertEquals(1, cancelCalls.get());
        assertSame(definition, editor.getDefinition());
        assertEquals("Owner", find(editor, TextField.class).stream()
                .filter(field -> field.getLabel().equals("Role name"))
                .findFirst().orElseThrow().getValue());
    }

    @Test
    void invalidRequiredFieldsPreventSave() {
        AtomicInteger saveCalls = new AtomicInteger();
        AccessControlEditor editor = Components.accessControlEditor()
                .definition(definition())
                .onSave(ignored -> saveCalls.incrementAndGet())
                .build();
        TextField roleName = find(editor, TextField.class).stream()
                .filter(field -> field.getLabel().equals("Role name"))
                .findFirst().orElseThrow();
        roleName.setValue("");

        findButton(editor, "Save changes").click();

        assertEquals(0, saveCalls.get());
        assertTrue(roleName.isInvalid());
    }

    @Test
    void rejectsNullGrantValues() {
        Map<String, Grant> grants = new java.util.LinkedHashMap<>();
        grants.put("owner", null);

        assertThrows(NullPointerException.class,
                () -> new Capability("view", "Records", "View records", "", grants));
    }

    @Test
    void rejectedSavePreservesDraftBaselineAndVersion() {
        Definition original = boundDefinition("records:view", Grant.full());
        AtomicReference<SaveRequest> received = new AtomicReference<>();
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .definition(original, "7").saveHandler(request -> {
                    received.set(request);
                    return SaveResult.rejected("This role is assigned to staff.");
                }).build();
        field(editor, "Role name").setValue("Supervisor");
        findButton(editor, "Save changes").click();

        assertSame(original, received.get().previousDefinition());
        assertEquals("7", received.get().expectedVersion());
        assertEquals("Supervisor", received.get().definition().roleGroups().get(0).roles().get(0).name());
        assertSame(original, editor.getDefinition());
        assertEquals("7", editor.getVersion());
        assertTrue(editor.isDirty());
        assertEquals("Supervisor", field(editor, "Role name").getValue());
        assertTrue(editor.getElement().getTextRecursively().contains("This role is assigned to staff."));
        findButton(editor, "Cancel").click();
        assertEquals("Owner", field(editor, "Role name").getValue());
    }

    @Test
    void successfulSaveAdvancesVersionAndNotifiesAfterCommit() {
        AtomicReference<SaveRequest> received = new AtomicReference<>();
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .definition(boundDefinition("records:view", Grant.full()), "7")
                .saveHandler(request -> {
                    received.set(request);
                    return SaveResult.saved(Integer.toString(Integer.parseInt(request.expectedVersion()) + 1));
                }).build();
        editor.addSaveListener(event -> {
            assertSame(event.getDefinition(), editor.getDefinition());
            assertFalse(editor.isDirty());
        });
        field(editor, "Role name").setValue("Supervisor");
        findButton(editor, "Save changes").click();
        assertEquals("8", editor.getVersion());
        field(editor, "Role name").setValue("Lead");
        findButton(editor, "Save changes").click();
        assertEquals("8", received.get().expectedVersion());
        assertEquals("9", editor.getVersion());
        assertThrows(UnsupportedOperationException.class,
                () -> editor.getDefinition().roleGroups().clear());
        assertThrows(UnsupportedOperationException.class, () -> editor.getDefinition().permissionMatrices().get(0)
                .capabilities().get(0).grants().clear());
    }

    @Test
    void persistenceExceptionsPropagateWithoutAcceptingTheDraft() {
        Definition original = definition();
        AccessControlEditor editor = Components.accessControlEditor().definition(original, "7")
                .saveHandler(request -> { throw new IllegalStateException("Database unavailable"); }).build();
        field(editor, "Role name").setValue("Supervisor");

        assertThrows(IllegalStateException.class, () -> findButton(editor, "Save changes").click());
        assertSame(original, editor.getDefinition());
        assertEquals("7", editor.getVersion());
        assertTrue(editor.isDirty());
    }

    @Test
    void noHandlerDoesNotPretendToSave() {
        AccessControlEditor editor = Components.accessControlEditor().definition(definition()).build();
        field(editor, "Role name").setValue("Supervisor");
        findButton(editor, "Save changes").click();
        assertTrue(editor.isDirty());
        assertTrue(editor.getElement().getTextRecursively().contains("No save handler is configured"));
    }

    @Test
    void scopeSelectionPersistsStableIdsInsteadOfDisplayLabels() {
        AtomicReference<Definition> saved = new AtomicReference<>();
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .definition(boundDefinition("records:view", Grant.full())).onSave(saved::set).build();
        choose(selection(editor, "View records - Owner"), "scope:own");
        findButton(editor, "Save changes").click();
        Grant grant = saved.get().permissionMatrices().get(0).capabilities().get(0).grants().get("owner");
        assertEquals("own", grant.scopeId());
        assertEquals("Own records", grant.label());
    }

    @Test
    void rebindingAnActionResetsAllGrantsToNoAccess() {
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .definition(boundDefinition("records:view", Grant.scoped("own", "Own records")))
                .onSave(ignored -> { }).build();
        choose(selection(editor, "Application action"), "records:edit");
        findButton(editor, "Save changes").click();
        Capability capability = editor.getDefinition().permissionMatrices().get(0).capabilities().get(0);
        assertEquals("records:edit", capability.actionKey());
        assertEquals(Grant.none(), capability.grants().get("owner"));
    }

    @Test
    void unrecognizedActionsAndScopesCannotReachTheSaveHandler() {
        AtomicInteger saves = new AtomicInteger();
        for (Definition invalid : List.of(
                boundDefinition("unknown", Grant.full()),
                boundDefinition("records:view", Grant.scoped("unknown", "Unknown")))) {
            AccessControlEditor editor = Components.accessControlEditor().actions(catalog()).definition(invalid)
                    .onSave(ignored -> saves.incrementAndGet()).build();
            field(editor, "Role name").setValue("Supervisor");
            findButton(editor, "Save changes").click();
            assertTrue(editor.isDirty());
        }
        assertEquals(0, saves.get());
    }

    @Test
    void duplicateActionBindingsInAMatrixAreRejected() {
        Definition original = boundDefinition("records:view", Grant.full());
        PermissionMatrix matrix = original.permissionMatrices().get(0);
        Capability duplicate = new Capability("second", "", "Second", "", Map.of("owner", Grant.none()),
                "records:view");
        Definition invalid = new Definition(original.title(), "", original.roleGroups(), List.of(
                new PermissionMatrix(matrix.id(), matrix.roleGroupId(), matrix.title(), "",
                        List.of(matrix.capabilities().get(0), duplicate))));
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog()).definition(invalid)
                .onSave(ignored -> { throw new AssertionError("Invalid policy must not be saved"); }).build();
        field(editor, "Role name").setValue("Supervisor");
        findButton(editor, "Save changes").click();
        assertTrue(editor.getElement().getTextRecursively().contains("only once"));
    }

    @Test
    void protectedRolesAndCapabilitiesCannotBeDeletedThroughTheirContainers() {
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .editingPolicy(new EditingPolicy(true, true, true, true, true,
                        Set.of("owner"), Set.of("view-records")))
                .definition(boundDefinition("records:view", Grant.full())).build();
        assertTrue(field(editor, "Role name").isReadOnly());
        assertTrue(field(editor, "Capability name").isReadOnly());
        assertTrue(selection(editor, "Application action").isReadOnly());
        for (String action : List.of("Remove role", "Remove capability", "Remove group", "Remove matrix")) {
            assertFalse(findButton(editor, action).isEnabled());
        }
        assertFalse(selection(editor, "View records - Owner").isReadOnly());
        assertTrue(findButton(editor, "Add role").isEnabled());
    }

    @Test
    void grantsOnlyPolicyLocksStructureButAllowsGrantEdits() {
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .editingPolicy(EditingPolicy.grantsOnly())
                .definition(boundDefinition("records:view", Grant.full())).build();
        for (String action : List.of("Add role group", "Add role", "Add capability matrix", "Add capability",
                "Remove group", "Remove role", "Remove matrix", "Remove capability")) {
            assertFalse(findButton(editor, action).isEnabled());
        }
        assertTrue(field(editor, "Group name").isReadOnly());
        assertFalse(selection(editor, "View records - Owner").isReadOnly());
    }

    @Test
    void hostCanOmitRoleHierarchyWithoutDroppingRolesFromGrantSaves() {
        Definition original = boundDefinition("records:view", Grant.full());
        AtomicReference<SaveRequest> saved = new AtomicReference<>();
        AccessControlEditor editor = Components.accessControlEditor().actions(catalog())
                .roleHierarchy(false).editingPolicy(EditingPolicy.grantsOnly())
                .definition(original, "7").saveHandler(request -> {
                    saved.set(request);
                    return SaveResult.saved("8");
                }).build();

        assertTrue(find(editor, Panel.class).stream().noneMatch(panel ->
                "Role hierarchy".equals(panel.getElement().getAttribute("aria-label"))));
        assertTrue(find(editor, Button.class).stream().noneMatch(button ->
                "Add role group".equals(button.getText())));
        assertTrue(find(editor, TextField.class).stream().noneMatch(field ->
                "Role name".equals(field.getLabel())));
        choose(selection(editor, "View records - Owner"), "none");
        findButton(editor, "Save changes").click();

        assertEquals(original.roleGroups(), saved.get().definition().roleGroups());
        assertSame(original, saved.get().previousDefinition());
        assertEquals("7", saved.get().expectedVersion());
        assertEquals(Grant.none(), editor.getDefinition().permissionMatrices().get(0)
                .capabilities().get(0).grants().get("owner"));
        assertEquals("8", editor.getVersion());
        assertFalse(editor.isDirty());
        assertTrue(find(editor, Button.class).stream().noneMatch(button ->
                "Add role group".equals(button.getText())));
    }

    @Test
    void actionOnlyEditorDoesNotMountUnsupportedEmptyFoundationSections() {
        var editor = Components.accessControlEditor()
                .actions(List.of(new Action("records:view", "View records", List.of())))
                .editingPolicy(EditingPolicy.grantsOnly())
                .definition(boundDefinition("records:view", Grant.full())).build();
        assertTrue(find(editor, Panel.class).stream().noneMatch(panel ->
                "Scope vocabulary".equals(panel.getElement().getAttribute("aria-label"))
                        || "Seats & plan rules".equals(panel.getElement().getAttribute("aria-label"))));
        assertFalse(editor.getElement().getTextRecursively().contains("Limited to a subset"));
        assertFalse(selection(editor, "View records - Owner").isReadOnly());
    }

    @Test
    void rankValidationPreventsModelConstructionExceptions() {
        AccessControlEditor editor = Components.accessControlEditor().definition(definition())
                .onSave(ignored -> { throw new AssertionError("Invalid rank must not be saved"); }).build();
        find(editor, IntegerField.class).get(0).setValue(0);
        findButton(editor, "Save changes").click();
        assertTrue(editor.isDirty());
        assertTrue(editor.getElement().getTextRecursively().contains("Rank must be positive"));
    }

    @Test
    void catalogsRejectDuplicateActionAndScopeKeys() {
        assertThrows(IllegalArgumentException.class,
                () -> Components.accessControlEditor().actions(List.of(catalog().get(0), catalog().get(0))));
        assertThrows(IllegalArgumentException.class, () -> new Action("view", "View",
                List.of(new Scope("own", "Own"), new Scope("own", "Duplicate"))));
        assertThrows(IllegalArgumentException.class, () -> new Scope("", "Missing key"));
    }

    @Test
    void applicationCannotAccidentallyConfigureTwoPersistenceHandlers() {
        assertThrows(IllegalStateException.class, () -> Components.accessControlEditor().definition(definition())
                .onSave(ignored -> { }).saveHandler(request -> SaveResult.saved("1")).build());
    }

    @Test
    void restrictionsAreRecheckedBeforePersistence() {
        AccessControlEditor editor = Components.accessControlEditor().definition(definition())
                .editingPolicy(EditingPolicy.grantsOnly())
                .onSave(ignored -> { throw new AssertionError("Read-only metadata must not be persisted"); }).build();
        field(editor, "Role name").setValue("Changed programmatically");
        findButton(editor, "Save changes").click();
        assertTrue(editor.isDirty());
        assertTrue(editor.getElement().getTextRecursively().contains("Roles are not editable"));
    }

    @Test
    void applicationBoundaryCanReuseBindingValidationWithoutAComponent() {
        assertTrue(AccessControlEditor.validateBindings(
                boundDefinition("records:view", Grant.scoped("own", "Own records")), catalog()).isEmpty());
        assertFalse(AccessControlEditor.validateBindings(
                boundDefinition("records:view", Grant.full()), List.of()).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> AccessControlEditor.validateBindings(
                boundDefinition("unknown", Grant.full()), catalog()).clear());
    }

    @Test
    void filtersDoNotDirtyThePolicyOrDiscardHiddenEdits() {
        AccessControlEditor editor = Components.accessControlEditor().definition(definition())
                .onSave(ignored -> { }).build();
        field(editor, "Search capabilities").setValue("no matching capability");
        assertFalse(editor.isDirty());
        field(editor, "Capability name").setValue("Edited while filtered");
        findButton(editor, "Save changes").click();
        assertEquals("Edited while filtered",
                editor.getDefinition().permissionMatrices().get(0).capabilities().get(0).name());
    }

    @Test
    void addingAndRemovingRolesKeepsGrantCellsAligned() {
        AccessControlEditor editor = Components.accessControlEditor().definition(definition())
                .onSave(ignored -> { }).build();
        findButton(editor, "Add role").click();
        findButton(editor, "Save changes").click();
        Role added = editor.getDefinition().roleGroups().get(0).roles().get(1);
        assertEquals(Grant.none(), editor.getDefinition().permissionMatrices().get(0).capabilities().get(0)
                .grants().get(added.id()));
        find(editor, Button.class).stream().filter(button -> button.getText().equals("Remove role"))
                .toList().get(1).click();
        findButton(editor, "Save changes").click();
        assertEquals(Set.of("owner"), editor.getDefinition().permissionMatrices().get(0).capabilities().get(0)
                .grants().keySet());
    }

    @Test
    void stagesAndCancelsVocabularyPlanAndSeatRuleEdits() {
        Definition original = foundationDefinition();
        AccessControlEditor editor = Components.accessControlEditor().definition(original)
                .onSave(ignored -> { }).build();
        field(editor, "Scope name").setValue("Personal records");
        field(editor, "Monthly base").setValue("140.50");
        field(editor, "Rule description").setValue("Pending invitations expire after seven days.");
        assertSame(original, editor.getDefinition());
        assertTrue(editor.isDirty());
        findButton(editor, "Save changes").click();
        assertEquals("Personal records", editor.getDefinition().foundation().vocabulary().get(0).name());
        assertEquals(new BigDecimal("140.50"), editor.getDefinition().foundation().plans().get(0).monthlyBase());
        assertEquals("Pending invitations expire after seven days.",
                editor.getDefinition().foundation().seatRules().get(0).description());
        field(editor, "Monthly base").setValue("999");
        findButton(editor, "Cancel").click();
        assertEquals(new BigDecimal("140.50"), editor.getDefinition().foundation().plans().get(0).monthlyBase());
        assertEquals("140.50", field(editor, "Monthly base").getValue());
    }

    @Test
    void rejectsInvalidPlanTextAndCapsWithoutLosingTheBuffer() {
        AtomicInteger saves = new AtomicInteger();
        AccessControlEditor editor = Components.accessControlEditor().definition(foundationDefinition())
                .onSave(ignored -> saves.incrementAndGet()).build();
        field(editor, "Monthly base").setValue("-5");
        findButton(editor, "Save changes").click();
        assertEquals(0, saves.get());
        assertEquals("-5", field(editor, "Monthly base").getValue());
        assertTrue(editor.getElement().getTextRecursively().contains("nonnegative"));
        field(editor, "Monthly base").setValue("130");
        field(editor, "Seat cap").setValue("2");
        findButton(editor, "Save changes").click();
        assertEquals(0, saves.get());
        field(editor, "Seat cap").setValue("15");
        findButton(editor, "Save changes").click();
        assertEquals(1, saves.get());
    }

    @Test
    void rechecksFoundationLocksAtSaveAndRetainsRejectedDrafts() {
        AccessControlEditor editor = Components.accessControlEditor().definition(foundationDefinition())
                .editingPolicy(EditingPolicy.grantsOnly())
                .onSave(ignored -> { throw new AssertionError("Locked metadata saved"); }).build();
        assertTrue(field(editor, "Plan name").isReadOnly());
        assertTrue(field(editor, "Scope name").isReadOnly());
        field(editor, "Plan name").setValue("Changed programmatically");
        findButton(editor, "Save changes").click();
        assertTrue(editor.getElement().getTextRecursively().contains("Plans are not editable"));
        findButton(editor, "Cancel").click();
        assertEquals("Starter", field(editor, "Plan name").getValue());
    }

    @Test
    void rejectsDuplicateVocabularyIdsAndUserScopesOnRoles() {
        ScopeDefinition userScope = new ScopeDefinition("inventory", "Inventory", "Module", "",
                AccessControlEditor.ScopeTarget.USER);
        assertThrows(IllegalArgumentException.class, () -> new Foundation(List.of(userScope, userScope),
                List.of(), List.of(), List.of(), "", "", ""));
        Foundation invalid = new Foundation(List.of(userScope),
                List.of(new RoleScopes("workspace", "owner", List.of("inventory"))),
                List.of(), List.of(), "", "", "");
        assertThrows(IllegalArgumentException.class, () -> new Definition("Access", "",
                definition().roleGroups(), definition().permissionMatrices(), invalid));
        assertThrows(IllegalArgumentException.class, () -> new Plan("bad", "Bad", "USD",
                BigDecimal.ZERO, 4, null, 3));
    }

    @Test
    void createsRoleScopeControlsOnDemandAndRetainsTheirDraftWhenToggled() {
        AccessControlEditor editor = Components.accessControlEditor().definition(foundationDefinition())
                .onSave(ignored -> { }).build();
        assertTrue(find(editor, Select.class).stream()
                .noneMatch(select -> select.getLabel().equals("Own records")));
        Button edit = find(editor, Button.class).stream()
                .filter(button -> "Edit Owner scopes".equals(button.getElement().getAttribute("aria-label")))
                .findFirst().orElseThrow();
        edit.click();
        Select<?> assignment = selection(editor, "Own records");
        choose(assignment, "not-assigned");
        edit.click();
        edit.click();
        assertSame(assignment, selection(editor, "Own records"));
        assertEquals("not-assigned", assignment.getValue());
        findButton(editor, "Save changes").click();
        assertTrue(editor.getDefinition().foundation().roleScopes().get(0).scopeIds().isEmpty());
    }

    @Test
    void removesDescriptiveAssignmentsAlongWithTheirRole() {
        AccessControlEditor editor = Components.accessControlEditor().definition(foundationDefinition())
                .onSave(ignored -> { }).build();
        findButton(editor, "Remove role").click();
        findButton(editor, "Save changes").click();
        assertTrue(editor.getDefinition().foundation().roleScopes().isEmpty());
    }

    private static Definition foundationDefinition() {
        Definition original = definition();
        return new Definition(original.title(), original.description(), original.roleGroups(),
                original.permissionMatrices(), new Foundation(
                        List.of(new ScopeDefinition("own", "Own records", "Record set", "Personally owned records.")),
                        List.of(new RoleScopes("workspace", "owner", List.of("own"))),
                        List.of(new Plan("starter", "Starter", "USD", new BigDecimal("120"), 5,
                                new BigDecimal("18"), 10)),
                        List.of(new SeatRule("invites", "Pending invitations", "Hold a seat for fourteen days.")),
                        "", "Bill used seats.", ""));
    }

    private static List<Action> catalog() {
        return List.of(
                new Action("records:view", "View records", List.of(new Scope("own", "Own records"))),
                new Action("records:edit", "Edit records", List.of()));
    }

    private static Definition boundDefinition(String actionKey, Grant grant) {
        Definition original = definition();
        return new Definition(original.title(), "", original.roleGroups(), List.of(
                new PermissionMatrix("workspace-matrix", "workspace", "Workspace access", "", List.of(
                        new Capability("view-records", "Records", "View records", "",
                                Map.of("owner", grant), actionKey)))));
    }

    private static TextField field(Component root, String label) {
        return find(root, TextField.class).stream().filter(field -> field.getLabel().equals(label))
                .findFirst().orElseThrow();
    }

    private static Select<?> selection(Component root, String label) {
        return find(root, Select.class).stream().filter(select -> select.getLabel().equals(label))
                .findFirst().orElseThrow(() -> new AssertionError("Select not found: " + label + "; found labels: "
                        + find(root, Select.class).stream().map(Select::getLabel).toList()));
    }

    private static <T> void choose(Select<T> select, Object value) {
        select.setValue(select.getListDataView().getItems().filter(value::equals).findFirst().orElseThrow());
    }

    private static Definition definition() {
        Role role = new Role("owner", "Owner", "Full access.", 1);
        RoleGroup group = new RoleGroup("workspace", "Workspace", "", List.of(role));
        Capability capability = new Capability("view-records", "Records", "View records", "",
                Map.of(role.id(), Grant.full()));
        PermissionMatrix matrix = new PermissionMatrix("workspace-matrix", group.id(), "Workspace access", "",
                List.of(capability));
        return new Definition("Access control", "Manage access.", List.of(group), List.of(matrix));
    }

    private static <T extends Component> List<T> find(Component root, Class<T> type) {
        List<T> matches = root.getChildren().filter(type::isInstance).map(type::cast).toList();
        return java.util.stream.Stream.concat(matches.stream(),
                        root.getChildren().flatMap(child -> find(child, type).stream()))
                .toList();
    }

    private static Button findButton(Component root, String text) {
        return find(root, Button.class).stream()
                .filter(button -> button.getText().equals(text))
                .findFirst().orElseThrow();
    }
}
