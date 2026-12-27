package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.support.ColSpan;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.SerializableSupplier;

import com.iyensoft.vaadin.flow.utils.responsive.WindowSizeTracker;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;

/**
 * A responsive container {@link Div} with a fluent builder API covering the five
 * universal responsive layout patterns:
 *
 * <ol>
 *   <li><b>Stack → Inline</b> — flex-col on mobile-first, flex-row on desktop</li>
 *   <li><b>1-col → N-col Grid</b> — column count adapts per breakpoint</li>
 *   <li><b>Asymmetric Split</b> — explicit {@link ColSpan} per child</li>
 *   <li><b>Responsive Spacing</b> — gap scales per viewport</li>
 *   <li><b>Show / Hide</b> — visibility toggled at breakpoints</li>
 * </ol>
 *
 * <h3>Default gap</h3>
 * <p>Both {@link #flex()} and {@link #grid()} containers default to {@code gap-m} (1 rem)
 * so content is never accidentally squished. Override with any {@code .gapXS/S/L/XL()} call,
 * or remove entirely with {@code .noGap()}:</p>
 * <pre>{@code
 * ResponsiveDiv.grid().mobile(3).gapXS().build()   // override → gap-xs
 * ResponsiveDiv.flex().column().noGap().build()     // remove  → no gap class
 * }</pre>
 *
 * <h3>Mobile-first convention</h3>
 * <p>Base methods (without a scope) apply to <em>all</em> viewport sizes.
 * Scoped methods ({@code .desktop().row().end()}) apply only at that breakpoint and above,
 * overriding the base. This mirrors the standard mobile-first CSS approach.</p>
 *
 * <h3>Entry points</h3>
 * <ul>
 *   <li>{@link #flex()} — Flexbox container builder</li>
 *   <li>{@link #grid()} — CSS Grid container builder</li>
 * </ul>
 *
 * <h3>Examples</h3>
 * <pre>{@code
 * // Pattern 1 — hero: stacked on mobile, side-by-side on desktop
 * ResponsiveDiv hero = ResponsiveDiv.flex()
 *     .column().gapS()
 *     .desktop().row().gapL().alignCenter().end()
 *     .content(textBlock, imageBlock)
 *     .build();
 *
 * // Pattern 2 — card grid: 1 → 2 → 3 columns
 * ResponsiveDiv cards = ResponsiveDiv.grid()
 *     .mobile(1).tablet(2).desktop(3).gapM()
 *     .content(card1, card2, card3)
 *     .build();
 *
 * // Pattern 3 — asymmetric: 8-col main + 4-col sidebar
 * ResponsiveDiv layout = ResponsiveDiv.grid()
 *     .mobile(1).desktop(12)
 *     .content(
 *         GridEntry.of(mainContent).base(ColSpan.COL_12).desktop(ColSpan.COL_8),
 *         GridEntry.of(sidebar).base(ColSpan.COL_12).desktop(ColSpan.COL_4)
 *     )
 *     .build();
 * }</pre>
 *
 * @since 10.0.0
 */

@StyleSheet("context://layout.css")
@StyleSheet("context://utilities.css")
public final class ResponsiveDiv extends Div {

    private ResponsiveDiv() {
        // constructed via builders or subclass
    }

    // ── Entry points ──────────────────────────────────────────────────────────

    /**
     * Starts a Flexbox-based responsive container ({@code class="flex"}).
     *
     * @return a new {@link FlexBuilder}
     */
    public static FlexBuilder flex() {
        return new FlexBuilder();
    }

    /**
     * Starts a CSS Grid-based responsive container ({@code class="grid"}).
     *
     * @return a new {@link GridBuilder}
     */
    public static GridBuilder grid() {
        return new GridBuilder();
    }

    /**
     * Starts a fluid wrap-and-grow container: children keep a minimum width, wrap by available
     * space, and leftovers on the last row stretch to fill it.
     *
     * @return a new {@link FluidBuilder}
     */
    public static FluidBuilder fluid() {
        return new FluidBuilder();
    }

    /**
     * Starts a mode-switching container that renders one child for mobile-sized viewports
     * and a different child for desktop-sized viewports.
     *
     * <p>The suppliers are resolved lazily and only once per branch. The currently selected
     * branch is swapped in response to viewport resize events, so the caller can reuse the
     * same master component instance across both branches while deferring the desktop detail
     * subtree until a desktop viewport is actually active.
     */
    public static ModeSwitchBuilder modeSwitch() {
        return new ModeSwitchBuilder();
    }

    /**
     * Configures an <em>existing</em> {@link ResponsiveDiv} instance using the full
     * fluent builder API. All existing CSS class names are preserved — no new layout
     * class ({@code flex} / {@code grid}) is added.
     *
     * <pre>{@code
     * // Inject additional responsive behaviour into a pre-built div:
     * ResponsiveDiv.configure(existingDiv)
     *     .fullWidth()
     *     .padM()
     *     .desktop().gapL().end()
     *     .build();          // returns the same existingDiv instance
     * }</pre>
     *
     * @param div the existing {@link ResponsiveDiv} to configure (not null)
     * @return a {@link DivConfigurator} wrapping the given instance
     */
    public static DivConfigurator configure(Div div) {
        return new DivConfigurator(div);
    }

    /**
     * Configures an <em>existing</em> {@link Div} as a Flexbox container, exposing the full
     * flex fluent API ({@code column()/row()}, gaps, {@code align*()}, {@code justify*()} and
     * per-breakpoint {@code desktop().row().end()} scopes) in addition to the shared sizing /
     * slot API from {@link BaseBuilder}.
     *
     * <p>The {@code flex} class and the default {@code gap-m} are applied to the given div, and
     * the same instance is returned from {@link FlexConfigurator#build()}.
     *
     * <pre>{@code
     * ResponsiveDiv.configureFlex(this)
     *     .column().gapM().alignStretch()
     *     .desktop().row().gapL().end()
     *     .fullHeight()
     *     .slotOnce(ViewMode.DESKTOP, this::buildDesktopView)
     *     .slotOnce(ViewMode.MOBILE,  this::buildMobileView)
     *     .build();
     * }</pre>
     *
     * @param div the existing {@link Div} to turn into a flex container (not null)
     * @return a {@link FlexConfigurator} wrapping the given instance
     */
    public static FlexConfigurator configureFlex(Div div) {
        return new FlexConfigurator(div);
    }

    /**
     * Configures an <em>existing</em> {@link Div} as a CSS Grid container, exposing the full
     * grid fluent API ({@code mobile(n)/tablet(n)/desktop(n)}, gaps, {@code placeCenter()},
     * {@code dense()}, col-span content and per-breakpoint {@code desktop().gridCols(3).end()}
     * scopes) in addition to the shared sizing / slot API from {@link BaseBuilder}.
     *
     * <p>The {@code grid} class and the default {@code gap-m} are applied to the given div, and
     * the same instance is returned from {@link GridConfigurator#build()}.
     *
     * <pre>{@code
     * ResponsiveDiv.configureGrid(this)
     *     .mobile(1).tablet(2).desktop(3).gapM()
     *     .fullHeight()
     *     .slotOnce(ViewMode.DESKTOP, this::buildDesktopView)
     *     .slotOnce(ViewMode.MOBILE,  this::buildMobileView)
     *     .build();
     * }</pre>
     *
     * @param div the existing {@link Div} to turn into a grid container (not null)
     * @return a {@link GridConfigurator} wrapping the given instance
     */
    public static GridConfigurator configureGrid(Div div) {
        return new GridConfigurator(div);
    }

    /**
     * Non-building configurator for an existing {@link Div} (or any subclass).
     *
     * <p>Provides the full {@link BaseBuilder} API (sizing, padding, margin, gap,
     * overflow, visibility, etc.) without adding an initial layout class.
     * Obtain via {@link ResponsiveDiv#configure(Div)}.
     */
    public static final class DivConfigurator extends BaseBuilder<DivConfigurator, Div> {

        private DivConfigurator(Div existing) {
            super(existing);
        }
    }

