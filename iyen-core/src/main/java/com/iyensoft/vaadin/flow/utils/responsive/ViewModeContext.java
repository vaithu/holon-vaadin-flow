package com.iyensoft.vaadin.flow.utils.responsive;

import java.util.Objects;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.page.WindowSize;
import com.vaadin.flow.component.screenorientation.ScreenOrientation;
import com.vaadin.flow.component.screenorientation.ScreenOrientationData;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;

/**
 * The current {@link ViewMode} of a {@link UI}, exposed as a derived {@link Signal} computed from the
 * browser's window-size and screen-orientation signals.
 *
 * <h3>Why derived, and why per-UI</h3>
 * <p>The view mode is a pure function of the viewport — there is no independent state to store — so
 * it is a {@link Signal#computed computed} signal rather than a value something has to remember to
 * write. Three properties follow, all three of which used to be hand-rolled:
 * <ul>
 *   <li><strong>De-duplication, via {@link Signal#cached}.</strong> A height-only resize recomputes
 *       to the same {@link ViewMode} and notifies nobody, so the "remember the last width"
 *       bookkeeping is gone. Note that this comes from the {@code cached} wrapper, <em>not</em> from
 *       {@code computed}: a bare computed signal invalidates its dependents whenever a source
 *       changes, regardless of the value it recomputes to. See {@link #derive}. See
 *       {@link UIUtils#getViewMode(int, int, com.vaadin.flow.component.screenorientation.ScreenOrientationType)}
 *       for why the result does not depend on the height once the browser reports an orientation.</li>
 *   <li><strong>No effect, no thread hazard.</strong> Nothing writes a signal from inside an effect
 *       (which Vaadin runs in a read-only transaction), and nothing blocks on the session lock from
 *       inside a signal transaction, so there is no lock-inversion risk under concurrency.</li>
 *   <li><strong>No lifecycle bookkeeping.</strong> There is no subscription to dispose, so nothing
 *       leaks when a UI closes abruptly or a session expires.</li>
 * </ul>
 *
 * <p>The signal is scoped to the {@link UI}, not the session, because the viewport is a property of
 * a browser tab. A session-scoped value let two tabs of the same user overwrite each other's mode
 * and fanned every resize out across both; it also rode along in the session attribute map on every
 * replication. It is created once per UI, on first access, and cached there.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * // Reactive: re-runs whenever the mode actually changes, disposed with the component.
 * ViewModeContext.bind(this, mode -> header.setViewMode(mode));
 *
 * // Reactive, from inside an effect you already have:
 * Signal.effect(this, () -> applyLayout(ViewModeContext.getSignal().get()));
 *
 * // One-off snapshot, e.g. to pick an initial variant in a constructor.
 * ViewMode mode = ViewModeContext.getCurrent();
 * }</pre>
 *
 * <p><strong>Do not call {@link #getCurrent()} in a hot path</strong> such as a grid renderer: it
 * resolves the UI and reads a signal on every call. Read it once and keep the value, or bind.
 *
 * @see WindowSizeTracker
 * @since 10.0.0
 */
public final class ViewModeContext {

    /** Key under which the per-UI computed signal is cached. */
    private static final String CACHE_KEY = ViewModeContext.class.getName();

    /**
     * Mode assumed when no {@link UI} is available (background thread, unit test, non-UI request).
     * Desktop is the safe default: it is the richest layout, so a wrong guess degrades gracefully and
     * is corrected on the first real viewport reading.
     */
    public static final ViewMode FALLBACK = ViewMode.DESKTOP;

    private ViewModeContext() {}

    // ── Signal access ─────────────────────────────────────────────────────────

    /**
     * Gets the {@link ViewMode} signal of the {@linkplain UI#getCurrent() current UI}.
     *
     * @return the view mode signal (never null)
     * @throws IllegalStateException if there is no current UI
     */
    public static Signal<ViewMode> getSignal() {
        UI ui = UI.getCurrent();
        if (ui == null) {
            throw new IllegalStateException(
                    "No current UI: ViewModeContext.getSignal() must be called from a UI thread. Use "
                            + "getSignal(UI) with an explicit UI, or getCurrent(), which falls back to "
                            + FALLBACK + ".");
        }
        return getSignal(ui);
    }

    /**
     * Gets the {@link ViewMode} signal of the given {@link UI}, creating it on first access and
     * caching it on the UI afterwards, so every observer in a UI shares one signal and the viewport
     * is classified once per change however many components are listening.
     *
     * @param ui the UI whose viewport to track (not null)
     * @return the view mode signal (never null)
     */
    @SuppressWarnings("unchecked")
    public static Signal<ViewMode> getSignal(UI ui) {
        Objects.requireNonNull(ui, "ui must not be null");
        Signal<ViewMode> cached = (Signal<ViewMode>) ComponentUtil.getData(ui, CACHE_KEY);
        if (cached == null) {
            cached = derive(ui.getPage().windowSizeSignal(), ScreenOrientation.orientationSignal(ui));
            ComponentUtil.setData(ui, CACHE_KEY, cached);
        }
        return cached;
    }

