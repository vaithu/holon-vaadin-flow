/*
 * Copyright 2016-2024 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.io.Serial;
import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.builders.SheetBuilder;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import org.vaadin.lineawesome.LineAwesomeIcon;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * A mobile-first slide-in panel inspired by shadcn/ui {@code Sheet}, aligned with the
 * <a href="https://m3.material.io/components/side-sheets/overview">Material Design 3 Side sheet</a>
 * (for {@link Side#LEFT} / {@link Side#RIGHT}) and Bottom sheet (for {@link Side#BOTTOM}) specs.
 *
 * <p>Unlike a modal {@link com.vaadin.flow.component.dialog.Dialog}, the Sheet slides in from a
 * viewport edge. The Sheet can integrate with the browser History API so the hardware
 * <em>back</em> button on Android and mobile browsers closes a non-modal sheet naturally.</p>
 *
 * <p>Supported sides:</p>
 * <ul>
 *   <li>{@link Side#BOTTOM}  slides up from the bottom (primary mobile pattern)</li>
 *   <li>{@link Side#LEFT}    slides in from the left  (navigation drawer)</li>
 *   <li>{@link Side#RIGHT}   slides in from the right (detail / filter panel)</li>
 * </ul>
 *
 * <p>Per M3, {@link Side#LEFT} / {@link Side#RIGHT} sheets support two {@link Mode}s:</p>
 * <ul>
 *   <li>{@link Mode#MODAL} (default)  dimming scrim, blocks interaction with the background,
 *       {@code role="dialog"}/{@code aria-modal="true"}.
 *       Recommended for compact (mobile) screens.</li>
 *   <li>{@link Mode#STANDARD}  no scrim; the background stays fully interactive
 *       ({@code role="complementary"}, no {@code aria-modal}); the panel is resizable by
 *       dragging its inner edge (min/max clamped via {@link #setMinResizeWidth(int)} /
 *       {@link #setMaxResizeWidth(int)}). Recommended for medium/expanded screens where the sheet
 *       coexists with the page content. Note: true content <em>reflow</em> (the main content
 *       area shrinking to make room) requires the hosting layout to react to the panel width;
 *       this component only removes the modal blocking/scrim and adds the resize handle.</li>
 * </ul>
 *
 * <p>Use {@link #sideForWidth(int, Side)} to follow the M3 recommendation of falling back to a
 * {@link Side#BOTTOM} sheet on compact (&lt; 600&nbsp;px) viewports instead of a side sheet.</p>
 *
 * <p>Composition:</p>
 * <pre>
 * Sheet  (.sheet + .sheet--{side} [.sheet--fullscreen-mobile])
 *   Backdrop     (.sheet__backdrop)        dimmed overlay, click-to-close
 *  Panel        (.sheet__panel)           the sliding surface
 *        Handle  (.sheet__handle)          drag indicator (BOTTOM only, visual)
 *        Header  (.sheet__header)          {@link MaterialHeader} with nav buttons + title
 *            leading   back Button (.sheet__btn-back)
 *            content   SheetTitle headline + SheetDescription details
 *           trailing  close Button (.sheet__btn-close)
 *        Content (.sheet__content)         arbitrary user content
 *       Footer  (.sheet__footer)          optional action / meta row
 * </pre>
 *
 * <p>The close button is shown by default; the back button is opt-in (used for nested flows, see
 * {@link SheetStack}). Toggle them via {@link #setShowCloseButton(boolean)} /
 * {@link #setShowBackButton(boolean)}.</p>
 *
 * <p>Optional presentation switches (all off by default):</p>
 * <ul>
 *   <li>{@link #setFullscreenOnMobile(boolean)} — cover the whole viewport below 600&nbsp;px</li>
 *   <li>{@link #setDocked(boolean)} — {@link Mode#STANDARD} side sheet that sits in the layout and
 *       lets the page content reflow instead of floating on top of it</li>
 *   <li>{@link #setDivided(boolean)} — hairlines under the header and above the footer</li>
 * </ul>
 *
 * <p>Preferred usage via builder:</p>
 * <pre>{@code
 * Sheet sheet = Sheet.builder(Sheet.Side.BOTTOM)
 *     .title("Filter options")
 *     .description("Narrow down your results.")
 *     .content(myFilterForm)
 *     .onClose(() -> applyFilters())
 *     .build();
 * sheet.open();
 * }</pre>
 *
 * @see SheetBuilder
 * @see SheetTitle
 * @see SheetDescription
 */