    /**
     * Responsive container that swaps between a mobile branch and a desktop branch.
     */
    public static final class ModeSwitchBuilder extends BaseBuilder<ModeSwitchBuilder, ResponsiveDiv> {

        private SerializableSupplier<Component> mobileSupplier;
        private SerializableSupplier<Component> desktopSupplier;
        private Component mobileComponent;
        private Component desktopComponent;
        private ViewMode currentMode;
        private SerializableConsumer<ViewMode> modeChangeListener;

        private ModeSwitchBuilder() {
        }

        public ModeSwitchBuilder mobile(SerializableSupplier<Component> supplier) {
            this.mobileSupplier = supplier;
            return this;
        }

        public ModeSwitchBuilder desktop(SerializableSupplier<Component> supplier) {
            this.desktopSupplier = supplier;
            return this;
        }

        public ModeSwitchBuilder onModeChange(SerializableConsumer<ViewMode> listener) {
            this.modeChangeListener = listener;
            return this;
        }

        @Override
        public ResponsiveDiv build() {
            // this::applyMode pins this builder for the lifetime of the div, which lives in the
            // VaadinSession — hence the serializable field types and the Serializable base class.
            // track() rather than enable(): the branch swap below is the responsive behaviour here,
            // so tagging the div with a vm-* class as well would be redundant.
            WindowSizeTracker.track(div, this::applyMode);
            return div;
        }

        private void applyMode(ViewMode mode) {
            if (mode == null) {
                return;
            }

            ViewMode target = isDesktopMode(mode) ? ViewMode.DESKTOP : ViewMode.MOBILE;
            if (target == currentMode && !div.getChildren().toList().isEmpty()) {
                return;
            }

            currentMode = target;
            div.removeAll();

            Component branch = target == ViewMode.MOBILE ? resolveMobile() : resolveDesktop();
            if (branch != null) {
                div.add(branch);
            }

            if (modeChangeListener != null) {
                modeChangeListener.accept(target);
            }
        }

        private Component resolveMobile() {
            if (mobileComponent == null && mobileSupplier != null) {
                mobileComponent = mobileSupplier.get();
            }
            return mobileComponent;
        }

        private Component resolveDesktop() {
            if (desktopComponent == null && desktopSupplier != null) {
                desktopComponent = desktopSupplier.get();
            }
            return desktopComponent;
        }

        private static boolean isDesktopMode(ViewMode mode) {
            return mode == ViewMode.TABLET
                    || mode == ViewMode.DESKTOP
                    || mode == ViewMode.LARGE_DESKTOP
                    || mode == ViewMode.ULTRA_WIDE;
        }
    }

    // ── Base Builder ──────────────────────────────────────────────────────────

    /**
     * Slot suppliers used to live in two process-wide
     * {@code Collections.synchronizedMap(new WeakHashMap<>())} registries keyed by the {@link Div}
     * being built. That had two costs that only show up under load:
     *
     * <ul>
     *   <li><strong>A single global monitor on a hot path.</strong> Every builder {@code build()}
     *       and every first attach took the same lock. With thousands of concurrent users
     *       rendering responsive containers, all of them serialize through one mutex for work
     *       that is entirely per-component.</li>
     *   <li><strong>An unbounded leak for containers that are never attached.</strong> Entries
     *       were only removed by the attach listener, so a {@code build()} whose result is
     *       discarded before attach left its suppliers pinned until a GC happened to clear the
     *       weak key — and the weak key could not help at all while the div was still reachable
     *       from the session.</li>
     * </ul>
     *
     * <p>The registries existed only to keep non-serializable {@link Supplier} lambdas out of the
     * session. Declaring the slots as {@link SerializableSupplier}/{@link SerializableConsumer}
     * removes that reason entirely: the suppliers can now be captured directly by the attach
     * listener, which is itself serializable. The result is no shared lock, no cross-component
     * map, and slot state that survives session replication instead of silently disappearing.</p>
     */

