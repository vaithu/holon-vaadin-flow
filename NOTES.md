# Native look notes

## Customers list (`/customer-master-detail-material`, master pane)

Checked at 390px with iPhone and Pixel UAs, light and dark. Before/after PNGs: `out/compare/customers-list/`.
`html[data-platform]`, `--native-font`, `mobile-native.css` and `native-look.css` all load and the phone media query matches.

**Was wrong:** no large title, filter chips wrapped over two lines, desktop-style search row with an options cog, a
`CUSTOMER / OPEN AR` column header, selection checkboxes, rows with overlapping number and name, monospace figures,
and dark-mode text near-invisible (fixed dark text colours from the desktop renderer sheet).

**Changed (`core/.../native-look.css`, new section 4b, phone/touch scope only):**
- Large title (34 bold iOS, 28 regular Android); filter chips on one scrolling row, iOS segmented control; counts hidden.
- Search field: grey fill, 36px, pill on Android; options cog hidden.
- Grid reads as a list: header row and selection column hidden, no cell borders; iOS rows sit in a 10px-radius card with chevrons.
- Rows are two lines: name and amount, then secondary line and status. Text uses `--lumo-body-text-color`, so dark mode works.
- Selectors are scoped (`.master-view`, `.listing-bundle`) to beat `mobile-list-lit-renderer.css`, which loads later.

**Decisions:** the reference number (`.mli-num`) and "when" label are hidden in the phone list to match the two-line row; they remain on desktop and in the detail.
Status shows as text, not a pill, to match the Android and iOS references.

**Still needs a human:**
- No avatar (initials circle) in rows: needs an avatar slot in `LitRendererBuilder.mobileListItem()`.
- Bottom bar is the shell's search/menu bar, not a Home / Customers / Orders tab bar; needs a shell change in `DemoMainLayout`.
- iOS page background should be grouped grey (#F2F2F7) behind the white card; Android "Add customer" extended button and the iOS "+" are not wired.
- Detail and New customer screens not yet checked.
