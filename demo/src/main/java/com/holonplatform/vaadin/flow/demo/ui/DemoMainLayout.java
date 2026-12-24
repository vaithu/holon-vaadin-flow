package com.holonplatform.vaadin.flow.demo.ui;

import com.holonplatform.vaadin.flow.components.AppearanceMenu;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.LanguageSelector;
import com.holonplatform.vaadin.flow.demo.ui.views.*;
import com.holonplatform.vaadin.flow.demo.itemgroups.ItemGroupsView;
import com.iyensoft.vaadin.flow.components.SideNavModel;
import com.iyensoft.vaadin.flow.enums.MaterialAppBarVariant;
import com.iyensoft.vaadin.flow.utils.responsive.MobileNative;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextField;
import org.vaadin.lineawesome.LineAwesomeIcon;

import java.util.Locale;

/**
 * Root application layout -- shared by every demo view.
 *
 * <p>The shell uses Aura's default component styling for the drawer and navbar.
 *
 * <p><b>Why the brand lives inside the nav wrapper.</b> {@code menu.css} makes
 * {@code vaadin-app-layout::part(drawer)} a bare transparent box and lets
 * {@code .sidenav-host} paint the whole surface, so there is exactly one surface owner and
 * a dark theme can never show a light strip. A brand block added to the drawer as a
 * sibling of the wrapper would therefore sit on transparency (and push the 100%-height
 * host out of view). It is prepended to the wrapper instead, so it is painted by the
 * theme and scrolls/collapses with the rest of the nav.
 */
public final class DemoMainLayout extends AppLayout {