    /**
     * Shared builder state and operations for both {@link FlexBuilder} and {@link GridBuilder}.
     *
     * @param <B> concrete builder subtype for fluent method chaining
     */
    public abstract static class BaseBuilder<B extends BaseBuilder<B, D>, D extends Div>
            implements java.io.Serializable {

        @java.io.Serial
        private static final long serialVersionUID = 1L;

        protected final D div;

        /** Tracks the currently active base gap class so it can be swapped, not stacked. */
        private String currentGap = null;

        @SuppressWarnings("unchecked")
        protected BaseBuilder() {
            this.div = (D) new ResponsiveDiv();
        }

        /**
         * Constructor for the {@link DivConfigurator} — wraps an existing instance.
         * No new layout class or default gap is applied.
         *
         * @param existing pre-built {@link Div} to wrap (not null)
         */
        protected BaseBuilder(D existing) {
            this.div = existing;
        }

        @SuppressWarnings("unchecked")
        protected final B self() {
            return (B) this;
        }

        /**
         * Replaces the current base gap class with {@code gapClass}.
         * Always swaps rather than stacking to avoid unpredictable cascade.
         */
        protected final void applyGap(String gapClass) {
            if (currentGap != null) {
                div.removeClassName(currentGap);
            }
            div.addClassName(gapClass);
            currentGap = gapClass;
        }

        /**
         * Removes the default (or any previously set) base gap class entirely.
         *
         * @return this builder
         */
        public B noGap() {
            if (currentGap != null) {
                div.removeClassName(currentGap);
                currentGap = null;
            }
            return self();
        }

        /**
         * Sets the HTML {@code id} attribute on the div.
         *
         * @return this builder
         */
        public B id(String id) {
            div.setId(id);
            return self();
        }

        /**
         * Adds one or more CSS class names directly to the div.
         *
         * @return this builder
         */
        public B styleName(String... names) {
            div.addClassNames(names);
            return self();
        }

        /**
         * Appends child components to this container.
         *
         * @return this builder
         */
        public B add(Component... components) {
            div.add(components);
            return self();
        }

        /**
         * Registers a <em>lazy</em> component supplier for a specific {@link ViewMode}.
         *
         * <p>The supplier is called <strong>once</strong> on first attach, using the actual
         * browser window size to select the matching slot. Only one component (the one that
         * matches the current viewport) is ever built and added to the DOM — all others stay
         * as cheap {@link Supplier} references on the heap and are discarded after attach.
         *
         * <p><strong>Fallback chain</strong> (when no exact slot matches):
         * <ul>
         *   <li>{@code MOBILE_PORTRAIT} / {@code MOBILE_LANDSCAPE} → {@code MOBILE} → {@code TABLET} → {@code DESKTOP}</li>
         *   <li>{@code TABLET} → {@code DESKTOP} → {@code MOBILE}</li>
         *   <li>{@code LARGE_DESKTOP} / {@code ULTRA_WIDE} → {@code DESKTOP}</li>
         * </ul>
         *
         * <h3>Usage</h3>
         * <pre>{@code
         * // Only the matching variant is added to the DOM — the other supplier is never called.
         * ResponsiveDiv container = ResponsiveDiv.flex().column()
         *     .slotOnce(ViewMode.MOBILE,   () -> new MobileCardList(items))
         *     .slotOnce(ViewMode.DESKTOP,  () -> new DesktopGrid(items))
         *     .build();
         * }</pre>
         *
         * @param mode     the viewport mode this slot should render for
         * @param supplier called at most once when the viewport matches {@code mode}
         * @return this builder
         */
        public B slotOnce(ViewMode mode, SerializableSupplier<Component> supplier) {
            if (slots == null) slots = new EnumMap<>(ViewMode.class);
            slots.put(mode, supplier);
            return self();
        }

        /**
         * Registers a <em>lazy</em>, no-return-value action for a specific {@link ViewMode},
         * called at most once on first attach when the viewport matches. Unlike
         * {@link #slotOnce(ViewMode, SerializableSupplier)}, the action does not need to return a single
         * wrapper {@link Component} — it can add any number of components directly to the
         * container built by this builder.
         *
         * <pre>{@code
         * ResponsiveDiv.flex().column()
         *     .slotOnce(ViewMode.MOBILE,  v -> add(new MobileHeader(), new MobileBody()))
         *     .slotOnce(ViewMode.DESKTOP, v -> add(new DesktopSidebar(), new DesktopBody()))
         *     .build();
         * }</pre>
         *
         * @param mode   the viewport mode this action should run for
         * @param action called at most once when the viewport matches {@code mode}
         * @return this builder
         */
        public B slotOnce(ViewMode mode, SerializableConsumer<Void> action) {
            if (directSlots == null) directSlots = new EnumMap<>(ViewMode.class);
            directSlots.put(mode, action);
            return self();
        }

        /**
         * Builds and returns the configured div.
         *
         * @return the built component
         */
        public D build() {
            if ((slots != null && !slots.isEmpty()) || (directSlots != null && !directSlots.isEmpty())) {
                final D capturedDiv = div;
                // Hold the slot maps in one-element arrays so the (serializable) attach listener
                // can release them after the first attach, making the unused suppliers and
                // everything they capture immediately eligible for GC.
                final Map<ViewMode, SerializableSupplier<Component>>[] slotsRef =
                        newHolder(slots == null || slots.isEmpty() ? null : new EnumMap<>(slots));
                final Map<ViewMode, SerializableConsumer<Void>>[] directSlotsRef =
                        newHolder(directSlots == null || directSlots.isEmpty() ? null : new EnumMap<>(directSlots));

                capturedDiv.addAttachListener(event -> {
                    Map<ViewMode, SerializableSupplier<Component>> storedSlots = slotsRef[0];
                    Map<ViewMode, SerializableConsumer<Void>> storedDirectSlots = directSlotsRef[0];
                    if (storedSlots == null && storedDirectSlots == null) {
                        return; // already realized on a previous attach
                    }
                    slotsRef[0] = null;
                    directSlotsRef[0] = null;
                    // Read the shared per-UI mode instead of re-deriving one from the raw window
                    // size: that second derivation ignored the screen orientation, so a slot keyed
                    // MOBILE_LANDSCAPE could never be selected on a device the tracker classified
                    // that way. One classifier, one set of constants.
                    ViewMode mode = ViewModeContext.getCurrent(event.getUI());
                    if (storedSlots != null) {
                        Supplier<Component> s = resolveSlot(storedSlots, mode);
                        if (s != null) capturedDiv.add(s.get());
                    }
                    if (storedDirectSlots != null) {
                        Consumer<Void> a = resolveSlot(storedDirectSlots, mode);
                        if (a != null) a.accept(null);
                    }
                });
            }
            return div;
        }

        @SuppressWarnings("unchecked")
        private static <V> Map<ViewMode, V>[] newHolder(Map<ViewMode, V> value) {
            return new Map[] { value };
        }

        // ── slot resolution ───────────────────────────────────────────────────

        /** Lazy slot registry — null until first {@link #slotOnce(ViewMode, SerializableSupplier)} call. */
        private Map<ViewMode, SerializableSupplier<Component>> slots = null;

        /** Lazy direct-action registry — null until first {@link #slotOnce(ViewMode, SerializableConsumer)} call. */
        private Map<ViewMode, SerializableConsumer<Void>> directSlots = null;

        /**
         * Resolves the best-matching entry for the given mode using a priority fallback chain.
         * Exact match is always preferred; falls back by semantic proximity.
         */
        private static <T> T resolveSlot(Map<ViewMode, T> slots, ViewMode mode) {
            T exact = slots.get(mode);
            if (exact != null) return exact;
            return switch (mode) {
                case MOBILE_PORTRAIT, MOBILE_LANDSCAPE -> {
                    T s = slots.get(ViewMode.MOBILE);
                    if (s != null) yield s;
                    s = slots.get(ViewMode.TABLET);
                    yield s != null ? s : slots.get(ViewMode.DESKTOP);
                }
                case TABLET -> {
                    T s = slots.get(ViewMode.DESKTOP);
                    yield s != null ? s : slots.get(ViewMode.MOBILE);
                }
                case LARGE_DESKTOP, ULTRA_WIDE -> slots.get(ViewMode.DESKTOP);
                default -> null;
            };
        }

        /**
         * Hides this div at the given breakpoint and above → {@code {prefix}:hidden}.
         *
         * @return this builder
         */
        public B hide(ViewMode mode) {
            div.addClassName(mode.toCssClass(CssClasses.CLASS_HIDDEN));
            return self();
        }

        /**
         * Makes this div visible ({@code display:block}) at the given breakpoint and above.
         *
         * @return this builder
         */
        public B show(ViewMode mode) {
            div.addClassName(mode.toCssClass(CssClasses.CLASS_BLOCK));
            return self();
        }

        /**
         * Hides this div at all sizes → {@code .hidden}.
         * Combine with {@link #show(ViewMode)} to create show-at-breakpoint patterns.
         *
         * @return this builder
         */
        public B hidden() {
            div.addClassName(CssClasses.CLASS_HIDDEN);
            return self();
        }

        /**
         * Applies a card surface to this div → {@code .rdiv-card}.
         *
         * <p>Adds background, padding, border-radius and a subtle border.
         * Use this whenever the container should appear as a distinct content card —
         * KPI tiles, chart panels, form sections, list widgets.</p>
         *
         * @return this builder
         * @see #elevated()
         */
        public B card() {
            div.addClassName(CssClasses.CLASS_RDIV_CARD);
            return self();
        }

        /**
         * Applies an elevated card surface to this div → {@code .rdiv-card--elevated}.
         *
         * <p>Same as {@link #card()} but uses a drop shadow instead of a border,
         * creating a stronger visual lift. Prefer for hero cards, featured content,
         * or cards that need to stand out from a tinted page background.</p>
         *
         * @return this builder
         */
        public B elevated() {
            div.addClassName(CssClasses.CLASS_RDIV_CARD_ELEVATED);
            return self();
        }

        // --- Sizing ---

        /** Sets {@code width: 100%} → {@code .w-full}. */
        public B fullWidth()  { div.addClassName(CssClasses.CLASS_W_FULL);     return self(); }

        /** Sets {@code height: 100%} → {@code .h-full}. */
        public B fullHeight() { div.addClassName(CssClasses.CLASS_H_FULL);     return self(); }

        /** Sets {@code min-height: 100%} → {@code .min-h-full}. */
        public B minHFull()   { div.addClassName(CssClasses.CLASS_MIN_H_FULL); return self(); }

        // --- Position shortcuts ---

        /** {@code position: relative} → {@code .relative}. */
        public B relative() { div.addClassName(CssClasses.CLASS_RELATIVE); return self(); }

        /** {@code position: absolute} → {@code .absolute}. */
        public B absolute() { div.addClassName(CssClasses.CLASS_ABSOLUTE); return self(); }

        /** {@code position: sticky} → {@code .sticky}. */
        public B sticky()   { div.addClassName(CssClasses.CLASS_STICKY);   return self(); }

        // --- Overflow ---

        /**
         * Controls how overflowing content is handled → one of the {@code .overflow-*} classes.
         *
         * @param o overflow behaviour
         * @return this builder
         */
        public B overflow(Overflow o) { div.addClassName(o.className()); return self(); }

        // --- Align self (when this div is a flex/grid child) ---

        /** {@code align-self: center} → {@code .self-center}. */
        public B selfCenter()  { div.addClassName(CssClasses.CLASS_SELF_CENTER);  return self(); }

        /** {@code align-self: flex-start} → {@code .self-start}. */
        public B selfStart()   { div.addClassName(CssClasses.CLASS_SELF_START);   return self(); }

        /** {@code align-self: flex-end} → {@code .self-end}. */
        public B selfEnd()     { div.addClassName(CssClasses.CLASS_SELF_END);     return self(); }

        /** {@code align-self: stretch} → {@code .self-stretch}. */
        public B selfStretch() { div.addClassName(CssClasses.CLASS_SELF_STRETCH); return self(); }

        // --- Flex child: grow / shrink ---

        /**
         * Allows this div to grow and fill remaining space → {@code .flex-1}
         * ({@code flex: 1 1 0%}).
         */
        public B grow()     { div.addClassName(CssClasses.CLASS_FLEX);   return self(); }

        /**
         * Prevents this div from shrinking below its natural size → {@code .shrink-0}
         * ({@code flex-shrink: 0}).
         */
        public B noShrink() { div.addClassName(CssClasses.CLASS_SHRINK_0); return self(); }

        // --- Text alignment ---

        /** {@code text-align: left} → {@code .text-left}. */
        public B textLeft()   { div.addClassName(CssClasses.CLASS_TEXT_LEFT);   return self(); }

        /** {@code text-align: center} → {@code .text-center}. */
        public B textCenter() { div.addClassName(CssClasses.CLASS_TEXT_CENTER); return self(); }

        /** {@code text-align: right} → {@code .text-right}. */
        public B textRight()  { div.addClassName(CssClasses.CLASS_TEXT_RIGHT);  return self(); }

        // --- Truncate ---

        /**
         * Clips overflowing text with an ellipsis → {@code .truncate}
         * ({@code white-space: nowrap; overflow: hidden; text-overflow: ellipsis}).
         */
        public B truncate() { div.addClassName(CssClasses.CLASS_TRUNCATE); return self(); }

        // --- Padding ---

        /**
         * Sets uniform padding using the shared spacing scale.
         *
         * @param s padding size token
         * @return this builder
         */
        public B pad(PadSize s)  { div.addClassName(CssClasses.CLASS_P  + s.token()); return self(); }

        /**
         * Sets inline (horizontal) padding using the shared spacing scale.
         *
         * @param s padding size token
         * @return this builder
         */
        public B padX(PadSize s) { div.addClassName(CssClasses.CLASS_PX + s.token()); return self(); }

        /**
         * Sets block (vertical) padding using the shared spacing scale.
         *
         * @param s padding size token
         * @return this builder
         */
        public B padY(PadSize s) { div.addClassName(CssClasses.CLASS_PY + s.token()); return self(); }

        /** Removes all padding → {@code .p-0}. */
        public B padNone() { div.addClassName(CssClasses.CLASS_P_0);              return self(); }
        /** Uniform small padding (0.5 rem). */
        public B padS()    { return pad(PadSize.S); }
        /** Uniform medium padding (1 rem). */
        public B padM()    { return pad(PadSize.M); }
        /** Uniform large padding (1.5 rem). */
        public B padL()    { return pad(PadSize.L); }

        // --- Border ---

        /** Thin border on all sides → {@code .border-all}. */
        public B border()       { div.addClassName(CssClasses.CLASS_BORDER_ALL);    return self(); }

        /** Thin border on the bottom edge only → {@code .border-bottom}. */
        public B borderBottom() { div.addClassName(CssClasses.CLASS_BORDER_BOTTOM); return self(); }

        // --- Margin ---

        /**
         * Sets uniform margin using the shared spacing scale.
         *
         * @param s margin size token
         * @return this builder
         */
        public B margin(MarginSize s)  { div.addClassName(CssClasses.CLASS_M  + s.token()); return self(); }

        /**
         * Sets inline (horizontal) margin.
         *
         * @param s margin size token
         * @return this builder
         */
        public B marginX(MarginSize s) { div.addClassName(CssClasses.CLASS_MX + s.token()); return self(); }

        /**
         * Sets block (vertical) margin.
         *
         * @param s margin size token
         * @return this builder
         */
        public B marginY(MarginSize s) { div.addClassName(CssClasses.CLASS_MY + s.token()); return self(); }

        /**
         * Sets top margin.
         *
         * @param s margin size token
         * @return this builder
         */
        public B marginTop(MarginSize s)    { div.addClassName(CssClasses.CLASS_MT + s.token()); return self(); }

        /**
         * Sets bottom margin.
         *
         * @param s margin size token
         * @return this builder
         */
        public B marginBottom(MarginSize s) { div.addClassName(CssClasses.CLASS_MB_2 + s.token()); return self(); }

        /**
         * Sets inline-start (LTR: left) margin.
         *
         * @param s margin size token
         * @return this builder
         */
        public B marginStart(MarginSize s) { div.addClassName(CssClasses.CLASS_MS + s.token()); return self(); }

        /**
         * Sets inline-end (LTR: right) margin.
         *
         * @param s margin size token
         * @return this builder
         */
        public B marginEnd(MarginSize s) { div.addClassName(CssClasses.CLASS_ME + s.token()); return self(); }

        /** Removes all margin → {@code .m-0}. */
        public B marginNone()  { div.addClassName(CssClasses.CLASS_M_0);      return self(); }

        /**
         * Centres this div horizontally inside its block container → {@code .mx-auto}
         * ({@code margin-inline: auto}). The div must have an explicit or max-width set.
         */
        public B marginXAuto() { div.addClassName(CssClasses.CLASS_MX_AUTO);  return self(); }

        /** Uniform small margin (0.5 rem). */
        public B marginS()     { return margin(MarginSize.S); }
        /** Uniform medium margin (1 rem). */
        public B marginM()     { return margin(MarginSize.M); }
        /** Uniform large margin (1.5 rem). */
        public B marginL()     { return margin(MarginSize.L); }

    }

