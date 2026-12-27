package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AccessControlEditor;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Action;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Capability;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Definition;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.EditingPolicy;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Grant;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.GrantKind;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.PermissionMatrix;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Role;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.RoleGroup;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.SaveRequest;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.SaveResult;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Scope;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Foundation;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.ScopeDefinition;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.RoleScopes;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.Plan;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.SeatRule;
import com.iyensoft.vaadin.flow.components.Components;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.math.BigDecimal;
import java.util.LinkedHashMap;

@PageTitle("Access Control Editor - Holon Demo")
@Route(value = "access-control", layout = DemoMainLayout.class)
@com.vaadin.flow.component.dependency.StyleSheet("context://access-control-editor-demo.css")
public class AccessControlEditorDemoView extends Div {

    // View-local demo storage only, not a tenant authorization or production persistence implementation.
    private final AtomicReference<Snapshot> stored = new AtomicReference<>(new Snapshot(initialDefinition(), 1));

    public AccessControlEditorDemoView() {
        addClassName(CssClasses.CLASS_ACCESS_CONTROL_EDITOR_DEMO);
        Snapshot snapshot = stored.get();
        AccessControlEditor editor = Components.accessControlEditor()
                .actions(actionCatalog())
                .editingPolicy(new EditingPolicy(true, true, true, true, true,
                        Set.of("owner", "platform-owner"), Set.of("change-role")))
                .definition(snapshot.definition(), Long.toString(snapshot.version()))
                .saveHandler(this::save)
                .onCancel(() -> Notification.show("Unsaved changes discarded."))
                .build();
        add(editor, new H1("Demo controls"),
                new Paragraph("Build this with Components.accessControlEditor(): provide a Definition and action "
                        + "catalog, set an EditingPolicy, then use saveHandler for version-aware persistence and "
                        + "rejections or onSave for a simple callback. This example covers role groups, ranked and "
                        + "unranked roles, permission matrices, grants, scopes, plans and seat rules. Edit metadata "
                        + "and grants to try protected definitions, validation and save conflicts. Demo storage is "
                        + "view-local; your application owns durable persistence, authorization and enforcement."),
                new Button("Simulate another admin saving", event -> {
                    stored.updateAndGet(current -> new Snapshot(current.definition(), current.version() + 1));
                    Notification.show("Stored policy version changed. Your next save will be rejected.");
                }),
                new Button("Reload saved policy", event -> {
                    Snapshot current = stored.get();
                    editor.setDefinition(current.definition(), Long.toString(current.version()));
                }));
    }

    private SaveResult save(SaveRequest request) {
        Snapshot current = stored.get();
        if (!Long.toString(current.version()).equals(request.expectedVersion())) {
            return SaveResult.rejected("Another admin changed this policy. Reload the saved policy before editing.");
        }
        boolean memberExists = request.definition().roleGroups().stream()
                .flatMap(group -> group.roles().stream()).anyMatch(role -> role.id().equals("member"));
        if (!memberExists) {
            return SaveResult.rejected("Member is assigned to demo staff. Reassign them before deleting this role.");
        }
        boolean hasAdministrator = request.definition().permissionMatrices().stream()
                .flatMap(matrix -> matrix.capabilities().stream())
                .filter(capability -> capability.actionKey().equals("users:change-role"))
                .flatMap(capability -> capability.grants().values().stream())
                .anyMatch(grant -> grant.kind() == GrantKind.FULL);
        if (!hasAdministrator) {
            return SaveResult.rejected("Keep at least one role with full access to Change a user's role.");
        }
        Snapshot updated = new Snapshot(request.definition(), current.version() + 1);
        if (!stored.compareAndSet(current, updated)) {
            return SaveResult.rejected("Another admin changed this policy. Reload the saved policy before editing.");
        }
        Notification.show("Access definition saved in demo memory.");
        return SaveResult.saved(Long.toString(updated.version()));
    }

