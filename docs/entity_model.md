# Access policy component value model

All values are immutable configuration snapshots, persisted by the consuming application.
No framework database tables or CRM entities are introduced.

| Value | Attributes and constraints |
|---|---|
| Definition | title, description, role groups, permission matrices, foundation settings |
| RoleGroup / Role | Stable group/role IDs; name, description; optional positive rank |
| PermissionMatrix / Capability | Stable IDs; group reference, category, notes, application action key; exactly one grant per group role |
| Grant | Full, scoped or none; scoped grants reference supported application scope IDs |
| ScopeDefinition | Stable ID, name, type, grant description |
| RoleScopes | Group ID, role ID, distinct vocabulary IDs; references must exist |
| Plan | Stable ID, name, ISO currency, nonnegative base and optional extra-seat prices; positive cap, included seats between zero and cap |
| SeatRule | Stable ID, title and explanation; policy prose is not executable billing logic |
| Foundation | Vocabulary, role scope assignments, plans, rules, scope note, billing note, plan notice |

```mermaid
erDiagram
    Definition ||--o{ RoleGroup : contains
    RoleGroup ||--o{ Role : contains
    RoleGroup ||--o{ PermissionMatrix : compares
    PermissionMatrix ||--o{ Capability : contains
    Capability ||--o{ Grant : assigns
    Role ||--o{ Grant : receives
    Role ||--o{ RoleScopes : describes
    ScopeDefinition ||--o{ RoleScopes : referenced_by
    Definition ||--|| Foundation : contains
    Foundation ||--o{ ScopeDefinition : defines
    Foundation ||--o{ Plan : offers
    Foundation ||--o{ SeatRule : documents
```

## Balance sheet report demo data

The demo stores a read-only report snapshot as ordered rows for the Holon Grid listings.
It is a display fixture, not a general ledger or an accounting domain model.

| Field | Type | Meaning |
|---|---|---|
| `id` | `Long` | Row identifier |
| `position` | `Integer` | Stable display order within the snapshot |
| `reportGroup` | `String` | `ASSETS`, `LIABILITIES_EQUITY`, or `RATIOS` |
| `rowType` | `String` | `SECTION`, `ACCOUNT`, `SUBTOTAL`, or `TOTAL` |
| `code` | `String` | Account code; blank for section and ratio rows |
| `account` | `String` | Account, section, total, or ratio label |
| `formula` | `String` | Ratio formula; blank for account rows |
| `currentValue` | `String` | June 2026 display value |
| `priorValue` | `String` | May 2026 display value |
| `varianceOrBenchmark` | `String` | Account variance or ratio benchmark |
| `status` | `String` | Ratio status; blank for account rows |

Each row belongs to one report group. Section and total rows are rendered as ordinary rows
with the same columns as their listing; the view does not merge cells.