    // ── Gap Size ──────────────────────────────────────────────────────────────

    /**
     * Strongly-typed gap size tokens for use with responsive gap overrides.
     *
     * <pre>{@code
     * ResponsiveDiv.grid()
     *     .gapXS()
     *     .gap(ViewMode.DESKTOP, GapSize.L)
     *     .build();
     * }</pre>
     */
    public enum GapSize {

        /** {@code gap-xs} — 0.25 rem */
        XS("xs"),
        /** {@code gap-s}  — 0.5 rem */
        S("s"),
        /** {@code gap-m}  — 1 rem (default) */
        M("m"),
        /** {@code gap-l}  — 1.5 rem */
        L("l"),
        /** {@code gap-xl} — 2.5 rem */
        XL("xl");

        private final String token;

        GapSize(String token) { this.token = token; }

        /** Returns the raw CSS token (e.g. {@code "m"} for {@code gap-m}). */
        public String token() { return token; }
    }

    // ── Pad Size ──────────────────────────────────────────────────────────────

    /**
     * Strongly-typed padding size tokens — mirrors the {@link GapSize} scale so
     * spacing is always consistent across gap and padding declarations.
     *
     * <pre>{@code
     * ResponsiveDiv.flex().column().padM().build();
     * ResponsiveDiv.grid().pad(PadSize.L).padX(PadSize.XL).build();
     * }</pre>
     */
    public enum PadSize {

        /** {@code p-xs} — 0.25 rem */
        XS("xs"),
        /** {@code p-s}  — 0.5 rem */
        S("s"),
        /** {@code p-m}  — 1 rem */
        M("m"),
        /** {@code p-l}  — 1.5 rem */
        L("l"),
        /** {@code p-xl} — 2.5 rem */
        XL("xl");

        private final String token;

        PadSize(String token) { this.token = token; }

        /** Returns the raw CSS token (e.g. {@code "m"} for {@code p-m}). */
        public String token() { return token; }
    }

    // ── Margin Size ───────────────────────────────────────────────────────────

    /**
     * Strongly-typed margin size tokens — mirrors the {@link PadSize} / {@link GapSize} scale
     * so that spacing is always consistent across gap, padding, and margin declarations.
     *
     * <pre>{@code
     * ResponsiveDiv.flex().column().marginXAuto().marginY(MarginSize.L).build();
     * }</pre>
     */
    public enum MarginSize {

        /** {@code m-xs} — 0.25 rem */
        XS("xs"),
        /** {@code m-s}  — 0.5 rem */
        S("s"),
        /** {@code m-m}  — 1 rem */
        M("m"),
        /** {@code m-l}  — 1.5 rem */
        L("l"),
        /** {@code m-xl} — 2.5 rem */
        XL("xl");

