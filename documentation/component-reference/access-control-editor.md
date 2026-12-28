# AccessControlEditor

`Components.accessControlEditor()` creates an application-neutral policy-authoring component. It does **not**
authenticate users, authorize administration, assign roles to users, evaluate scopes, or provide storage.
Use it inside an application's authorized SaaS Admin screen.

The main surface follows sections 01-05 of the roles-and-data-model mockup: independent role ladders, one
capability-by-role matrix per supplied matrix, role scope chips and a vocabulary table, then plans and seat rules.
Role groups, matrices, scope groups, plans and lifecycle rules use `Panel` with `MaterialHeader`.
**Edit actions live in panel headers**, never beside every summary row. They reveal `EntityFormPanel` metadata
editors; Done closes the editor and refreshes the summary. Grants are edited directly in `ComparisonMatrix`
cells, choosing Full, No access or a supported scope in one control. Category bands and notes remain visible.

All changes are staged until the single Save changes action succeeds. Cancel discards the whole draft.
Invalid plan input remains visible and blocks Save until corrected or cancelled. The same component tree renders
on phones; columns stack and wide matrices scroll inside their own region, not the page. Fields retain normal
framework styling. The shared `StickyActionBar` is in flow on phones.

When a containing detail screen already presents role identity, use
`.roleHierarchy(false)` to omit the role ladders and their metadata controls.
They are not mounted, rather than hidden. Matrices, applicable foundation sections
and save/cancel remain; every save still includes the complete role definition
and concurrency token. The default is unchanged: the hierarchy is visible.

## Optional scope vocabulary, plans and seat rules

The four-argument `Definition` constructor remains valid and supplies an empty `Foundation`. To populate all five
sections, pass a fifth argument:

```java
import java.math.BigDecimal;

Foundation foundation = new Foundation(
        List.of(new ScopeDefinition("own", "Own records", "Record set", "Records personally owned."),
                new ScopeDefinition("inventory", "Inventory", "Module", "Assigned to an individual user.",
                        ScopeTarget.USER)),
        List.of(new RoleScopes("store-staff", "cashier", List.of("own"))),
        List.of(new Plan("starter", "Starter", "USD", new BigDecimal("120"),
                5, new BigDecimal("18"), 10)),
        List.of(new SeatRule("pending-invite", "Pending invitations",
                "Hold one seat until accepted, revoked or expired.")),
        "User module scopes supplement role scopes.",
        "Bill used seats, not purchased capacity.",
        "The application enforces usage and billing.");

Definition policy = new Definition(title, description, groups, matrices, foundation);
```

`Plan` uses an ISO currency code and nonnegative `BigDecimal` prices. A null extra-seat price means unavailable,
not free. Included seats cannot exceed the positive seat cap. IDs are stable and never inferred from edited names.
Vocabulary IDs and `(roleGroupId, roleId)` references must be valid; user-targeted module scopes cannot be assigned
to roles. Vocabulary chips are descriptive, separate from executable per-action catalog scope bindings.
Only roles with explicit `RoleScopes` entries get scope cards when entries are supplied; new authored roles
receive an empty entry. With no entries, the editor offers scope cards for all roles.

Seat-rule text and plan values are configuration, **not an implementation of seat accounting, subscriptions,
proration, invitations or authorization**. The consuming application must interpret its rule IDs, validate
changes against current usage and persist them through the same save boundary as the rest of the definition.
The `/access-control` demo supplies the Relay example, including both matrices, pricing and lifecycle rules;
no Relay-specific data lives in the framework component.

## Application action catalog and authored policy

The application owns executable action keys and scope IDs. The administrator owns roles, capabilities, and grants.
A capability has a stable internal `id`, a display `name`, and an `actionKey` binding. Renaming a capability does not
change its action. A scoped grant carries a `scopeId`; its label is display text, never an executable rule.

```java
import com.iyensoft.vaadin.flow.components.AccessControlEditor;
import com.iyensoft.vaadin.flow.components.AccessControlEditor.*;
import com.iyensoft.vaadin.flow.components.Components;
import java.util.List;
import java.util.Map;
import java.util.Set;

List<Action> catalog = List.of(
        new Action("orders:create", "Take orders",
                List.of(new Scope("current-store", "Current store"))),
        new Action("orders:refund", "Issue refunds",
                List.of(new Scope("own-orders", "Own orders"),
                        new Scope("current-store", "Current store"))),
        new Action("menu:update", "Change menu", List.of()));

RoleGroup staff = new RoleGroup("store-staff", "Store staff", "", List.of(
        new Role("manager", "Store manager", "", null),
        new Role("cashier", "Cashier", "", null)));

Capability refunds = new Capability(
        "refunds", "Orders", "Issue refunds", "",
        Map.of("manager", Grant.full(), "cashier", Grant.none()),
        "orders:refund");

Definition initialPolicy = new Definition(
        "Pizza store access", "", List.of(staff),
        List.of(new PermissionMatrix("store-permissions", staff.id(),
                "Store permissions", "", List.of(refunds))));
```

In a real application, load the saved definition and its version instead of recreating the initial policy each time.
Keep tenant/store identity in the server-side application context; neither display labels nor component data establish
which tenant the caller may administer.

## Version-aware saving

The following `policyService` is an application-provided service, **not** a framework class:

