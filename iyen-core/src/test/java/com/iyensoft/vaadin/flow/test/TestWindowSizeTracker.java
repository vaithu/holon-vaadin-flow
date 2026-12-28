package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.page.WindowSize;
import com.vaadin.flow.component.screenorientation.ScreenOrientationData;
import com.vaadin.flow.component.screenorientation.ScreenOrientationType;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the view-mode derivation behind {@code WindowSizeTracker} / {@link ViewModeContext}.
 *
 * <p>The mode is a {@code Signal.computed} wrapped in {@code Signal.cached} over the window-size and
 * screen-orientation signals, so {@link ViewModeContext#derive} can be driven with plain
 * {@link ValueSignal}s. That removes the mocked {@code UI}, the stubbed {@code UIInternals}, the
 * reflective command invocation and the {@code Thread.sleep} timing the previous suite needed, and
 * lets the tests assert the two properties that actually matter: the classification itself, and that
 * nothing is notified when the classification does not change.</p>
 *
 * <p>The quiet-on-no-change tests below are the reason the {@code cached} wrapper exists. A bare
 * {@code Signal.computed} invalidates its dependents whenever a source signal changes, whatever it
 * recomputes to, so removing that wrapper makes
 * {@link #heightOnlyResizeDoesNotNotify()}, {@link #widthChangesWithinOneBreakpointDoNotNotify()}
 * and {@link #aDragAcrossBreakpointsNotifiesOncePerTransition()} fail with one notification per
 * viewport event. They are regression tests for that specific mistake.</p>
 */
class TestWindowSizeTracker {

    // ── helpers ──────────────────────────────────────────────────────────────

    private static ValueSignal<ScreenOrientationData> orientationSignal(ScreenOrientationType type) {
        return new ValueSignal<>(new ScreenOrientationData(type, 0));
    }

    /** Classifies a fixed viewport, with no signals involved. */
    private static ViewMode modeOf(int width, int height, ScreenOrientationType orientation) {
        return UIUtils.getViewMode(width, height, orientation);
    }

    /** Records every value the derived signal <em>propagates</em> (not every recomputation). */
    private static List<ViewMode> record(Signal<ViewMode> mode, List<Registration> cleanup) {
        List<ViewMode> received = new ArrayList<>();
        cleanup.add(Signal.unboundEffect(() -> received.add(mode.get())));
        return received;
    }

    // ── classification: orientation reported by the browser ───────────────────

    @Test
    void desktopWidthIsDesktop() {
        assertEquals(ViewMode.DESKTOP, modeOf(1280, 900, ScreenOrientationType.LANDSCAPE_PRIMARY));
    }

    @Test
    void tabletWidthIsTablet() {
        assertEquals(ViewMode.TABLET, modeOf(768, 1024, ScreenOrientationType.PORTRAIT_PRIMARY));
    }

    @Test
    void narrowPortraitIsMobilePortrait() {
        assertEquals(ViewMode.MOBILE_PORTRAIT, modeOf(375, 812, ScreenOrientationType.PORTRAIT_PRIMARY));
    }

    @Test
    void phoneOnItsSideIsMobileLandscape() {
        // 844x390: the width is the phone's long side, below the 950 landscape threshold.
        assertEquals(ViewMode.MOBILE_LANDSCAPE, modeOf(844, 390, ScreenOrientationType.LANDSCAPE_PRIMARY));
    }

    @Test
    void reportedOrientationOverridesTheWidthHeightShape() {
        // 375x812 looks portrait by shape, but the browser says landscape — the report wins.
        assertEquals(ViewMode.MOBILE_LANDSCAPE, modeOf(375, 812, ScreenOrientationType.LANDSCAPE_PRIMARY));
    }

    // ── classification: orientation not available ─────────────────────────────

    @Test
    void unknownOrientationFallsBackToTheShorterSide() {
        assertEquals(ViewMode.MOBILE_PORTRAIT, modeOf(375, 812, ScreenOrientationType.UNKNOWN));
        assertEquals(ViewMode.MOBILE_LANDSCAPE, modeOf(600, 375, ScreenOrientationType.UNKNOWN));
        assertEquals(ViewMode.TABLET, modeOf(768, 1024, ScreenOrientationType.UNKNOWN));
        assertEquals(ViewMode.DESKTOP, modeOf(1280, 900, ScreenOrientationType.UNKNOWN));
    }

    @Test
    void unsupportedOrientationFallsBackToTheShorterSide() {
        assertEquals(ViewMode.MOBILE_PORTRAIT, modeOf(375, 812, ScreenOrientationType.UNSUPPORTED));
    }

    @Test
    void nullOrientationIsTolerated() {
        assertEquals(ViewMode.DESKTOP, modeOf(1280, 900, null));
    }

    @Test
    void zeroSizedViewportDoesNotThrow() {
        assertDoesNotThrow(() -> modeOf(0, 0, ScreenOrientationType.UNKNOWN));
    }

    // ── height independence (soft keyboard, collapsing browser toolbar) ────────

    @Test
    void heightIsIrrelevantOnceTheOrientationIsKnown() {
        // A portrait tablet whose soft keyboard eats more than half the height must stay a tablet.
        assertEquals(ViewMode.TABLET, modeOf(768, 1024, ScreenOrientationType.PORTRAIT_PRIMARY));
        assertEquals(ViewMode.TABLET, modeOf(768, 420, ScreenOrientationType.PORTRAIT_PRIMARY));
        assertEquals(ViewMode.TABLET, modeOf(768, 120, ScreenOrientationType.PORTRAIT_PRIMARY));

        // Same for a landscape tablet, where the height is the short side.
        assertEquals(ViewMode.TABLET, modeOf(1024, 768, ScreenOrientationType.LANDSCAPE_PRIMARY));
        assertEquals(ViewMode.TABLET, modeOf(1024, 300, ScreenOrientationType.LANDSCAPE_PRIMARY));
    }

    @Test
    void heightOnlyResizeDoesNotNotify() {
        ValueSignal<WindowSize> size = new ValueSignal<>(new WindowSize(768, 1024));
        List<Registration> cleanup = new ArrayList<>();
        try {
            Signal<ViewMode> mode = ViewModeContext.derive(
                    size, orientationSignal(ScreenOrientationType.PORTRAIT_PRIMARY));
            List<ViewMode> received = record(mode, cleanup);
            assertEquals(List.of(ViewMode.TABLET), received);

            size.set(new WindowSize(768, 420));   // keyboard opens
            size.set(new WindowSize(768, 1024));  // keyboard closes

            assertEquals(List.of(ViewMode.TABLET), received,
                    "a height-only change must not propagate: the computed value is unchanged");
        } finally {
            cleanup.forEach(Registration::remove);
        }
    }

    // ── propagation: only on real transitions ─────────────────────────────────

    @Test
    void widthChangeThatCrossesABreakpointNotifies() {
        ValueSignal<WindowSize> size = new ValueSignal<>(new WindowSize(1280, 900));
        List<Registration> cleanup = new ArrayList<>();
        try {
            Signal<ViewMode> mode = ViewModeContext.derive(
                    size, orientationSignal(ScreenOrientationType.LANDSCAPE_PRIMARY));
            List<ViewMode> received = record(mode, cleanup);

            size.set(new WindowSize(375, 812));

            assertEquals(List.of(ViewMode.DESKTOP, ViewMode.MOBILE_LANDSCAPE), received);
        } finally {
            cleanup.forEach(Registration::remove);
        }
    }

    @Test
    void orientationChangeNotifies() {
        ValueSignal<WindowSize> size = new ValueSignal<>(new WindowSize(390, 844));
        ValueSignal<ScreenOrientationData> orientation = orientationSignal(ScreenOrientationType.PORTRAIT_PRIMARY);
        List<Registration> cleanup = new ArrayList<>();
        try {
            List<ViewMode> received = record(ViewModeContext.derive(size, orientation), cleanup);

            orientation.set(new ScreenOrientationData(ScreenOrientationType.LANDSCAPE_PRIMARY, 90));

            assertEquals(List.of(ViewMode.MOBILE_PORTRAIT, ViewMode.MOBILE_LANDSCAPE), received);
        } finally {
            cleanup.forEach(Registration::remove);
        }
    }

    @Test
    void widthChangesWithinOneBreakpointDoNotNotify() {
        // Dragging a desktop window from 1280 to 1100 stays DESKTOP, so the computed signal is
        // silent — this is what replaces the old hand-rolled "remember the last width" filter.
        ValueSignal<WindowSize> size = new ValueSignal<>(new WindowSize(1280, 900));
        List<Registration> cleanup = new ArrayList<>();
        try {
            List<ViewMode> received = record(
                    ViewModeContext.derive(size, orientationSignal(ScreenOrientationType.LANDSCAPE_PRIMARY)),
                    cleanup);

            for (int width : new int[] { 1260, 1200, 1150, 1100, 1040 }) {
                size.set(new WindowSize(width, 900));
            }

            assertEquals(List.of(ViewMode.DESKTOP), received,
                    "resizes that do not cross a breakpoint must not notify");
        } finally {
            cleanup.forEach(Registration::remove);
        }
    }

    @Test
    void aDragAcrossBreakpointsNotifiesOncePerTransition() {
        ValueSignal<WindowSize> size = new ValueSignal<>(new WindowSize(1280, 900));
        List<Registration> cleanup = new ArrayList<>();
        try {
            List<ViewMode> received = record(
                    ViewModeContext.derive(size, orientationSignal(ScreenOrientationType.LANDSCAPE_PRIMARY)),
                    cleanup);

            // Ten resize events, but only three distinct modes along the way.
            for (int width : new int[] { 1200, 1100, 1024, 1000, 950, 900, 800, 700, 650, 500 }) {
                size.set(new WindowSize(width, 900));
            }

            assertEquals(List.of(ViewMode.DESKTOP, ViewMode.TABLET, ViewMode.MOBILE_LANDSCAPE), received,
                    "11 viewport events must collapse to one notification per actual transition");
        } finally {
            cleanup.forEach(Registration::remove);
        }
    }

    // ── sharing ───────────────────────────────────────────────────────────────

    @Test
    void manyObserversShareOneDerivation() {
        ValueSignal<WindowSize> size = new ValueSignal<>(new WindowSize(1280, 900));
        List<Registration> cleanup = new ArrayList<>();
        try {
            Signal<ViewMode> mode = ViewModeContext.derive(
                    size, orientationSignal(ScreenOrientationType.LANDSCAPE_PRIMARY));

            List<List<ViewMode>> observers = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                observers.add(record(mode, cleanup));
            }

            size.set(new WindowSize(375, 812));

            for (List<ViewMode> received : observers) {
                assertEquals(List.of(ViewMode.DESKTOP, ViewMode.MOBILE_LANDSCAPE), received,
                        "every observer sees the same two values from the one shared computation");
            }
        } finally {
            cleanup.forEach(Registration::remove);
        }
    }
}
