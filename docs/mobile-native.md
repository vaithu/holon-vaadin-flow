# Mobile-native & responsive views

How this framework decides what a phone, a tablet and a desktop each see — and which of the
three available mechanisms you should reach for.

---

## 1. The three layers

| Layer | Where | What it does | How often |
|---|---|---|---|
| **Application** | `@Viewport(MobileNative.VIEWPORT)` + `@PWA` on your `AppShellConfigurator` | Enables `env(safe-area-inset-*)` and makes the soft keyboard shrink the viewport instead of covering inputs | Once per application |
| **Shell** | `MobileNative.install(appLayout)` in the `AppLayout` constructor | Loads the global stylesheets, sets `<html data-platform>`, tags the layout with the current `vm-*` class | Once per layout |
| **View** | Nothing, usually | Inherits everything above through the CSS cascade | — |

`Components.appShell()` calls `MobileNative.install(...)` for you. A hand-written `AppLayout`
calls it from its constructor. `install` is idempotent — the `INSTALLED_KEY` guard makes repeat
calls no-ops.

### What `MobileNative` is not

It does **not** detect mobile. There is no breakpoint, no width check, no viewport logic anywhere
in the class. It is a *delivery mechanism*: it installs stylesheets and attributes, and delegates
the actual viewport classification to `WindowSizeTracker` / `ViewModeContext`.

Detection happens in two places, neither of them `MobileNative`:

- **The browser**, through media queries in `mobile-native.css` (`@media (hover: none) and (pointer: coarse)`, `@media (max-width: 800px)`, …).
- **`ViewModeContext`**, a per-UI computed `Signal<ViewMode>` derived from the window-size and
  screen-orientation signals.

`EntityListBuilder` marks its phone presentation with `entity-list--phone`, based on the same
`ViewModeContext` value that selects the component tree. `native-look.css` targets this marker,
including on landscape phones. Touch tablets share native tokens and bottom navigation, but
retain the desktop ListingBundle card, toolbar, column headers and cell padding. A coarse pointer
is not a reason to restyle a table as a phone list.

Phone feeds preserve the renderer metadata (`__virtualListConnectorPatched` and `__rendererId`)
when guarding recycled Lit roots. Dropping the connector marker causes its renderer observer to
wrap recursively and overflow the browser stack during startup or refresh.

---

## 2. Choosing a mechanism

Work down this list. **Stop at the first one that answers your need** — each step down costs more.

### Tier 1 — a plain CSS media query

```css
.my-view .toolbar { display: flex; gap: var(--app-space-m); }

@media (max-width: 767px) {
  .my-view .toolbar { flex-direction: column; }
}
```

Evaluated by the browser. Applies before the first server response, costs nothing on resize,
cannot drift out of sync with anything. **Your view needs zero Java.** Use this unless you have a
specific reason not to.

`767px` is not arbitrary: it is one pixel below `UIUtils.VIEWMODE_TABLET_MIN_WIDTH`, so this rule
covers exactly the band Java calls mobile. Prefer the framework's boundaries over invented ones —
see the breakpoint table in §5.

### Tier 2 — the `vm-*` class / `data-view-prefix`

The shell keeps `<vaadin-app-layout>` tagged:

| Class | Attribute | Width band |
|---|---|---|
| `vm-mobile-portrait` | `data-view-prefix="sm"` | `< 768` |
| `vm-mobile-landscape` | `data-view-prefix="sm"` | `< 768` |
| `vm-tablet` | `data-view-prefix="md"` | `768 – 1023` |
| `vm-desktop` | `data-view-prefix="lg"` | `>= 1024` |

`ViewMode` also defines `LARGE_DESKTOP` (`vm-large-desktop`, `xl`) and `ULTRA_WIDE`
(`vm-ultra-wide`, `2xl`), but **the shell never applies them**: `UIUtils.getViewMode` returns
`DESKTOP` for every width at or above 1024. Writing `.vm-ultra-wide .foo` gives you a rule that can
never match. Those two constants exist for `toCssClass` / `applyTo`, which generate `xl:` and `2xl:`
utility classes — and those *are* live, because `layout.css` and `utilities.css` back them with
media queries at 1280px and 1536px.

