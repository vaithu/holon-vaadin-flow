/*
 * Copyright 2016-2026 Axioma srl.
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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.builders.MobileScreenBuilder;
import com.iyensoft.vaadin.flow.components.builders.MobileSectionBuilder;
import com.iyensoft.vaadin.flow.components.builders.MobileTabBarBuilder;
import com.iyensoft.vaadin.flow.components.builders.MobileTilesBuilder;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Switch;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.IFrame;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinSession;

/**
 * Building blocks for the "native app" detail, list and form screens: a hero, action tiles, grouped
 * key/value sections, list rows, filters, tab bar and a sticky action bar. Every block is one plain
 * component tree styled by {@code mobile-detail.css}; nothing is hidden or duplicated.
 *
 * <p>The same blocks serve phone and desktop. Put the {@link #root(boolean)} wrapper around the screen
 * and the stylesheet renders them as grouped inset lists (iOS) or flat lists (Android) on a phone, and as
 * cards with a two-column grid on a desktop. Which tree to build per mode is decided by the view, usually
 * inside {@code ViewModeContext.bind}.</p>
 *
 * <p>The platform ({@link #platform()}) is taken from the browser user agent, like
 * {@code MobileNative} does on the client, and can be overridden with {@link #platformOverride(UI, Platform)}.</p>
 *
 * @since 12.0.1
 */
public final class MobileDetail {

    /** Name of the stylesheet that styles every block, served from {@code META-INF/resources}. */
    public static final String STYLESHEET = "mobile-detail.css";

    private static final String PLATFORM_KEY = MobileDetail.class.getName() + ".platform";

    /** Native look to render. */
    public enum Platform {
        IOS, ANDROID
    }

    /** Colour role of a tag or value. */
    public enum Tone {
        NEUTRAL, SUCCESS, WARNING, DANGER, INFO
    }

    /**
     * Maps an accent colour to the tone that draws it: the status colours and their stripe counterparts (green,
     * red, orange) keep their meaning, other accents read as informational and none is neutral.
     * @param accent the accent colour, may be null
     * @return the tone
     */
    public static Tone toneOf(Highlight.AccentColor accent) {
        if (accent == null) {
            return Tone.NEUTRAL;
        }
        return switch (accent) {
            case SUCCESS, GREEN -> Tone.SUCCESS;
            case WARNING, ORANGE -> Tone.WARNING;
            case ERROR, RED -> Tone.DANGER;
            default -> Tone.INFO;
        };
    }

    private MobileDetail() {
    }

    /**
     * Resolves a {@link Localizable} to its text for the current locale.
     * @param localizable the localizable (not null)
     * @return the localized text, or the default message when no localization is available
     */
    public static String text(Localizable localizable) {
        Objects.requireNonNull(localizable, "Localizable must be not null");
        return LocalizationProvider.localize(localizable).orElse(localizable.getMessage());
    }

    /**
     * Gets the CSS class that tints a value with the given tone.
     * @param tone the tone (not null)
     * @return the CSS class name
     */
    public static String toneClass(Tone tone) {
        return CssClasses.CLASS_MD_TONE_PREFIX + tone.name().toLowerCase();
    }

    // ---------------------------------------------------------------- platform

    private static final String SESSION_PLATFORM_KEY = MobileDetail.class.getName() + ".platform";

    /**
     * The platform of the current UI: the override when set, else derived from the current request's user agent,
     * else the platform the client reported for this session (see {@code MobileNative}; covers iPadOS, which
     * sends a Mac user agent). No cookie is used.
     */
    public static Platform platform() {
        UI ui = UI.getCurrent();
        if (ui != null) {
            Platform override = (Platform) ComponentUtil.getData(ui, PLATFORM_KEY);
            if (override != null) {
                return override;
            }
        }
        String ua = userAgent();
        if (ua != null && ua.matches(".*(iPhone|iPad|iPod).*")) {
            return Platform.IOS;
        }
        if (ua != null && ua.matches(".*Android.*")) {
            return Platform.ANDROID;
        }
        VaadinSession session = VaadinSession.getCurrent();
        Object reported = session == null ? null : session.getAttribute(SESSION_PLATFORM_KEY);
        return reported instanceof Platform p ? p : Platform.ANDROID;
    }

