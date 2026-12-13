# Access policy authoring requirements

Source: `mockups/relay-crm-spec-roles-and-data-model.html`, sections 01-05.
This is a reusable framework component, not a CRM implementation or authorization engine.

## Functional requirements

| ID | Requirement | Priority | Traces to |
|---|---|---|---|
| FR-001 | Display independent role groups as compact ranked or unranked ladders; expose explicit metadata edit actions. | Must | UC-001 |
| FR-002 | Display one capability-by-role matrix per application-supplied matrix, including category bands, notes and inline grant editing. | Must | UC-001 |
| FR-003 | Display role scope chips and a shared scope vocabulary with stable identifiers, type and grant descriptions; allow explicit editing. | Must | UC-001 |
| FR-004 | Display and edit plans with monthly base fee, included seats, extra-seat price and cap. | Must | UC-001 |
| FR-005 | Display and edit seat-lifecycle rules and application-supplied billing notes and notices. | Must | UC-001 |
| FR-006 | Stage all edits until Save; Cancel restores the loaded snapshot. Preserve drafts after validation or persistence rejection. | Must | UC-001 |
| FR-007 | Retain application action bindings, supported scope IDs, protected definitions and optimistic concurrency. | Must | UC-001 |

## Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-001 | The consuming application authorizes loading/saving and enforces grants, hierarchy, billing and seat rules. Framework display never implies enforcement. |
| NFR-002 | Use the same component tree on desktop and phone. Wide matrices scroll inside their own region, never the page. |
| NFR-003 | No Relay-specific roles, prices or permission keys in framework code. |
| NFR-004 | Sections 06 and 07 (entity diagram and product decisions) are out of scope. |

## Roles and permissions

Role names and executable action catalogs are application supplied. The author requires an
application-defined policy-management permission. Tenant and platform groups are separate;
rank display does not automatically implement inheritance.

## Balance sheet report

Source: `reports-finance-balance-sheet.html`. This is a read-only demo report. The supplied
sample figures are preserved; the view explicitly warns that their totals and ratios do not
reconcile. Account section and total rows are ordinary Grid rows, not merged rows.

### Functional requirements

| ID | Requirement | Priority | Traces to |
|---|---|---|---|
| FR-008 | Display the balance-sheet accounts, comparison values, variances, and ratio rows from a service-backed data source. | Must | UC-002 |
| FR-009 | Display assets and liabilities/equity in separate listings and show key ratios in a separate listing. | Must | UC-002 |
| FR-010 | Allow users to search each listing while preserving lazy, chunked data retrieval. | Must | UC-002 |
| FR-011 | Identify section, subtotal, and total records as ordinary Grid rows; do not merge or span cells. | Must | UC-002 |
| FR-012 | Preserve the mockup's sample values and visibly flag its unreconciled figures. | Must | UC-002 |

### Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-005 | Use the same component tree on desktop and phone; the two statement listings become one column on narrow viewports. |
| NFR-006 | The demo report is read-only and does not imply that export or period locking is implemented. |

### Roles & permissions

| Role | Permissions |
|---|---|
| `Senior Accountant` (mockup actor) | View the demo report; production authorization is supplied by the consuming application. |