Routed views are light-DOM children of that element, so a descendant selector in any view
stylesheet works:

```css
.vm-mobile-landscape .media-player { flex-direction: row; }
[data-view-prefix="lg"] .media-player { display: grid; }
```

**Use when a media query cannot express the rule:** real orientation from the Screen Orientation
API rather than a width/height guess, or when CSS must agree exactly with what `ViewModeContext`
told your Java code.

**Costs one round-trip** to establish — see the pre-hydration note in §4.

`view-modes.css` ships ready-made helpers on top of this:

| Class | Visible on |
|---|---|
| `only-mobile` | mobile portrait + landscape |
| `only-desktop` | tablet, desktop, large desktop, ultra-wide |
| `not-tablet` | everything except tablet |
| `only-portrait` / `only-landscape` | the matching phone posture |

### Tier 3 — `ViewModeContext` in Java

Only when the **component tree** must differ — not its styling. See §3.

---

## 3. Showing a genuinely different UI: Grid on desktop, cards on mobile

Three ways, in increasing cost. Pick on one question: **how expensive is the branch you are not
showing?**

### 3a. Both branches in the DOM, CSS picks one

```java
Component grid  = buildGrid();
Component cards = buildCardList();

grid.addClassName("only-desktop");
cards.addClassName("only-mobile");
add(grid, cards);
```

Zero Java logic, instant switching on resize, no server round-trip when the window changes.

**Only when both branches are cheap.** You build both, so two lazy `Grid` data providers means two
sets of queries. Do not use this for a `Grid` with a backing data provider, a chart, or a
40-input form.

### 3b. `Responsive.modeSwitch()` — build one branch, lazily

```java
add(Responsive.modeSwitch()
        .desktop(this::buildGrid)      // Supplier — not called until desktop is active
        .mobile(this::buildCardList)   // Supplier — not called until mobile is active
        .build());
```

**This is the right default for Grid-vs-cards.** Each supplier runs at most once, the first time
its branch is needed, and the result is cached — rotating a tablet back and forth does not rebuild
anything. The branch you never show is never built, so its queries never run.

The builder normalises every mobile constant to `MOBILE` and every desktop-class constant
(`TABLET`, `DESKTOP`, `LARGE_DESKTOP`, `ULTRA_WIDE`) to `DESKTOP`, so you only supply two branches.

Add `.onModeChange(mode -> …)` to react to the swap — restoring selection, say.

### 3c. `ViewModeContext` directly — full control

**One-off snapshot**, when the structure is decided at construction and never changes:

```java
public CustomerView() {
    ViewMode mode = ViewModeContext.getCurrent();   // never null; DESKTOP fallback
    add(mode.isMobile() ? buildCardList() : buildGrid());
}
```

**Reactive**, when something must track the mode for the component's lifetime:

```java
public CustomerView() {
    ViewModeContext.bind(this, mode -> header.setViewMode(mode));
}
```

`bind` creates a component-scoped effect: dormant while detached, disposed with the component, and
— because the signal is `Signal.cached` — invoked only on real mode transitions, not on every resize
event.

> A `Signal.computed` on its own would **not** give you that. A computed signal re-runs its
> computation on every read and invalidates its dependents whenever a source signal changes,
> whatever value it recomputes to. The value-based cut-off is a property of the `Signal.cached`
> wrapper around it. `ViewModeContext.derive` applies both; if you write your own derivation and
> find your callback firing on every resize, this is the reason.

---

## 4. Traps

### `ViewMode.MOBILE` is never produced

The tracker emits `MOBILE_PORTRAIT` / `MOBILE_LANDSCAPE`. `mode == ViewMode.MOBILE` silently never
matches. **Always use `mode.isMobile()`.** `MOBILE` exists as a slot key for
`ResponsiveDiv.slotOnce(...)`, which resolves it through a fallback chain — not as a value the
tracker returns.

### Overlays escape the shell

`Dialog`, `Notification`, `ContextMenu` are teleported to `<body>`, outside the app layout, so the
shell's `vm-*` class does not reach them. Tag the overlay itself with
`WindowSizeTracker.enable(dialog)`, or use a media query inside it.

### The first paint has no `vm-*` class