    private static List<Action> actionCatalog() {
        // The fixed application catalog is independent of edits to the loaded policy.
        return initialDefinition().permissionMatrices().stream().flatMap(matrix -> matrix.capabilities().stream())
                .map(capability -> new Action(capability.actionKey(), capability.name(),
                        capability.grants().values().stream().filter(grant -> grant.kind() == GrantKind.SCOPED)
                                .map(grant -> new Scope(grant.scopeId(), grant.label())).distinct().toList()))
                .toList();
    }

    private static Definition initialDefinition() {
        RoleGroup tenant = new RoleGroup("tenant", "Tenant roles",
                "Inside one workspace - ranked. Higher ranks include lower ranks within their scope.", List.of(
                new Role("owner", "Owner", "One per tenant. Billing, ownership, deletion.", 1),
                new Role("admin", "Admin", "Everything except billing, ownership, deletion.", 2),
                new Role("manager", "Manager", "Own team, shared records, team reporting.", 3),
                new Role("member", "Member", "Own records, own pipeline, own tasks.", 4),
                new Role("viewer", "Viewer", "Read-only on shared surfaces. Exports reports.", 5)));
        RoleGroup platform = new RoleGroup("platform", "Platform roles",
                "Across all tenants - not ranked. Rights are granted explicitly, not inherited.", List.of(
                new Role("platform-owner", "Platform Owner", "Leadership. Everything, including tenant deletion.", null),
                new Role("operator", "Platform Operator", "Provision, plan, seats, suspend, impersonate.", null),
                new Role("support", "Support Agent", "Tickets and impersonation with customer consent.", null),
                new Role("billing", "Billing Operator", "Subscriptions, invoices, refunds. No tenant data.", null),
                new Role("auditor", "Auditor", "Read-only across the platform, full audit log.", null)));
        PermissionMatrix tenantMatrix = new PermissionMatrix("tenant-matrix", tenant.id(), "Tenant role matrix",
                "What each tenant role can do inside one workspace. Scope labels are the literal strings shown in the UI.",
                List.of(
                        capability(tenant, "users:view", "Workspace administration", "View the users list",
                                "Managers see their own team's members only; Members and Viewers see themselves.",
                                "Full", "Full", "Team", "Self", "Self"),
                        capability(tenant, "users:invite", "Workspace administration", "Invite users",
                                "One role and one team per invite batch. Seat cap is enforced before sending.",
                                "Full", "Full", "-", "-", "-"),
                        capability(tenant, "users:remove", "Workspace administration", "Remove or suspend users",
                                "Admins cannot remove the Owner. Suspending locks sign-in, not data.",
                                "Full", "Full", "-", "-", "-"),
                        capability(tenant, "users:change-role", "Workspace administration", "Change a user's role",
                                "Ownership can only be transferred by the current Owner.",
                                "Full", "Except Owner", "-", "-", "-"),
                        capability(tenant, "teams:manage", "Workspace administration", "Manage teams",
                                "Deleting a team reassigns its members to Unassigned, it never deletes them.",
                                "Full", "Full", "-", "-", "-"),
                        capability(tenant, "records:view", "CRM records", "View contacts & companies",
                                "Members see records assigned to their team or owned by them.",
                                "Full", "Full", "Full", "Team", "-"),
                        capability(tenant, "records:edit", "CRM records", "Create & edit records",
                                "Viewers are strictly read-only, including in bulk edit.",
                                "Full", "Full", "Full", "Own", "-"),
                        capability(tenant, "records:export", "CRM records", "Bulk export",
                                "Exports are queued, watermarked and written to the audit log.",
                                "Full", "Full", "Team", "Own", "Reports"),
                        capability(tenant, "deals:manage", "CRM records", "Pipeline & deals",
                                "Viewers can read pipeline but cannot move stages.",
                                "Full", "Full", "Team", "Own", "View"),
                        capability(tenant, "tasks:manage", "CRM records", "Activities & tasks",
                                "Viewers get no task list at all, not an empty one.",
                                "Full", "Full", "Team", "Own", "-"),
                        capability(tenant, "reports:view", "CRM records", "Reports & dashboards",
                                "Scope string shown in the UI: Reports / View reports.",
                                "Full", "Full", "Team", "Own", "View"),
                        capability(tenant, "integrations:manage", "Commercial & platform surface", "Integrations & API keys",
                                "Keys are shown once, prefixed rlk_, and scoped per integration.",
                                "Full", "Full", "-", "-", "-"),
                        capability(tenant, "invoices:view", "Commercial & platform surface", "Billing & invoices",
                                "Admins can read invoices but cannot pay them.",
                                "Full", "View", "-", "-", "-"),
                        capability(tenant, "seats:manage", "Commercial & platform surface", "Buy or release seats",
                                "Admins request seats from the Owner; they cannot spend.",
                                "Full", "Request", "-", "-", "-"),
                        capability(tenant, "audit:view", "Commercial & platform surface", "Audit log",
                                "Every export, role change and impersonation is written here.",
                                "Full", "Full", "Own team", "-", "-"),
                        capability(tenant, "workspace:delete", "Commercial & platform surface", "Delete workspace",
                                "Owner only, with a typed confirmation and a 30-day recovery window.",
                                "Full", "-", "-", "-", "-")));
        PermissionMatrix platformMatrix = new PermissionMatrix("platform-matrix", platform.id(),
                "Platform operator matrix",
                "What staff can do across every tenant. Customer-data access is justified and logged.", List.of(
                capability(platform, "tenants:view", "", "View the tenant directory",
                        "The directory is account metadata, not customer records.",
                        "Full", "Full", "Full", "Commercial", "Full"),
                capability(platform, "tenants:create", "", "Provision a new tenant",
                        "Creates the workspace, plan and the first Owner invite.", "Full", "Full", "-", "-", "-"),
                capability(platform, "tenants:plan", "", "Change plan or seat limit",
                        "Seat limits above the plan cap require a contract, not a toggle.",
                        "Full", "Full", "-", "Commercial", "-"),
                capability(platform, "tenants:suspend", "", "Suspend or restore a tenant",
                        "Suspension locks sign-in for everyone in the tenant.", "Full", "Full", "Request", "-", "-"),
                capability(platform, "tenants:delete", "", "Delete a tenant",
                        "A request needs a second operator to approve it; 30-day grace.",
                        "2-person", "Request", "-", "-", "-"),
                capability(platform, "tenants:impersonate", "", "Impersonate a tenant admin",
                        "Session is read-tagged, expires in 30 minutes, and the tenant sees a banner.",
                        "Full", "Reason + log", "Consent + log", "-", "-"),
                capability(platform, "pii:read", "", "Read customer PII",
                        "Reason required, 15-minute window, entry written to the audit log.",
                        "Full", "Break-glass", "Ticket-scoped", "-", "-"),
                capability(platform, "billing:manage", "", "Billing, invoices & refunds",
                        "Billing operators never see CRM records - a hard boundary.",
                        "Full", "View", "-", "Full", "View"),
                capability(platform, "flags:manage", "", "Feature flags",
                        "Flags are tenant-scoped and can carry an expiry date.", "Full", "Full", "-", "-", "View"),
                capability(platform, "jobs:manage", "", "Infrastructure & jobs",
                        "Never surfaces tenant business data, only job state.", "Full", "Full", "View", "-", "View"),
                capability(platform, "platform-audit:view", "", "Audit log",
                        "Audit entries are append-only and never deleted by operators.",
                        "Full", "Full", "Own actions", "Own actions", "Full"),
                capability(platform, "support:manage", "", "Support ticket actions",
                        "Agents can reset a password but cannot change a role.", "Full", "Full", "Full", "-", "-")));
        return new Definition("Roles, permissions & data model",
                "The application-owned contract: who can do what in a tenant and on the platform, "
                        + "scope vocabulary, and what a seat actually means. Sections 01-05.",
                List.of(tenant, platform), List.of(tenantMatrix, platformMatrix), foundation());
    }