    /**
     * Builds the derived {@link ViewMode} signal from the two browser signals it depends on.
     *
     * <p>The derivation is a {@link Signal#computed computed} signal wrapped in
     * {@link Signal#cached cached}, and the wrapper is the load-bearing half. A bare
     * {@code Signal.computed} does <em>not</em> de-duplicate: it re-runs its computation on every
     * read and invalidates every dependent whenever any source signal changes, whatever the
     * resulting value. {@code Signal.cached} stores the last value and stops the update chain when a
     * recomputation produces the same one — which is exactly the "notify only on a real transition"
     * property this class promises. Without it, dragging a window across 200&nbsp;px of the desktop
     * band would notify every observer on every reported width.
     *
     * <p>Exposed separately from {@link #getSignal(UI)} so the derivation can be exercised with plain
     * value signals, with no UI, session or effect machinery involved.
     *
     * @param windowSize  the viewport size signal (not null)
     * @param orientation the screen orientation signal (not null)
     * @return a signal that propagates only when the resulting {@link ViewMode} changes
     */
    public static Signal<ViewMode> derive(Signal<WindowSize> windowSize,
            Signal<ScreenOrientationData> orientation) {
        Objects.requireNonNull(windowSize, "windowSize signal must not be null");
        Objects.requireNonNull(orientation, "orientation signal must not be null");
        Signal<ViewMode> computed = Signal.computed(() -> {
            // Both signals are read unconditionally and first, so the dependency set is identical on
            // every run, as Vaadin's signal contract requires.
            WindowSize size = windowSize.get();
            ScreenOrientationData orientationData = orientation.get();
            return UIUtils.getViewMode(size.width(), size.height(),
                    orientationData == null ? null : orientationData.type());
        });
        // Not an optimisation of the arithmetic — the classification is a handful of comparisons.
        // This is what makes the signal quiet: ViewMode is an enum, so the cache's unchanged-value
        // check is an identity comparison, and a height-only resize ends the propagation here.
        return Signal.cached(computed);
    }

    // ── Snapshot access ───────────────────────────────────────────────────────

    /**
     * Gets the current {@link ViewMode} as a plain snapshot, without subscribing to it.
     *
     * <p>Safe to call anywhere, including a constructor and a background thread: it returns
     * {@link #FALLBACK} when no UI is available instead of throwing. A value read this way does not
     * update when the window is resized — use {@link #bind(Component, SerializableConsumer)} for that.
     *
     * @return the current view mode, never null
     */
    public static ViewMode getCurrent() {
        UI ui = UI.getCurrent();
        return ui == null ? FALLBACK : getCurrent(ui);
    }

    /**
     * Gets the current {@link ViewMode} of the given UI as a plain snapshot.
     *
     * @param ui the UI to read (not null)
     * @return the current view mode, never null
     */
    public static ViewMode getCurrent(UI ui) {
        // peek(), not get(): a snapshot must not register a dependency when it happens to run inside
        // somebody else's effect, and must work outside a reactive context entirely.
        ViewMode mode = getSignal(ui).peek();
        return mode == null ? fallback(ui) : mode;
    }

    // ── Binding ───────────────────────────────────────────────────────────────

    /**
     * Invokes {@code onModeChange} with the current {@link ViewMode} and again whenever it changes,
     * for as long as {@code owner} lives.
     *
     * <p>Backed by a component-scoped {@code Signal.effect}: it is dormant while {@code owner} is
     * detached and disposed with it, so there is no {@code onAttach}/{@code onDetach} bookkeeping and
     * no {@link Registration} field to remember. Because the underlying signal is cached, the
     * callback runs on real mode transitions only — a handful of times per session — rather than on
     * every resize event the browser reports.
     *
     * <p>Keep the callback cheap. Prefer toggling a CSS class (see
     * {@link WindowSizeTracker#enable(Component)}) over rebuilding a component tree: a rebuild is
     * re-serialized to the client in full, and that is the one part of this mechanism that does not
     * scale.
     *
     * @param owner        the component whose lifecycle bounds the binding (not null)
     * @param onModeChange invoked with the current mode, immediately and on every change (not null)
     * @return a {@link Registration} that removes the binding early, if ever needed
     */
    public static Registration bind(Component owner, SerializableConsumer<ViewMode> onModeChange) {
        Objects.requireNonNull(owner, "owner must not be null");
        Objects.requireNonNull(onModeChange, "onModeChange must not be null");

        // The effect is attach-aware by itself, but the signal it reads has to be resolved from a UI,
        // so creation waits for the first attach. The null check keeps re-attachment from stacking
        // effects: one effect per owner, reused across every later attach/detach cycle.
        final Registration[] effect = new Registration[1];
        final Registration attach = owner.addAttachListener(event -> {
            if (effect[0] == null) {
                effect[0] = createEffect(owner, event.getUI(), onModeChange);
            }
        });
        owner.getUI().ifPresent(ui -> {
            if (effect[0] == null) {
                effect[0] = createEffect(owner, ui, onModeChange);
            }
        });

        return () -> {
            attach.remove();
            if (effect[0] != null) {
                effect[0].remove();
                effect[0] = null;
            }
        };
    }

    private static Registration createEffect(Component owner, UI ui,
            SerializableConsumer<ViewMode> onModeChange) {
        Signal<ViewMode> signal = getSignal(ui);
        return Signal.effect(owner, () -> {
            ViewMode mode = signal.get();
            onModeChange.accept(mode == null ? fallback(ui) : mode);
        });
    }

    /**
     * The mode to assume until the browser reports its viewport. A phone user agent starts as
     * mobile, so the first render is not a desktop layout that is swapped out a moment later.
     */
    private static ViewMode fallback(UI ui) {
        var session = ui.getSession();
        String ua = session == null || session.getBrowser() == null ? null
                : session.getBrowser().getBrowserApplication();
        return ua != null && ua.matches(".*(Mobi|iPhone|iPod).*") ? ViewMode.MOBILE_PORTRAIT : FALLBACK;
    }
}
