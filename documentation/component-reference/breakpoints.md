# Breakpoints

One breakpoint scale is shared by CSS, Java, Lumo utilities and `ViewMode`.

| Token | Min width | CSS prefix | `ViewMode` (width only) |
|---|---|---|---|
| xs | 0 | — | `MOBILE` |
| sm | 640px | `sm:` | `MOBILE` |
| md | 768px | `md:` | `TABLET` |
| lg | 1024px | `lg:` | `DESKTOP` |
| xl | 1280px | `xl:` | `LARGE_DESKTOP` |
| 2xl | 1536px | `2xl:` | `ULTRA_WIDE` |

## Java

```java
import com.holonplatform.vaadin.flow.components.support.Breakpoints;

Breakpoints.MD;                       // 768
Breakpoints.isMobile(width);          // width < 768
Breakpoints.viewMode(width);          // tier from the table above
Breakpoints.viewMode(w, h, landscape) // MOBILE_PORTRAIT / MOBILE_LANDSCAPE for phones
```

`viewMode(w, h, landscape)` treats a viewport as a phone when it is narrower than `md`, **or** when it is phone-shaped
(short side < 600 and long side < 1024). This keeps landscape phones mobile, and short desktop windows stay desktop.

`BreakPoint` (FormLayout steps), `Breakpoint` (Lumo), `UIUtils.getViewMode/getBreakPoint/isMobile` and
`PlatformDetector` all derive from `Breakpoints`.

## CSS

Custom properties are defined in `layout.css`: `--breakpoint-sm` … `--breakpoint-2xl`. They can't be used inside media
queries, so write the literal values:

- mobile-first: `@media (min-width: 768px)`
- desktop-first: use **N − 1**, e.g. `@media (max-width: 767px)`, so ranges never overlap.

Don't invent new widths. Use 479px only for compact-phone refinements.

## Migration notes

- FormLayout `BreakPoint` steps moved: 576 → 640, 992 → 1024, 1200 → 1280, 1400 → 1536.
- Runtime `ViewMode` now returns `LARGE_DESKTOP`/`ULTRA_WIDE`. A width of 1024 is now `DESKTOP`.
- `UIUtils.isMobile` now uses 768, not 480. `UIUtils.MOBILE_BREAKPOINT` is deprecated.
- `UIUtils.findScreenSize` is deprecated. It no longer leaks resize listeners and now resolves from the width, the UI
  window-size signal, or `ViewModeContext`. Prefer `WindowSizeTracker` / `ViewModeContext`.
