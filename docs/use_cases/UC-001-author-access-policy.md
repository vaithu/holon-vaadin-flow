# UC-001 - Author access policy

**Primary actor:** Authorized SaaS policy administrator.

**Goal:** Review and maintain roles, grants, scope vocabulary, plans and seat rules.

**Preconditions:** The application has authorized the actor and loaded its current catalog,
policy snapshot and concurrency token.

## Main success scenario

1. The administrator reviews role ladders, tenant/platform matrices, scopes and plan rules.
2. The administrator chooses Edit for metadata and adjusts the intended definition.
3. The administrator changes a role's grant directly in the capability matrix.
4. The administrator reviews the staged changes and chooses Save changes.
5. The application validates and persists the policy and supplies its new version.
6. The editor displays the accepted policy.

## Alternative flows

- At step 2, a protected definition cannot be changed. Use case continues at step 1.
- At step 4, missing names, invalid plan limits or unsupported scope bindings are reported
  and the draft remains available. Use case continues at step 2.
- At step 4, Cancel discards all staged changes. Use case ends.
- At step 5, stale versions or application rules reject the save with an explicit message;
  the draft remains available. Use case continues at step 2.

## Postconditions

Only an accepted save replaces the baseline. Displayed settings do not independently
authorize users, assign modules, charge subscriptions or enforce seat limits.

## Business rules

- BR-001: Tenant roles never imply platform roles.
- BR-002: Catalog action/scope identifiers are authoritative; labels are presentation only.
- BR-003: Removing a role removes its grants and descriptive scope assignments.
- BR-004: Included plan seats cannot exceed the seat cap; monetary amounts cannot be negative.
- BR-005: Structural locks and protected definitions are rechecked before persistence.

## Visual region inventory

One supplied responsive HTML document maps to one `AccessControlEditor`, not separate views.

| HTML region | Framework component | Fidelity |
|---|---|---|
| Page title and description | MaterialHeader | Full |
| Numbered section headers | MaterialHeader with number leading slot | Full |
| 01 independent role ladders | Panel + MaterialHeader, role summaries and EntityFormPanel edit regions | Partial: compact ladder layout requires component CSS |
| 02/03 grouped capability matrices and legend | Panel + MaterialHeader, ComparisonMatrix, inline grant selects | Partial: category rows and grant tones require component CSS |
| 04 role chips and vocabulary table | Panel + MaterialHeader, ComparisonMatrix, EntityFormPanel | Partial: chip wrapping requires component CSS |
| 05 plan table and lifecycle rules | Panel + MaterialHeader, ComparisonMatrix, EntityFormPanel | Full |
| Notes and action callout | Alert and descriptive text | Full |
| Save/Cancel and rejected-save message | StickyActionBar | Full |

All regions map to framework components; there are no unresolved manual regions.
All metadata Edit operations are in Panel headers. There are no per-row metadata Edit actions on the summary surface.