        private final String token;

        MarginSize(String token) { this.token = token; }

        /** Returns the raw CSS token (e.g. {@code "m"} for {@code m-m}). */
        public String token() { return token; }
    }

    // ── Overflow ──────────────────────────────────────────────────────────────
    /**
     * Overflow behaviour options for use with {@link BaseBuilder#overflow(Overflow)}.
     *
     * <pre>{@code
     * ResponsiveDiv.flex().column().overflow(Overflow.Y_AUTO).build();
     * }</pre>
     */
    public enum Overflow {

        /** {@code overflow-auto} — scrollbars when needed */
        AUTO(CssClasses.CLASS_OVERFLOW_AUTO),
        /** {@code overflow-hidden} — clip content */
        HIDDEN(CssClasses.CLASS_OVERFLOW_HIDDEN),
        /** {@code overflow-scroll} — always show scrollbars */
        SCROLL(CssClasses.CLASS_OVERFLOW_SCROLL),
        /** {@code overflow-visible} — allow content to bleed out */
        VISIBLE(CssClasses.CLASS_OVERFLOW_VISIBLE),
        /** {@code overflow-x-auto} — horizontal scroll only */
        X_AUTO(CssClasses.CLASS_OVERFLOW_X_AUTO),
        /** {@code overflow-y-auto} — vertical scroll only */
        Y_AUTO(CssClasses.CLASS_OVERFLOW_Y_AUTO);

        private final String cls;

        Overflow(String cls) { this.cls = cls; }

        /** Returns the CSS class name for this overflow value. */
        public String className() { return cls; }
    }

    // ── Grid Builder ──────────────────────────────────────────────────────────

    /**
     * Fluent builder for CSS Grid responsive containers.
     *
     * <pre>{@code
     * ResponsiveDiv.grid()
     *     .mobile(1).tablet(2).desktop(3).gapM()
     *     .content(card1, card2, card3)
     *     .build();
     * }</pre>
     */
    public abstract static class AbstractGridBuilder<B extends AbstractGridBuilder<B, D>, D extends Div>
            extends BaseBuilder<B, D> {

        /** Creates a brand-new {@link ResponsiveDiv} as the grid container. */
        protected AbstractGridBuilder() {
        }

        /** Wraps an existing {@link Div} as the grid container. */
        protected AbstractGridBuilder(D existing) {
            super(existing);
        }

        // --- Column count per breakpoint ---

        public B mobile(int cols) {
            div.addClassName(CssClasses.CLASS_GRID_COLS + cols);
            return self();
        }

        public B tablet(int cols) {
            div.addClassName(ViewMode.TABLET.toCssClass(CssClasses.CLASS_GRID_COLS + cols));
            return self();
        }

        public B desktop(int cols) {
            div.addClassName(ViewMode.DESKTOP.toCssClass(CssClasses.CLASS_GRID_COLS + cols));
            return self();
        }

        public B largeDesktop(int cols) {
            div.addClassName(ViewMode.LARGE_DESKTOP.toCssClass(CssClasses.CLASS_GRID_COLS + cols));
            return self();
        }

        public B columns(ViewMode mode, int cols) {
            div.addClassName(mode.toCssClass(CssClasses.CLASS_GRID_COLS + cols));
            return self();
        }

        /**
         * Sets the column count for mobile, tablet, desktop and large desktop in one call.
         * Omitted trailing values inherit from the previous breakpoint (mobile-first), e.g.
         * {@code columns(2, 3, 5)} is {@code mobile(2).tablet(3).desktop(5)}.
         */
        public B columns(int... cols) {
            if (cols == null || cols.length == 0 || cols.length > 4) {
                throw new IllegalArgumentException("columns() takes 1 to 4 values: mobile, tablet, desktop, largeDesktop");
            }
            mobile(cols[0]);
            if (cols.length > 1) {
                tablet(cols[1]);
            }
            if (cols.length > 2) {
                desktop(cols[2]);
            }
            if (cols.length > 3) {
                largeDesktop(cols[3]);
            }
            return self();
        }

        // --- Gap ---

        /** Uniform gap: {@code gap-xs} (0.25 rem). */
        public B gapXS() { applyGap(CssClasses.CLASS_GAP_XS); return self(); }
        /** Uniform gap: {@code gap-s} (0.5 rem). */
        public B gapS()  { applyGap(CssClasses.CLASS_GAP_S);  return self(); }
        /** Uniform gap: {@code gap-m} (1 rem). Default. */
        public B gapM()  { applyGap(CssClasses.CLASS_GAP_M);  return self(); }
        /** Uniform gap: {@code gap-l} (1.5 rem). */
        public B gapL()  { applyGap(CssClasses.CLASS_GAP_L);  return self(); }
        /** Uniform gap: {@code gap-xl} (2.5 rem). */
        public B gapXL() { applyGap(CssClasses.CLASS_GAP_XL); return self(); }

        /** Responsive gap override for a specific breakpoint → {@code {prefix}:gap-{token}}. */
        public B gap(ViewMode mode, GapSize size) {
            div.addClassName(mode.toCssClass(CssClasses.CLASS_GAP + size.token()));
            return self();
        }

        // --- Independent column / row gaps ---

        /** Column gap (x-axis): xs (0.25 rem). */
        public B columnGapXS() { div.addClassName(CssClasses.CLASS_GAP_X_XS); return self(); }
        /** Column gap (x-axis): s (0.5 rem). */
        public B columnGapS()  { div.addClassName(CssClasses.CLASS_GAP_X_S);  return self(); }
        /** Column gap (x-axis): m (1 rem). */
        public B columnGapM()  { div.addClassName(CssClasses.CLASS_GAP_X_M);  return self(); }
        /** Column gap (x-axis): l (1.5 rem). */
        public B columnGapL()  { div.addClassName(CssClasses.CLASS_GAP_X_L);  return self(); }

        /** Row gap (y-axis): xs (0.25 rem). */
        public B rowGapXS() { div.addClassName(CssClasses.CLASS_GAP_Y_XS); return self(); }
        /** Row gap (y-axis): s (0.5 rem). */
        public B rowGapS()  { div.addClassName(CssClasses.CLASS_GAP_Y_S);  return self(); }
        /** Row gap (y-axis): m (1 rem). */
        public B rowGapM()  { div.addClassName(CssClasses.CLASS_GAP_Y_M);  return self(); }
        /** Row gap (y-axis): l (1.5 rem). */
        public B rowGapL()  { div.addClassName(CssClasses.CLASS_GAP_Y_L);  return self(); }

        // --- Grid extras ---

        /**
         * Centers all grid children both axes → {@code .place-center}
         * ({@code place-items: center}).
         */
        public B placeCenter() { div.addClassName(CssClasses.CLASS_PLACE_CENTER);     return self(); }

        /**
         * Enables dense auto-placement so grid fills blank cells → {@code .grid-flow-dense}.
         * Useful for masonry-style card grids.
         */
        public B dense()       { div.addClassName(CssClasses.CLASS_GRID_FLOW_DENSE);  return self(); }

        // --- Scoped breakpoint blocks ---

        public GridScopeBuilder<B> mobile()       { return new GridScopeBuilder<>(self(), ViewMode.MOBILE);        }
        public GridScopeBuilder<B> tablet()       { return new GridScopeBuilder<>(self(), ViewMode.TABLET);        }
        public GridScopeBuilder<B> desktop()      { return new GridScopeBuilder<>(self(), ViewMode.DESKTOP);       }
        public GridScopeBuilder<B> largeDesktop() { return new GridScopeBuilder<>(self(), ViewMode.LARGE_DESKTOP); }
        public GridScopeBuilder<B> on(ViewMode mode) { return new GridScopeBuilder<>(self(), mode); }

        // --- Col-span–aware content ---

        public B add(ColSpan colSpan, Component... components) {
            for (Component c : components) {
                c.addClassName(colSpan.getCssClass());
                div.add(c);
            }
            return self();
        }

        public B add(GridEntry... entries) {
            for (GridEntry e : entries) {
                if (e.base != null) {
                    e.component.addClassName(e.base.getCssClass());
                }
                e.spans.forEach((mode, span) -> e.component.addClassName(mode.toCssClass(span.getCssClass())));
                div.add(e.component);
            }
            return self();
        }
    }

