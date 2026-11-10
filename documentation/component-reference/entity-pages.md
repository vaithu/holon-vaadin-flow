# Entity pages — list, master-detail, create (composition pattern + theme)

There are **no page template classes**. A list, master-detail or create screen is a route view that
composes the **existing** Holon builders, then tags the pieces with `ep-*` CSS classes.
`entity-pages.css` (in `iyen-core` `META-INF/resources`) supplies the desktop, tablet and native phone
look. Reference implementation: `spring-boot/src/test/java/.../demo/customers/`.

| Screen | Existing components composed | Phone variant |
|---|---|---|
| List | `Components.header()`, `ChipGroup`, `Components.listing(T.class)` (`ListingBundle`), `Components.highlight()` KPIs, `Components.fab()` | `ResponsiveDiv.modeSwitch(desktop, phone)`: app bar, search, chip scroller, card rows, FAB |
| Master-detail | `Components.masterDetail(T.class)` (`MasterDetailLayout`), `HeroStrip`, `lazyTabs()`, `EntityFormPanel` (read-only), `KeyValueList`, `ArAgingBar` | pushed page: hero, quick actions, tabs |
| Create | `EntityFormPanel`, `Components.panel()` cards, `ChecklistPanel`, `StickyActionBar`, live-preview panel | hero, tabbed single-column form, sticky footer |

The layout switches at the shared breakpoint (see [breakpoints.md](./breakpoints.md)). There are no
separate mobile views.

## Shell

```java
@StyleSheet("context://entity-pages.css")
public class CrmLayout extends AppLayout {
    public CrmLayout() {
        addClassName("ep-shell");
        // nav wrapper "ep-rail"; brand logo "ep-brand-mark"; user chip "ep-user" / "ep-user__name" / "ep-user__role"
    }
}
```

Each view's root gets `ep-page`. Every rule is scoped to `.ep-shell` / `.ep-page`, so other screens are
not affected.

## Master-detail: reach the master grid

`MasterDetailLayout.getMasterBundle()` returns the `ListingBundle` that backs the master side, so you can
add rail chips or a search box and refresh the grid:

```java
MasterDetailLayout<Customer> md = Components.masterDetail(Customer.class) /* ...existing builder... */ .build();
md.addClassName("ep-md");
md.getMasterBundle().ifPresent(bundle -> {
    ChipGroup chips = Components.chipGroup();
    chips.addClassName("ep-chips");
    chips.onSelect(e -> bundle.grid().getDataProvider().refreshAll());
});
```

## Class vocabulary

| Area | Classes |
|---|---|
| Page head | `ep-head`, `ep-title`, `ep-sub`, `ep-count`, `ep-actions`, `ep-btn-primary`, `ep-btn-outline`, `ep-icon-btn` |
| List | `ep-list`, `ep-kpis`, `ep-viewbar`, `ep-chips`, `ep-sort`, `ep-table`, `ep-table-head`, `ep-range` |
| Grid cells | `ep-id` (`__body`, `__name`, `__meta`, `__end`, `__amt`), `ep-num`, `ep-mono`, `ep-star`, `ep-tone-warning`, `ep-tone-danger` |
| Tags | `ep-tag` + `ep-tag--gold` / `--primary` / `--neutral` / `--violet` / `--success` / `--warning` / `--danger` |
| Detail | `ep-md`, `ep-rail-title`, `ep-detail`, `ep-dhead`, `ep-identity`, `ep-strip`, `ep-tabs`, `ep-tab-content`, `ep-overview`, `ep-card`, `ep-kv`, `ep-label`, `ep-link`, `ep-callout`, `ep-tiles` / `ep-tile` |
| Create | `ep-new` (`__form`, `__aside`), `ep-newpage`, `ep-form-grid`, `ep-field`, `ep-span-all`, `ep-preview`, `ep-checks`, `ep-note`, `ep-draft`, `ep-footer`, `ep-seg` |
| Phone | `ep-mobile`, `ep-mbar` / `ep-mbar--crumb`, `ep-mlist`, `ep-mdetail`, `ep-hero` / `ep-hero--new`, `ep-quick`, `ep-thumb` / `ep-thumb--new` |

Design tokens use the `--ep-*` prefix (colour, radius, elevation, type scale). Override them on
`.ep-shell` to re-brand without touching rules.

## Fluent methods (existing builders, no page classes)

| Builder | Methods |
|---|---|
| `Components.listing(T.class)` (`ListingBundleConfigurer`) | `items(supplier, searchText)`, `chips(Map<label, Predicate>)`, `chip`, `chipCounter`, `rangeSummary(noun)`, `columnRenderer`, `columnWidth`, `columnGrow`, `columnAlign`, `columnPartName`, `hiddenBelow(ViewMode, cols…)`, `withColumn`, `mobileViewColumn(renderer)` |
| `ListingBundle` | `toolbar()`, `chips()`, `addAboveGrid` |
| `Components.header()` (`HeaderConfigurator`) | `suffix`, `count`, `subtitle`, `back`, `link`, `iconAction`, `primaryAction`, `secondaryAction` |
| `Components.entityFormPanel(T.class)` | `field`, `fullRow`, `required`, `bind`, `withBean(draft)`, `checklist(ChecklistPanel)`, `onValueChange`, `noFooter` |

`mobileViewColumn(renderer)` turns the listing into a card list: the card replaces the auto-generated data
columns (`columns(...)` then only drives search and sort) unless `autoCreateColumns(...)` is set explicitly.
`EntityFormPanel` writes every edit through to the `withBean` draft, so the checklist and preview stay live.
Use boxed types (`Double`, not `double`) for required numeric fields; a primitive `0` counts as filled.

## Adding a new entity (Product example)

Reference: `demo/products/`. A new entity needs only entity-specific code:

1. **Bean** (`Product`) plus a store with `all()`, `searchText(T)` and a `CHIPS` map of label → predicate.
2. **List view**: share one `static listing(placeholder)` builder between desktop, phone and the master rail.
   Desktop adds columns; phone adds `.columns("name").mobileViewColumn(mobileItem(...))`.
3. **Detail view**: `Components.masterDetail(T.class).master(m -> m.listing(l -> ...mobileViewColumn(...)))`
   reusing the same `mobileItem` renderer with a `SELECTED` row variant, then `lazyDetail(... withDetailSync)`.
4. **Create view**: `entityFormPanel(T.class).required(...).withBean(draft).checklist(checklist)` inside
   `Components.panel().header()...card()`.

Styling, paging, chips, search, the phone app bar and heroes come from the framework and `entity-pages.css`.

## Builder quirks

- `KeyValueList` is a `Composite`: classes land on its inner `kv-list` div.
- `Header` normalises actions to "small"; add `primary` back after `build()` when needed.
- Style built panels with `.ep-page .iyen-panel.rdiv-card` (class names added after build are not applied).

## Responsive columns and avatars

- Give the identity column `flexGrow(1)` and every other column a fixed width with `flexGrow(0)`, so cells never truncate.
- Hide secondary columns per screen size with `WindowSizeTracker.enable(grid, mode -> col.setVisible(...))`. It fires once immediately and again on every resize.
- `.ep-shell` overrides `--vaadin-user-color-0..6`. Set `.colorIndex(n)` on an avatar to get a tinted gradient.