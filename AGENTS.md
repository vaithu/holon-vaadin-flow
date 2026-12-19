# Instructions for AI assistants (Claude, Copilot, Cursor, …)

This repository is a Vaadin Flow component framework (`iyen-core`, `core`) with a demo app (`demo`). When you are asked
to build a screen, **declare it with the screen builders. Do not assemble layouts from raw components.**

## Start here

1. Read [docs/ui-patterns/README.md](docs/ui-patterns/README.md): the intent-to-API table. Find the row that matches
   what the user wants to show or do, then open the pattern file it points to.
2. Copy the structure of the working example named in the pattern (the Quotations views in
   `demo/src/main/java/com/holonplatform/vaadin/flow/demo/ui/views/Quotations*.java`).
3. Only if no builder fits, drop to a component. Use the existing one (see the decision table). Add an option to it
   before creating a new component.

## Rules

- **Screens**: list = `Components.entityList(...)` in an `EntityListView`, detail = `Components.entityDetail(...)` in an `EntityDetailView`,
  create form = `Components.entityForm(...)` in an `EntityFormView`. Always create builders through `Components`; the
  views keep their services as fields and declare the screen by overriding `define()`; a screen built over another
  calls `new XView(service).define()`. Each handles phone and desktop.
  You never write a phone-only tree.
- **Colour and status**: use `Highlight.AccentColor` (`SUCCESS`, `WARNING`, `ERROR`, `INFO`, `null` = neutral). Declare a
  status-to-colour `Map` once per entity and reuse it everywhere. Never write a colour literal, a theme colour token or a
  fallback colour in CSS.
- **Sizes in CSS**: use the `--native-*` tokens for font size, radius and height on phone styles.
- **Data**: always lazy and chunked through `EntityListBuilder.rows(...)`, `.count(...)` and `.positionOf(...)`, bound to a standalone Spring service's `fetch(offset, limit, text, filter, sort)`, `count(filter)` and `positionOf(...)` over holon-core's `BeanDatastoreHelper` (see `QuotationService`).
  Never `allRowsVisible`, never load all rows.
- **Formatting**: use `UIUtils` (`formatMoney`, `formatMoneyWhole`, `formatMoneyCompact`, `formatDate`,
  `formatDateShort`, `ago`, `initials`). Do not create per-entity helper classes (`FooUi`, `FooUtils`). `CrmUi.java` and `QuotationsUi.java` in the demo are leftovers that nothing references; do not copy them. Business text such
  as "expires in 3d" is a method on the entity.
- **Custom blocks**: place your own components with the list builder's `.layout(l -> l.title().add(() -> block).rows())` and the detail
  builder's `.detailLayout(l -> l.panel("A").add(item -> block).panels())`; see `docs/ui-patterns/list.md` and `detail.md`. Every block must render on every screen size: never hide a block, return an empty `Div`, or
  branch on the view mode inside a block. If a component does not fit a phone, fix the component (a rule in
  `native-look.css`), not the view.
- **Navigation**: real routes. The list declares `.route(ListView.class)`, `.detail(DetailView.class)` and `.create(label, FormView.class)`; the detail and form derive their back label and target from it (`.list(new ListView(service).define())` on a form). Never an in-place swap.
- **Native look**: phone styling lives in `core/src/main/resources/META-INF/resources/native-look.css` only. The rules for
  it are in `.claude/skills/native-mobile-look/SKILL.md`; read that before touching a phone style.

## Verify what you build

Check phone and desktop in Playwright, not in the embedded browser: `cd demo && npx playwright test <spec>`. A screen
needs a screenshot test like `demo/e2e/quotations-screens.spec.ts` (iOS and Android at 320 and 390, plus desktop). Look
at the screenshots at 320, 375 and 390 and fix what looks poor before reporting.

## Dev loop

The app is owned by a daemon: `bash demo/.vaadin/vaadin-dev apply` (see `.agents/skills/vaadin-devloop`). Never start the
app with Maven. A change in `iyen-core` restarts the app, which takes one to four minutes.