    /**
     * Fluid (wrap-and-grow) container builder. Children keep at least {@code minCardWidth}
     * and wrap by available width; leftover children on the last row stretch to fill it,
     * so there are no empty cells and no breakpoints to maintain. Obtain via
     * {@link ResponsiveDiv#fluid()}.
     */
    public static final class FluidBuilder extends BaseBuilder<FluidBuilder, ResponsiveDiv> {

        private FluidBuilder() {
            div.addClassName(CssClasses.CLASS_FLUID);
            applyGap(CssClasses.CLASS_GAP_M);
        }

        /** Minimum child width in pixels before wrapping (default 180). */
        public FluidBuilder minCardWidth(int px) {
            div.getStyle().set("--fluid-min", px + "px");
            return this;
        }

        public FluidBuilder gapXS() { applyGap(CssClasses.CLASS_GAP_XS); return this; }
        public FluidBuilder gapS()  { applyGap(CssClasses.CLASS_GAP_S);  return this; }
        public FluidBuilder gapM()  { applyGap(CssClasses.CLASS_GAP_M);  return this; }
        public FluidBuilder gapL()  { applyGap(CssClasses.CLASS_GAP_L);  return this; }
        public FluidBuilder gapXL() { applyGap(CssClasses.CLASS_GAP_XL); return this; }

        /** Adds children that always take a full row. */
        public FluidBuilder wide(Component... components) {
            for (Component c : components) {
                c.addClassName(CssClasses.CLASS_FLUID_WIDE);
                div.add(c);
            }
            return this;
        }

        /** Adds children that take a full row below {@code mode} and flow as normal items from it upwards. */
        public FluidBuilder wideBelow(ViewMode mode, Component... components) {
            for (Component c : components) {
                c.addClassNames(CssClasses.CLASS_FLUID_WIDE, mode.toCssClass(CssClasses.CLASS_FLUID_AUTO));
                div.add(c);
            }
            return this;
        }
    }

    /**
     * CSS Grid container builder that creates a fresh {@link ResponsiveDiv}.
     * Obtain via {@link ResponsiveDiv#grid()}.
     */
    public static final class GridBuilder extends AbstractGridBuilder<GridBuilder, ResponsiveDiv> {

        private GridBuilder() {
            div.addClassName(CssClasses.CLASS_GRID);
            applyGap(CssClasses.CLASS_GAP_M);
        }
    }

    /**
     * CSS Grid configurator that turns an <em>existing</em> {@link Div} into a grid container,
     * exposing the full {@link AbstractGridBuilder} API (column counts, gap, breakpoint scopes,
     * col-span content) plus the shared {@link BaseBuilder} sizing / slot API.
     *
     * <p>Obtain via {@link ResponsiveDiv#configureGrid(Div)}:
     * <pre>{@code
     * ResponsiveDiv.configureGrid(this)
     *     .mobile(1).tablet(2).desktop(3).gapM()
     *     .fullHeight()
     *     .slotOnce(ViewMode.DESKTOP, this::buildDesktopView)
     *     .slotOnce(ViewMode.MOBILE,  this::buildMobileView)
     *     .build();
     * }</pre>
     */
    public static final class GridConfigurator extends AbstractGridBuilder<GridConfigurator, Div> {

        private GridConfigurator(Div existing) {
            super(existing);
            div.addClassName(CssClasses.CLASS_GRID);
            applyGap(CssClasses.CLASS_GAP_M);
        }
    }

    // ── Grid Entry ────────────────────────────────────────────────────────────

    /**
     * Self-documenting column-span configuration for a single grid child.
     *
     * <pre>{@code
     * .content(
     *     GridEntry.of(mainContent).base(ColSpan.COL_12).desktop(ColSpan.COL_8),
     *     GridEntry.of(sidebar).base(ColSpan.COL_12).desktop(ColSpan.COL_4)
     * )
     * }</pre>
     */
    public static final class GridEntry {

        private final Component component;
        private ColSpan base;
        private final Map<ViewMode, ColSpan> spans = new EnumMap<>(ViewMode.class);

        private GridEntry(Component component) {
            this.component = component;
        }

        /** Creates a new {@link GridEntry} for the given component. */
        public static GridEntry of(Component component) {
            return new GridEntry(component);
        }

        /** Base (mobile-first, no prefix) column span → {@code col-span-{N}}. */
        public GridEntry base(ColSpan colSpan) {
            this.base = colSpan;
            return this;
        }

        /** Responsive span override at the given breakpoint → {@code {prefix}:col-span-{N}}. */
        public GridEntry at(ViewMode mode, ColSpan span) {
            spans.put(mode, span);
            return this;
        }

        /** Alias of {@link #at(ViewMode, ColSpan)}; may be called for several breakpoints. */
        public GridEntry span(ViewMode mode, ColSpan span) {
            return at(mode, span);
        }

        /** Column-count overload of {@link #span(ViewMode, ColSpan)} (1–12). */
        public GridEntry span(ViewMode mode, int columns) {
            return at(mode, ColSpan.values()[columns - 1]);
        }

        /**
         * Spans the full row below the given breakpoint and a single cell from it upwards,
         * e.g. {@code fullWidthBelow(ViewMode.DESKTOP)} → {@code col-span-full lg:col-span-1}.
         */
        public GridEntry fullWidthBelow(ViewMode mode) {
            return base(ColSpan.COL_FULL).at(mode, ColSpan.COL_1);
        }

        /** Shorthand for {@link #at(ViewMode, ColSpan) at(ViewMode.TABLET, span)}. */
        public GridEntry tablet(ColSpan span) { return at(ViewMode.TABLET, span); }

        /** Shorthand for {@link #at(ViewMode, ColSpan) at(ViewMode.DESKTOP, span)}. */
        public GridEntry desktop(ColSpan span) { return at(ViewMode.DESKTOP, span); }

        /** Shorthand for {@link #at(ViewMode, ColSpan) at(ViewMode.LARGE_DESKTOP, span)}. */
        public GridEntry largeDesktop(ColSpan span) { return at(ViewMode.LARGE_DESKTOP, span); }
    }

    // ── Grid Scope Builder ────────────────────────────────────────────────────

    /**
     * A transient scope opened by {@link GridBuilder#mobile()}, {@link GridBuilder#tablet()},
     * {@link GridBuilder#desktop()}, etc. Every method adds a breakpoint-prefixed CSS class
     * (e.g. {@code lg:grid-cols-3}). Call {@link #end()} to return to the parent builder.
     *
     * <pre>{@code
     * ResponsiveDiv.grid()
     *     .mobile(1)
     *     .tablet().gridCols(2).gapM().end()
     *     .desktop().gridCols(3).gapL().end()
     *     .build();
     * }</pre>
     */
    public static final class GridScopeBuilder<P extends AbstractGridBuilder<P, ?>> {

        private final P parent;
        private final ViewMode mode;

        private GridScopeBuilder(P parent, ViewMode mode) {
            this.parent = parent;
            this.mode   = mode;
        }

        private void css(String base) {
            parent.div.addClassName(mode.toCssClass(base));
        }

        // --- Columns ---

        /** Sets the number of grid columns at this breakpoint. */
        public GridScopeBuilder<P> gridCols(int n) { css(CssClasses.CLASS_GRID_COLS + n);  return this; }

        // --- Gap ---

        public GridScopeBuilder<P> gapXS() { css(CssClasses.CLASS_GAP_XS); return this; }
        public GridScopeBuilder<P> gapS()  { css(CssClasses.CLASS_GAP_S);  return this; }
        public GridScopeBuilder<P> gapM()  { css(CssClasses.CLASS_GAP_M);  return this; }
        public GridScopeBuilder<P> gapL()  { css(CssClasses.CLASS_GAP_L);  return this; }
        public GridScopeBuilder<P> gapXL() { css(CssClasses.CLASS_GAP_XL); return this; }