    /**
     * The navigation menu, declared once as data and shared by every UI: the browser renders it (see
     * {@link com.iyensoft.vaadin.flow.components.AppSideNav}), so the server holds no component per entry.
     */
    private static final SideNavModel MENU = SideNavModel.builder()
                .group("Layout & Structure", "icons/nav/layout.svg", g -> g
                        .item("Layout",        LayoutDemoView.class,            LucideIcon.LAYOUT_GRID)
                        .item("SplitLayout",   SplitLayoutDemoView.class,       LucideIcon.SPLIT)
                        .item("Sheet",         SheetDemoView.class,             LucideIcon.CLIPBOARD)
                        .item("Scroller",      ScrollerDemoView.class,          LucideIcon.MOVE_VERTICAL)
                        .item("RowBuilder",    RowColumnBuilderDemoView.class,  LucideIcon.LAYOUT_GRID)
                        .item("VaadinLayouts", VaadinLayoutsDemoView.class,     LucideIcon.BOXES)
                        .item("Div",           DivDemoView.class,               LucideIcon.CHEVRON_RIGHT)
                        )
                .group("Responsive", "icons/nav/smartphone.svg", g -> g
                        .item("ResponsiveDiv",     ResponsiveDivDemoView.class,     LucideIcon.MOVE_VERTICAL)
                        .item("ResponsiveDivSlot", ResponsiveDivSlotDemoView.class, LucideIcon.MOVE_VERTICAL)
                        .item("Responsive Layouts", ResponsiveLayoutsDemoView.class, LucideIcon.MOVE_HORIZONTAL)
                        .item("ViewMode",          ViewModeDemoView.class,          LucideIcon.MONITOR)
                        .item("ViewModeContext",   ViewModeContextDemoView.class,   LucideIcon.LINK)
                        .item("Native Look",       NativeLookDemoView.class,        LucideIcon.SMARTPHONE)
                        .item("Customers Mobile",  CustomersMobileDemoView.class,   LucideIcon.USERS)
                        .item("CRM Customers",     CustomersListView.class,         LucideIcon.BRIEFCASE)
                        .item("CRM Quotations",    QuotationsListView.class,        LucideIcon.FILE_TEXT)
                        .item("RFQ (sheet)",       RfqListView.class,               LucideIcon.CIRCLE_QUESTION_MARK)
                        .item("Vehicles (page)",   VehicleListView.class,           LucideIcon.CAR)
                        .item("Drivers (sheet)",   DriverListView.class,            LucideIcon.CONTACT)
                        .item("Timesheets",        TimesheetsListView.class,        LucideIcon.CLOCK)
                        .item("Contacts (sheet)",  com.holonplatform.vaadin.flow.demo.ui.formmode.ContactsListView.class, LucideIcon.USER)
                        .item("Employees (page)",  com.holonplatform.vaadin.flow.demo.ui.formmode.EmployeesListView.class, LucideIcon.USERS)
                        .item("Payroll",           PayrollListView.class,           LucideIcon.WALLET)
                        .item("Sales Invoices",    SalesInvoicesListView.class,     LucideIcon.RECEIPT)
                        .item("Payvora Payments",  PayvoraPaymentsView.class,       LucideIcon.CREDIT_CARD)
                        .item("Sales Orders", SalesOrdersListView.class, LucideIcon.SHOPPING_CART)
                        .item("Suppliers", SuppliersListView.class, LucideIcon.TRUCK)
                        .item("Invoices", InvoicesListView.class, LucideIcon.RECEIPT)
                        .item("Balance Sheet", BalanceSheetReportView.class, LucideIcon.BOOK)
                        .item("Item groups", ItemGroupsView.class, LucideIcon.LIST)
                        .item("Jewellery shop", com.holonplatform.vaadin.flow.demo.jewellery.JewelleryInventoryView.class, LucideIcon.STORE)
                        )
                .group("Navigation", "icons/nav/menu.svg", g -> g
                        .item("AppShellLayout",   AppShellLayoutDemoView.class,   LucideIcon.MONITOR)
                        .item("Breadcrumb",       BreadcrumbDemoView.class,       LucideIcon.ARROW_RIGHT)
                        .item("SideNav",          SideNavDemoView.class,          LucideIcon.MENU)
                        .item("Pagination",       PaginationDemoView.class,       LucideIcon.ELLIPSIS)
                        .item("PageSizeSelector", PageSizeSelectorDemoView.class, LucideIcon.LIST)
                        )
                .group("Tabs & Steppers", "icons/nav/folder.svg", g -> g
                        .item("Tab",             TabsDemoView.class,            LucideIcon.FOLDER)
                        .item("LazyTabs",        LazyTabsDemoView.class,        LucideIcon.FOLDER)
                        .item("TabSheet",        TabSheetDemoView.class,        LucideIcon.FILE)
                        .item("FlowStepper",     FlowStepperDemoView.class,     LucideIcon.LOADER_CIRCLE)
                        .item("TimelineStepper", TimelineStepperDemoView.class, LucideIcon.CLOCK)
                        )
                .group("Data & Listings", "icons/nav/table.svg", g -> g
                        .item("Product CRUD (JPA)",      ProductCrudDemoView.class,         LucideIcon.DATABASE)
                        .item("BeanListing",             BeanListingDemoView.class,         LucideIcon.TABLE)
                        .item("ItemListing Matrix",      ItemListingMatrixDemoView.class,   LucideIcon.TABLE)
                        .item("PropertyListing",         PropertyListingDemoView.class,     LucideIcon.TABLE)
                        .item("KanbanBoard",             KanbanBoardDemoView.class,         LucideIcon.LIST_CHECKS)
                        .item("PawnItemGrid",            PawnItemGridDemoView.class,        LucideIcon.BANKNOTE)
                        .item("ListingBundle",           ListingBundleDemoView.class,       LucideIcon.DATABASE)
                        .item("Threshold breakdowns",    ThresholdBreakdownListingDemoView.class, LucideIcon.BAR_CHART)
                        .item("FilterPanel",             FilterPanelDemoView.class,         LucideIcon.FILTER)
                        .item("Chart of Accounts",       ChartOfAccountsDemoView.class,     LucideIcon.BOOK)
                        .item("MasterDetail (Products)", MasterDetailDemoV2.class,          LucideIcon.SPLIT)
                        .item("MasterDetail (Customer 360)", CustomerMasterDetailMaterialView.class, LucideIcon.BUILDING)
                        .item("MasterDetail (Bills AP)", BillsMasterDetailView.class,       LucideIcon.FILE_TEXT)
                        .item("MasterDetail (Orders)",   OrdersMasterDetailView.class,      LucideIcon.SHOPPING_CART)
                        )
                .group("Forms & Input", "icons/nav/edit.svg", g -> g
                        .item("EntityFormPanel",   EntityFormPanelDemoView.class,          LucideIcon.FORM)
                        .item("Wizard (Desktop)",  WizardDesktopDemoView.class,            LucideIcon.USER)
                        .item("Wizard (Mobile)",   WizardMobileDemoView.class,             LucideIcon.SMARTPHONE)
                        .item("New Customer (CRM)", NewCustomerDemoView.class,             LucideIcon.BUILDING)
                        .item("BeanInputForm",     BeanInputFormDemoView.class,            LucideIcon.PENCIL)
                        .item("PropertyInputForm", PropertyInputFormDemoView.class,        LucideIcon.PENCIL)
                        .item("CollabFormSupport", CollaborationFormSupportDemoView.class, LucideIcon.USERS)
                        .item("Inputs",            InputsDemoView.class,                   LucideIcon.KEYBOARD)
                        .item("InputGroup",        InputGroupDemoView.class,               LucideIcon.LIST)
                        .item("InputOTP",          InputOTPDemoView.class,                 LucideIcon.LOCK)
                        .item("IntegerField",      IntegerFieldDemoView.class,             LucideIcon.PLUS)
                        .item("NumberField",       NumberFieldDemoView.class,              LucideIcon.HASH)
                        .item("MultiSelect",       MultiSelectDemoView.class,              LucideIcon.CHECK_SQUARE)
                        .item("SingleSelect",      SingleSelectDemoView.class,             LucideIcon.CIRCLE_DOT)
                        .item("Select",            SelectDemoView.class,                   LucideIcon.CHEVRON_DOWN)
                        .item("ValidatableInput",  ValidatableInputDemoView.class,         LucideIcon.CHECK)
                        .item("FormLayout",        FormLayoutDemoView.class,               LucideIcon.FORM)
                        )
                .group("Feedback & Overlay", "icons/nav/bell.svg", g -> g
                        .item("Alert",          AlertDemoView.class,          LucideIcon.TRIANGLE_ALERT)
                        .item("AlertDialog",    AlertDialogDemoView.class,    LucideIcon.CIRCLE_ALERT)
                        .item("AlertModal",     AlertModalDemoView.class,     LucideIcon.CIRCLE_ALERT)
                        .item("Notification",   NotificationDemoView.class,   LucideIcon.BELL)
                        .item("Dialog",         DialogDemoView.class,         LucideIcon.SQUARE)
                        .item("Popover",        PopoverDemoView.class,        LucideIcon.MESSAGE_SQUARE)
                        .item("Tooltip",        TooltipDemoView.class,        LucideIcon.CIRCLE_HELP)
                        .item("Empty",          EmptyDemoView.class,          LucideIcon.INBOX)
                        .item("BulkItemPicker", BulkItemPickerDemoView.class, LucideIcon.PLUS_CIRCLE)
                        )
                .group("Content & Display", "icons/nav/file-text.svg", g -> g
                        .item("Highlight",          HighlightDemoView.class,          LucideIcon.CHART_NO_AXES_COLUMN)
                        .item("KeyValuePairs",      KeyValuePairsDemoView.class,      LucideIcon.LIST)
                        .item("KeyValueList",       KeyValueListDemoView.class,       LucideIcon.LIST)
                        .item("HeroStrip",          HeroStripDemoView.class,          LucideIcon.GRID_2X2)
                        .item("DoubleLabel",        DoubleLabelDemoView.class,        LucideIcon.TYPE)
                        .item("PriceList",          PriceListDemoView.class,          LucideIcon.BANKNOTE)
                        .item("TotalsCard",         TotalsCardDemoView.class,         LucideIcon.FILE_TEXT)
                        .item("ListItem",           ListItemDemoView.class,           LucideIcon.LIST)
                        .item("LitRendererBuilder", LitRendererBuilderDemoView.class, LucideIcon.CODE)
                        .item("MaterialHeader",     MaterialHeaderDemoView.class,     LucideIcon.HEADING)
                        .item("MaterialAppBar",     MaterialAppBarDemoView.class,     LucideIcon.MONITOR)
                        .item("GridToolbar",        GridToolbarDemoView.class,        LucideIcon.TOOLBOX)
                        .item("ComponentView",      ComponentViewDemoView.class,      LucideIcon.EYE)
                        .item("Label",              LabelDemoView.class,              LucideIcon.TYPE)
                        )
                .group("Buttons & Controls", "icons/nav/pointer.svg", g -> g
                        .item("Button",       ButtonDemoView.class,      LucideIcon.MOUSE_POINTER)
                        .item("ButtonGroup",  ButtonGroupDemoView.class, LucideIcon.SLIDERS)
                        .item("NativeButton", NativeButtonDemoView.class,LucideIcon.HAND)
                        .item("ContextMenu",  ContextMenuDemoView.class, LucideIcon.ELLIPSIS_VERTICAL)
                        .item("MenuBar",      MenuBarDemoView.class,     LucideIcon.MENU)
                        .item("TransferList", TransferListDemoView.class,LucideIcon.MOVE)
                        .item("Fab",          FabDemoView.class,         LucideIcon.PLUS_CIRCLE)
                        )
                .group("Rich Components", "icons/nav/line-chart.svg", g -> g
                        .item("ChartJs",  ChartJsDemoView.class,  LucideIcon.LINE_CHART)
                        .item("Quill",    QuillDemoView.class,    LucideIcon.EDIT)
                        .item("Calendar", CalendarDemoView.class, LucideIcon.CALENDAR)
                        .item("BPMN",     BpmnDemoView.class,     LucideIcon.NETWORK)
                        .item("Invoice approval", InvoiceApprovalDemoView.class, LucideIcon.FILE_TEXT)
                        .item("Onboarding", OnboardingDemoView.class, LucideIcon.USER_CHECK)
                        .item("Carousel", CarouselDemoView.class, LucideIcon.IMAGE)
                        .item("LiveChat", LiveChatDemoView.class, LucideIcon.MESSAGE_CIRCLE)
                        .item("AI assistant", AiAssistantDemoView.class, LucideIcon.WAND_SPARKLES)
                        )
                .group("Badges & Indicators", "icons/nav/tag.svg", g -> g
                        .item("Badge",       BadgeDemoView.class,       LucideIcon.TAG)
                        .item("IconBadge",   IconBadgeDemoView.class,   LucideIcon.CIRCLE)
                        .item("Tag",         TagDemoView.class,         LucideIcon.TAGS)
                        .item("StatusBadge", StatusBadgeDemoView.class, LucideIcon.CIRCLE_DOT)
                        .item("ArAgingBar",  ArAgingBarDemoView.class,  LucideIcon.BAR_CHART)
                        .item("Chip",        ChipDemoView.class,        LucideIcon.FILTER)
                        .item("Avatar",      AvatarDemoView.class,      LucideIcon.USER)
                        .item("LucideIcon",  LucideIconDemoView.class,  LucideIcon.STAR)
                        .item("Ribbons",     RibbonDemoView.class,      LucideIcon.BOOKMARK)
                        )
                .group("Containers", "icons/nav/copy.svg", g -> g
                        .item("Card",                     CardDemoView.class,                     LucideIcon.COPY)
                        .item("Panel",                    PanelDemoView.class,                    LucideIcon.COG)
                        .item("MasterDetailConfigurator", MasterDetailConfiguratorDemoView.class, LucideIcon.SPLIT)
                        .item("Details",       DetailsDemoView.class,       LucideIcon.CHEVRON_DOWN)
                        .item("Accordion",     AccordionDemoView.class,     LucideIcon.ALIGN_JUSTIFY)
                        .item("LazyComponent", LazyComponentDemoView.class, LucideIcon.HOURGLASS)
                        .item("Separator",     SeparatorDemoView.class,     LucideIcon.MINUS)
                        .item("Dashboard",     DashboardDemoView.class,     LucideIcon.LAYOUT_DASHBOARD)
                        )
                .group("Patterns", "icons/nav/zap.svg", g -> g
                        .item("ViewComponent", ViewComponentDemoView.class, LucideIcon.NETWORK)
                        .item("Signals",       SignalsDemoView.class,       LucideIcon.BOLT)
                        .item("Sign In",       SignInPageDemoView.class,    LucideIcon.LOG_IN)
                        .item("Sign Up",       SignUpPageDemoView.class,    LucideIcon.USER)
                        .item("Forgot Password", ForgotPasswordPageDemoView.class, LucideIcon.KEY)
                        .item("Reset Password", ResetPasswordPageDemoView.class, LucideIcon.UNLOCK)
                        .item("Two Step Verification", TwoStepVerificationPageDemoView.class, LucideIcon.SHIELD)
                        .item("Access Control Editor", AccessControlEditorDemoView.class, LucideIcon.SHIELD)
                        )
                .build();

