package com.holonplatform.vaadin.flow.components.support;

/**
 * The single breakpoint scale shared by the Java API and every stylesheet.
 *
 * <p>The values are the {@code min-width} at which each tier starts and mirror the CSS utility
 * prefixes ({@code sm:}, {@code md:}, {@code lg:}, {@code xl:}, {@code 2xl:}) in
 * {@code layout.css} / {@code utilities.css}. Media queries cannot read custom properties, so
 * stylesheets use the literal values: {@code (min-width: 768px)} to start a tier and
 * {@code (max-width: 767px)} to target everything below it. {@code 480px} is allowed as a
 * CSS-only "compact phone" refinement.
 *
 * <table>
 * <caption>Width to {@link ViewMode}</caption>
 * <tr><th>Viewport width</th><th>ViewMode</th><th>CSS prefix in effect</th></tr>
 * <tr><td>&lt; 768</td><td>{@link ViewMode#MOBILE}</td><td>none / {@code sm:}</td></tr>
 * <tr><td>768 &ndash; 1023</td><td>{@link ViewMode#TABLET}</td><td>{@code md:}</td></tr>
 * <tr><td>1024 &ndash; 1279</td><td>{@link ViewMode#DESKTOP}</td><td>{@code lg:}</td></tr>
 * <tr><td>1280 &ndash; 1535</td><td>{@link ViewMode#LARGE_DESKTOP}</td><td>{@code xl:}</td></tr>
 * <tr><td>&ge; 1536</td><td>{@link ViewMode#ULTRA_WIDE}</td><td>{@code 2xl:}</td></tr>
 * </table>
 */
public final class Breakpoints {

    public static final int SM = 640;
    public static final int MD = 768;
    public static final int LG = 1024;
    public static final int XL = 1280;
    public static final int XXL = 1536;

    /**
     * Device threshold, not a layout breakpoint: a screen whose shorter side is below this value is
     * a phone (Material "compact" window class). Used to keep landscape phones in mobile mode.
     */
    public static final int PHONE_MAX_SHORT_SIDE = 600;

    private Breakpoints() {
    }

    /**
     * @param width viewport width in CSS pixels
     * @return {@code true} if the width is below {@link #MD}
     */
    public static boolean isMobile(int width) {
        return width < MD;
    }

    /**
     * Width-only classification, see the class table.
     *
     * @param width viewport width in CSS pixels
     * @return the view mode, never {@code null}
     */
    public static ViewMode viewMode(int width) {
        if (width < MD) {
            return ViewMode.MOBILE;
        }
        if (width < LG) {
            return ViewMode.TABLET;
        }
        if (width < XL) {
            return ViewMode.DESKTOP;
        }
        if (width < XXL) {
            return ViewMode.LARGE_DESKTOP;
        }
        return ViewMode.ULTRA_WIDE;
    }

    /**
     * Posture-aware classification. Mobile viewports are reported as
     * {@link ViewMode#MOBILE_PORTRAIT} / {@link ViewMode#MOBILE_LANDSCAPE}. A landscape phone (shorter
     * side below {@link #PHONE_MAX_SHORT_SIDE}, longer side below {@link #LG}) stays mobile even when
     * it is wider than {@link #MD}.
     *
     * @param width     viewport width in CSS pixels
     * @param height    viewport height in CSS pixels
     * @param landscape the orientation reported by the browser, or {@code null} to derive it from the
     *                  dimensions
     * @return the view mode, never {@code null}
     */
    public static ViewMode viewMode(int width, int height, Boolean landscape) {
        boolean phoneShaped = Math.min(width, height) < PHONE_MAX_SHORT_SIDE && Math.max(width, height) < LG;
        if (isMobile(width) || phoneShaped) {
            boolean isLandscape = landscape != null ? landscape : width > height;
            return isLandscape ? ViewMode.MOBILE_LANDSCAPE : ViewMode.MOBILE_PORTRAIT;
        }
        return viewMode(width);
    }

    /**
     * @param minWidth a tier start, e.g. {@link #MD}
     * @return the value as a CSS length, e.g. {@code "768px"}
     */
    public static String px(int minWidth) {
        return minWidth + "px";
    }
}