        // --- Visibility ---

        public GridScopeBuilder<P> hide() { css(CssClasses.CLASS_HIDDEN); return this; }
        public GridScopeBuilder<P> show() { css(CssClasses.CLASS_BLOCK);  return this; }

        // --- Margin ---

        public GridScopeBuilder<P> marginNone()  { css(CssClasses.CLASS_M_0);     return this; }
        public GridScopeBuilder<P> marginXAuto() { css(CssClasses.CLASS_MX_AUTO); return this; }
        public GridScopeBuilder<P> marginM()     { css(CssClasses.CLASS_M_M);     return this; }
        public GridScopeBuilder<P> marginL()     { css(CssClasses.CLASS_M_L);     return this; }
        public GridScopeBuilder<P> marginYM()    { css(CssClasses.CLASS_MY_M);    return this; }
        public GridScopeBuilder<P> marginTopM()  { css(CssClasses.CLASS_MT_M);    return this; }
        public GridScopeBuilder<P> marginBotM()  { css(CssClasses.CLASS_MB_M);    return this; }

        /** Returns to the parent grid builder / configurator. */
        public P end() { return parent; }
    }

    // ── Flex Builder ──────────────────────────────────────────────────────────

    /**
     * Fluent builder for Flexbox responsive containers.
     *
     * <pre>{@code
     * ResponsiveDiv.flex()
     *     .column().gapS()
     *     .desktop().row().gapL().alignCenter().end()
     *     .content(child1, child2)
     *     .build();
     * }</pre>
     */
    public abstract static class AbstractFlexBuilder<B extends AbstractFlexBuilder<B, D>, D extends Div>
            extends BaseBuilder<B, D> {

        /** Creates a brand-new {@link ResponsiveDiv} as the flex container. */
        protected AbstractFlexBuilder() {
        }

        /** Wraps an existing {@link Div} as the flex container. */
        protected AbstractFlexBuilder(D existing) {
            super(existing);
        }

        // --- Base (no-prefix) flex direction ---

        public B column()  { div.addClassName(CssClasses.CLASS_FLEX_COL);    return self(); }
        public B row()     { div.addClassName(CssClasses.CLASS_FLEX_ROW);    return self(); }
        public B wrap()    { div.addClassName(CssClasses.CLASS_FLEX_WRAP);   return self(); }
        public B noWrap()  { div.addClassName(CssClasses.CLASS_FLEX_NOWRAP); return self(); }

        /**
         * Switches the container to {@code inline-flex} instead of {@code flex}.
         * Useful for inline widgets (tag groups, badge rows).
         */
        public B inlineFlex() {
            div.removeClassName(CssClasses.CLASS_FLEX);
            div.addClassName(CssClasses.CLASS_INLINE_FLEX);
            return self();
        }

        // --- Base gap ---

        public B gapXS()  { applyGap(CssClasses.CLASS_GAP_XS); return self(); }
        public B gapS()   { applyGap(CssClasses.CLASS_GAP_S);  return self(); }
        public B gapM()   { applyGap(CssClasses.CLASS_GAP_M);  return self(); }
        public B gapL()   { applyGap(CssClasses.CLASS_GAP_L);  return self(); }
        public B gapXL()  { applyGap(CssClasses.CLASS_GAP_XL); return self(); }

        public B gap(ViewMode mode, GapSize size) {
            div.addClassName(mode.toCssClass(CssClasses.CLASS_GAP + size.token()));
            return self();
        }

        // --- Independent column / row gaps ---

        /** Column gap (x-axis): xs (0.25 rem). */
        public B columnGapXS() { div.addClassName(CssClasses.CLASS_GAP_X_XS); return self(); }
        /** Column gap (x-axis): s (0.5 rem). */
        public B columnGapS()  { div.addClassName(CssClasses.CLASS_GAP_X_S);  return self(); }
        /** Column gap (x-axis): m (1 rem). */
        public B columnGapM()  { div.addClassName(CssClasses.CLASS_GAP_X_M);  return self(); }
        /** Column gap (x-axis): l (1.5 rem). */
        public B columnGapL()  { div.addClassName(CssClasses.CLASS_GAP_X_L);  return self(); }

        /** Row gap (y-axis): xs (0.25 rem). */
        public B rowGapXS() { div.addClassName(CssClasses.CLASS_GAP_Y_XS); return self(); }
        /** Row gap (y-axis): s (0.5 rem). */
        public B rowGapS()  { div.addClassName(CssClasses.CLASS_GAP_Y_S);  return self(); }
        /** Row gap (y-axis): m (1 rem). */
        public B rowGapM()  { div.addClassName(CssClasses.CLASS_GAP_Y_M);  return self(); }
        /** Row gap (y-axis): l (1.5 rem). */
        public B rowGapL()  { div.addClassName(CssClasses.CLASS_GAP_Y_L);  return self(); }

        // --- Base align ---

        public B alignCenter()   { div.addClassName(CssClasses.CLASS_ITEMS_CENTER);   return self(); }
        public B alignStart()    { div.addClassName(CssClasses.CLASS_ITEMS_START);    return self(); }
        public B alignEnd()      { div.addClassName(CssClasses.CLASS_ITEMS_END);      return self(); }
        public B alignStretch()  { div.addClassName(CssClasses.CLASS_ITEMS_STRETCH);  return self(); }
        public B alignBaseline() { div.addClassName(CssClasses.CLASS_ITEMS_BASELINE); return self(); }

        // --- Base justify ---

        public B justifyBetween() { div.addClassName(CssClasses.CLASS_JUSTIFY_BETWEEN); return self(); }
        public B justifyCenter()  { div.addClassName(CssClasses.CLASS_JUSTIFY_CENTER);  return self(); }
        public B justifyEnd()     { div.addClassName(CssClasses.CLASS_JUSTIFY_END);     return self(); }
        public B justifyStart()   { div.addClassName(CssClasses.CLASS_JUSTIFY_START);   return self(); }
        public B justifyAround()  { div.addClassName(CssClasses.CLASS_JUSTIFY_AROUND);  return self(); }
        public B justifyEvenly()  { div.addClassName(CssClasses.CLASS_JUSTIFY_EVENLY);  return self(); }

        // --- Scoped breakpoint blocks ---

        public FlexScopeBuilder<B> mobile()       { return new FlexScopeBuilder<>(self(), ViewMode.MOBILE);        }
        public FlexScopeBuilder<B> tablet()       { return new FlexScopeBuilder<>(self(), ViewMode.TABLET);        }
        public FlexScopeBuilder<B> desktop()      { return new FlexScopeBuilder<>(self(), ViewMode.DESKTOP);       }
        public FlexScopeBuilder<B> largeDesktop() { return new FlexScopeBuilder<>(self(), ViewMode.LARGE_DESKTOP); }
        public FlexScopeBuilder<B> on(ViewMode mode) { return new FlexScopeBuilder<>(self(), mode); }
    }

    /**
     * Flexbox container builder that creates a fresh {@link ResponsiveDiv}.
     * Obtain via {@link ResponsiveDiv#flex()}.
     */
    public static final class FlexBuilder extends AbstractFlexBuilder<FlexBuilder, ResponsiveDiv> {

        private FlexBuilder() {
            div.addClassName(CssClasses.CLASS_FLEX);
            applyGap(CssClasses.CLASS_GAP_M);
        }
    }

