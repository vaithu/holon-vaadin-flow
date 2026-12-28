# CRM Customers — mockup-to-component mapping

Source: `C:\tmp\crm-01-customers-6\workspace` (`crm-mockup` = desktop, `crm-mockup-mobile` = mobile).
Status: **proposal, awaiting approval. No code written.**

Rule: use existing Holon / iyen components. A new component is proposed only where none fits,
and each one is listed in section 4 for explicit approval.

## 1. What the six mockups contain

| # | Mockup | Content |
|---|--------|---------|
| D1 | `customer-list.html` | Breadcrumb, title + count + sub-stats, actions (filter, export, New), 4 KPI cards, filter chips with counts, sort/density/group bar, 9-column table, pagination, selected-row footer |
| D2 | `customer-detail.html` | Master list (search, chips, rich rows) + detail: header (thumb, name, number line, 5 tags, actions), 5 tabs; Overview = health/AR/orders/ARR/NPS tiles, Account & terms form, addresses, AR aging, contacts, orders table, invoices table, activity log, files, 360 summary, notes, revenue totals |
| D3 | `customer-new.html` | Page head (breadcrumb, title, "Unsaved draft" badge, autosave text, 4 actions), 6 numbered step cards (3-col field grid, avatar picker, tips, inline validation), sticky save bar |
| M1 | `customer-list.mobile.html` | Large title + sub, filter/search icons, search field, chips, card list (avatar, name, meta, amount, status), FAB, tab bar |
| M2 | `customer-detail.mobile.html` | Hero (avatar, tags, health/AR/SO/ARR tiles), Call/Email/WhatsApp/More, then stacked sections (terms, AR aging, contacts, orders, invoices, activity, files, 360) |
| M3 | `customer-new.mobile.html` | Draft header, live-preview tiles, stacked form sections, live preview card, workflow toggles, sticky Create |

## 2. Component coverage (existing)

| Region | Existing component | Notes |
|---|---|---|
| App shell, side nav, mobile tab bar | `AppShellLayout`, `SideNavBuilder`, `MobileDetail.tabBar` | |
| D1 page header | `Components.breadcrumb()`, `Components.materialHeader()` | |
| D1 KPI cards | `Components.highlight` / `Highlight`, `IconBadge`, `Responsive.statRow` | `wideLast` still to apply on Users view |
| D1 filter chips + counts | `ChipGroup` / `Chip` | |
| D1 toolbar, sort, bulk actions | `GridToolbar` | |
| D1 table + pagination | `Components.listing(...)` → `ListingBundle`, `ItemListingPaginationBar`, `ItemListingPageSizeSelector` | |
| D2 master/detail split, selection, URL sync, mobile sheet | `Components.masterDetail(...)`, `EntityMasterDetailView<T>` base | Already used by `CustomerView`, `CustomerMasterDetailView` |
| D2 header | `materialHeader`, `Avatar`, `StatusBadge` / `Tag` / `Badge`, `Breadcrumb` | |
| D2 tabs with counts, lazy | `TabSheet`, `LazyTabsBuilder` | |
| D2 sections / tables | `DetailPanelBuilder`, `EntityFormPanel`, `PropertyViewForm`, `Components.detailList(...)`, `ArAgingBar`, `HeroStrip`, `TimelineStepper`, `TotalsCard` | Already in `CustomerMasterDetailMaterialView` |
| D3 page scaffold | `EntityCreationForm`, `FormStepCard`, `StickyActionBar`, `AvatarPicker`, `LivePreviewCard` | Already in `NewCustomerDemoView` |
| M1 list row | `LitRendererBuilder.MobileListItemBuilder` (`RowVariant`, `StatusVariant`, `ChipVariant`), `Components.mobileGridColumn()` | |
| M1 FAB | `Components.fab()` | |
| M2 / M3 sections | `MobileDetail` helpers backed by `MobileSection/Tiles/TabBarBuilder` | |

## 3. Key finding

Most of D2 and D3 already exist as demos:
`CustomerMasterDetailMaterialView` (624 lines, port of `customer-detail.html`),
`NewCustomerDemoView` (548 lines, `EntityCreationForm` + `FormStepCard`), and the
`EntityMasterDetailView<T>` base (105 lines) behind `CustomerView`.

So the real problem is not missing components. It is **boilerplate per entity**: each view hand-assembles
the same regions in 300–600 lines, and the mobile mode is written separately.

Also: my earlier `CustomersMobileView` / `MobileDetail` Customers demo does **not** use
`EntityMasterDetailView`, `MasterDetailLayout`, `EntityCreationForm` or `LitRendererBuilder.MobileListItemBuilder`.
That duplicates existing patterns and should be reworked or retired.

## 4. Proposed additions (each needs approval)

None are built. Ordered by confidence.

1. **`EntityListView<T>`** — abstract base, mirroring `EntityMasterDetailView<T>`. Owns D1/M1: header with
   count + sub-stats, KPI strip, `ChipGroup` → listing filter binding, `ListingBundle`, FAB on mobile.
   Subclass supplies the `Datastore` query, chip definitions and columns.
   *Why not existing:* nothing wires chips, KPI cards, listing and FAB together; every list view repeats it.
2. **`EntityCreationView<T>`** — abstract base over `EntityCreationForm`. Owns D3/M3: draft state,
   autosave status, validation progress → `setProgress`, Save / Save & add another / Discard. Subclass supplies steps.
   *Why not existing:* `NewCustomerDemoView` does this by hand in ~550 lines.
3. **Mobile mapping for `EntityCreationForm`** — render the same steps stacked as `MobileDetail` sections
   in mobile mode (M3), so one step definition serves both modes. Possibly just an option on the existing
   component and not a new class.
4. **`EntityDetailView` helper** (low confidence) — only if, after items 1–3, D2 and M2 still duplicate
   a header + tabs + sections definition. Decide after seeing real duplication.

Not proposed: new CSS, new badge/chip/card/tile components, any replacement of `MasterDetailLayout`.

## 5. Decisions needed

1. Approve items 1–3 (or a subset)?
2. Should the first deliverable refactor an existing demo (`CustomerMasterDetailMaterialView`, `NewCustomerDemoView`)
   onto the new bases, or add new Customers views next to them?
3. Keep or remove my `CustomersMobile*` demo views?
4. Data source: a real bean + `Datastore` (as `CustomerView` does) or static sample data?