    private static Capability capability(RoleGroup group, String actionKey, String category, String name,
                                         String notes, String... values) {
        Map<String, Grant> grants = new LinkedHashMap<>();
        for (int i = 0; i < group.roles().size(); i++) {
            String value = values[i];
            grants.put(group.roles().get(i).id(), value.equals("Full") ? Grant.full()
                    : value.equals("-") ? Grant.none() : Grant.scoped(scopeId(value), value));
        }
        return new Capability(actionKey.equals("users:change-role") ? "change-role" : actionKey,
                category, name, notes, grants, actionKey);
    }

    private static String scopeId(String value) {
        return value.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
    }

    private static Foundation foundation() {
        List<ScopeDefinition> scopes = List.of(
                scope("Full workspace", "Workspace", "Every record, setting and member in the tenant, including delete."),
                scope("Manage users", "Workspace", "Invite, suspend, remove, change role and manage teams."),
                scope("Billing & plan", "Commercial", "Read invoices, MRR and plan. Spending needs the Owner."),
                scope("Roles & access", "Workspace", "Manage role definitions and access grants."),
                scope("Delete workspace", "Workspace", "Owner-only workspace deletion."),
                scope("Own team", "Record set", "Records owned by, or assigned to, the member's team."),
                scope("All contacts", "Record set", "Every contact and company in the tenant."),
                scope("Own records", "Record set", "Records the user created or owns personally."),
                scope("Pipeline & deals", "Surface", "Deal pipeline including stage changes."),
                scope("Reports", "Surface", "Dashboards scoped to the user's team."),
                scope("View reports", "Surface", "Read-only dashboards, no export of raw records."),
                scope("Export data", "Surface", "Export of report output only, never bulk records."),
                scope("Support inbox", "Module", "The shared support queue. Granted to an individual, not to a role."),
                scope("Inventory", "Module", "Stock and warehouse records. Granted to an individual, not to a role."));
        return new Foundation(scopes, List.of(
                assignment("owner", "Full workspace", "Billing & plan", "Roles & access", "Delete workspace"),
                assignment("admin", "Full workspace", "Manage users", "Billing & plan"),
                assignment("manager", "Own team", "All contacts", "Pipeline & deals", "Reports"),
                assignment("member", "Own records", "Pipeline & deals"),
                assignment("viewer", "View reports", "Export data")),
                List.of(plan("Free", "0", 3, null, 3), plan("Starter", "120", 5, "18", 10),
                        plan("Pro", "450", 15, "24", 30), plan("Enterprise", "2400", 50, "22", 500)),
                List.of(
                        new SeatRule("consumed", "A seat is consumed",
                                "By an accepted user or a pending invitation, which holds its seat for 14 days."),
                        new SeatRule("suspended", "Suspended users keep their seat",
                                "Until they are removed. Suspension is not a refund."),
                        new SeatRule("removed", "Removing a user releases the seat immediately",
                                "It can be re-issued mid-cycle. The current period is not prorated down."),
                        new SeatRule("proration", "Adding seats mid-cycle is prorated daily",
                                "Downgrading below current usage is blocked, not silently trimmed."),
                        new SeatRule("trial", "Trials",
                                "All seats free for 14 days, capped at the plan's seat cap."),
                        new SeatRule("past-due", "A past-due tenant keeps its seats",
                                "It cannot add any until billing clears.")),
                "Role scopes apply to everyone holding a role. Module scopes are assigned to individual users. "
                        + "Effective scope is their union; these descriptive chips do not implement enforcement.",
                "Seats are billed on used seats, not purchased seats. Buying 15 and using 12 bills 12.",
                "MRR figures in the tenant-management mockup are illustrative placeholders. "
                        + "Regenerate them from the plan table before using the console with customers.");
    }

    private static ScopeDefinition scope(String name, String type, String description) {
        return new ScopeDefinition(scopeId(name), name, type, description,
                type.equals("Module") ? AccessControlEditor.ScopeTarget.USER : AccessControlEditor.ScopeTarget.ROLE);
    }

    private static RoleScopes assignment(String roleId, String... names) {
        return new RoleScopes("tenant", roleId, java.util.Arrays.stream(names)
                .map(AccessControlEditorDemoView::scopeId).toList());
    }

    private static Plan plan(String name, String base, int included, String extra, int cap) {
        return new Plan(scopeId(name), name, "USD", new BigDecimal(base), included,
                extra == null ? null : new BigDecimal(extra), cap);
    }

    private record Snapshot(Definition definition, long version) {
    }
}