It arrives on the first round-trip. `view-modes.css` covers this with a fallback scoped to
`vaadin-app-layout:not([data-view-prefix])`, which governs the first paint and then stops applying
the moment the real mode lands. If you write your own `vm-*` rules and see both branches flash,
this is why — mirror that pattern rather than leaving a bare media query active.

The scoping matters because a media query and a `vm-*` rule are not interchangeable: width is all a
media query can see, while the shell also knows the real orientation. Leave both active and a
phone held sideways gets the portrait rule and the landscape rule at once, with the cascade — not
your intent — picking the winner.

### Keep mode-change callbacks cheap

A callback that rebuilds a component tree is re-serialized to the client in full. At scale that is
the only part of this mechanism that does not scale. Prefer a CSS class toggle; reserve rebuilds
for structural changes CSS genuinely cannot express.

### Height is deliberately ignored

Once the browser reports an orientation, `UIUtils.getViewMode(width, height, orientation)` does not
look at the height. This is load-bearing: a soft keyboard shrinking a 768×1024 tablet to 768×420
must not flip it to a mobile layout mid-typing. Do not reintroduce a height check.

### `sm:` does not mean "on mobile"

The prefixes are Tailwind's, and Tailwind's are **min-width**: `sm:` means *640px and wider*. But
`ViewMode.MOBILE.getPrefix()` is `"sm"`, and a `MOBILE` viewport is one *narrower* than 768px.

So `ViewMode.MOBILE.applyTo(c, "flex-col")` adds `sm:flex-col`, which is **inactive on a 375px
phone** and active on a 900px tablet — the opposite of what the call reads like. The same trap is in
`ResponsiveDiv.hide(ViewMode)`, whose javadoc correctly says "at the given breakpoint *and above*".

Read every prefixed class as "this width and up". When you want "only on phones", use
`only-mobile` from `view-modes.css`, or a `max-width` media query — not an `sm:` class.

---

## 5. Breakpoints

One scale, shared by the CSS and `UIUtils.getViewMode`. These are Tailwind's defaults, and the
`md`/`lg` lines are also the `ViewMode` boundaries, which is what lets CSS and Java agree on what a
tablet is.

| Prefix | Media query | `ViewMode` boundary |
|---|---|---|
| *(none)* | base, mobile-first | — |
| `sm:` | `min-width: 640px` | — |
| `md:` | `min-width: 768px` | `VIEWMODE_TABLET_MIN_WIDTH` → `TABLET` |
| `lg:` | `min-width: 1024px` | `VIEWMODE_DESKTOP_MIN_WIDTH` → `DESKTOP` |
| `xl:` | `min-width: 1280px` | — |
| `2xl:` | `min-width: 1536px` | — |

Defined in `layout.css` and `utilities.css`; the constants are in `UIUtils`. **If you change one,
change both** — the `vm-*` contract is precisely the claim that they match.

Note the `2xl` class needs a hex escape in CSS, because an identifier may not start with a digit:
write `.\32xl\:hidden`, never `.2xl\:hidden`. The escape is not optional cosmetics — an
unparseable selector invalidates the *entire* comma-separated rule it appears in, taking the valid
selectors down with it silently.

A separate Bootstrap-scale ladder (576/768/992/1200/1400) lives in `UIUtils.getBreakPoint(int)`. It
is **not** this scale and is used only for `FormLayout.ResponsiveStep` sizing. Do not classify a
viewport with it.

---

## 6. Adding new CSS — checklist

1. Can a media query express it? Use one. Stop.
2. Does it need real orientation or the framework's exact breakpoints? Use `vm-*` / `data-view-prefix`, and add the `:not([data-view-prefix])` pre-hydration fallback.
3. Reading safe-area insets? Use `var(--hv-safe-bottom, env(safe-area-inset-bottom, 0px))` so it still works if `mobile-native.css` is not loaded.
4. Platform-specific? Key off `html[data-platform="ios"]` / `html[data-platform="android"]`.
5. Full-height? Use `dvh`, not `vh` — `vh` ignores the collapsing mobile browser toolbar.
6. Hiding something? Only ever set `display: none`. Never set a positive `display` on a web component — you will clobber the value the component defines for itself.