    /**
     * Flexbox configurator that turns an <em>existing</em> {@link Div} into a flex container,
     * exposing the full {@link AbstractFlexBuilder} API (direction, gap, align, justify,
     * breakpoint scopes) plus the shared {@link BaseBuilder} sizing / slot API.
     *
     * <p>Obtain via {@link ResponsiveDiv#configureFlex(Div)}:
     * <pre>{@code
     * ResponsiveDiv.configureFlex(this)
     *     .column().gapM().alignStretch()
     *     .desktop().row().gapL().end()
     *     .fullHeight()
     *     .slotOnce(ViewMode.DESKTOP, this::buildDesktopView)
     *     .slotOnce(ViewMode.MOBILE,  this::buildMobileView)
     *     .build();
     * }</pre>
     */
    public static final class FlexConfigurator extends AbstractFlexBuilder<FlexConfigurator, Div> {

        private FlexConfigurator(Div existing) {
            super(existing);
            div.addClassName(CssClasses.CLASS_FLEX);
            applyGap(CssClasses.CLASS_GAP_M);
        }
    }

    // ── Flex Scope Builder ────────────────────────────────────────────────────

    /**
     * A transient scope opened by {@link FlexBuilder#mobile()}, {@link FlexBuilder#tablet()},
     * {@link FlexBuilder#desktop()}, etc. Every method adds a breakpoint-prefixed CSS class
     * (e.g. {@code lg:flex-row}). Call {@link #end()} to return to the parent builder.
     *
     * <pre>{@code
     * .desktop().row().gapL().alignCenter().justifyBetween().end()
     * // adds: lg:flex-row lg:gap-l lg:items-center lg:justify-between
     * }</pre>
     */
    public static final class FlexScopeBuilder<P extends AbstractFlexBuilder<P, ?>> {

        private final P parent;
        private final ViewMode mode;

        private FlexScopeBuilder(P parent, ViewMode mode) {
            this.parent = parent;
            this.mode   = mode;
        }

        private void css(String base) {
            parent.div.addClassName(mode.toCssClass(base));
        }

        // --- Direction ---

        public FlexScopeBuilder<P> column()  { css(CssClasses.CLASS_FLEX_COL);    return this; }
        public FlexScopeBuilder<P> row()     { css(CssClasses.CLASS_FLEX_ROW);    return this; }
        public FlexScopeBuilder<P> wrap()    { css(CssClasses.CLASS_FLEX_WRAP);   return this; }
        public FlexScopeBuilder<P> noWrap()  { css(CssClasses.CLASS_FLEX_NOWRAP); return this; }

        // --- Gap ---

        public FlexScopeBuilder<P> gapXS()  { css(CssClasses.CLASS_GAP_XS); return this; }
        public FlexScopeBuilder<P> gapS()   { css(CssClasses.CLASS_GAP_S);  return this; }
        public FlexScopeBuilder<P> gapM()   { css(CssClasses.CLASS_GAP_M);  return this; }
        public FlexScopeBuilder<P> gapL()   { css(CssClasses.CLASS_GAP_L);  return this; }
        public FlexScopeBuilder<P> gapXL()  { css(CssClasses.CLASS_GAP_XL); return this; }

        // --- Align items ---

        public FlexScopeBuilder<P> alignCenter()   { css(CssClasses.CLASS_ITEMS_CENTER);   return this; }
        public FlexScopeBuilder<P> alignStart()    { css(CssClasses.CLASS_ITEMS_START);    return this; }
        public FlexScopeBuilder<P> alignEnd()      { css(CssClasses.CLASS_ITEMS_END);      return this; }
        public FlexScopeBuilder<P> alignStretch()  { css(CssClasses.CLASS_ITEMS_STRETCH);  return this; }
        public FlexScopeBuilder<P> alignBaseline() { css(CssClasses.CLASS_ITEMS_BASELINE); return this; }

        // --- Justify content ---

        public FlexScopeBuilder<P> justifyBetween() { css(CssClasses.CLASS_JUSTIFY_BETWEEN); return this; }
        public FlexScopeBuilder<P> justifyCenter()  { css(CssClasses.CLASS_JUSTIFY_CENTER);  return this; }
        public FlexScopeBuilder<P> justifyEnd()     { css(CssClasses.CLASS_JUSTIFY_END);     return this; }
        public FlexScopeBuilder<P> justifyStart()   { css(CssClasses.CLASS_JUSTIFY_START);   return this; }
        public FlexScopeBuilder<P> justifyAround()  { css(CssClasses.CLASS_JUSTIFY_AROUND);  return this; }
        public FlexScopeBuilder<P> justifyEvenly()  { css(CssClasses.CLASS_JUSTIFY_EVENLY);  return this; }

        // --- Align self (this div is a flex/grid child) ---

        public FlexScopeBuilder<P> selfCenter()  { css(CssClasses.CLASS_SELF_CENTER);  return this; }
        public FlexScopeBuilder<P> selfStart()   { css(CssClasses.CLASS_SELF_START);   return this; }
        public FlexScopeBuilder<P> selfEnd()     { css(CssClasses.CLASS_SELF_END);     return this; }
        public FlexScopeBuilder<P> selfStretch() { css(CssClasses.CLASS_SELF_STRETCH); return this; }

        // --- Sizing ---

        /** Forces {@code width: 100%} at this breakpoint → {@code {prefix}:w-full}. */
        public FlexScopeBuilder<P> fullWidth() { css(CssClasses.CLASS_W_FULL); return this; }

        /** Forces {@code height: 100%} at this breakpoint → {@code {prefix}:h-full}. */
        public FlexScopeBuilder<P> fullHeight() { css(CssClasses.CLASS_H_FULL); return this; }

        // --- Padding ---

        public FlexScopeBuilder<P> padS() { css(CssClasses.CLASS_P_S); return this; }
        public FlexScopeBuilder<P> padM() { css(CssClasses.CLASS_P_M); return this; }
        public FlexScopeBuilder<P> padL() { css(CssClasses.CLASS_P_L); return this; }

        // --- Text alignment ---

        public FlexScopeBuilder<P> textLeft()   { css(CssClasses.CLASS_TEXT_LEFT);   return this; }
        public FlexScopeBuilder<P> textCenter() { css(CssClasses.CLASS_TEXT_CENTER); return this; }
        public FlexScopeBuilder<P> textRight()  { css(CssClasses.CLASS_TEXT_RIGHT);  return this; }

        // --- Overflow ---

        public FlexScopeBuilder<P> overflowHidden() { css(CssClasses.CLASS_OVERFLOW_HIDDEN); return this; }

        // --- Margin ---

        public FlexScopeBuilder<P> marginNone()   { css(CssClasses.CLASS_M_0);      return this; }
        public FlexScopeBuilder<P> marginXAuto()  { css(CssClasses.CLASS_MX_AUTO);  return this; }
        public FlexScopeBuilder<P> marginS()      { css(CssClasses.CLASS_M_S);      return this; }
        public FlexScopeBuilder<P> marginM()      { css(CssClasses.CLASS_M_M);      return this; }
        public FlexScopeBuilder<P> marginL()      { css(CssClasses.CLASS_M_L);      return this; }
        public FlexScopeBuilder<P> marginXS()     { css(CssClasses.CLASS_MX_S);     return this; }
        public FlexScopeBuilder<P> marginXM()     { css(CssClasses.CLASS_MX_M);     return this; }
        public FlexScopeBuilder<P> marginYS()     { css(CssClasses.CLASS_MY_S);     return this; }
        public FlexScopeBuilder<P> marginYM()     { css(CssClasses.CLASS_MY_M);     return this; }
        public FlexScopeBuilder<P> marginTopS()   { css(CssClasses.CLASS_MT_S);     return this; }
        public FlexScopeBuilder<P> marginTopM()   { css(CssClasses.CLASS_MT_M);     return this; }
        public FlexScopeBuilder<P> marginBotS()   { css(CssClasses.CLASS_MB_S);     return this; }
        public FlexScopeBuilder<P> marginBotM()   { css(CssClasses.CLASS_MB_M);     return this; }

        // --- Visibility ---

        public FlexScopeBuilder<P> hide() { css(CssClasses.CLASS_HIDDEN); return this; }
        public FlexScopeBuilder<P> show() { css(CssClasses.CLASS_BLOCK);  return this; }

        /** Returns to the parent flex builder / configurator. */
        public P end() { return parent; }
    }
}