```java
AccessControlEditor editor = Components.accessControlEditor()
        .actions(catalog)
        .definition(snapshot.definition(), snapshot.version())
        .editingPolicy(new EditingPolicy(
                true, true, true, true, true,
                Set.of("manager"), Set.of()))
        .saveHandler(request -> policyService.save(authorizedStoreId, request))
        .build();
```

`SaveRequest` contains `previousDefinition`, the proposed `definition`, and an opaque `expectedVersion`.
The synchronous save handler must return one of:

```java
return SaveResult.saved(newVersion); // Only after persistence succeeds.
return SaveResult.rejected("Another admin changed this policy. Reload before editing.");
```

On rejection, the message appears inline with `role="alert"`. The saved baseline and version do not change; the draft
remains editable and Cancel restores the baseline. A successful save updates the baseline/version and clears dirty
state. `addSaveListener` observes successful saves **after** that commit; it is not the persistence handler.

Expected business failures should return `rejected` with safe user-facing copy. Unexpected exceptions propagate to the
application's normal error handling without accepting the draft. No configured handler means Save shows an error,
not false success. `isDirty()` and `getVersion()` expose state.

The application service must:

1. Authenticate the caller and authorize administration of the requested tenant/store.
2. Validate the proposed catalog bindings again at the service boundary:
   `AccessControlEditor.validateBindings(request.definition(), catalog)` returns an immutable list of errors.
3. Validate business rules against authoritative storage: assigned roles cannot be deleted without reassignment,
   protected definitions cannot be modified, and at least one assigned administrator must retain access.
4. Atomically compare `expectedVersion` and write the new policy in the same transaction. Checking a version and then
   saving unconditionally is not optimistic locking. Do not trust `previousDefinition` as the stored truth.
5. Invalidate authorization caches only for a committed policy. Return its new version.

For a simple synchronous callback, `.onSave(definition -> service.save(definition))` is retained. Normal return accepts
the save; exceptions leave the draft unchanged. It does not advance a concurrency token or provide inline rejection.
Use either `onSave` or `saveHandler`, not both.

Reload a fresh snapshot after a conflict with `editor.setDefinition(snapshot.definition(), snapshot.version())`.
This deliberately discards the current draft; the consuming application owns reload/discard UX.

## Editing restrictions

`EditingPolicy` has separate flags for role-group metadata/creation/deletion, roles, matrices, capabilities, grants,
scope vocabulary/assignments, plans/billing note, and seat rules/plan notice.
`fullAuthoring()` enables everything; `grantsOnly()` locks structure and metadata while allowing grant changes.
The original seven-argument constructor remains supported; its three new metadata flags follow
`roleGroupsEditable`. Use the extended constructor to control them independently. Locks are checked again at Save.

`protectedRoleIds` locks role metadata and prevents deletion, including deletion via its containing group.
`protectedCapabilityIds` locks capability metadata/action binding and prevents deletion via its matrix/group.
Protected capability grants remain editable if `grantsEditable` is true. Protect grant invariants in the application's
save service. Role ranks are descriptive metadata, **not** permission inheritance.

These are editor restrictions, not a security boundary. The service must independently enforce allowed changes,
including edits received through another client/API.

## Binding and scope rules

Each matrix references an existing role group. Every capability must have exactly one grant per role in that group.
Adding a role initializes its cells to no access; removing a role removes its cells.
Each matrix includes capability search and a category filter. Filtering does not change policy data or discard edits.
At desktop widths, capability metadata sits beside its role-grant cells; the same controls stack on phones.

With `.actions(catalog)` configured:

- Every capability must bind to a known action key before saving, even if its grants are all no access.
- An action may be bound only once per matrix. Multiple matrices/groups are separate policy partitions;
  the application defines their composition, conflict handling, and assignment semantics.
- Scoped grants must select an allowed scope ID from that action. No scopes on an action means scoped grants are invalid.
- Changing an action binding resets all of that capability's grants to no access, preventing accidental privilege transfer.
- New capabilities can bind only to recognized actions. The app must register new executable actions; adding a UI row
  does not add application behavior. An explicitly empty catalog allows no bindings.

Without `.actions(...)`, the component retains document-authoring mode: unbound capabilities and
`Grant.scoped("Display label")` are allowed. Such a document is **not** an enforceable application policy.
The older `Capability` and `Grant` constructors remain available for this mode.

## Runtime use in a pizza SaaS

An application action, such as refunding an order, must check the same stable key:

```java
// Illustrative application service code, not AccessControlEditor API.
PizzaOrder order = orders.requireAccessibleOrder(orderId);
access.requirePermission(order.storeId(), "orders:refund", order);
payments.refund(order);
```

The authorization service resolves the authenticated user's membership and assigned role IDs, loads the current policy,
and evaluates its grants. `own-orders` requires an ownership check; `current-store` requires a store check.
`FULL` never bypasses tenant isolation. Unknown roles, missing bindings, unsupported scopes, and missing grants deny access.
Validate in the backend even when the Refund button is hidden.

The runnable demo is at `/access-control`. It demonstrates a pizza catalog, protected definitions, assigned-role and
last-administrator rejection, version conflicts, and reload. Its storage is deliberately view-local memory, not production
persistence or an authorization engine.
