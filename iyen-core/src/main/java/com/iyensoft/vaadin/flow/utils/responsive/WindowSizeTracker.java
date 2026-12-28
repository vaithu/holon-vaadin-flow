package com.iyensoft.vaadin.flow.utils.responsive;

import java.util.Objects;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;

/**
 * Reacts to the browser viewport by observing the {@link ViewMode} signal of a {@link UI}.
 *
 * <p>This is a convenience facade over {@link ViewModeContext}, which holds the actual mechanism: a
 * per-UI {@link Signal#computed computed} signal derived from Vaadin's window-size and
 * screen-orientation signals. Everything meaningful about the behaviour — in particular why a soft
 * keyboard cannot flip the layout, and why a resize that does not change the mode notifies nobody —
 * is documented there and on
 * {@link UIUtils#getViewMode(int, int, com.vaadin.flow.component.screenorientation.ScreenOrientationType)}.
 *
 * <h3>Cost</h3>
 * <p>There is no subscription machinery per observer and no polling: one derived signal per UI
 * (~150 bytes) plus one component-scoped effect per observer. The signal recomputes on every
 * viewport event — a handful of integer comparisons — but <em>propagates</em> only on an actual mode
 * transition, so callbacks run a few times per session rather than a few times per resize. That
 * last property comes from the {@code Signal.cached} wrapper in {@link ViewModeContext#derive}, not
 * from {@code Signal.computed}, which invalidates its dependents on every source change regardless
 * of the value it recomputes to.
 *
 * <p>The remaining cost is entirely in what the callbacks do. Rebuilding a component tree on a mode
 * change is re-serialized to the client in full; a CSS class toggle is a single attribute update.
 * {@link #enable(Component)} does the latter, and is the preferred way to be responsive.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * // In the application shell, once: tags the layout with vm-mobile-portrait / vm-tablet / …
 * // and data-view-prefix, so the whole app can respond in CSS alone.
 * public MainLayout() {
 *     WindowSizeTracker.enable(this);
 * }
 *
 * // Where Java has to react as well:
 * WindowSizeTracker.enable(this, mode -> header.setViewMode(mode));
 *
 * // A one-off snapshot, e.g. to choose an initial variant:
 * ViewMode mode = ViewModeContext.getCurrent();
 * }</pre>
 *
 * @see ViewModeContext
 * @see UIUtils#getViewMode(int, int, com.vaadin.flow.component.screenorientation.ScreenOrientationType)
 * @since 10.0.0
 */
public final class WindowSizeTracker {

    private WindowSizeTracker() {}

    // ── Tracking ──────────────────────────────────────────────────────────────

    /**
     * Invokes {@code onModeChange} with the current {@link ViewMode} and again on every change, for
     * as long as {@code owner} lives.
     *
     * <p>Equivalent to {@link ViewModeContext#bind(Component, SerializableConsumer)}; the UI is
     * resolved from {@code owner} when it attaches, so no explicit {@link UI} is needed.
     *
     * @param owner        the component whose lifecycle bounds the subscription (not null)
     * @param onModeChange invoked with the current mode, immediately and on every change (not null)
     * @return a {@link Registration} that cancels the subscription
     */
    public static Registration track(Component owner, SerializableConsumer<ViewMode> onModeChange) {
        return ViewModeContext.bind(owner, onModeChange);
    }

    /**
     * Variant of {@link #track(Component, SerializableConsumer)} taking the {@link UI} explicitly,
     * for callers that already hold one (e.g. from {@code AttachEvent.getUI()}).
     *
     * @param ui           the UI whose viewport to observe (not null)
     * @param owner        the component whose lifecycle bounds the subscription (not null)
     * @param onModeChange invoked with the current mode, immediately and on every change (not null)
     * @return a {@link Registration} that cancels the subscription
     */
    public static Registration track(UI ui, Component owner, SerializableConsumer<ViewMode> onModeChange) {
        Objects.requireNonNull(ui, "ui must not be null");
        Objects.requireNonNull(owner, "owner must not be null");
        Objects.requireNonNull(onModeChange, "onModeChange must not be null");
        Signal<ViewMode> signal = ViewModeContext.getSignal(ui);
        return Signal.effect(owner, () -> {
            ViewMode mode = signal.get();
            onModeChange.accept(mode == null ? ViewModeContext.FALLBACK : mode);
        });
    }

    // ── CSS-only responsiveness ───────────────────────────────────────────────

    /**
     * Keeps {@code owner} tagged with the current {@link ViewMode}: the semantic class
     * ({@code vm-mobile-portrait}, {@code vm-tablet}, {@code vm-desktop}, …) and the
     * {@code data-view-prefix} attribute, swapping them whenever the mode changes.
     *
     * <p>Applied once to the application shell, this makes the whole application responsive in CSS
     * alone — the cheapest possible answer at scale, since a mode change then costs one attribute
     * update per client instead of a re-serialized component tree:
     *
     * <pre>{@code
     * .vm-mobile-portrait .toolbar { flex-direction: column; }
     * [data-view-prefix="lg"] .toolbar { flex-direction: row; }
     * }</pre>
     *
     * <p>Only the outgoing mode's semantic class is removed, so prefixed utility classes added by the
     * application (e.g. {@code sm:flex-col}) survive the swap.
     *
     * @param owner the component to tag, typically the application shell layout (not null)
     * @return a {@link Registration} that stops the tagging
     */
    public static Registration enable(Component owner) {
        Objects.requireNonNull(owner, "owner must not be null");
        final ViewMode[] applied = new ViewMode[1];
        return ViewModeContext.bind(owner, mode -> {
            if (applied[0] == mode) {
                return;
            }
            if (applied[0] != null) {
                owner.getElement().getClassList().remove(applied[0].getSemanticClass());
            }
            mode.applyTo(owner);
            applied[0] = mode;
        });
    }

    /**
     * {@link #enable(Component)} plus a callback, for the cases CSS cannot express.
     *
     * @param owner        the component to tag, and whose lifecycle bounds the subscription (not null)
     * @param onModeChange invoked with the current mode, immediately and on every change (not null)
     * @return a {@link Registration} that stops both the tagging and the callback
     */
    public static Registration enable(Component owner, SerializableConsumer<ViewMode> onModeChange) {
        Objects.requireNonNull(onModeChange, "onModeChange must not be null");
        return Registration.combine(enable(owner), track(owner, onModeChange));
    }
}