    /**
     * Records the platform the client detected for the current session (server-side, no cookie).
     * @param platform the detected platform
     */
    public static void reportPlatform(Platform platform) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_PLATFORM_KEY, platform);
        }
    }

    // Read from the current request: the session caches the user agent of its first request only.
    private static String userAgent() {
        VaadinRequest request = VaadinRequest.getCurrent();
        if (request != null && request.getHeader("User-Agent") != null) {
            return request.getHeader("User-Agent");
        }
        VaadinSession session = VaadinSession.getCurrent();
        return session == null || session.getBrowser() == null ? null
                : session.getBrowser().getBrowserApplication();
    }

    /**
     * Overrides the detected platform for the given UI, e.g. for previews.
     * @param ui the UI (not null)
     * @param platform the platform to render, {@code null} to restore detection
     */
    public static void platformOverride(UI ui, Platform platform) {
        ComponentUtil.setData(Objects.requireNonNull(ui), PLATFORM_KEY, platform);
    }

    /**
     * @param ui the UI (not null)
     * @return {@code true} if a platform override is set for the UI
     */
    public static boolean hasPlatformOverride(UI ui) {
        return ComponentUtil.getData(Objects.requireNonNull(ui), PLATFORM_KEY) != null;
    }

    // -------------------------------------------------------------------- root

    /**
     * Wrapper that loads the stylesheet and tags the platform and layout kind, so every block inside
     * renders for them.
     *
     * @param mobile {@code true} for the phone tree, {@code false} for the desktop tree
     */
    public static Div root(boolean mobile) {
        Div root = new Div() {
            @Override
            protected void onAttach(AttachEvent attachEvent) {
                super.onAttach(attachEvent);
                StyleSheetSupport.require(this, STYLESHEET);
            }
        };
        root.addClassNames(CssClasses.CLASS_MD_APP, mobile ? CssClasses.CLASS_MD_MOBILE : CssClasses.CLASS_MD_DESKTOP,
                platform() == Platform.IOS ? CssClasses.CLASS_MD_IOS : CssClasses.CLASS_MD_ANDROID);
        return root;
    }

    /**
     * Like {@link #root(boolean)}, for a detail embedded in a host that already provides the master pane and the
     * frame (e.g. an {@code EntityMasterDetailView}): the desktop shell grid, border and background are dropped.
     *
     * @param mobile {@code true} for the phone tree, {@code false} for the desktop tree
     */
    public static Div embedded(boolean mobile) {
        Div root = root(mobile);
        root.addClassName(CssClasses.CLASS_MD_EMBEDDED);
        return root;
    }

    // ----------------------------------------------------------------- bars

    /** Top bar with a leading and a trailing slot (either may be null). */
    public static Div topBar(Component leading, Component trailing) {
        Div bar = new Div();
        bar.addClassName(CssClasses.CLASS_MD_TOPBAR);
        Div l = new Div();
        l.addClassName(CssClasses.CLASS_MD_TOPBAR_LEADING);
        if (leading != null) {
            l.add(leading);
        }
        Div t = new Div();
        t.addClassName(CssClasses.CLASS_MD_TOPBAR_TRAILING);
        if (trailing != null) {
            t.add(trailing);
        }
        bar.add(l, t);
        return bar;
    }

    /** Back control: "‹ label" on iOS, an arrow on Android. */
    public static Button backButton(String iosLabel, Runnable onBack) {
        boolean ios = platform() == Platform.IOS;
        Button b = iconButton(ios ? LucideIcon.CHEVRON_LEFT : LucideIcon.ARROW_LEFT,
                LocalizationProvider.localize("Back", "utils.back_aria"), onBack);
        if (ios) {
            b.setText(iosLabel);
            b.addClassName(CssClasses.CLASS_MD_BACK_LABELLED);
        }
        return b;
    }

    /** The overflow control: three dots, horizontal on iOS and vertical on Android. */
    public static Button moreButton(Runnable onClick) {
        return iconButton(platform() == Platform.IOS ? LucideIcon.ELLIPSIS : LucideIcon.ELLIPSIS_VERTICAL,
                LocalizationProvider.localize("More actions", "material_header.more_actions_aria"), onClick);
    }

    /** Round icon-only tertiary button with an accessible label. */
    public static Button iconButton(LucideIcon icon, String ariaLabel, Runnable onClick) {
        Button b = new Button(icon.create());
        b.addThemeVariants(ButtonVariant.TERTIARY);
        b.addClassName(CssClasses.CLASS_MD_ICON_BTN);
        b.setAriaLabel(ariaLabel);
        if (onClick != null) {
            b.addClickListener(e -> onClick.run());
        }
        return b;
    }

    /** Screen title: large and bold on iOS, regular on Android. */
    public static H2 title(String text) {
        H2 h = new H2(text);
        h.addClassName(CssClasses.CLASS_MD_TITLE);
        return h;
    }

    // ------------------------------------------------------------------ hero

    /** Initials avatar. */
    public static Span avatar(String initials) {
        Span s = new Span(initials);
        s.addClassName(CssClasses.CLASS_MD_AVATAR);
        return s;
    }

    /** Small pill tinted by the given tone. */
    public static Span tag(String text, Tone tone) {
        Span s = new Span(text);
        s.addClassNames(CssClasses.CLASS_MD_TAG, toneClass(tone));
        return s;
    }

    /**
     * Identity header: avatar, name, subtitle and tags. Centred on a phone, a left-aligned row on
     * desktop.
     */
    public static Div hero(String initials, String name, String subtitle, Component... tags) {
        Div hero = new Div();
        hero.addClassName(CssClasses.CLASS_MD_HERO);
        Div text = new Div();
        text.addClassName(CssClasses.CLASS_MD_HERO_TEXT);
        H2 h = new H2(name);
        h.addClassName(CssClasses.CLASS_MD_HERO_NAME);
        Span sub = new Span(subtitle);
        sub.addClassName(CssClasses.CLASS_MD_HERO_SUBTITLE);
        text.add(h, sub);
        if (tags.length > 0) {
            Div t = new Div(tags);
            t.addClassName(CssClasses.CLASS_MD_HERO_TAGS);
            text.add(t);
        }
        Span avatar = avatar(initials);
        avatar.addClassName(CssClasses.CLASS_MD_AVATAR_XL);
        hero.add(avatar, text);
        return hero;
    }

    // ----------------------------------------------------------------- tiles

    /**
     * Creates a builder for equal-width quick actions: icon above label on a phone, inline buttons on desktop.
     * @return a new {@link MobileTilesBuilder}
     */
    public static MobileTilesBuilder tiles() {
        return MobileTilesBuilder.create();
    }

    // --------------------------------------------------------------- sections

    /**
     * Creates a builder for a titled group of rows: a grouped inset list on iOS, a flat list on Android and a card with
     * a two-column grid on desktop.
     * @param title the section title, {@code null} for an untitled section
     * @return a new {@link MobileSectionBuilder}
     */
    public static MobileSectionBuilder section(String title) {
        return MobileSectionBuilder.create(title);
    }

    /**
     * Creates a section builder with a localizable title.
     * @param title the localizable section title (not null)
     * @return a new {@link MobileSectionBuilder}
     */
    public static MobileSectionBuilder section(Localizable title) {
        return MobileSectionBuilder.create(title);
    }

    /** A row with a title, helper text and an on/off switch. */
    public static Div switchRow(String title, String helper, boolean value, Consumer<Boolean> onChange) {
        Switch cb = new Switch(value);
        cb.setAriaLabel(title);
        cb.addValueChangeListener(e -> onChange.accept(e.getValue()));
        Div text = new Div(new Span(title), new Span(helper));
        text.addClassName(CssClasses.CLASS_MD_ITEM_TEXT);
        Div row = new Div(text, cb);
        row.addClassName(CssClasses.CLASS_MD_SWITCH_ROW);
        return row;
    }

    // ------------------------------------------------------------------- list

    /** List row: avatar, two lines, a trailing value (and a chevron on iOS). */
    public static Div listRow(String initials, String title, String subtitle, String value, Tone tone,
            Runnable onClick) {
        Div text = new Div(new Span(title), new Span(subtitle));
        text.addClassName(CssClasses.CLASS_MD_LIST_ROW_TEXT);
        Span v = new Span(value);
        v.addClassNames(CssClasses.CLASS_MD_LIST_ROW_VALUE, toneClass(tone));
        Div row = new Div(avatar(initials), text, v);
        row.addClassName(CssClasses.CLASS_MD_LIST_ROW);
        if (platform() == Platform.IOS) {
            SvgIcon chevron = LucideIcon.CHEVRON_RIGHT.create();
            chevron.addClassName(CssClasses.CLASS_MD_LIST_ROW_CHEVRON);
            row.add(chevron);
        }
        if (onClick != null) {
            row.getElement().setAttribute("role", "button");
            row.getElement().setAttribute("tabindex", "0");
            row.addClickListener(e -> onClick.run());
            row.getElement().addEventListener("keydown", event ->
                    ComponentUtil.fireEvent(row,
                            new com.vaadin.flow.component.ClickEvent<>(row, true,
                                    0, 0, 0, 0, 1, 0, false, false, false, false)))
                    .setFilter("event.target === element && (event.key === 'Enter' || event.key === ' ')")
                    .addEventData("event.preventDefault()");
        }
        return row;
    }

    /** Container for list rows: an inset group on iOS, flat on Android. */
    public static Div list(Component... rows) {
        Div list = new Div(rows);
        list.addClassName(CssClasses.CLASS_MD_LIST);
        return list;
    }

    /** Filter: a segmented control on iOS, filter chips on Android. */
    public static Div filter(String[] options, String selected, Consumer<String> onSelect) {
        Div group = new Div();
        group.addClassNames(CssClasses.CLASS_MD_FILTER, platform() == Platform.IOS ? CssClasses.CLASS_MD_FILTER_SEGMENTED : CssClasses.CLASS_MD_FILTER_CHIPS);
        for (Button b : options(group, options, selected)) {
            b.addClickListener(e -> {
                group.getChildren().forEach(c -> {
                    boolean pressed = c == b;
                    c.getElement().getClassList().set(CssClasses.CLASS_MD_FILTER_OPTION_ON, pressed);
                    c.getElement().setAttribute("aria-pressed", Boolean.toString(pressed));
                });
                onSelect.accept(b.getText());
            });
        }
        return group;
    }

    private static List<Button> options(Div group, String[] options, String selected) {
        List<Button> buttons = new ArrayList<>();
        for (String option : options) {
            Button b = new Button(option);
            b.addClassName(CssClasses.CLASS_MD_FILTER_OPTION);
            if (option.equals(selected)) {
                b.addClassName(CssClasses.CLASS_MD_FILTER_OPTION_ON);
            }
            b.getElement().setAttribute("aria-pressed", Boolean.toString(option.equals(selected)));
            group.add(b);
            buttons.add(b);
        }
        return buttons;
    }

    /** Extended floating action button (Android's add control). */
    public static Button fab(String label, Runnable onClick) {
        Button b = new Button(label, LucideIcon.PLUS.create());
        b.addClassName(CssClasses.CLASS_MD_FAB);
        b.addClickListener(e -> onClick.run());
        return b;
    }

    /** Small caption above a list, e.g. "7 customers". */
    public static Span caption(String text) {
        Span s = new Span(text);
        s.addClassName(CssClasses.CLASS_MD_CAPTION);
        return s;
    }

    // -------------------------------------------------------- bottom bars

    /** Bottom action bar pinned to the screen on a phone, a right-aligned footer on desktop. */
    public static Div stickyActions(Button secondary, Button primary) {
        secondary.addClassName(CssClasses.CLASS_MD_STICKY_SECONDARY);
        primary.addClassName(CssClasses.CLASS_MD_STICKY_PRIMARY);
        primary.addThemeVariants(ButtonVariant.PRIMARY);
        secondary.addThemeVariants(ButtonVariant.TERTIARY);
        Div bar = new Div(secondary, primary);
        bar.addClassName(CssClasses.CLASS_MD_STICKY);
        return bar;
    }

    /**
     * Creates a builder for a bottom tab bar for standalone screens; inside an AppLayout the shell's own bar is used.
     * @return a new {@link MobileTabBarBuilder}
     */
    public static MobileTabBarBuilder tabBar() {
        return MobileTabBarBuilder.create();
    }

    // ------------------------------------------------------- screen structure

    /**
     * Creates a builder for a complete phone screen (root, top bar, body, bottom bars, FAB).
     * @return a new {@link MobileScreenBuilder}
     */
    public static MobileScreenBuilder phone() {
        return MobileScreenBuilder.create();
    }

    /**
     * One phone screen: the scrolling body that leaves room for the bars.
     * @param parts the screen content
     * @return the screen {@link Div}
     */
    public static Div screen(Component... parts) {
        return withClass(new Div(parts), "md-screen");
    }

    /**
     * Vertical stack with the standard spacing between blocks.
     * @param parts the blocks
     * @return the stack {@link Div}
     */
    public static Div stack(Component... parts) {
        return withClass(new Div(parts), "md-stack");
    }

    /**
     * Sections laid out side by side on desktop and one under another on a phone.
     * @param sections the sections
     * @return the container {@link Div}
     */
    public static Div sections(Component... sections) {
        return withClass(new Div(sections), "md-sections");
    }

    /**
     * Desktop master pane: header, caption and list.
     * @param parts the pane content
     * @return the master {@link Div}
     */
    public static Div master(Component... parts) {
        return withClass(new Div(parts), "md-master");
    }

    /**
     * Header of the master pane: title and primary action on one row, then search and filter.
     * @param title the pane title
     * @param action the primary action
     * @param below components shown under the title row
     * @return the header {@link Div}
     */
    public static Div masterHead(Component title, Component action, Component... below) {
        Div head = withClass(new Div(title, action), "md-master__head");
        head.add(below);
        return head;
    }

    /**
     * Desktop detail pane.
     * @param parts the pane content
     * @return the detail {@link Div}
     */
    public static Div detail(Component... parts) {
        return withClass(new Div(parts), "md-detail");
    }

    /**
     * Marks a list row as the selected one (desktop master list).
     * @param row the row from {@link #listRow}
     * @return the same row
     */
    public static Div selected(Div row) {
        row.addClassName(CssClasses.CLASS_MD_LIST_ROW_ON);
        return row;
    }

    /**
     * Search field styled for the platform.
     * @param placeholder the placeholder text
     * @return the search {@link TextField}
     */
    public static TextField search(String placeholder) {
        TextField search = new TextField();
        search.setPlaceholder(placeholder);
        search.setAriaLabel(placeholder == null || placeholder.isBlank()
                ? LocalizationProvider.localize("Search", "utils.search_aria")
                : placeholder);
        search.setPrefixComponent(LucideIcon.SEARCH.create());
        com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport.require(search, "utilities.css");
        search.addClassName(CssClasses.CLASS_UI_WIDTH_FULL);
        search.addClassName(CssClasses.CLASS_MD_SEARCH);
        return search;
    }

    // ------------------------------------------------------------- form blocks

    /**
     * Primary call to action sized for a header.
     * @param label the button label
     * @param icon the leading icon
     * @param onClick the click action
     * @return the button
     */
    public static Button primaryAction(String label, LucideIcon icon, Runnable onClick) {
        Button button = new Button(label, icon.create(), e -> onClick.run());
        button.addClassName(CssClasses.CLASS_MD_ADD);
        button.addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.SMALL);
        return button;
    }

    /**
     * Row of status tags under a title.
     * @param tags the tags
     * @return the row {@link Div}
     */
    public static Div statusRow(Component... tags) {
        return withClass(new Div(tags), "md-status-row");
    }

    /**
     * Small helper text under a title.
     * @param text the hint
     * @return the hint {@link Span}
     */
    public static Span hint(String text) {
        return withClass(new Span(text), "md-hint");
    }

    /**
     * Identity row of a form: a large avatar followed by pill actions.
     * @param initials the avatar initials
     * @param actions the pill actions, see {@link #chip}
     * @return the row {@link Div}
     */
    public static Div identityRow(String initials, Component... actions) {
        Span avatar = avatar(initials);
        avatar.addClassName(CssClasses.CLASS_MD_AVATAR_XL);
        Div row = withClass(new Div(avatar), "md-identity");
        row.add(actions);
        return row;
    }

    /**
     * Pill-shaped text action.
     * @param label the label
     * @param onClick the click action, may be {@code null}
     * @return the button
     */
    public static Button chip(String label, Runnable onClick) {
        Button button = new Button(label);
        button.addClassName(CssClasses.CLASS_MD_CHIP);
        if (onClick != null) {
            button.addClickListener(e -> onClick.run());
        }
        return button;
    }

    /**
     * Numbered navigation row (a wizard step): badge, two lines and a chevron on iOS.
     * @param number the badge text
     * @param title the row title
     * @param subtitle the row subtitle
     * @return the row {@link Div}
     */
    public static Div navRow(String number, String title, String subtitle) {
        Div text = withClass(new Div(new Span(title), new Span(subtitle)), CssClasses.CLASS_MD_ITEM_TEXT);
        Div row = withClass(new Div(avatar(number), text), CssClasses.CLASS_MD_NAV_ROW);
        if (platform() == Platform.IOS) {
            SvgIcon chevron = LucideIcon.CHEVRON_RIGHT.create();
            chevron.addClassName(CssClasses.CLASS_MD_LIST_ROW_CHEVRON);
            row.add(chevron);
        }
        return row;
    }

    /**
     * Marks a field as valid: its helper text turns green.
     * @param field the field component
     * @return the same component
     */
    public static <C extends Component> C valid(C field) {
        field.getElement().getClassList().add(CssClasses.CLASS_MD_FIELD_VALID);
        return field;
    }

    /**
     * Preview frame for a screen: a phone bezel or a desktop window, so the viewport media queries apply.
     * @param url the page to show
     * @param width the viewport width in pixels
     * @param height the viewport height in pixels
     * @param phone {@code true} for a phone bezel, {@code false} for a desktop window
     * @return the frame
     */
    public static IFrame deviceFrame(String url, int width, int height, boolean phone) {
        IFrame frame = new IFrame(url);
        frame.setWidth(width + "px");
        frame.setHeight(height + "px");
        frame.addClassNames(CssClasses.CLASS_MD_DEVICE, phone ? CssClasses.CLASS_MD_DEVICE_PHONE : CssClasses.CLASS_MD_DEVICE_DESKTOP);
        return frame;
    }

    private static <C extends Component> C withClass(C component, String className) {
        component.getElement().getClassList().add(className);
        return component;
    }

}