@StyleSheet("context://sheet.css")
public class Sheet extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // -----------------------------------------------------------------------
    // JS  browser History API bridge
    // -----------------------------------------------------------------------

    private static final String JS_PUSH_HISTORY = """
            (function(sheetId) {
                if (!window.__vaadinSheets) {
                    window.__vaadinSheets = [];
                    window.addEventListener('popstate', function() {
                        if (window.__vaadinSheets.length > 0) {
                            var id = window.__vaadinSheets.pop();
                            var el = document.getElementById(id);
                            if (el && el.dataset.modal === 'true') {
                                window.__vaadinSheets.push(id);
                                history.pushState({__vs: id}, document.title, el.dataset.historyUrl);
                            } else if (el && el.$server) {
                                el.$server.closeFromHistory();
                            }
                        }
                    });
                }
                var el = document.getElementById(sheetId);
                if (el) el.dataset.historyUrl = window.location.href;
                window.__vaadinSheets.push(sheetId);
                history.pushState({__vs: sheetId}, document.title);
            })($0);
            """;

    private static final String JS_CLEAN_HISTORY = """
            (function(sheetId) {
                if (window.__vaadinSheets) {
                    var idx = window.__vaadinSheets.lastIndexOf(sheetId);
                    if (idx !== -1) window.__vaadinSheets.splice(idx, 1);
                }
                history.replaceState(null, document.title);
            })($0);
            """;

    // -----------------------------------------------------------------------
    // JS  drag-to-resize (LEFT/RIGHT only)
    // -----------------------------------------------------------------------

    private static final String JS_ENABLE_RESIZE = """
            (function(sheetEl, handle, panel) {
                if (handle.__resizeBound) return;
                handle.__resizeBound = true;
                let startX = 0, startWidth = 0, dragging = false;
                handle.addEventListener('pointerdown', function(ev) {
                    if (ev.button !== 0 || handle.offsetParent === null) return;
                    dragging = true;
                    startX = ev.clientX;
                    startWidth = panel.getBoundingClientRect().width;
                    handle.setPointerCapture(ev.pointerId);
                    ev.preventDefault();
                });
                handle.addEventListener('pointermove', function(ev) {
                    if (!dragging) return;
                    const isLeftSide = sheetEl.classList.contains('sheet--left');
                    const delta = isLeftSide ? (ev.clientX - startX) : (startX - ev.clientX);
                    const viewportWidth = document.documentElement.clientWidth;
                    const maxW = Math.min(viewportWidth,
                            parseFloat(handle.dataset.maxWidth) || viewportWidth);
                    const minW = Math.min(parseFloat(handle.dataset.minWidth), maxW);
                    const newWidth = Math.max(minW, Math.min(maxW, startWidth + delta));
                    sheetEl.style.setProperty('--sheet-resized-width', newWidth + 'px');
                });
                const end = function(ev) {
                    if (!dragging) return;
                    dragging = false;
                    if (handle.hasPointerCapture(ev.pointerId)) handle.releasePointerCapture(ev.pointerId);
                    if (sheetEl.$server && sheetEl.$server.onPanelResized) {
                        sheetEl.$server.onPanelResized(panel.getBoundingClientRect().width);
                    }
                };
                handle.addEventListener('pointerup', end);
                handle.addEventListener('pointercancel', end);
            })($0, $1, $2);
            """;

    private static final String JS_ENABLE_SWIPE_DISMISS = """
            (function(sheetEl, handle, panel) {
                if (handle.__swipeBound) return;
                handle.__swipeBound = true;
                let startY = 0, startT = 0, dy = 0, dragging = false;
                handle.addEventListener('pointerdown', function(ev) {
                    dragging = true;
                    startY = ev.clientY;
                    startT = ev.timeStamp;
                    dy = 0;
                    panel.style.transition = 'none';
                    handle.setPointerCapture(ev.pointerId);
                });
                handle.addEventListener('pointermove', function(ev) {
                    if (!dragging) return;
                    dy = Math.max(0, ev.clientY - startY);
                    panel.style.transform = 'translateY(' + dy + 'px)';
                });
                const end = function(ev) {
                    if (!dragging) return;
                    dragging = false;
                    try { handle.releasePointerCapture(ev.pointerId); } catch (e) {}
                    const velocity = dy / Math.max(1, ev.timeStamp - startT);
                    const dismiss = dy > panel.getBoundingClientRect().height * 0.3 || (dy > 24 && velocity > 0.6);
                    panel.style.transition = '';
                    panel.style.transform = '';
                    if (dismiss && sheetEl.$server) sheetEl.$server.closeFromSwipe();
                };
                handle.addEventListener('pointerup', end);
                handle.addEventListener('pointercancel', end);
            })($0, $1, $2);
            """;

    // -----------------------------------------------------------------------
    // Mode
    // -----------------------------------------------------------------------

    /** Modal vs. standard behaviour for {@link Side#LEFT} / {@link Side#RIGHT} sheets (M3). */
    public enum Mode {
        /** Dimming scrim, blocks background interaction, integrates with browser history. */
        MODAL,
        /** No scrim, background stays interactive, panel is resizable by dragging its inner edge. */
        STANDARD
    }

    // -----------------------------------------------------------------------
    // Side
    // -----------------------------------------------------------------------

    /** The edge from which the Sheet panel slides in. */
    public enum Side {
        /** Slides up from the bottom  primary mobile pattern (action sheet / bottom drawer). */
        BOTTOM(CssClasses.CLASS_SHEET_BOTTOM),
        /** Slides down from the top edge (shadcn {@code side="top"}); always modal. */
        TOP(CssClasses.CLASS_SHEET_TOP),
        /** Slides in from the left  navigation drawer. */
        LEFT(CssClasses.CLASS_SHEET_LEFT),
        /** Slides in from the right  detail panel / filter panel. */
        RIGHT(CssClasses.CLASS_SHEET_RIGHT);

        private final String cssClass;

        Side(String cssClass) { this.cssClass = cssClass; }

        /** Returns the BEM modifier class for this side. */
        public String getCssClass() { return cssClass; }
    }

    // -----------------------------------------------------------------------
    // DOM structure
    // -----------------------------------------------------------------------

    private Div handle;
    /** Custom or default Material 3 header; set via {@link #setHeader(MaterialHeader)} or built lazily by {@link #ensureHeader()}. */
    private MaterialHeader materialHeader;
    private Button backButton;
    private boolean showBackButton;
    private Button closeButton;
    private boolean showCloseButton = true;
    private final Div    contentSlot;
    private final Div    panel;
    private Div resizeHandle;

    // -----------------------------------------------------------------------
    // State
    // -----------------------------------------------------------------------

    private Side             currentSide;
    private Mode              mode = Mode.MODAL;
    private SheetTitle       currentTitle;
    private SheetDescription currentDescription;

    private boolean closeOnBackdropClick = true;
    private boolean modal = true;
    private boolean historyEnabled       = true;
    private boolean historyEntryPushed   = false;
    private boolean backdropVisible      = true;
    private boolean belowHeader          = false;
    private boolean customHeaderVisible   = false;
    private boolean resizable            = true;
    private int     minWidthPx           = 256;
    private int     maxWidthPx           = 0;

    private Supplier<Component[]> lazyContentSupplier;
    private Runnable onOpenCallback;
    private Runnable onCloseCallback;
    private BooleanSupplier closeGuard;
    private IntConsumer onResizeCallback;
    private Footer footer;

    // -----------------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------------

    /** Creates a {@link Side#BOTTOM} sheet with no content. */
    public Sheet() {
        this(Side.BOTTOM);
    }

    /**
     * Creates a sheet that slides in from the given {@code side}.
     *
     * @param side the slide direction (not null)
     */
    public Sheet(Side side) {
        addClassName(CssClasses.CLASS_SHEET);

        // Backdrop  full-screen dimmed overlay
        Div backdrop = Components.div().styleName(CssClasses.CLASS_SHEET_BACKDROP).build();
        backdrop.addClickListener(e -> { if (!modal && closeOnBackdropClick) close(); });

        // Panel  the visible sliding surface
        this.panel = Components.div().styleName(CssClasses.CLASS_SHEET_PANEL).build();

        // Handle  drag indicator (visual only, BOTTOM sheets on mobile)
        // Header (leading = back, content = title+description, trailing = close) is created
        // lazily, via ensureHeader(), only once actually needed (title/description set, or
        // back/close shown) — avoids building a full MaterialHeader + nested layouts for
        // sheets that use setHeader(MaterialHeader) to supply a fully custom header instead.

        // Content slot  holds arbitrary user components
        this.contentSlot = Components.div().styleName(CssClasses.CLASS_SHEET_CONTENT).build();

        // ARIA: panel is the modal dialog surface
        this.panel.getElement().setAttribute("role", "dialog");
        this.panel.getElement().setAttribute("aria-modal", "true");
        this.panel.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Sheet panel", "sheet.panel_aria_label"));

        rebuildPanel();
        add(backdrop, panel);

        getElement().setAttribute("data-modal", String.valueOf(modal));
        setSide(side);
        setMode(Mode.MODAL);
        syncHeaderVisibility();

    }
    // -----------------------------------------------------------------------
    // Static factories
    // -----------------------------------------------------------------------

    /** @return a new {@link SheetBuilder} for a {@link Side#BOTTOM} sheet */
    public static SheetBuilder builder() {
        return SheetBuilder.create();
    }

    /**
     * @param side the slide direction (not null)
     * @return a new {@link SheetBuilder} for the given side
     */
    public static SheetBuilder builder(Side side) {
        return SheetBuilder.create(side);
    }

    // -----------------------------------------------------------------------
    // Lifecycle  open / close
    // -----------------------------------------------------------------------

    /**
     * Opens the sheet: populates lazy content on first call, attaches to UI, triggers the
     * slide-in CSS transition, pushes a history entry (if enabled), fires {@code onOpen}.
     */
    public void open() {
        if (lazyContentSupplier != null) {
            Component[] components = lazyContentSupplier.get();
            lazyContentSupplier = null;
            contentSlot.removeAll();
            if (components != null) contentSlot.add(components);
        }

        UI ui = UI.getCurrent();
        if (ui != null && !isAttached()) ui.add(this);

        addClassName(CssClasses.CLASS_SHEET_OPEN);

        if (historyEnabled && ui != null && isAttached()) {
            getElement().executeJs(JS_PUSH_HISTORY, ensureId());
            this.historyEntryPushed = true;
        }
        if (onOpenCallback != null) onOpenCallback.run();
    }

    /**
     * Closes the sheet: triggers slide-out CSS transition, cleans up history entry via
     * {@code replaceState} (does NOT fire {@code popstate}), fires {@code onClose}.
     * Idempotent  safe to call on an already-closed sheet.
     */
    public void close() {
        if (!isOpen()) return;
        if (closeGuard != null && !closeGuard.getAsBoolean()) return;
        if (historyEntryPushed) {
            getElement().executeJs(JS_CLEAN_HISTORY, ensureId());
        }
        doInternalClose();
    }

    /** @return {@code true} if the sheet is currently open */
    public boolean isOpen() {
        return getClassNames().contains(CssClasses.CLASS_SHEET_OPEN);
    }

    /**
     * Removes the sheet from the UI DOM entirely.
     * For routine open/close cycles prefer {@link #close()}  the element stays attached.
     */
    public void detach() {
        if (isAttached()) {
            getParent().ifPresent(parent -> {
                if (parent instanceof HasComponents hc) hc.remove(this);
            });
        }
    }

    // -----------------------------------------------------------------------
    // @ClientCallable  hardware back button bridge
    // -----------------------------------------------------------------------

    /**
     * Called from JS when {@code popstate} fires and this sheet is top of the stack.
     * The browser has already consumed the history entry; modal sheets are kept open.
     */
    @ClientCallable
    public void closeFromHistory() {
        if (!isOpen() || modal) return;
        doInternalClose();
    }

    /** Called from JS when the user swipes the bottom-sheet handle down far enough to dismiss it. */
    @ClientCallable
    public void closeFromSwipe() {
        if (!modal) close();
    }

    // -----------------------------------------------------------------------
    // Side API
    // -----------------------------------------------------------------------

    public Side getSide() { return currentSide; }

    public void setSide(Side side) {
        if (this.currentSide != null) removeClassName(this.currentSide.getCssClass());
        this.currentSide = side;
        if (side != null) {
            addClassName(side.getCssClass());
            updateResizeHandleVisibility();
        }
        if (mode != null) {
            setMode(mode);
        }
        rebuildPanel();
    }

    /**
     * Recommends a {@link Side} based on the current viewport width, following the M3 guidance
     * to prefer a {@link Side#BOTTOM} sheet over a side sheet on compact (&lt; 600&nbsp;px) screens.
     *
     * @param viewportWidthPx  the current viewport width in pixels (e.g. from
     * @param preferredSide    the side to use on medium/expanded screens ({@link Side#LEFT} or
     *                         {@link Side#RIGHT}; not null)
     * @return {@link Side#BOTTOM} if {@code viewportWidthPx < 600}, {@code preferredSide} otherwise
     */
    public static Side sideForWidth(int viewportWidthPx, Side preferredSide) {
        return viewportWidthPx < 600 ? Side.BOTTOM : preferredSide;
    }

    // -----------------------------------------------------------------------
    // Mode API (M3: Modal vs. Standard side sheet)
    // -----------------------------------------------------------------------

    /** @return the current {@link Mode} (default {@link Mode#MODAL}) */
    public Mode getMode() { return mode; }

    /**
     * Sets the sheet {@link Mode}. Only meaningful for {@link Side#LEFT} / {@link Side#RIGHT}
     * sheets; {@link Side#BOTTOM} sheets always behave as {@link Mode#MODAL}.
     *
     * <ul>
     *   <li>{@link Mode#MODAL}  restores the dimming scrim (per {@link #isBackdropVisible()}),
     *       {@code role="dialog"}, {@code aria-modal="true"}, browser-history integration
     *       (per {@link #isHistoryEnabled()}).</li>
     *   <li>{@link Mode#STANDARD}  hides the scrim, keeps the background interactive,
     *       switches to {@code role="complementary"} (no {@code aria-modal}), disables browser
     *       history integration (a standard sheet is not a navigational "screen").</li>
     * </ul>
     *
     * @param mode the mode to apply (not null)
     */
    public void setMode(Mode mode) {
        this.mode = mode;
        boolean standard = mode == Mode.STANDARD && isSideEdge();
        setClassName(CssClasses.CLASS_SHEET_STANDARD, standard);
        this.historyEnabled = !standard;
        updateResizeHandleVisibility();
        if (standard) {
            addClassName(CssClasses.CLASS_SHEET_NO_BACKDROP);
            panel.getElement().setAttribute("role", "complementary");
            panel.getElement().removeAttribute("aria-modal");
        } else {
            if (backdropVisible) removeClassName(CssClasses.CLASS_SHEET_NO_BACKDROP);
            panel.getElement().setAttribute("role", "dialog");
            panel.getElement().setAttribute("aria-modal", "true");
        }
    }

    /**
     * Enables/disables drag-to-resize on the panel's inner edge. Enabled by default for
     * {@link Side#LEFT} / {@link Side#RIGHT} sheets, independently of {@link Mode}.
     *
     * @param resizable {@code true} to allow the user to drag-resize the panel
     */
    public void setResizable(boolean resizable) {
        this.resizable = resizable;
        updateResizeHandleVisibility();
    }

    /** @return {@code true} if the panel can be drag-resized by the user */
    public boolean isResizable() { return resizable && isSideEdge(); }

    /**
     * Sets the panel width on viewports at least 600 px wide. For example, {@code "40vw"}
     * expands a left/right sheet to 40% of the viewport. Compact-screen sizing is unchanged.
     * Replaces any width selected by dragging; subsequent drags can resize it again.
     *
     * @param width a CSS width, or {@code null} to restore the default
     */
    public void setDesktopWidth(String width) {
        if (width == null) {
            getStyle().remove("--sheet-width");
        } else {
            getStyle().set("--sheet-width", width);
        }
        getStyle().remove("--sheet-resized-width");
        // Dragging owns this property on the client, outside Flow's tracked style state.
        getElement().executeJs("this.style.removeProperty('--sheet-resized-width');");
    }

    /**
     * Sets the minimum panel width (in pixels) allowed while drag-resizing.
     * Default: {@code 256} (M3 minimum side sheet width).
     *
     * @param minWidthPx the minimum width in pixels (&gt; 0)
     */
    public void setMinResizeWidth(int minWidthPx) {
        this.minWidthPx = minWidthPx;
        if (resizeHandle != null) {
            resizeHandle.getElement().setAttribute("data-min-width", String.valueOf(minWidthPx));
        }
    }

    /** @return the minimum drag-resize width in pixels (default {@code 256}) */
    public int getMinResizeWidth() { return minWidthPx; }

    /**
     * Sets the maximum panel width (in pixels) allowed while drag-resizing.
     * Default: {@code 0}, which allows resizing up to the viewport width.
     *
     * @param maxWidthPx the maximum width in pixels, or {@code 0} for the viewport width
     */
    public void setMaxResizeWidth(int maxWidthPx) {
        this.maxWidthPx = maxWidthPx;
        if (resizeHandle != null) {
            resizeHandle.getElement().setAttribute("data-max-width", String.valueOf(maxWidthPx));
        }
    }

    /** @return the maximum drag-resize width in pixels, or {@code 0} for the viewport width */
    public int getMaxResizeWidth() { return maxWidthPx; }

    /**
     * Registers a callback fired after the user finishes drag-resizing the panel
     * (on pointer release), receiving the resulting panel width in pixels.
     *
     * @param onResize the callback (may be {@code null})
     */
    public void setOnResize(IntConsumer onResize) { this.onResizeCallback = onResize; }

    /** Called from JS when the user releases the drag-to-resize handle. */
    @ClientCallable
    public void onPanelResized(double widthPx) {
        if (onResizeCallback != null) onResizeCallback.accept((int) Math.round(widthPx));
    }

    private void updateResizeHandleVisibility() {
        boolean needed = resizable && isSideEdge();
        if (needed && resizeHandle == null) {
            resizeHandle = Components.div().styleName(CssClasses.CLASS_SHEET_RESIZE_HANDLE).build();
            resizeHandle.getElement().setAttribute("data-min-width", String.valueOf(minWidthPx));
            resizeHandle.getElement().setAttribute("data-max-width", String.valueOf(maxWidthPx));
            panel.add(resizeHandle);
            getElement().executeJs(JS_ENABLE_RESIZE, getElement(), resizeHandle.getElement(), panel.getElement());
        } else if (!needed && resizeHandle != null) {
            panel.remove(resizeHandle);
            resizeHandle = null;
        }
    }

    // -----------------------------------------------------------------------
    // Title API
    // -----------------------------------------------------------------------

    /** @return the current title component, or {@code null} if not set */
    public SheetTitle getSheetTitle() { return currentTitle; }

    /**
     * Sets (or replaces) the title. Passing {@code null} removes it.
     *
     * @param title the title component, or {@code null} to remove
     */
    public void setTitle(SheetTitle title) {
        ensureHeader();
        this.currentTitle = title;
        materialHeader.setHeadline(title);
        if (title != null) {
            // Ensure the title has an ID so the panel can be labelled by it
            String titleId = title.getId().orElseGet(() -> {
                String id = "sheet-title-" + Integer.toHexString(System.identityHashCode(title));
                title.setId(id);
                return id;
            });
            panel.getElement().setAttribute("aria-labelledby", titleId);
            panel.getElement().removeAttribute("aria-label");
        } else {
            panel.getElement().removeAttribute("aria-labelledby");
            panel.getElement().setAttribute("aria-label",
                    LocalizationProvider.localize("Sheet panel", "sheet.panel_aria_label"));
        }
        syncHeaderVisibility();
    }

    public void setTitle(String text) {
        setTitle(new SheetTitle(text));
    }

    public void setTitle(Localizable localizable) {
        setTitle(new SheetTitle(localizable));
    }

    // -----------------------------------------------------------------------
    // Description API
    // -----------------------------------------------------------------------

    /** @return the current description component, or {@code null} if not set */
    public SheetDescription getSheetDescription() { return currentDescription; }

    /**
     * Sets (or replaces) the description. Passing {@code null} removes it.
     *
     * @param description the description component, or {@code null} to remove
     */
    public void setDescription(SheetDescription description) {
        ensureHeader();
        this.currentDescription = description;
        if (description != null) {
            materialHeader.setDetails(description);
        } else {
            materialHeader.setDetails();
        }
        syncHeaderVisibility();
    }

    public void setDescription(String text) {
        setDescription(new SheetDescription(text));
    }

    public void setDescription(Localizable localizable) {
        setDescription(new SheetDescription(localizable));
    }

    // -----------------------------------------------------------------------
    // Content API
    // -----------------------------------------------------------------------

    /**
     * Replaces the content slot. Clears any pending lazy-content supplier.
     *
     * @param components the components to display in the sheet body
     */
    public void setContent(Component... components) {
        this.lazyContentSupplier = null;
        contentSlot.removeAll();
        if (components != null) contentSlot.add(components);
    }

    /**
     * Replaces the sheet header shown above the content with a Material 3 {@link MaterialHeader}.
     *
     * <p>Passing {@code null} restores the default compact sheet header.</p>
     */
    public void setHeader(MaterialHeader header) {
        if (header != null) {
            this.materialHeader = header;
        } else {
            this.materialHeader = createDefaultHeader();
            if (currentTitle != null) {
                materialHeader.setHeadline(currentTitle);
            }
            if (currentDescription != null) {
                materialHeader.setDetails(currentDescription);
            }
        }
        this.customHeaderVisible = header != null;
        rebuildPanel();
        syncHeaderVisibility();
    }

    /**
     * Replaces the sheet footer shown below the content.
     *
     * <p>Passing {@code null} removes the footer slot entirely.</p>
     */
    public void setFooter(Footer footer) {
        this.footer = footer;
        rebuildPanel();
    }

    public void clearContent() {
        contentSlot.removeAll();
    }

    // -----------------------------------------------------------------------
    // Behaviour API
    // -----------------------------------------------------------------------

    /**
     * Sets whether closing the sheet requires an explicit action.
     *
     * <p>When modal (the default), backdrop clicks, swipe gestures, and browser back do not close
     * the sheet. Use the close button or call {@link #close()} explicitly. When non-modal, these
     * dismissal mechanisms are enabled according to their respective settings.</p>
     *
     * @param modal {@code true} to require an explicit close action
     */
    public void setModal(boolean modal) {
        this.modal = modal;
        getElement().setAttribute("data-modal", String.valueOf(modal));
    }

    /** @return {@code true} when an explicit close action is required (default) */
    public boolean isModal() { return modal; }

    /**
     * Sets whether clicking the backdrop closes the sheet. Only applies when the sheet is
     * non-modal; modal sheets always require an explicit close action.
     *
     * @param closeOnBackdropClick {@code true} to close on backdrop click when non-modal
     */
    public void setCloseOnBackdropClick(boolean closeOnBackdropClick) {
        this.closeOnBackdropClick = closeOnBackdropClick;
    }

    public boolean isCloseOnBackdropClick() { return closeOnBackdropClick; }

    /**
     * Sets whether the semi-transparent backdrop is shown behind the panel when the sheet opens.
     *
     * <ul>
     *   <li>{@code true} (default)  backdrop dims the content behind the sheet</li>
     *   <li>{@code false}  the sheet slides in on top of the existing view with no dimming;
     *       useful for persistent side panels or filter drawers where the user needs to
     *       interact with the background after closing</li>
     * </ul>
     *
     * @param backdropVisible {@code true} to show the dimming backdrop
     */
    public void setBackdropVisible(boolean backdropVisible) {
        this.backdropVisible = backdropVisible;
        if (backdropVisible) {
            removeClassName(CssClasses.CLASS_SHEET_NO_BACKDROP);
        } else {
            addClassName(CssClasses.CLASS_SHEET_NO_BACKDROP);
        }
    }

    /** @return {@code true} if the dimming backdrop is shown (default) */
    public boolean isBackdropVisible() { return backdropVisible; }

    /**
     * Controls whether the panel (and backdrop) start below the application header on
     * non-mobile screens (&ge; 768 px), keeping the AppBar and its navigation buttons visible.
     *
     * <ul>
     *   <li>{@code false} (default)  panel covers the full viewport height, including
     *       the AppBar area</li>
     *   <li>{@code true}  panel starts below the AppBar; uses the CSS custom property
     *       {@code --vaadin-app-layout-navbar-offset-top} for the top offset.
     *       Vaadin {@code AppLayout} sets this automatically. For custom AppBars, declare
     *       it in your application CSS:
     *       <pre>:root &#123; --vaadin-app-layout-navbar-offset-top: 64px; &#125;</pre>
     *       Has no effect on mobile (&le; 767 px) or on {@link Side#BOTTOM} sheets.</li>
     * </ul>
     *
     * @param belowHeader {@code true} to keep the AppBar visible above the sheet
     */
    public void setBelowHeader(boolean belowHeader) {
        this.belowHeader = belowHeader;
        if (belowHeader) {
            addClassName(CssClasses.CLASS_SHEET_BELOW_HEADER);
        } else {
            removeClassName(CssClasses.CLASS_SHEET_BELOW_HEADER);
        }
    }

    /** @return {@code true} if the panel starts below the AppBar on non-mobile screens */
    public boolean isBelowHeader() { return belowHeader; }

    public void setHistoryEnabled(boolean historyEnabled) {
        this.historyEnabled = historyEnabled;
    }

    public boolean isHistoryEnabled() { return historyEnabled; }

    /**
     * Makes the sheet cover the whole viewport on compact screens (&lt; 600&nbsp;px), dropping its
     * rounded corners (and the drag handle for {@link Side#BOTTOM}). Wider screens are unaffected.
     * Default: {@code false} (LEFT/RIGHT sheets are 85vw wide on phones, BOTTOM sheets are up to
     * 92dvh tall).
     *
     * @param fullscreen {@code true} to enable full-viewport mode on compact screens
     */
    public void setFullscreenOnMobile(boolean fullscreen) {
        if (fullscreen) addClassName(CssClasses.CLASS_SHEET_FULLSCREEN_MOBILE);
        else removeClassName(CssClasses.CLASS_SHEET_FULLSCREEN_MOBILE);
    }

    public boolean isFullscreenOnMobile() {
        return getClassNames().contains(CssClasses.CLASS_SHEET_FULLSCREEN_MOBILE);
    }

    /**
     * Docks a {@link Mode#STANDARD} {@link Side#LEFT} / {@link Side#RIGHT} sheet into the layout so
     * it <em>coexists</em> with the page content: the sheet takes its own width in the parent's
     * flex row and the sibling content shrinks to make room (M3 standard side sheet), instead of
     * floating on top of the page.
     *
     * <p>Requirements and behaviour:</p>
     * <ul>
     *   <li>The sheet must be a child of the layout that also holds the main content — add it
     *       there yourself, e.g. {@code a horizontal {@code Layout} of mainContent and sheet} with a definite
     *       height. If the sheet is not attached when {@link #open()} is called it falls back to
     *       the UI root, where docking has no visible effect.</li>
     *   <li>Only applies to {@link Mode#STANDARD} sheets on LEFT/RIGHT sides, and only on screens
     *       &ge; 600&nbsp;px. On compact screens, or in {@link Mode#MODAL}, the flag is kept but
     *       the sheet floats as usual.</li>
     *   <li>Closed sheets collapse to zero width; the width is {@code --sheet-width}
     *       (default 440&nbsp;px).</li>
     * </ul>
     *
     * @param docked {@code true} to dock the sheet into the layout
     */
    public void setDocked(boolean docked) {
        setClassName(CssClasses.CLASS_SHEET_DOCKED, docked);
    }

    /** @return {@code true} if the sheet is configured to dock into the layout (see {@link #setDocked(boolean)}) */
    public boolean isDocked() {
        return getClassNames().contains(CssClasses.CLASS_SHEET_DOCKED);
    }

    /**
     * Shows hairline dividers under the header and above the footer. M3 shows them only when
     * content scrolls or when explicitly wanted; default: {@code false}.
     *
     * @param divided {@code true} to draw the dividers
     */
    public void setDivided(boolean divided) {
        setClassName(CssClasses.CLASS_SHEET_DIVIDED, divided);
    }

    /** @return {@code true} if header/footer dividers are shown */
    public boolean isDivided() {
        return getClassNames().contains(CssClasses.CLASS_SHEET_DIVIDED);
    }

    /**
     * Shows or hides the back navigation button.
     * Default: {@code false} (hidden; opt-in for nested navigation flows).
     */
    public void setShowBackButton(boolean show) {
        showBackButton = show;
        if (show) {
            ensureHeader();
            materialHeader.addToLeading(getBackButton());
        } else if (backButton != null) {
            backButton.removeFromParent();
            backButton = null;
        }
        syncHeaderVisibility();
    }

    public boolean isShowBackButton() { return showBackButton; }

    /**
     * Shows or hides the close button.
     * Default: {@code true} (visible).
     */
    public void setShowCloseButton(boolean show) {
        showCloseButton = show;
        if (show) {
            ensureHeader();
            materialHeader.addToTrailing(getCloseButton());
        } else if (closeButton != null) {
            closeButton.removeFromParent();
            closeButton = null;
        }
        syncHeaderVisibility();
    }

    public boolean isShowCloseButton() { return showCloseButton; }

    /**
     * Returns the Sheet's built-in close {@link Button}.
     *
     * <p>Useful when a custom header is supplied via {@link #setHeader(MaterialHeader)}: the
     * caller can embed this button inside the custom header so close functionality is
     * preserved.</p>
     */
    public Button getCloseButton() {
        if (closeButton == null) {
            closeButton = Components.button().icon(LineAwesomeIcon.TIMES_SOLID.create())
                    .styleName(CssClasses.CLASS_SHEET_BTN_CLOSE)
                    .ariaLabel(LocalizationProvider.localize("Close", "sheet.close_aria"))
                    .withClickListener(e -> close()).build();
            closeButton.addThemeVariants(ButtonVariant.TERTIARY);
        }
        return closeButton;
    }

    /**
     * Returns the Sheet's built-in back navigation {@link Button}, if the corresponding feature
     * is enabled (e.g. for per-user visibility/authorization control).
     */
    public Button getBackButton() {
        if (backButton == null) {
            backButton = Components.button().icon(LineAwesomeIcon.ARROW_LEFT_SOLID.create())
                    .styleName(CssClasses.CLASS_SHEET_BTN_BACK)
                    .ariaLabel(LocalizationProvider.localize("Back", "sheet.back_aria"))
                    .withClickListener(e -> close()).build();
            backButton.addThemeVariants(ButtonVariant.TERTIARY);
        }
        return backButton;
    }

    /**
     * Sets a lazy-content supplier invoked exactly once on the first {@link #open()} call.
     * The DOM tree is reused on subsequent opens; the supplier is discarded after first use.
     *
     * @param supplier supplier returning the initial content; always called on the UI thread
     */
    public void setLazyContent(Supplier<Component[]> supplier) {
        this.lazyContentSupplier = supplier;
    }

    public void setOnOpen(Runnable onOpen) { this.onOpenCallback = onOpen; }

    public void setOnClose(Runnable onClose) { this.onCloseCallback = onClose; }

    /**
     * Installs a guard asked before {@link #close()} closes the sheet. When it returns
     * {@code false} the sheet stays open, so the owner can ask for confirmation first and call
     * {@link #close()} again. Closing from browser history is not guarded.
     *
     * @param closeGuard the guard, {@code null} for none
     */
    public void setCloseGuard(BooleanSupplier closeGuard) { this.closeGuard = closeGuard; }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    private boolean isSideEdge() {
        return currentSide == Side.LEFT || currentSide == Side.RIGHT;
    }

    private void doInternalClose() {
        removeClassName(CssClasses.CLASS_SHEET_OPEN);
        this.historyEntryPushed = false;
        if (onCloseCallback != null) onCloseCallback.run();
    }

    /** Mounts the header only when it contains declared content or dismiss controls. */
    private void syncHeaderVisibility() {
        if (materialHeader == null) {
            return;
        }
        rebuildPanel();
    }

    private MaterialHeader createDefaultHeader() {
        MaterialHeader defaultHeader = new MaterialHeader();
        defaultHeader.addClassName(CssClasses.CLASS_SHEET_HEADER);
        if (showBackButton) {
            defaultHeader.addToLeading(getBackButton());
        }
        if (showCloseButton) {
            defaultHeader.addToTrailing(getCloseButton());
        }
        return defaultHeader;
    }

    private void ensureHeader() {
        if (materialHeader == null) {
            materialHeader = createDefaultHeader();
            customHeaderVisible = false;
            rebuildPanel();
        }
    }

    private void rebuildPanel() {
        panel.removeAll();
        if (currentSide == Side.BOTTOM) {
            if (handle == null) {
                handle = Components.div().styleName(CssClasses.CLASS_SHEET_HANDLE).build();
                getElement().executeJs(JS_ENABLE_SWIPE_DISMISS, getElement(), handle.getElement(),
                        panel.getElement());
            }
            panel.add(handle);
        } else {
            handle = null;
        }
        if (materialHeader != null && (customHeaderVisible || currentTitle != null
                || currentDescription != null || showBackButton || showCloseButton)) {
            panel.add(materialHeader);
        }
        panel.add(contentSlot);
        if (footer != null) {
            footer.addClassName(CssClasses.CLASS_SHEET_FOOTER);
            panel.add(footer);
        }
        if (resizeHandle != null) {
            panel.add(resizeHandle);
        }
    }

    private String ensureId() {
        return getId().orElseGet(() -> {
            String id = "vs-" + Integer.toHexString(System.identityHashCode(this));
            setId(id);
            return id;
        });
    }
}
