package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;

import com.holonplatform.vaadin.flow.components.ItemListing;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.shared.Registration;

/**
 * Single entry point for responsive UI.
 *
 * <pre>{@code
 * Responsive.grid().columns(1, 2, 3).add(a, b, c).build();     // breakpoint grid
 * Responsive.fluid().minCardWidth(220).add(cards).build();     // wrap-and-grow, no breakpoints
 * Responsive.flex().row().wrap().gapM().add(a, b).build();     // flex row / column
 * Responsive.statRow(a, b, c).wideLast(d).build();             // KPI tiles
 * Responsive.onMode(this, mode -> ...);                        // react to viewport mode
 * Responsive.cardsOnMobile(bundle.listing(), bundle.grid());   // grid on desktop, cards on phone
 * }</pre>
 *
 * <p>Builders return {@link ResponsiveDiv}, which remains the component type.
 */
public final class Responsive {

    private Responsive() {
    }

    // ── Layout builders ───────────────────────────────────────────────────────

    /** Breakpoint grid: {@code columns(...)}, per-child spans via {@link ResponsiveDiv.GridEntry}. */
    public static ResponsiveDiv.GridBuilder grid() {
        return ResponsiveDiv.grid();
    }

    /** Flex row or column with optional wrapping and gaps. */
    public static ResponsiveDiv.FlexBuilder flex() {
        return ResponsiveDiv.flex();
    }

    /** Wrap-and-grow layout: children keep a minimum width and the last row stretches. */
    public static ResponsiveDiv.FluidBuilder fluid() {
        return ResponsiveDiv.fluid();
    }

    /** Switches between components per {@link ViewMode}. */
    public static ResponsiveDiv.ModeSwitchBuilder modeSwitch() {
        return ResponsiveDiv.modeSwitch();
    }

    /** Applies responsive configuration to an existing {@link Div}. */
    public static ResponsiveDiv.DivConfigurator configure(Div div) {
        return ResponsiveDiv.configure(div);
    }

    // ── Presets ───────────────────────────────────────────────────────────────

    /**
     * KPI / stat tile row. Tiles wrap by available width (min 180px) and leftovers on the last
     * row stretch to fill it. An optional wide tile takes a full row below desktop and flows
     * inline with the others from desktop upwards.
     */
    public static StatRow statRow(Component... tiles) {
        return new StatRow(tiles);
    }

    public static final class StatRow {

        private final ResponsiveDiv.FluidBuilder builder = ResponsiveDiv.fluid();

        private StatRow(Component... tiles) {
            builder.add(tiles);
        }

        /** Minimum tile width in pixels before wrapping (default 180). */
        public StatRow minTileWidth(int px) {
            builder.minCardWidth(px);
            return this;
        }

        /** Adds a tile that is full width below desktop and a normal tile from desktop upwards. */
        public StatRow wideLast(Component tile) {
            builder.wideBelow(ViewMode.DESKTOP, tile);
            return this;
        }

        public ResponsiveDiv build() {
            return builder.styleName(CssClasses.CLASS_RESPONSIVE_STAT_ROW).build();
        }
    }

    // ── Viewport mode ─────────────────────────────────────────────────────────

    /** The current {@link ViewMode} of the current UI (snapshot, no subscription). */
    public static ViewMode currentMode() {
        return ViewModeContext.getCurrent();
    }

    /**
     * Invokes {@code onChange} with the current mode and again on every mode change, for as long
     * as {@code owner} lives. Keep the callback cheap (toggle visibility or classes, don't rebuild).
     */
    public static Registration onMode(Component owner, SerializableConsumer<ViewMode> onChange) {
        return ViewModeContext.bind(owner, onChange);
    }

    /**
     * Shows the card-style mobile column of {@code listing} on mobile view modes and the regular
     * columns otherwise. The listing must have been built with {@code mobileViewColumn(...)}.
     *
     * @param owner a component attached with the listing, bounding the binding's lifecycle
     */
    public static Registration cardsOnMobile(ItemListing<?, ?> listing, Component owner) {
        return onMode(owner, mode -> listing.showMobileColumn(mode.isMobile()));
    }
}
