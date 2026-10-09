package com.iyensoft.vaadin.flow.utils.responsive;

import java.util.Objects;

import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.applayout.AppLayout;

/**
 * Single entry point of the framework's "native app feel" on phones and tablets.
 *
 * <p>The pattern has three layers, so a new view inherits it without doing anything:</p>
 * <ol>
 *   <li><b>Application, once.</b> Put {@code @Viewport(MobileNative.VIEWPORT)} (and {@code @PWA}) on the
 *       class implementing {@code AppShellConfigurator}. Annotation values must be compile-time
 *       constants, which is why the viewport lives here as a constant. {@code viewport-fit=cover}
 *       activates the {@code env(safe-area-inset-*)} values every fixed bar relies on.</li>
 *   <li><b>Shell, once per layout.</b> {@link #install(AppLayout)} loads {@code mobile-native.css}
 *       (global scroll, touch and input behaviour), starts the {@link WindowSizeTracker} that keeps
 *       {@code ViewModeContext} in sync, and marks bottom-navbar layouts. {@code Components.appShell()}
 *       calls it for you; a hand-written {@code AppLayout} calls it from its constructor.</li>
 *   <li><b>Components, always.</b> Fixed bars, floating buttons, sheets and dialogs carry their own
 *       safe-area and {@code dvh} rules in their own stylesheets, so they behave correctly wherever a
 *       view uses them.</li>
 * </ol>
 *
 * <p>Views themselves need nothing. See {@code documentation/mobile-native.md} for the checklist to
 * follow when adding new CSS.</p>
 *
 * @since 12.0.1
 */
public final class MobileNative {

    /**
     * Viewport meta content for every application. Use as {@code @Viewport(MobileNative.VIEWPORT)}.
     *
     * <ul>
     *   <li>{@code viewport-fit=cover} — lets the page extend under the notch and home indicator, and
     *       exposes the safe-area insets so components can pad themselves.</li>
     *   <li>{@code interactive-widget=resizes-content} — the soft keyboard shrinks the layout viewport
     *       instead of covering inputs or panning the page (Chromium; iOS ignores it harmlessly).</li>
     * </ul>
     */
    public static final String VIEWPORT =
            "width=device-width, initial-scale=1, viewport-fit=cover, interactive-widget=resizes-content";

    /** Global mobile stylesheet, served from {@code context://}. */
    public static final String STYLESHEET = "mobile-native.css";

    /**
     * Class added to an {@code AppLayout} whose touch-optimised navbar moves to the bottom of the screen
     * on phones, so safe-area insets are applied to the bar that actually touches the screen edge.
     */
    public static final String BOTTOM_NAV_CLASS = "nav-bottom";

    private static final String INSTALLED_KEY = MobileNative.class.getName() + ".installed";

    // Warns once per page when an app forgot @Viewport(MobileNative.VIEWPORT): everything still works,
    // but every env(safe-area-inset-*) silently resolves to 0 and fixed bars sit under the notch.
    private static final String VIEWPORT_CHECK_JS =
            "if(!window.__holonViewportChecked){window.__holonViewportChecked=true;"
                    + "var m=document.querySelector('meta[name=viewport]');"
                    + "if(!m||!/viewport-fit=cover/.test(m.content)){console.warn("
                    + "'[holon] viewport-fit=cover is missing, so safe-area insets are 0 and fixed bars can "
                    + "sit under the notch. Add @Viewport(MobileNative.VIEWPORT) to your AppShellConfigurator.');}}";

    private MobileNative() {
    }

    /**
     * Installs the mobile behaviour on a layout whose navbar is touch-optimised (the framework default).
     * Equivalent to {@code install(layout, true)}.
     *
     * @param layout the application layout (not null)
     */
    public static void install(AppLayout layout) {
        install(layout, true);
    }

    /**
     * Installs the mobile behaviour on the given layout. Safe to call more than once: later calls are
     * ignored.
     *
     * @param layout           the application layout (not null)
     * @param bottomNavOnPhones {@code true} if the layout adds its navbar with
     *                          {@code addToNavbar(true, ...)}, which Vaadin moves to the bottom on phones
     */
    public static void install(AppLayout layout, boolean bottomNavOnPhones) {
        Objects.requireNonNull(layout, "layout must not be null");
        if (ComponentUtil.getData(layout, INSTALLED_KEY) != null) {
            return;
        }
        ComponentUtil.setData(layout, INSTALLED_KEY, Boolean.TRUE);

        if (bottomNavOnPhones) {
            layout.getElement().getClassList().add(BOTTOM_NAV_CLASS);
        }
        StyleSheetSupport.require(layout, STYLESHEET);
        WindowSizeTracker.enable(layout);
        layout.addAttachListener(event -> event.getUI().getPage().executeJs(VIEWPORT_CHECK_JS));
    }
}