    DemoMainLayout() {

        // Mobile behaviour for every view in this shell: global stylesheet, ViewModeContext kept in sync
        // app-wide before any child view builds its content, bottom-navbar marker (addToNavbar(true, ...) below).
        MobileNative.install(this);
//        StyleSheetSupport.require(this,"brand-aura-lime.css");

        // Sidebar nav: one element, rendered in the browser from the shared MENU.
        var nav = Components.appSideNav(MENU)
                .searchable("Filter components")
                .sections()
                .collapsible()

                .footer("v12.0.1 · Pulse Studio");

        // Navbar: MaterialAppBar (Material 3 style), styled by Aura.
        // The search field is placed in the headline (content) slot and the bar
        // is centered (symmetric 1fr / auto / 1fr grid), so the field sits truly
        // in the middle while the remaining actions are pinned flush right.
        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.SEARCH)
                .centered()
                .leading(createRestoreDrawerToggle())
                .headline(createSearchField())
                .build();
        appBar.addToTrailing(
                Components.desktopMenuBarToggle(this, appBar, nav, MENU),
                createNotificationsButton(),
                createLanguagesButton(),
                AppearanceMenu.create(),
                createUserAvatar());

        // Assemble shell manually: navbar (MaterialAppBar) + drawer (themed nav wrapper).
        setPrimarySection(AppLayout.Section.DRAWER);
        // On phones the bottom tab bar replaces the app bar in this navbar (hidden on desktop).
        var tabBar = Components.bottomTabBar()
                .exactTab(LucideIcon.HOME, "Home", IndexView.class)
                .tab(LucideIcon.USERS, "Customers", CustomersListView.class, "crm-customer")
                .tab(LucideIcon.FILE_TEXT, "Quotes", QuotationsListView.class, "quotation")
                .tab(LucideIcon.SHOPPING_CART, "Sales", SalesOrdersListView.class, "sales-order")
                .tab(LucideIcon.BOX, "Orders", OrdersMasterDetailView.class);
        addToNavbar(true, appBar, tabBar);
        addToDrawer(createDrawerHeader(), nav);

    }

    /** Shown in the app bar only while the drawer is closed (CSS in app-shell.css), so it can be reopened. */
    private static Component createRestoreDrawerToggle() {
        var toggle = new DrawerToggle();
        toggle.addClassName("app-bar__drawer-restore");
        return toggle;
    }

    /** Drawer header as on the Aura page: logo, brand name and the drawer toggle, inside the drawer. */
    private static Component createDrawerHeader() {
        var header = new com.vaadin.flow.component.html.Div();
        header.getStyle().set("display", "flex").set("align-items", "center").set("gap", "0.5rem")
                .set("padding", "0.5rem 0.75rem");
        var name = new com.vaadin.flow.component.html.Span("Pulse Studio");
        name.getStyle().set("flex", "1").set("font-weight", "600").set("color",
                "var(--sidebar-brand-fg, var(--sidebar-fg, inherit))");
        var toggle = new DrawerToggle();
        header.add(createNavbarLogo(), name, toggle);
        return header;
    }

    /**
     * Small brand logo for the navbar start slot (20 px).
     *
     * <p>Inherits {@code currentColor} rather than pinning {@code --app-primary-color},
     * so it stays legible on the GRADIENT bar's saturated background.
     */
    @Override
    public void showRouterLayoutContent(com.vaadin.flow.component.HasElement content) {
        super.showRouterLayoutContent(content);
        if (content != null) {
            content.getElement().getClassList().add("aura-surface");
        }
    }

    private static Component createNavbarLogo() {
        var icon = LineAwesomeIcon.CUBES_SOLID.create();
        icon.setSize("20px");
        icon.setColor("currentColor");
        return icon;
    }

    private static Component createSearchField() {
        var search = new TextField();
        search.setPlaceholder("Search docs, components\u2026");
        search.setPrefixComponent(LucideIcon.SEARCH.create());
        search.addClassName("app-bar__search");
        return search;
    }

    private static Component createNotificationsButton() {
        var button = new Button(LucideIcon.BELL.create());
        button.addThemeVariants(ButtonVariant.TERTIARY);
        Components.lazyContextMenu(button, menu -> {
            menu.addItem("\uD83D\uDD14 New release: Vaadin 25.2");
            menu.addItem("\u2705 Build passed -- 847 tests");
            menu.addItem("\uD83D\uDCE6 3 dependencies outdated");
        }).openOnClick();
        return button;
    }

    private static Component createLanguagesButton() {
        return Components.languageButton(
                language -> com.vaadin.flow.component.UI.getCurrent()
                        .setLocale(Locale.forLanguageTag(language)),
                new LanguageSelector.Language("en-US", "\uD83C\uDDFA\uD83C\uDDF8 English (US)"),
                new LanguageSelector.Language("de", "\uD83C\uDDE9\uD83C\uDDEA Deutsch"),
                new LanguageSelector.Language("fr", "\uD83C\uDDEB\uD83C\uDDF7 Fran\u00E7ais"),
                new LanguageSelector.Language("ja", "\uD83C\uDDEF\uD83C\uDDF5 \u65E5\u672C\u8A9E"));
    }

    private static Component createUserAvatar() {
        var avatar = new Avatar("Jane Smith");
        Components.lazyContextMenu(avatar, menu -> {
            menu.addItem("Jane Smith");
            menu.addItem("Profile & settings");
            menu.addItem("Switch workspace");
            menu.addItem("Sign out");
        }).openOnClick();
        return avatar;
    }

}
