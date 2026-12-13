package com.iyensoft.vaadin.flow.components.utils;

import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.PropertySet;
import com.holonplatform.vaadin.flow.components.*;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.builders.LabelBuilder;
import com.holonplatform.vaadin.flow.components.events.ClickEventListener;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.internal.components.support.BreakPoint;
import com.holonplatform.vaadin.flow.components.support.ButtonPreset;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.contextmenu.HasMenuItems;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.dataview.GridLazyDataView;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.TextFieldVariant;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.converter.StringToBigDecimalConverter;
import com.vaadin.flow.data.converter.StringToIntegerConverter;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.DataProviderListener;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.renderer.NumberRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServletRequest;
import com.vaadin.flow.shared.communication.PushMode;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.jetbrains.annotations.NotNull;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.text.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.holonplatform.vaadin.flow.internal.components.support.BreakPoint.*;
import static com.vaadin.flow.component.button.ButtonVariant.TERTIARY;

public class UIUtils {

    /**
     * Create a {@link Div} with the given CSS class name and children.
     *
     * @param className  CSS class name to add, or {@code null} for none
     * @param children   optional child components
     * @return the created {@link Div}
     */
    public static Div div(String className, com.vaadin.flow.component.Component... children) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        final Div div = new Div(children);
        if (className != null && !className.isEmpty()) {
            div.addClassName(className);
        }
        return div;
    }

    public static final String IMG_PATH = "images/";
    public static final String MIN_DESKTOP_WIDTH = "700px";
    public static final String MARGIN_RIGHT = "margin-right";
    public static final String AUTO = "auto";
    public static final int MIN_DESKTOP_COLUMNS = 4;
    public static final String LEFT_SMALL_PADDING = "padding-h-small";
    public static final String RIGHT_SMALL_PADDING = "padding-end-small";
    public static final String CARD = "card";
    public static final String CONTAINER = "container";

    public static final String DISCARD_MESSAGE = "There are unsaved modifications to the %s. Discard changes?";
    public static final String DELETE_MESSAGE = "Are you sure you want to delete the selected %s? This action cannot be undone.";

    public static final String CUSTOM_COMBOBOX_ITEMS = """
            <div style="display: flex;">
            <vaadin-avatar style="height: var(--app-size-m); margin-right: var(--app-space-s);"
            name= ${item.primaryName}>
            </vaadin-avatar>
            <div>
            ${item.primaryName}
            <div style="font-size: var(--app-font-size-s); color: var(--app-secondary-text-color);">
            ${item.secondaryName}
            </div>
            </div>
            """;

    /**
     * Returns a {@link NumberFormat} for currency in the current UI locale.
     *
     * <p>Deliberately returns a new instance per call rather than caching one in a static
     * field. {@link NumberFormat} is mutable and <strong>not thread-safe</strong>: a shared
     * instance formatted concurrently by several UI threads interleaves internal
     * {@code DigitList} state, which silently yields wrong amounts or throws. Sharing one is
     * especially damaging here because the values are monetary.</p>
     *
     * <p>Resolving the locale per call also means each user sees their own currency and
     * grouping conventions, instead of whichever locale the JVM happened to start with.</p>
     */
    private static NumberFormat currencyFormat() {
        return NumberFormat.getCurrencyInstance(currentLocale());
    }

    /**
     * Resolves the locale of the <em>current user</em>, falling back to the JVM default only when
     * there is no UI and no localization context (e.g. a plain background thread).
     *
     * <p>In a multi-tenant deployment the JVM default locale is an arbitrary server property and
     * has nothing to do with any particular user, so it must never be the primary source of
     * formatting conventions.</p>
     *
     * @return the current user locale, never {@code null}
     */
    private static Locale currentLocale() {
        final UI ui = UI.getCurrent();
        if (ui != null && ui.getLocale() != null) {
            return ui.getLocale();
        }
        return com.holonplatform.vaadin.flow.i18n.LocalizationProvider.getCurrentLocale()
                .orElseGet(Locale::getDefault);
    }

    public static com.holonplatform.vaadin.flow.components.Input<String> createSearchField() {
        return Input.string()
                .clearButtonVisible(true)
                .blankValuesAsNull(true)
                .emptyValuesAsNull(true)
                .build();
    }

    public static String[] getTitleStyles() {
        return new String[]{"color-text-primary", "padding-small",
                "border-bottom",
                "border-color-contrast-10"};
    }

    public static Component[] toComponents(HasComponent[] components) {
        StyleSheetSupport.require("utilities.css");
        return Arrays.stream(components).map(HasComponent::getComponent).toArray(Component[]::new);
    }

    /**
     * Default debounce interval, in milliseconds, applied to the filter text fields created by this class.
     * <p>
     * A filter change normally triggers a backend query, so the filter fields use
     * {@link ValueChangeMode#LAZY} with this timeout instead of {@link ValueChangeMode#EAGER}: without it, a query
     * would be issued for every single keystroke.
     * </p>
     */
    public static final int DEFAULT_FILTER_VALUE_CHANGE_TIMEOUT = 300;

    /**
     * Create a filter header, composed by a label and a debounced filter text field.
     * <p>
     * The filter field uses {@link ValueChangeMode#LAZY} with a
     * {@link #DEFAULT_FILTER_VALUE_CHANGE_TIMEOUT} ms debounce, so that the
     * <code>filterChangeConsumer</code> is invoked once the user pauses typing, not once per keystroke.
     * </p>
     *
     * @param labelText            The filter label text
     * @param filterChangeConsumer The consumer to invoke with the current filter text
     * @return The filter header component
     */
    public static Component createTextFieldFilterHeader(String labelText,
                                                        Consumer<String> filterChangeConsumer) {
        return createTextFieldFilterHeader(labelText, filterChangeConsumer, DEFAULT_FILTER_VALUE_CHANGE_TIMEOUT);
    }

    /**
     * Create a filter header, composed by a label and a debounced filter text field, using the given
     * <code>valueChangeTimeout</code> as debounce interval.
     *
     * @param labelText            The filter label text
     * @param filterChangeConsumer The consumer to invoke with the current filter text
     * @param valueChangeTimeout   The debounce interval in milliseconds. Use <code>0</code> to disable the debounce
     *                             and notify the consumer on every keystroke, which issues a backend query per typed
     *                             character and should be reserved for in-memory data sets
     * @return The filter header component
     */
    public static Component createTextFieldFilterHeader(String labelText,
                                                        Consumer<String> filterChangeConsumer,
                                                        int valueChangeTimeout) {
        NativeLabel label = new NativeLabel(labelText);
        label.addClassNames("filter-header__label");

        TextField textField = textFieldFilter(filterChangeConsumer, valueChangeTimeout);
        VerticalLayout layout = new VerticalLayout(label, textField);
        textField.addThemeVariants(TextFieldVariant.SMALL);
        layout.getThemeList().add("spacing-xs");

        return layout;
    }

    private static TextField textFieldFilter(Consumer<String> filterChangeConsumer, int valueChangeTimeout) {
        StyleSheetSupport.require("utilities.css");
        TextField textField = new TextField();
        if (valueChangeTimeout > 0) {
            // LAZY + debounce: a filter change normally triggers a backend query, so EAGER would
            // issue one server round-trip (and one query) for every character typed.
            textField.setValueChangeMode(ValueChangeMode.LAZY);
            textField.setValueChangeTimeout(valueChangeTimeout);
        } else {
            textField.setValueChangeMode(ValueChangeMode.EAGER);
        }
        textField.setClearButtonVisible(true);
        textField.addClassName("filter-header__field");
        textField.setWidthFull();
        textField.addValueChangeListener(e -> filterChangeConsumer.accept(e.getValue()));
        return textField;
    }

    public static LabelBuilder<H4> createH4(String title) {
        StyleSheetSupport.require("utilities.css");
        return LabelBuilder.h4()
                .text(title)
                .title(title)
                .styleNames(titleStyles());
    }

    public static String[] titleStyles() {
        return new String[]{"color-text-primary", "padding-small"};
    }

    public static String[] borderStyles() {
        return new String[]{"border-bottom", "border-color-contrast-10"};
    }

    public static Span createDaySpan() {
        StyleSheetSupport.require("utilities.css");
        Span daySpan = new Span();
        daySpan.addClassName("day-span");
        return daySpan;
    }

    public static Button createChangeLanguageButton(AttachEvent attachEvent) {
        StyleSheetSupport.require("utilities.css");
        final Locale locale = attachEvent.getUI().getLocale();
        Button changeLanguage = ButtonBuilder.create()
                .styleName("btn-change-language")
                .withClickListener(e ->
                        VaadinService.getCurrentResponse().addCookie(new Cookie("locale", locale.toLanguageTag())))
                .build();
        updateChangeLanguageButtonIcon(attachEvent.getUI(), changeLanguage);
        return changeLanguage;
    }

    private static void updateChangeLanguageButtonIcon(UI ui, Button changeLanguage) {
        StyleSheetSupport.require("utilities.css");
        Image image;
        if (ui.getLocale() != null) {
            image = new Image("icons/finnish.png", "Finnish");
            changeLanguage.setAriaLabel("Switch to English");
        } else {
            image = new Image("icons/english.png", "English");
            changeLanguage.setAriaLabel("Switch to Finnish");
        }
        image.setHeightFull();
        final Span icon = new Span();
        icon.add(image);
        icon.addClassNames(
                "align-items-center",
                "border-radius-large",
                "display-flex",
                "icon-size-medium",
                "justify-content-center",
                "overflow-hidden"
        );
        changeLanguage.setIcon(icon);
    }

    public static void addChildIfNotExists(VerticalLayout parent, Component child) {
        if (parent.getChildren().noneMatch(Predicate.isEqual(child))) {
            parent.add(child);
        }
    }

    public static void addChildIfNotExists(HorizontalLayout parent, Component child) {
        if (parent.getChildren().noneMatch(Predicate.isEqual(child))) {
            parent.add(child);
        }
    }

    public static void addChildIfNotExists(Div parent, Component child) {
        // Check if the child already exists in the parent
        if (parent.getChildren().noneMatch(Predicate.isEqual(child))) {
            parent.add(child);// Add the child if it doesn't exist
        }
    }

    public static void setPageUrlWithoutReloading(UI ui, String deepLinkingUrl) {
        ui.getUI().ifPresent(ui1 -> ui1.getPage().getHistory().replaceState(null, deepLinkingUrl));
    }

    public static void addChildIfNotExists(FlexLayout parent, Component child) {
        if (parent.getChildren().noneMatch(Predicate.isEqual(child))) {
            parent.add(child);
        }
    }

    public static String formatSize(int size) {
        return String.format("%dpx", size);
    }

    public static boolean isPropertyBoxEmpty(PropertyBox propertyBox) {
        return propertyBox
                .propertyValues().noneMatch(PropertyBox.PropertyValue::hasValue);
    }

    public static void clearContainer(VerticalLayout container) {
        container.removeAll();
    }

    public static void clearContainer(Div container) {
        container.removeAll();
    }

    public static void handleNoValuesFound(VerticalLayout container) {
        container.setSizeFull();
        container.add(createImage("no-values-found.png", "No values found"));
    }

    public static void handleNoRecordsFound(VerticalLayout container) {
        container.setSizeFull();
        container.add(createNoRecordsFoundImage());
    }

    /****************************************/

    public static final Map<Integer, FormLayout.ResponsiveStep> FIXED_COLUMNS_EXTRA_SMALL = Map.of(
            1, new FormLayout.ResponsiveStep(BREAKPOINT_XS.getSize(), 1),
            2, new FormLayout.ResponsiveStep(BREAKPOINT_XS.getSize(), 2),
            3, new FormLayout.ResponsiveStep(BREAKPOINT_XS.getSize(), 3),
            4, new FormLayout.ResponsiveStep(BREAKPOINT_XS.getSize(), 4),
            5, new FormLayout.ResponsiveStep(BREAKPOINT_XS.getSize(), 5)
    );

    public static final Map<Integer, FormLayout.ResponsiveStep> FIXED_COLUMNS_SMALL = Map.of(
            1, new FormLayout.ResponsiveStep(BREAKPOINT_SM.getSize(), 1),
            2, new FormLayout.ResponsiveStep(BREAKPOINT_SM.getSize(), 2),
            3, new FormLayout.ResponsiveStep(BREAKPOINT_SM.getSize(), 3),
            4, new FormLayout.ResponsiveStep(BREAKPOINT_SM.getSize(), 4),
            5, new FormLayout.ResponsiveStep(BREAKPOINT_SM.getSize(), 5)
    );

    public static final Map<Integer, FormLayout.ResponsiveStep> FIXED_COLUMNS_MEDIUM = Map.of(
            1, new FormLayout.ResponsiveStep(BREAKPOINT_MD.getSize(), 1),
            2, new FormLayout.ResponsiveStep(BREAKPOINT_MD.getSize(), 2),
            3, new FormLayout.ResponsiveStep(BREAKPOINT_MD.getSize(), 3),
            4, new FormLayout.ResponsiveStep(BREAKPOINT_MD.getSize(), 4),
            5, new FormLayout.ResponsiveStep(BREAKPOINT_MD.getSize(), 5)
    );

    public static final Map<Integer, FormLayout.ResponsiveStep> FIXED_COLUMNS_LARGE = Map.of(
            1, new FormLayout.ResponsiveStep(BREAKPOINT_LG.getSize(), 1),
            2, new FormLayout.ResponsiveStep(BREAKPOINT_LG.getSize(), 2),
            3, new FormLayout.ResponsiveStep(BREAKPOINT_LG.getSize(), 3),
            4, new FormLayout.ResponsiveStep(BREAKPOINT_LG.getSize(), 4),
            5, new FormLayout.ResponsiveStep(BREAKPOINT_LG.getSize(), 5)
    );

    public static final Map<Integer, FormLayout.ResponsiveStep> FIXED_COLUMNS_EXTRA_LARGE = Map.of(
            1, new FormLayout.ResponsiveStep(BREAKPOINT_XL.getSize(), 1),
            2, new FormLayout.ResponsiveStep(BREAKPOINT_XL.getSize(), 2),
            3, new FormLayout.ResponsiveStep(BREAKPOINT_XL.getSize(), 3),
            4, new FormLayout.ResponsiveStep(BREAKPOINT_XL.getSize(), 4)
    );

    public static final List<FormLayout.ResponsiveStep> FLEXIBLE_COLUMNS = List.of(
            new FormLayout.ResponsiveStep(BREAKPOINT_SM.getSize(), 1),
            new FormLayout.ResponsiveStep(BREAKPOINT_MD.getSize(), 2),
            new FormLayout.ResponsiveStep(BREAKPOINT_LG.getSize(), 3),
            new FormLayout.ResponsiveStep(BREAKPOINT_XL.getSize(), 4)
    );

    public static Anchor createAnchor(String href, String text) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        Anchor anchor = new Anchor(href, text);

        anchor.getStyle()
                .setTextDecoration("underline")
                .set("margin-block-start", "1em")
                .set("margin-block-end", "1em");

        anchor.addClassNames("line-height-small", "margin-bottom-none", "display-block");
        anchor.addClassNames("font-weight-semibold");

        return anchor;
    }


    /**
     * Amount pattern used by {@link #formatAmount(Double)} and {@link #formatAmount(int)}.
     *
     * <p>Only the <em>pattern</em> is shared — a {@link DecimalFormat} instance never is.
     * {@code DecimalFormat} is documented as not thread-safe, and it was previously held in a
     * static {@link ThreadLocal}. That was wrong twice over: the symbols were pinned to
     * {@link Locale#US} so every user saw US grouping and decimal separators regardless of their
     * own locale, and the instance was pinned for the lifetime of a pooled request thread, which
     * both retains it indefinitely and lets it drift across the different users that the pooled
     * thread serves over time.</p>
     */
    private static final String AMOUNT_PATTERN = "###,###.00";

    /**
     * Date pattern used by {@link #formatDate(java.time.LocalDate)}.
     *
     * <p>A locale-resolved {@link DateTimeFormatter} is built per call rather than cached in a
     * {@link ThreadLocal}: the formatter must follow the current user's locale, and the previous
     * thread-pinned instance rendered {@code MMM} using whichever locale the thread first saw.</p>
     */
    private static final String DATE_PATTERN = "MMM dd, yyyy";

    /* ==== BUTTONS ==== */

    // Styles


    public static void clear(List<PropertyInputForm> inputForms) {
        inputForms.forEach(propertyInputForm -> propertyInputForm.clear());
    }

    public static boolean isValid(List<PropertyInputForm> inputForms) {
        return inputForms.stream()
                .allMatch(propertyInputForm -> propertyInputForm.isValid());
    }

    public static PropertyBox copyValues(PropertySet<?> properties, List<PropertyInputForm> inputForms) {
        PropertyBox propertyBox = PropertyBox.builder(properties)
                .build();
        for (PropertyInputForm inputForm : inputForms) {
            propertyBox = propertyBox.cloneBox(inputForm.getValue());
        }

        return propertyBox;
    }

    public static void enable(List<PropertyInputForm> inputForms, boolean enabled) {
        inputForms.forEach(form -> form.setEnabled(enabled));
    }

    /* ==== TEXTFIELDS ==== */

    public static TextField createSmallTextField() {
        TextField textField = new TextField();
        textField.addThemeVariants(TextFieldVariant.SMALL);
        return textField;
    }


    /* === NUMBERS === */

    public static String formatAmount(Double amount) {
        return amountFormat().format(amount);
    }

    public static String formatAmount(int amount) {
        return amountFormat().format(amount);
    }

    /**
     * Formats a decimal in the current user's locale, without trailing zeros, e.g. {@code 1,250.5}.
     *
     * @param value the value, null is shown as an empty string
     * @return the formatted value
     */
    public static String formatDecimal(BigDecimal value) {
        if (value == null) {
            return "";
        }
        NumberFormat format = NumberFormat.getNumberInstance(currentLocale());
        format.setMaximumFractionDigits(Math.max(0, value.stripTrailingZeros().scale()));
        return format.format(value);
    }

    /**
     * Formats a percent value given in hundreds, e.g. 12.5 becomes {@code 12.5%}.
     *
     * @param percent the percent, null is shown as an empty string
     * @return the formatted percent
     */
    public static String formatPercent(BigDecimal percent) {
        return percent == null ? "" : formatDecimal(percent) + "%";
    }

    /**
     * Creates a fresh, locale-correct amount formatter for the current user.
     *
     * @return a {@link DecimalFormat} that must not be shared between threads
     */
    private static DecimalFormat amountFormat() {
        return new DecimalFormat(AMOUNT_PATTERN, DecimalFormatSymbols.getInstance(currentLocale()));
    }

    public static String formatUnits(int units) {
        return NumberFormat.getIntegerInstance(currentLocale()).format(units);
    }

    public static H3 createUnitsLabel(int units) {
        StyleSheetSupport.require("utilities.css");
        H3 label = new H3(formatUnits(units));
        label.addClassName("font-weight-thin");
//        CSSUtils.FontFamily.MONOSPACE
        return label;
    }

    public static String getCurrencySymbol() {
        return currencyFormat().getCurrency().getSymbol(currentLocale());
    }

    public static Double formatNumber(String number) throws ParseException {
        return NumberFormat.getInstance(currentLocale()).parse(number).doubleValue();
    }

    public static void setTextColor(String textColor, Component... components) {
        StyleSheetSupport.require("utilities.css");
        for (Component component : components) {
            component.addClassName(textColor);
        }
    }

    /* === ICONS === */

    public static void formatPhoneField(TextField field) {
        field.setAllowedCharPattern("[0-9()]");
        field.setMinLength(10);
        field.setMaxLength(10);
    }

    // Combinations

    /* === DATES === */

    public static String formatDate(LocalDate date) {
        return DateTimeFormatter.ofPattern(DATE_PATTERN, currentLocale()).format(date);
    }

    /**
     * Formats a monetary amount in the current user's locale, e.g. {@code €213,619.28}.
     *
     * @param amount   the amount, null is shown as zero
     * @param currency the ISO 4217 currency code, e.g. "EUR"
     * @return the formatted amount
     */
    public static String formatMoney(BigDecimal amount, String currency) {
        NumberFormat format = currencyFormat();
        format.setCurrency(Currency.getInstance(currency));
        return format.format(amount == null ? BigDecimal.ZERO : amount);
    }

    /**
     * Like {@link #formatMoney} without the cents, for places where the width matters, e.g. {@code €213,619}.
     *
     * @param amount   the amount, null is shown as zero
     * @param currency the ISO 4217 currency code
     * @return the formatted amount
     */
    public static String formatMoneyWhole(BigDecimal amount, String currency) {
        NumberFormat format = currencyFormat();
        format.setCurrency(Currency.getInstance(currency));
        format.setMaximumFractionDigits(0);
        return format.format(amount == null ? BigDecimal.ZERO : amount);
    }

    /**
     * Compact amount: 14810 becomes {@code €14.8K}, 1840000 becomes {@code €1.84M}.
     *
     * @param amount   the amount, null is shown as zero
     * @param currency the ISO 4217 currency code
     * @return the formatted amount
     */
    public static String formatMoneyCompact(BigDecimal amount, String currency) {
        double v = amount == null ? 0 : amount.doubleValue();
        String symbol = Currency.getInstance(currency).getSymbol(currentLocale());
        if (v >= 1_000_000) {
            return String.format(Locale.ROOT, "%s%.2fM", symbol, v / 1_000_000);
        }
        if (v >= 1_000) {
            return String.format(Locale.ROOT, "%s%.1fK", symbol, v / 1_000);
        }
        return String.format(Locale.ROOT, "%s%.0f", symbol, v);
    }

    /**
     * The initials of a name: two letters of the first two words, or the first two letters of a single word.
     *
     * @param name the name
     * @return the upper-case initials, "?" when the name is blank
     */
    public static String initials(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }
        String[] parts = name.trim().split("\s+");
        return parts.length > 1 ? ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase()
                : name.trim().substring(0, Math.min(2, name.trim().length())).toUpperCase();
    }

    /**
     * Short date for tight rows, e.g. "6 Dec".
     *
     * @param date the date, null shows a dash
     * @return the formatted date
     */
    public static String formatDateShort(LocalDate date) {
        return date == null ? "—" : DateTimeFormatter.ofPattern("d MMM", currentLocale()).format(date);
    }

    /**
     * How long ago a moment was: "35m ago", "5h ago", "Yesterday", "3d ago", "2w ago".
     *
     * @param instant the moment, null shows a dash
     * @return the relative text
     */
    public static String ago(java.time.Instant instant) {
        if (instant == null) {
            return "—";
        }
        java.time.Duration d = java.time.Duration.between(instant, java.time.Instant.now());
        if (d.toHours() < 1) {
            return Math.max(1, d.toMinutes()) + "m ago";
        }
        if (d.toHours() < 24) {
            return d.toHours() + "h ago";
        }
        if (d.toDays() == 1) {
            return "Yesterday";
        }
        return d.toDays() < 14 ? d.toDays() + "d ago" : d.toDays() / 7 + "w ago";
    }

    /* === NOTIFICATIONS === */

    public static void showNotification(String text) {
        Notification.show(text, 3000, Notification.Position.BOTTOM_CENTER);
    }

    /**
     * Shows a brief toast notification at the bottom-end of the viewport.
     *
     * @param message the message to display
     * @param variant the notification variant (e.g. {@code SUCCESS}, {@code ERROR})
     */
    public static void toast(String message, NotificationVariant variant) {
        Notification n = Notification.show(message, 2000, Notification.Position.BOTTOM_END);
        n.addThemeVariants(variant);
    }


    public static void setColSpan(int span, Component... components) {
        for (Component component : components) {
            component.getElement().setAttribute("colSpan",
                    Integer.toString(span));
        }
    }


    public static void setLineHeight(String value,
                                     Component... components) {
        for (Component component : components) {
            component.getElement().getStyle().set("line-height",
                    value);
        }
    }

    public static void setMaxWidth(String value, Component... components) {
        for (Component component : components) {
            component.getElement().getStyle().set("max-width", value);
        }
    }

    public static void setTooltip(String tooltip, Component... components) {
        for (Component component : components) {
            Tooltip.forComponent(component).withText(tooltip);
        }
    }

    public static <T extends HasComponents> T populateLink(T a, VaadinIcon icon, String title) {
        a.add(icon.create());
        a.add(title);
        return a;
    }

    public static Div createWrapper() {
        final var wrapper = UIUtils.div("margin-h-auto");
        wrapper.setWidthFull();
        wrapper.setMaxWidth("1024px");
        return wrapper;
    }

    public static Div createCard(Component... components) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        final var div = UIUtils.div("card", components);
        return div;
    }

    /*private static FlexLayout createCard(Component... components) {
        FlexLayout layout = new FlexLayout();
        layout.setFlexDirection(FlexLayout.FlexDirection.COLUMN);
        layout.addClassName("card");
        layout.addClassName("gap-m");
        layout.content(components);
        return layout;
    }*/
    public static FlexLayout createCard(String heading, Component... components) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        FlexLayout layout = new FlexLayout();
        layout.setFlexDirection(FlexLayout.FlexDirection.COLUMN);
        layout.addClassName("card");
        layout.addClassName("gap-m");
        if (!heading.isEmpty()) {
            layout.add(new H3(heading));
        }
        layout.add(components);
        return layout;
    }

    public static FlexLayout createCard(String heading, String classnames, Component... components) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        FlexLayout layout = new FlexLayout();
        layout.setFlexDirection(FlexLayout.FlexDirection.COLUMN);
        layout.addClassName("card");
        layout.addClassName(classnames);
        if (!heading.isEmpty()) {
            layout.add(new H3(heading));
        }
        layout.add(components);
        return layout;
    }

    public static MenuItem createCheckableItem(HasMenuItems menu, String item, boolean checked,
                                               ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        MenuItem menuItem = menu.addItem(item, clickListener);
        menuItem.setCheckable(true);
        menuItem.setChecked(checked);
        return menuItem;
    }

    public static <T> Renderer<T> createCheckboxRenderer(ValueProvider<T, Boolean> valueProvider) {
        return LitRenderer.<T>of("<vaadin-checkbox ?checked=${item.active} onclick='return false;' onkeydown='return false;'></vaadin-checkbox>")
                .withProperty("active", valueProvider);
    }


    public static void setEnabled(boolean isEnabled, HasEnabled... hasEnableds) {
        Stream.of(hasEnableds).forEach(field -> field.setEnabled(isEnabled));
    }

    public static void addErrorHandling(Upload upload) {
        upload.addFileRejectedListener(e -> {
            Notification.show("File was rejected: " + e.getErrorMessage());
        });
    }

    public static Div createWrapDiv(Component... components) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        Div wrapDiv = new Div(components);
        wrapDiv.addClassNames("flex", "flex-wrap", "margin-top-medium", "padding-start-small");
        return wrapDiv;
    }

    public static Component createSectionHeader(String title, String actionLabel,
                                                ClickEventListener<Button, com.holonplatform.vaadin.flow.components.events.ClickEvent<Button>> clickListener) {
        return Components.layout()
                .add(new H4(title))
                .add(
                      Components.button().text(actionLabel).tertiaryInline()
                              .small()
                              .onClick(clickListener).build()
                )
                .build();
    }

    public static Component createSectionHeader(String title) {
        StyleSheetSupport.require("utilities.css");
        H2 header = LabelBuilder.h2().text(title).build();
        header.addClassNames("font-size-medium", "margin-none");
        return header;
    }



    public static Div addSection(Div div, String title) {
        final var overviewDiv = createWrapDiv();
        final var overviewHeader = createSectionHeader(title);
        final var details = new Details(overviewHeader, overviewDiv);
        details.setOpened(true);
        div.add(details);
        return overviewDiv;
    }

    public static boolean isLogout(BeforeEnterEvent ev) {
        return ev.getLocation().getQueryParameters().getParameters().containsKey("logout");
    }

    public static void removeLoginRoute() {
        RouteConfiguration.forSessionScope().removeRoute("login");
    }


    public static void ensureLoginPresent(Class<? extends Component> loginComponent) {
        // no double registration for route !
        if (!RouteConfiguration.forSessionScope().getRoute("login").isPresent()) {
            RouteConfiguration.forSessionScope().setRoute("login", loginComponent);
        }
    }

    public static String getClientIp() {
        HttpServletRequest request;
        VaadinServletRequest current = VaadinServletRequest.getCurrent();
        request = current.getHttpServletRequest();

        String remoteAddr = "";

        if (request != null) {
            remoteAddr = request.getHeader("X-FORWARDED-FOR");
            if (remoteAddr == null || "".equals(remoteAddr)) {
                remoteAddr = request.getRemoteAddr();
            }
        }
        return remoteAddr;
    }

    public static void storeInSessionStorage(String key, String value) {
        UI.getCurrent().getElement().executeJs("window.sessionStorage.setItem($0, $1);", key, value);
    }


    public static void setWidth(String value, Component... components) {
        for (Component component : components) {
            component.getElement().getStyle().set("width", value);
        }
    }


    /* === ACCESSIBILITY === */

    public static void setAriaLabel(String value, Component... components) {
        for (Component component : components) {
            component.getElement().setAttribute("aria-label", value);
        }
    }


    public static Div addDummyDiv(String size) {
        Div dummyDiv = new Div();
        dummyDiv.setHeight(size);
        return dummyDiv;
    }

    public static Div addDummyDiv() {
        return addDummyDiv("200px");
    }

    public static final int MOBILE_BREAKPOINT = 480;



    public static boolean isMobile(int width) {
        return width < MOBILE_BREAKPOINT;
    }

    public static void successNotification(String text) {
        notification(text, NotificationVariant.SUCCESS);
    }

    public static void errorNotification(String text) {
        notification(text, NotificationVariant.ERROR);
    }

    public static void errorNotification(Exception e) {
        notification(ExceptionUtils.getRootCauseMessage(e), NotificationVariant.ERROR);
    }

    public static void primaryNotification(String text) {
        Notification notification = new Notification(text);
        notification.setDuration(3000);
        notification.setPosition(Notification.Position.TOP_END);
        notification.open();
    }

    public static void singleColumn(FormLayout form) {
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1, FormLayout.ResponsiveStep.LabelsPosition.TOP),
                new FormLayout.ResponsiveStep("600px", 1, FormLayout.ResponsiveStep.LabelsPosition.ASIDE));
    }


    public static void createReadOnlyTextArea(TextArea textArea) {
        StyleSheetSupport.require("utilities.css");
        textArea.addClassNames("color-text-disabled", "border-color-contrast-10",
                "color-bg-contrast-5");
        textArea.setSizeFull();
    }

    public static TextArea createReadOnlyTextArea() {
        StyleSheetSupport.require("utilities.css");
        TextArea textArea = new TextArea();
        textArea.setWidthFull();
        textArea.addClassNames("color-text-disabled", "border-color-contrast-10",
                "color-bg-contrast-5");
        return textArea;
    }

    public static void createTooltip(String tip, Component component) {
        Tooltip.forComponent(component)
                .withText(tip)
                .withPosition(Tooltip.TooltipPosition.BOTTOM_END);
    }

    public static Component mobileViewHeader(String column1, String column2) {
        Span startLabel = new Span(column1);
        startLabel.addClassName("mobile-grid-header-start");
        Span endLabel = new Span(column2);
        endLabel.addClassName("mobile-grid-header-end");

        return Components.hl()
                .addToStart(startLabel)
                .styleName("mobile-grid-header")
                .addToEnd(endLabel)
                .build();

    }

    public static final class DeleteDialog extends ConfirmDialog {

        private String headerTitle;
        private String message;

        public DeleteDialog() {
            super();
            initializeUI();
        }

        private void initializeUI() {
            setCancelable(true);
            setConfirmText(LocalizationProvider.localize("Delete", "utils.delete_btn"));
        }

        public DeleteDialog(String headerTitle, String message) {
            this();
            this.headerTitle = headerTitle;
            this.message = message;
        }

        public String getHeaderTitle() {
            return headerTitle;
        }

        public DeleteDialog setHeaderTitle(String headerTitle) {
            this.headerTitle = headerTitle;
            setHeader(this.headerTitle);
//            content(new Hr());
            return this;
        }

        public String getMessage() {
            return message;
        }

        public DeleteDialog setMessage(String message) {
            this.message = message;
            add(new Paragraph(this.message));
            return this;
        }

        public void delete(DeleteButton deleteButton) {
            super.setConfirmButton(deleteButton);
            open();
        }
    }


    public static void preventBrowserKeys(Component component, Key key) {
        // Prevent click shortcut of the OK button from also triggering when
        // another button is focused
        ShortcutRegistration shortcutRegistration = Shortcuts
                .addShortcutListener(component, () -> {
                }, key)
                .listenOn(component);
        shortcutRegistration.setEventPropagationAllowed(false);
        shortcutRegistration.setBrowserDefaultAllowed(true);
    }

    public static void beforeLeave(BeforeLeaveEvent event, Binder<?> binder) {
        if (binder.hasChanges()) {
            final BeforeLeaveEvent.ContinueNavigationAction action = event.postpone();
            final ConfirmDialog dialog = new ConfirmDialog();
            dialog.setText(LocalizationProvider.localize("Are you sure you want to leave? You have unsaved data.", "utils.leave_confirm"));
            dialog.setConfirmButton("Stay", e -> dialog.close());
            dialog.setCancelButton("Leave", e -> action.proceed());
            dialog.setCancelable(true);
            dialog.open();
        }
    }

    public static void trimPadding(Grid<?> grid) {
        // Tip: Grid uses these values for padding, lets set them smaller value
        // so that editor will look nicer.
        grid.getStyle().set("--app-space-xs", "1px");
        grid.getStyle().set("--app-space-m", "1px");
    }

    public static MenuBar createMenuToggle(Map<Grid.Column<?>, String> toggleableColumns) {
        MenuBar menuBar = com.holonplatform.vaadin.flow.components.utils.CoreUIUtils.localizeMenuBar(new MenuBar());
        menuBar.addThemeVariants(MenuBarVariant.TERTIARY);
        MenuItem menuItem = menuBar.addItem(VaadinIcon.GRID_H.create(),
                (ComponentEventListener<ClickEvent<MenuItem>>) null);
        SubMenu subMenu = menuItem.getSubMenu();

        toggleableColumns.forEach(
                (column, header) -> {
                    Checkbox checkbox = new Checkbox(header);
                    checkbox.setValue(column.isVisible());
                    checkbox.addValueChangeListener(e -> column.setVisible(e.getValue()));
                    subMenu.addItem(checkbox, (ComponentEventListener<ClickEvent<MenuItem>>) null);
                }
        );

        return menuBar;
    }

    public static final class ColumnToggleContextMenu extends ContextMenu {
        public ColumnToggleContextMenu(Component target) {
            super(target);
            setOpenOnClick(true);
        }

        public void addColumnToggleItem(String label, Grid.Column<?> column) {
            MenuItem menuItem = this.addItem(label, e -> {
                column.setVisible(e.getSource().isChecked());
            });
            menuItem.setCheckable(true);
            menuItem.setChecked(column.isVisible());
        }
    }

    public static DataProviderListener<?> gridNoDataListener(Grid<?> grid, Div noDataWarningMsg) {
        StyleSheetSupport.require("utilities.css");
        DataProvider<?, ?> dataProvider = grid.getDataProvider();
        DataProviderListener<?> listener = dataChangeEvent -> {
            if (dataProvider.size(new Query<>()) == 0) {
                noDataWarningMsg.addClassName("hidden");
            } else {
                noDataWarningMsg.removeClassName("hidden");
            }
        };

        // Initial run of the listener, as there is no event fired for the initial state
        // of the data set that might be empty or not.
        listener.onDataChange(null);

        return listener;

    }

    public static class PriceConverter extends StringToBigDecimalConverter {

        public PriceConverter() {
            super(BigDecimal.ZERO, "Cannot convert value to a number.");
        }

        @Override
        protected NumberFormat getFormat(Locale locale) {
            // Always display currency with two decimals
            final NumberFormat format = super.getFormat(locale);
            if (format instanceof DecimalFormat) {
                format.setMaximumFractionDigits(2);
                format.setMinimumFractionDigits(2);
            }
            return format;
        }
    }

    public static class StockCountConverter extends StringToIntegerConverter {

        public StockCountConverter() {
            super(0, "Could not convert value to " + Integer.class.getName()
                    + ".");
        }

        @Override
        protected NumberFormat getFormat(Locale locale) {
            // Do not use a thousands separator, as HTML5 input type
            // number expects a fixed wire/DOM number format regardless
            // of how the browser presents it to the user (which could
            // depend on the browser locale).
            final DecimalFormat format = new DecimalFormat();
            format.setMaximumFractionDigits(0);
            format.setDecimalSeparatorAlwaysShown(false);
            format.setParseIntegerOnly(true);
            format.setGroupingUsed(false);
            return format;
        }
    }

    public static void updateSaveBtnStatus(Binder<?> binder, Button save, Button discard) {
        // enable/disable save button while editing
        binder.addStatusChangeListener(event -> {
            final boolean isValid = !event.hasValidationErrors();
            final boolean hasChanges = binder.hasChanges();
            save.setEnabled(hasChanges && isValid);
            discard.setEnabled(hasChanges);
        });
    }

    public static TextField addFocusShortcut(TextField filter) {
        // A shortcut to focus on the textField by pressing ctrl + F
        filter.addFocusShortcut(Key.KEY_F, KeyModifier.CONTROL);
        return filter;
    }

    public static Button shortcutForNew(Button newProduct) {
        // A shortcut to click the new product button by pressing ALT + N
        newProduct.addClickShortcut(Key.KEY_N, KeyModifier.ALT);
        return newProduct;
    }

    public static Button saveBtnShortcut(Button save) {
        save.addClickShortcut(Key.ENTER);
        return save;
    }

    public static void useLocale(Grid<?> grid, Locale locale) {
        grid.removeAllColumns();
        grid.addColumn(value -> value).setHeader("Unformatted number");
        grid.addColumn(new NumberRenderer<>(item -> (Number) item, NumberFormat.getNumberInstance(locale)))
                .setHeader("Formatted number");
    }

    public static Component createWidget(String title, Double accountBalance) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        VaadinIcon icon = VaadinIcon.MONEY;
        String prefix = " ";
        String theme = "badge";

        H2 welcomeText = LabelBuilder.h2().text(title).build();
        welcomeText.addClassNames("font-weight-normal", "margin-none",
                "color-text-secondary", "font-size-medium");

        Span accountBalanceSpan = new Span(LocalizationProvider.localize("Account Balance", "utils.account_balance"));

        if (accountBalance > 0) {
            prefix = "+";
        }

        com.vaadin.flow.component.icon.Icon i = icon.create();
        i.addClassNames("box-border", "padding-xsmall");

        String balance = currencyFormat().format(accountBalance);
        Span badge = new Span();
        badge.add(i, new Span(prefix + balance));
        badge.getElement().getThemeList().add(theme);

        VerticalLayout layout = new VerticalLayout(welcomeText, accountBalanceSpan, badge);
        layout.addClassName("padding-large");
        layout.setPadding(false);
        layout.setSpacing(false);
        return layout;
    }

    public static Component createWidget(String title, String value, Integer year) {
        StyleSheetSupport.require("utilities.css", "layout.css");

        H2 titleText = LabelBuilder.h2().text(title).build();
        titleText.addClassNames("font-weight-normal", "margin-none",
                "color-text-secondary", "font-size-medium");

        Span valueSpan = new Span(value);
        valueSpan.addClassNames("font-weight-semibold", "font-size-xxxlarge");

        String theme = "badge";
        Span badge = new Span(year.toString());
        badge.getElement().getThemeList().add(theme);

        VerticalLayout layout = new VerticalLayout(titleText, valueSpan, badge);
        layout.addClassName("padding-large");
        layout.setPadding(false);
        layout.setSpacing(false);
        return layout;
    }

    public static HorizontalLayout createHeader(String title, String subtitle) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        H2 h2 = LabelBuilder.h2().text(title).build();
        h2.addClassNames("font-size-xlarge", "margin-none");

        Span span = new Span(subtitle);
        span.addClassNames("color-text-secondary", "font-size-xsmall");
        span.getElement().getThemeList().add("badge");

        VerticalLayout column = new VerticalLayout(h2, span);
        column.setPadding(false);
        column.setSpacing(false);

        HorizontalLayout header = new HorizontalLayout(column);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setSpacing(false);
        header.setWidthFull();
        return header;
    }


    public static final class UpdateButton extends Button {

        public UpdateButton() {
            super();
            setButtonProperties();

        }

        private void setButtonProperties() {
            setText(LocalizationProvider.localize("Update", "utils.update_btn"));
            addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.SUCCESS);
        }

        public UpdateButton(ComponentEventListener<ClickEvent<Button>> buttonClickEvent) {
            this();
            setButtonProperties();
            action(buttonClickEvent);

        }

        public void action(ComponentEventListener<ClickEvent<Button>> buttonClickEvent) {
            addClickListener(buttonClickEvent);
        }
    }

    public static final class DeleteButton extends Button {

        public DeleteButton() {
            super();
            setButtonProperties();

        }

        private void setButtonProperties() {
            setText(LocalizationProvider.localize("Delete", "utils.delete_btn"));
            addThemeVariants(ButtonVariant.PRIMARY, ButtonVariant.ERROR);
        }

        public DeleteButton(ComponentEventListener<ClickEvent<Button>> buttonClickEvent) {
            super();
            setButtonProperties();
            action(buttonClickEvent);


        }

        public void action(ComponentEventListener<ClickEvent<Button>> buttonClickEvent) {
            addClickListener(buttonClickEvent);
        }
    }


    /**
     * Create a standalone debounced filter text field.
     * <p>
     * The field uses {@link ValueChangeMode#LAZY} with a {@link #DEFAULT_FILTER_VALUE_CHANGE_TIMEOUT} ms debounce, so
     * that the <code>filterChangeConsumer</code> is invoked once the user pauses typing, not once per keystroke.
     * </p>
     *
     * @param filterChangeConsumer The consumer to invoke with the current filter text
     * @return The filter text field
     */
    public static Component createTextFieldFilterHeader(Consumer<String> filterChangeConsumer) {
        return textFieldFilter(filterChangeConsumer, DEFAULT_FILTER_VALUE_CHANGE_TIMEOUT);
    }

    public static LitRenderer<String> customerNameRenederer(Supplier<String> name) {
        return LitRenderer.<String>of("""
                <vaadin-horizontal-layout style="align-items: center;" theme="spacing">
                  <vaadin-avatar name="${item.fullName}"></vaadin-avatar>
                  <span> ${item.fullName} </span>
                </vaadin-horizontal-layout>
                """)
                .withProperty("fullName", s -> name.get());
    }

    public static void addComponentAsLastAndAlignToRight(VerticalLayout layout, Component component) {
        layout.addComponentAtIndex(layout.getComponentCount(), component);
        component.getElement().getStyle().set("margin-left", "auto");
    }

    public static void addComponentAsLastAndAlignToRight(HorizontalLayout layout, Component component) {
        layout.addComponentAtIndex(layout.getComponentCount(), component);
        component.getElement().getStyle().set("margin-left", "auto");
    }

    public static void setTabErrorIcon(Tab tab, boolean partHasErrors) {
        Component currentIcon = tab.getChildren().filter(child -> child instanceof com.vaadin.flow.component.icon.Icon).findAny().orElse(null);

        if (partHasErrors && currentIcon == null) {
            tab.add(VaadinIcon.EXCLAMATION.create());
        } else if (!partHasErrors && currentIcon != null) {
            tab.remove(currentIcon);
        }
    }

    public static void selectGridRowsUsingUpDownKeys(Grid<?> grid) {
        // A 'keyup' event is used (1) to do the selection on the client-side
        // when arrow keys are used, and (2) to inform the server of the
        // selection.
        grid.addAttachListener(
                a -> {
                    grid
                            .getElement()
                            .executeJs(
                                    "this.addEventListener('keyup', function(e) {" +
                                            // ignore Space as it can still be used to
                                            // (de)select items
                                            "if (e.keyCode == 32) return;" +
                                            "let grid = $0;" +
                                            "if (grid.selectedItems){" +
                                            "grid.activeItem=this.getEventContext(e).item;" +
                                            "grid.selectedItems=[this.getEventContext(e).item];" +
                                            "grid.$server.select(this.getEventContext(e).item.key);}} )",
                                    grid.getElement()
                            );
                }
        );
    }

    public static LitRenderer<MyImage> imageLitRenderer() {
        return LitRenderer.<MyImage>of("<img src=${item.image} />")
                .withProperty("image", pojo -> {
                    if (pojo.getImage() == null) {
                        return "";
                    }
                    return "data:image;base64," + Base64.getEncoder().encodeToString(pojo.getImage());
                });
    }

    public static class MyImage {
        private byte[] image;

        public MyImage(byte[] image) {
            this.image = image;
        }

        public byte[] getImage() {
            return image;
        }

        public void setImage(byte[] image) {
            this.image = image;
        }
    }

    public static void disableBtnDoubleClick(Button button, Supplier<Void> action) {
        button
                .getElement()
                .addEventListener(
                        "click",
                        e -> {
                            JsonNode detail = e.getEventData().get("event.detail");
                            if (detail.asInt() <= 1) {
                                action.get();
                            }
                        }
                )
                .addEventData("event.detail");
    }

    public static final class MyGrid {
        public static Grid<?> createIndexColumn(Grid<?> grid) {
            final Grid.Column<?> rowIndex = grid.addColumn(item -> "").setKey("rowIndex").setHeader("#ID");
            rowIndex.setFlexGrow(0);

            grid.addAttachListener(event -> {
                grid.getColumnByKey("rowIndex").getElement().executeJs(
                        "this.renderer = function(root, column, rowData) {root.textContent = rowData.index + 1}"
                );
            });

            return grid;
        }

        public static Grid<?> makeCompact(Grid<?> grid) {
            grid.addThemeName("compact");
            return grid;
        }

        public static void setDefaultLoadSize(Grid<?> grid) {
            grid.setPageSize(100);
        }

        public static void setDefaultItemCount(GridLazyDataView<?> dataView) {
            dataView.setItemCountEstimate(1000);
            dataView.setItemCountEstimateIncrease(500);
        }
    }

    public static void showFailureDialog(String title, String errMessage) {
        ConfirmDialog dialog = new ConfirmDialog();

        com.vaadin.flow.component.icon.Icon errorIcon = new com.vaadin.flow.component.icon.Icon(VaadinIcon.EXCLAMATION_CIRCLE);
        errorIcon.setSize("2.5em");

        H2 headerMessage = LabelBuilder.h2().text(LocalizationProvider.localize("Creation failed", "utils.creation_failed")).build();
        headerMessage.getStyle().set("font-family", "system-ui").set("font-weight", "900");

        HorizontalLayout headerLayout = new HorizontalLayout(errorIcon, headerMessage);
        headerLayout.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);

        dialog.setHeader(headerLayout);
        dialog.setText(new Html(
                String.format(

                        "<h5>%s. <br/><br/>" +
                                "If the problem persists, please contact: " +
                                "<b><a href=\"mailto:prospero.support@pm.me\">prospero.support@pm.me</a></b></h5>", errMessage)));

        dialog.setConfirmText("OK");
        dialog.open();
    }

    public static Component mapToTextArea(final String value) {
        final var resultTextArea = new TextArea();
        resultTextArea.setReadOnly(true);
        resultTextArea.setWidth("100%");
        resultTextArea.setValue(value != null ? value : "");
        return resultTextArea;
    }

    private static void notification(String whatToShow, NotificationVariant notificationVariant) {
        Notification.Position position = Notification.Position.TOP_END;
        Notification notification = Notification.show(whatToShow, 3000, position);
        notification.addThemeVariants(notificationVariant);
    }

    /**
     * @param task The task to execute
     * @return A future that can be used to check for task completion and to cancel
     * the task
     */
    public static Future<Void> access(UI ui, final Consumer<UI> task) {
        Objects.requireNonNull(ui, "UI must be not null");
        return ui.access(() -> {
            task.accept(ui);
            // check push
            final PushMode pushMode = ui.getPushConfiguration().getPushMode();
            if (PushMode.MANUAL == pushMode) {
                ui.push();
            }
        });
    }

    public static UnorderedList unorderedPriceList() {
        StyleSheetSupport.require("utilities.css");
        UnorderedList unorderedList = new UnorderedList();
        unorderedList.addClassNames(
//                FontFamily.MONO,
                "list-style-none",
                "margin-h-auto",
                "margin-y-none",
                "max-width-screen-sm",
                "padding-none"
        );

        return unorderedList;
    }


    public static ListItem listItem(Span timeSpan, Span priceSpan) {
        StyleSheetSupport.require("utilities.css");
        ListItem listItem = new ListItem(timeSpan, priceSpan);
        listItem.addClassNames(
                "border-bottom",
                "flex",
                "justify-between",
                "padding-small"
        );

        return listItem;
    }

    public static void serviceInit(ServiceInitEvent serviceInitEvent) {
//        Check the below line and see how it works
//        setProperty("vaadin.i18n.provider", TranslationProvider.class.getName());
        serviceInitEvent.getSource().addUIInitListener(uiInitEvent -> {
            // Whenever a new user arrives, determine locale
            initLanguage(uiInitEvent.getUI());
            //uiInitEvent.getUI().setLocale(fiLocale);
        });
    }

    public static void initLanguage(UI ui) {
        Optional<Cookie> localeCookie = Optional.empty();
        Cookie[] cookies = VaadinService.getCurrentRequest().getCookies();
        if (cookies != null) {
            localeCookie = Arrays.stream(cookies).filter(cookie -> "locale".equals(cookie.getName())).findFirst();
        }
        if (localeCookie.isPresent() && !"".equals(localeCookie.get().getValue())) {
            // Cookie found, use that
            ui.setLocale(Locale.forLanguageTag(localeCookie.get().getValue()));
        } else {
            // Try to use Vaadin's browser locale detection
            ui.setLocale(VaadinService.getCurrentRequest().getLocale());
        }
    }

    /**
     * Check whether the current browser is running on a touch device.
     *
     * @return Whether the current browser is running on a touch device
     */
    public static boolean isTouchDevice() {
        final UI ui = UI.getCurrent();
        if (ui != null && ui.getInternals() != null && ui.getInternals().getExtendedClientDetails() != null) {
            return ui.getInternals().getExtendedClientDetails().isTouchDevice();
        }

        return false;
    }

    public static void updateMenuItemsAsCheckable(MenuItem parentItem, String menuItemText) {
        parentItem.getSubMenu().getChildren().forEach(component -> {
            if (component instanceof MenuItem) {
                MenuItem menuItem = (MenuItem) component;

                menuItem.setCheckable(true);
                if (menuItem.getText().equals(menuItemText)) {

                    menuItem.setChecked(true);
                } else {
                    menuItem.setChecked(false);
                }
            }
        });
    }

    public static void setSortable(Grid<?> grid, boolean sortable) {
        grid.getColumns()
                .forEach(column -> column.setSortable(sortable));
    }

    public static void setToggleColumns(Grid<?> grid, MenuItem toggleColumnMenuItem) {
        SubMenu menuItemToggleColumn = toggleColumnMenuItem.getSubMenu();
        grid.getColumns().forEach(column -> {
                       /*Checkbox checkbox = new Checkbox(column.getHeaderText());
                       checkbox.setFormValue(column.isVisible());
                       checkbox.addValueChangeListener(e -> column.setVisible(e.getFormValue()));
            menuItemToggleColumn.addItem(checkbox);*/

            MenuItem menuItem = menuItemToggleColumn.addItem(column.getHeaderText(), e -> {
                column.setVisible(e.getSource().isChecked());
            });
            menuItem.setCheckable(true);
            menuItem.setChecked(column.isVisible());
            menuItem.setKeepOpen(true);
        });
    }

    public static void notifyOptimisticLockingFailureException() {
        Notification n = Notification.show(
                "Error updating the data. Somebody else has updated the record while you were making changes.");
        n.setPosition(Notification.Position.MIDDLE);
        n.addThemeVariants(NotificationVariant.ERROR);
    }

    public static void notifyValidationException() {
        Notification.show(LocalizationProvider.localize("Failed to update the data. Check again that all values are valid", "utils.update_failed"));
    }

    /*public static BulkActionBuilder createBulkActionBuilder(GridMultiSelectionModel<?> gridMultiSelectionModel) {
        return BulkActionBuilder.create()
                .selectAll(BooleanInputBuilder.create()
                        .withValueChangeListener(event -> {
                            if (event.getValue()) {
                                gridMultiSelectionModel.selectAll();
                            } else {
                                gridMultiSelectionModel.deselectAll();
                            }
                        }))
                .hidden();
    }

    private static void showHideSearchBarAndBulkActionBar(int selectedItems, LabelBuilder<Span> labelBuilder, BulkActionBuilder bulkActionBuilder, SearchBarBuilder searchBarBuilder) {
        if (selectedItems > 0) {
            bulkActionBuilder.selected(labelBuilder.text(String.format("%d selected", selectedItems)));
            searchBarBuilder.visible(false);
            bulkActionBuilder.visible(true);

        } else {
            searchBarBuilder.visible(true);
            bulkActionBuilder.visible(false);
        }
    }

    public static void showHideSearchBarAndBulkActionBar(Selectable.SelectionEvent<?> selectionEvent, LabelBuilder<Span> labelBuilder, BulkActionBuilder bulkActionBuilder, SearchBarBuilder searchBarBuilder) {
        showHideSearchBarAndBulkActionBar(selectionEvent.getAllSelectedItems().size(), labelBuilder, bulkActionBuilder, searchBarBuilder);
    }

    public static void showHideSearchBarAndBulkActionBar(MultiSelectionEvent<Grid<?>, ?> multiSelectionEvent, LabelBuilder<Span> labelBuilder, BulkActionBuilder bulkActionBuilder, SearchBarBuilder searchBarBuilder) {
        int selectedItems = multiSelectionEvent.getAllSelectedItems().size();

        showHideSearchBarAndBulkActionBar(selectedItems, labelBuilder, bulkActionBuilder, searchBarBuilder);

    }*/

    // Helper method to parse minWidth string to integer for sorting
    public static int parseMinWidth(FormLayout.ResponsiveStep step) {
        String minWidth = StringUtils.substringAfter(step.toJson().toString(), ":");
        minWidth = StringUtils.substringBetween(minWidth, "\"", "\"");
        if (minWidth.endsWith("px")) {
            return Integer.parseInt(minWidth.replace("px", ""));
        }
        return 0; // Default to 0 if not a pixel value
    }

    public static int parseMinColumn(FormLayout.ResponsiveStep step) {
        String minWidth = StringUtils.substringAfter(step.toJson().toString(), ":");
        minWidth = StringUtils.substringBetween(minWidth, "\"", "\"");
        if (minWidth.endsWith("px")) {
            return Integer.parseInt(minWidth.replace("px", ""));
        }
        return 0; // Default to 0 if not a pixel value
    }

    public static List<FormLayout.ResponsiveStep> updateColumnValues(List<FormLayout.ResponsiveStep> steps, int sumOfAllColumnsSize) {
        List<FormLayout.ResponsiveStep> updatedList = new ArrayList<>();

        for (FormLayout.ResponsiveStep step : steps) {
            final tools.jackson.databind.node.ObjectNode jsonObject = step.toJson();
            if (jsonObject.has("columns")) {

                double columns = jsonObject.get("columns").asDouble();
                if (columns < sumOfAllColumnsSize) {
                    jsonObject.put("columns", sumOfAllColumnsSize);
                }
            }
            updatedList.add(step.readJson(jsonObject));
        }

        return updatedList;
    }

    public static Image createNoRecordsFoundImage() {
        return createImage("no-records-found.png", LocalizationProvider.localize("No Records Found", "utils.no_records_found"));
    }

    public static com.vaadin.flow.component.badge.Badge createNoRecordsFoundSpan() {
        com.vaadin.flow.component.badge.Badge badge =
                new com.vaadin.flow.component.badge.Badge(
                        LocalizationProvider.localize("No Records Found", "utils.no_records_found"));
        badge.addThemeVariants(BadgeVariant.ERROR);
        return badge;
    }

    public static Image createImage(String imageName, String altText) {
        return new Image(String.format("images/%s", imageName), altText);
    }

    public static BreakPoint getBreakPoint(int width) {
        if (width < 576) {
            return BREAKPOINT_XS;
        } else if (width < 768) {
            return BREAKPOINT_SM;
        } else if (width < 992) {
            return BREAKPOINT_MD;
        } else if (width < 1200) {
            return BREAKPOINT_LG;
        } else if (width < 1400) {
            return BREAKPOINT_XL;
        } else {
            return BREAKPOINT_XXL;
        }
    }

    public static ViewMode getViewMode(int width) {

        return switch (getBreakPoint(width)) {
            case BREAKPOINT_XS, BREAKPOINT_SM -> ViewMode.MOBILE;
            case BREAKPOINT_MD -> ViewMode.TABLET;
            default -> ViewMode.DESKTOP;
        };
    }

    public static ViewMode getViewMode(int width, int height) {
        return getViewMode(width, height, null);
    }

    /**
     * Same as {@link #getViewMode(int, int)}, but uses the browser's real
     * {@link com.vaadin.flow.component.screenorientation.ScreenOrientationType} (from the Screen
     * Orientation API) to classify the viewport.
     *
     * <p><strong>When the orientation is known, the result does not depend on {@code height} at
     * all.</strong> That is deliberate and load-bearing: on phones and tablets the window height
     * changes whenever the soft keyboard opens or the browser toolbar collapses, while the width and
     * the orientation do not. A height-sensitive rule turned a 768x1024 portrait tablet into a mobile
     * layout the moment the keyboard appeared, rebuilding the view under the user's finger. Because
     * the mode is now a pure function of {@code (width, orientation)}, the derived signal in
     * {@code ViewModeContext} recomputes to the same value and its {@code Signal.cached} wrapper
     * ends the propagation there — the fix is structural rather than a remembered "last width"
     * comparison.
     *
     * <p>{@code height} is consulted only when {@code orientation} is {@code null},
     * {@link com.vaadin.flow.component.screenorientation.ScreenOrientationType#UNKNOWN UNKNOWN}
     * (not yet reported by the client) or
     * {@link com.vaadin.flow.component.screenorientation.ScreenOrientationType#UNSUPPORTED UNSUPPORTED}
     * (browser without the API), where the shorter side is the only available signal. That window is
     * brief — the client reports the real orientation on the first round-trip.
     *
     * <p>Width thresholds, matching the CSS breakpoints the framework ships:
     * <ul>
     *   <li>{@code <= 600} — phone, in either posture</li>
     *   <li>{@code <= 950} <em>and landscape</em> — phone on its side (long side of a phone is
     *       roughly 667–932 logical px; a tablet's is 1024+)</li>
     *   <li>{@code <= 1024} — tablet</li>
     *   <li>otherwise — desktop</li>
     * </ul>
     *
     * @param width       viewport width in pixels
     * @param height      viewport height in pixels; used only when {@code orientation} is unavailable
     * @param orientation the current {@code ScreenOrientationType}, or {@code null} if not available
     * @return the corresponding {@link ViewMode}
     */
    public static ViewMode getViewMode(int width, int height,
            com.vaadin.flow.component.screenorientation.ScreenOrientationType orientation) {

        final boolean orientationKnown =
                orientation != null && (orientation.isLandscape() || orientation.isPortrait());

        if (!orientationKnown) {
            // No posture reported yet: the shorter side is the only reliable indicator of a phone,
            // and the width/height comparison the only available guess at the posture.
            if (Math.min(width, height) <= 600) {
                return width > height ? ViewMode.MOBILE_LANDSCAPE : ViewMode.MOBILE_PORTRAIT;
            }
            return width <= 1024 ? ViewMode.TABLET : ViewMode.DESKTOP;
        }

        final boolean landscape = orientation.isLandscape();

        if (width <= 600) {
            // Narrow in any posture: a phone held upright, or a phone whose landscape width is still
            // small. Height is irrelevant here, which is exactly what makes the soft keyboard safe.
            return landscape ? ViewMode.MOBILE_LANDSCAPE : ViewMode.MOBILE_PORTRAIT;
        }
        if (landscape && width <= 950) {
            // In landscape the width is the device's LONG side, so this range is a phone on its side
            // rather than a tablet. Checking the height instead would reintroduce keyboard sensitivity.
            return ViewMode.MOBILE_LANDSCAPE;
        }
        if (width <= 1024) {
            return ViewMode.TABLET;
        }
        return ViewMode.DESKTOP;
    }


    public static boolean isGrid(Component component) {
        return component instanceof BeanListing<?> || component instanceof Grid<?>;
    }

    public static void removeGrid(Div div) {
        // Check if the div contains a grid and remove it if present
        div.getChildren()
                .filter(UIUtils::isGrid)
                .forEach(div::remove);
    }

    public static boolean containsGrid(Div div) {

        return div.getChildren().anyMatch(UIUtils::isGrid);
    }

    public static Optional<ViewMode> findScreenSize(UI ui, int width) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        final ViewMode[] viewMode = new ViewMode[1];
        ui.getPage().addBrowserWindowResizeListener(browserWindowResizeEvent -> {

            if (getViewMode(browserWindowResizeEvent.getWidth()) == ViewMode.MOBILE) {
                viewMode[0] = ViewMode.MOBILE;
            } else if (getViewMode(browserWindowResizeEvent.getWidth()) == ViewMode.DESKTOP) {
                viewMode[0] = ViewMode.DESKTOP;
            }

        });

        if (width != 0 && getViewMode(width) == ViewMode.MOBILE) {
            viewMode[0] = ViewMode.MOBILE;
        } else if (getViewMode(width) == ViewMode.DESKTOP) {
            viewMode[0] = ViewMode.DESKTOP;
        }

        return Optional.ofNullable(viewMode[0]);

    }

    public static final class Buttons {

        private Buttons() {}

        public static Button createErrorButton(String text) {
            return createButton(text, ButtonVariant.ERROR);
        }

        public static Button createErrorButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.ERROR);
        }

        public static Button createErrorButton(String text, VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.ERROR);
        }

        public static Button createErrorPrimaryButton(String text) {
            return createButton(text, ButtonVariant.ERROR,
                    ButtonVariant.PRIMARY);
        }

        public static Button createErrorPrimaryButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.ERROR,
                    ButtonVariant.PRIMARY);
        }

        public static Button createErrorPrimaryButton(String text,
                                                          VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.ERROR,
                    ButtonVariant.PRIMARY);
        }

        private static Button contrast(Button button) {
            button.addThemeName("contrast");
            return button;
        }

        public static Button createContrastButton(String text) {
            return contrast(createButton(text));
        }

        public static Button createContrastButton(VaadinIcon icon) {
            return contrast(createButton(icon));
        }

        public static Button createContrastButton(String text, VaadinIcon icon) {
            return contrast(createButton(text, icon));
        }

        public static Button createContrastPrimaryButton(String text) {
            return contrast(createButton(text,
                    ButtonVariant.PRIMARY));
        }

        public static Button createContrastPrimaryButton(VaadinIcon icon) {
            return contrast(createButton(icon,
                    ButtonVariant.PRIMARY));
        }

        public static Button createContrastPrimaryButton(String text,
                                                             VaadinIcon icon) {
            return contrast(createButton(text, icon,
                    ButtonVariant.PRIMARY));
        }

        public static Button createLargeButton(String text) {
            return createButton(text, ButtonVariant.LARGE);
        }

        public static Button createLargeButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.LARGE);
        }

        public static Button createLargeButton(String text, VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.LARGE);
        }

        public static Button createButton(String text, ButtonVariant... variants) {
            Button button = ButtonBuilder.create().text(text).ariaLabel(text).build();
            button.addThemeVariants(variants);
            return button;
        }

        public static Button createButton(VaadinIcon icon,
                                              ButtonVariant... variants) {
            Button button = ButtonBuilder.create().icon(icon).build();
            button.addThemeVariants(variants);
            return button;
        }

        public static Button createButton(String text, VaadinIcon icon,
                                              ButtonVariant... variants) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            i.addClassName("icon-size-small");
            Button button = ButtonBuilder.create().text(text).build();
            button.setPrefixComponent(i);
            button.addThemeVariants(variants);
            return button;
        }

        public static Button createFloatingActionButton(VaadinIcon icon) {
            Button button = createPrimaryButton(icon);
            button.addThemeName("fab");
            return button;
        }

        public static Button createCloseBtn(Notification notification) {
            Button closeBtn = createCloseButton();
            closeBtn.addClickListener(e -> notification.close());
            return closeBtn;
        }

        public static Button createCloseButton() {
            return ButtonBuilder.create()
                    .icon(Icon.createCloseIcon())
                    .ariaLabel("Close", "close.code")
                    .tooltip("Close", "close.code")
                    .tertiaryInline()
                    .error()
                    .small()
                    .build();
        }

        public static Button createPrimaryButton(String text) {
            return createButton(text, ButtonVariant.PRIMARY);
        }

        public static Button createPrimaryButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.PRIMARY);
        }

        public static Button createPrimaryButton(String text, VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.PRIMARY);
        }

        public static Button createTertiaryButton(String text) {
            return createButton(text, ButtonVariant.TERTIARY);
        }

        public static Button createTertiaryButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.TERTIARY);
        }

        public static Button createTertiaryButton(String text, VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.TERTIARY);
        }

        public static Button backButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
            Button back = createTertiaryButton(VaadinIcon.ANGLE_LEFT);
            back.setAriaLabel(LocalizationProvider.localize("Back", "utils.back_aria"));
            configurator.accept(ButtonConfigurator.configure(back));
            return back;
        }

        public static Button closeButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator) {
            Button close = createCloseButton();
            close.setAriaLabel(LocalizationProvider.localize("Close", "utils.close_aria"));
            configurator.accept(ButtonConfigurator.configure(close));
            return close;
        }

        public static Button createTertiaryInlineButton(String text) {
            return createButton(text, TERTIARY);
        }

        public static Button createTertiaryInlineButton(VaadinIcon icon) {
            return createButton(icon, TERTIARY);
        }

        public static Button createTertiaryInlineButton(String text,
                                                            VaadinIcon icon) {
            return createButton(text, icon, TERTIARY);
        }

        public static Button createSuccessButton(String text) {
            return createButton(text, ButtonVariant.SUCCESS);
        }

        public static Button createSuccessButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.SUCCESS);
        }

        public static Button createSuccessButton(String text, VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.SUCCESS);
        }

        public static Button createSuccessPrimaryButton(String text) {
            return createButton(text, ButtonVariant.SUCCESS,
                    ButtonVariant.PRIMARY);
        }

        public static Button createSuccessPrimaryButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.SUCCESS,
                    ButtonVariant.PRIMARY);
        }

        public static Button createSuccessPrimaryButton(String text,
                                                            VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.SUCCESS,
                    ButtonVariant.PRIMARY);
        }

        public static Button createSmallButton(String text) {
            return createButton(text, ButtonVariant.SMALL);
        }

        public static Button createSmallButton(VaadinIcon icon) {
            return createButton(icon, ButtonVariant.SMALL);
        }

        public static Button createSmallButton(String text, VaadinIcon icon) {
            return createButton(text, icon, ButtonVariant.SMALL);
        }


    }

    public static final class  Badge {

        private  Badge() {}

        public static com.vaadin.flow.component.icon.Icon badgeIcon(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconSuceess(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge success");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconError(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge error");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconContrast(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge contrast");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimary(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimarySuccess(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge success primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimaryError(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge error primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimaryContrast(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge contrast primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconSmall(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge small");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconSmallSuccess(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge success small");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconSmallError(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge error smalle");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconSmallContrast(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge contrast small");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimarySmall(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge small primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimarySmallSuccess(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge success small primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimarySmallError(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge error small primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPrimarySmallContrast(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge contrast small primary");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPill(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillSuccess(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge success pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillError(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge error pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillContrast(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge contrast pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillPrimary(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge primary pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillPrimarySuccess(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge success primary pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillPrimaryError(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge error primary pill");
        }

        public static com.vaadin.flow.component.icon.Icon badgeIconPillPrimaryContrast(VaadinIcon vaadinIcon, String ariaLabel) {
            return Icon.createIconBadge(vaadinIcon, ariaLabel, "badge contrast primary pill");
        }

        public static Span createBadge(int value) {
            Span badge = new Span(String.valueOf(value));
            badge.getElement().getThemeList().add("badge small contrast");
            badge.getStyle().set("margin-inline-start", "var(--app-space-xs)");
            return badge;
        }
    }

    public static final class Icon {

        private Icon() {}

        public record MenuItemComponent(MenuItem menuItem, Text text) { }

        /****************************************/
    //    https://github.com/fredpena/vaadin-i18n/blob/main/src/main/java/dev/fredpena/app/views/MainLayout.java
        public static MenuItemComponent createIconItem(MenuBar menu, VaadinIcon iconName, String label, String ariaLabel) {
            return createIconItem(menu, new com.vaadin.flow.component.icon.Icon(iconName), label, ariaLabel, false);
        }

        @SuppressWarnings("unused") // kept for future use
        private static MenuItemComponent createIconItem(HasMenuItems menu, String iconName, String label) {
            com.vaadin.flow.component.icon.Icon icon = new com.vaadin.flow.component.icon.Icon("vaadin", iconName);
            return createIconItem(menu, icon, label, null, false);
        }

        private static MenuItemComponent createIconItem(HasMenuItems menu, com.vaadin.flow.component.icon.Icon component, String label, String ariaLabel, boolean isChild) {
            if (isChild) {
                component.addClassName("margin-right-medium");
            }
            MenuItem item = menu.addItem(component, e -> {});
            if (ariaLabel != null) {
                item.setAriaLabel(ariaLabel);
            }
            Text text = new Text(label != null ? label : "");
            if (label != null) {
                item.add(text);
            }
            return new MenuItemComponent(item, text);
        }

        @SuppressWarnings("unused") // kept for future use
        private static Component createIcon(String name) {
            Image image = new Image("icons/" + name + ".png", name);
            image.setMaxWidth("25px");
            return image;
        }

        public static com.vaadin.flow.component.icon.Icon createPrimaryIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            i.addClassName("icon-size-small");
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createSecondaryIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            i.addClassName("icon-size-large");
            setTextColor("color-text-secondary", i);
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createTertiaryIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            setTextColor("color-text-tertiary", i);
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createDisabledIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            setTextColor("color-text-disabled", i);
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createSuccessIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            setTextColor("color-text-success", i);
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createErrorIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            setTextColor("color-text-error", i);
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createSmallIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            i.addClassName("icon-size-small");
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createLargeIcon(VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            i.addClassName("icon-size-large");
            return i;
        }

        public static com.vaadin.flow.component.icon.Icon createIcon(String iconSize, String color,
                                                                     VaadinIcon icon) {
            com.vaadin.flow.component.icon.Icon i = new com.vaadin.flow.component.icon.Icon(icon);
            i.addClassNames(iconSize, color);
            setTextColor(color, i);
            return i;
        }

        @SuppressWarnings("PMD.UnnecessaryFullyQualifiedName")
        public static MenuItem createIconItem(HasMenuItems menu, VaadinIcon iconName, String label, String ariaLabel,
                                              boolean isChild) {
            com.vaadin.flow.component.icon.Icon icon = iconName.create();
            MenuItem item = menu.addItem(icon, (ComponentEventListener<ClickEvent<MenuItem>>) null);
            item.setAriaLabel(ariaLabel);

            if (label != null) {
                item.add(new Text(label));
            }
            return item;
        }

        public static MenuItem createIconItem(HasMenuItems menu, VaadinIcon iconName, String label, String ariaLabel,
                                              ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
            com.vaadin.flow.component.icon.Icon icon = new com.vaadin.flow.component.icon.Icon(iconName);
            icon.addClassName("icon-size-small");
            MenuItem item = menu.addItem(icon, clickListener);
            item.setAriaLabel(ariaLabel);

            if (label != null) {
                item.add(new Text(label));
            }

            return item;
        }

        public static com.vaadin.flow.component.icon.Icon createTrashIcon() {
            return createIcon("icon-size-small", "color-text-error", VaadinIcon.TRASH);
        }

        public static com.vaadin.flow.component.icon.Icon createEditIcon() {
            return createIcon("icon-size-small", "color-text-primary", VaadinIcon.EDIT);
        }

        public static com.vaadin.flow.component.icon.Icon createCloseIcon() {
            final com.vaadin.flow.component.icon.Icon closeIcon = VaadinIcon.CLOSE.create();
            closeIcon.addClassName("icon-size-small");
            closeIcon.addClassName("color-text-primary");
            return closeIcon;
        }

        private static com.vaadin.flow.component.icon.Icon createIconBadge(VaadinIcon vaadinIcon, String ariaLabel, String theme) {
            com.vaadin.flow.component.icon.Icon icon = vaadinIcon.create();
            icon.addClassName("padding-xsmall");
            // Accessible label
            icon.getElement().setAttribute("aria-label", ariaLabel);
            // Tooltip
            icon.getElement().setAttribute("title", ariaLabel);
            icon.getElement().getThemeList().add(theme);
            return icon;
        }

        public static com.vaadin.flow.component.icon.Icon createStatusIcon(String status) {
            boolean isAvailable = "Available".equals(status);
            com.vaadin.flow.component.icon.Icon icon;
            if (isAvailable) {
                icon = VaadinIcon.CHECK.create();
                icon.getElement().getThemeList().add("badge success");
            } else {
                icon = VaadinIcon.CLOSE.create();
                icon.getElement().getThemeList().add("badge error");
            }
            icon.addClassName("padding-xsmall");
            return icon;
        }

        public static com.vaadin.flow.component.icon.Icon createIcon(VaadinIcon vaadinIcon) {
            com.vaadin.flow.component.icon.Icon icon = vaadinIcon.create();
            icon.addClassName("color-text-primary");
            icon.setSize("20px");
            return icon;
        }

        public static HorizontalLayout createIconMenuItem(VaadinIcon vaadinIcon, String text) {

            com.vaadin.flow.component.icon.Icon icon = new com.vaadin.flow.component.icon.Icon(vaadinIcon);
            icon.addClassName("color-text-primary");
            icon.setSize("15px");

            HorizontalLayout layout = new HorizontalLayout();
            layout.setWidthFull();
            layout.setSpacing(true);
            layout.setPadding(false);
            layout.setAlignItems(FlexComponent.Alignment.CENTER);
            layout.add(icon);
            layout.add(new Text(text));
            return layout;
        }

        public static MenuItem createIconItem(MenuBar menu, VaadinIcon iconName,
                                                  String ariaLabel) {
            com.vaadin.flow.component.icon.Icon icon = new com.vaadin.flow.component.icon.Icon(iconName);
            MenuItem item = menu.addItem(icon);
            item.setAriaLabel(ariaLabel);

            return item;
        }
    }

    public static String translate(String fallback, String code, Object... arguments) {
        String message = LocalizationProvider.localize(fallback, code, arguments);
        return arguments.length == 0 || !message.contains("{") ? message : MessageFormat.format(message, arguments);
    }

    public static Alert.Variant badgeVariant(Highlight.AccentColor accent) {
        if (accent == null) {
            return Alert.Variant.DEFAULT;
        }
        return switch (accent) {
            case SUCCESS -> Alert.Variant.SUCCESS;
            case WARNING -> Alert.Variant.WARNING;
            case ERROR -> Alert.Variant.DESTRUCTIVE;
            case INFO -> Alert.Variant.INFO;
            default -> Alert.Variant.DEFAULT;
        };
    }

}
