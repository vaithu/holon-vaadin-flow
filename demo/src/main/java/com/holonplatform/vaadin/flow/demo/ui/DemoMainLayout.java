package com.holonplatform.vaadin.flow.demo.ui;

import com.holonplatform.vaadin.flow.components.AppearanceMenu;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.iyensoft.vaadin.flow.components.Components;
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
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextField;
import org.vaadin.lineawesome.LineAwesomeIcon;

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
                        .item("Layout",        LayoutDemoView.class,            VaadinIcon.GRID_V)
                        .item("SplitLayout",   SplitLayoutDemoView.class,       VaadinIcon.SPLIT)
                        .item("Sheet",         SheetDemoView.class,             VaadinIcon.CLIPBOARD_TEXT)
                        .item("Scroller",      ScrollerDemoView.class,          VaadinIcon.RESIZE_V)
                        .item("RowBuilder",    RowColumnBuilderDemoView.class,  VaadinIcon.GRID_H)
                        .item("VaadinLayouts", VaadinLayoutsDemoView.class,     VaadinIcon.CUBES)
                        .item("Div",           DivDemoView.class,               VaadinIcon.ANGLE_RIGHT)
                        )
                .group("Responsive", "icons/nav/smartphone.svg", g -> g
                        .item("ResponsiveDiv",     ResponsiveDivDemoView.class,     VaadinIcon.RESIZE_V)
                        .item("ResponsiveDivSlot", ResponsiveDivSlotDemoView.class, VaadinIcon.RESIZE_V)
                        .item("Responsive Layouts", ResponsiveLayoutsDemoView.class, VaadinIcon.RESIZE_H)
                        .item("ViewMode",          ViewModeDemoView.class,          VaadinIcon.DESKTOP)
                        .item("ViewModeContext",   ViewModeContextDemoView.class,   VaadinIcon.CONNECT)
                        .item("Native Look",       NativeLookDemoView.class,        VaadinIcon.MOBILE)
                        .item("Customers Mobile",  CustomersMobileDemoView.class,   VaadinIcon.USERS)
                        .item("CRM Customers",     CustomersListView.class,         VaadinIcon.BRIEFCASE)
                        .item("CRM Quotations",    QuotationsListView.class,        VaadinIcon.FILE_TEXT)
                        .item("RFQ (sheet)",       RfqListView.class,               VaadinIcon.QUESTION_CIRCLE)
                        .item("Vehicles (page)",   VehicleListView.class,           VaadinIcon.CAR)
                        .item("Drivers (sheet)",   DriverListView.class,            VaadinIcon.USER_CARD)
                        .item("Timesheets",        TimesheetsListView.class,        VaadinIcon.CLOCK)
                        .item("Contacts (sheet)",  com.holonplatform.vaadin.flow.demo.ui.formmode.ContactsListView.class, VaadinIcon.USER)
                        .item("Employees (page)",  com.holonplatform.vaadin.flow.demo.ui.formmode.EmployeesListView.class, VaadinIcon.USERS)
                        .item("Payroll",           PayrollListView.class,           VaadinIcon.WALLET)
                        .item("Sales Invoices",    SalesInvoicesListView.class,     VaadinIcon.INVOICE)
                        .item("Payvora Payments",  PayvoraPaymentsView.class,       VaadinIcon.CREDIT_CARD)
                        .item("Sales Orders", SalesOrdersListView.class, VaadinIcon.CART)
                        .item("Suppliers", SuppliersListView.class, VaadinIcon.TRUCK)
                        .item("Invoices", InvoicesListView.class, VaadinIcon.INVOICE)
                        .item("Balance Sheet", BalanceSheetReportView.class, VaadinIcon.BOOK)
                        .item("Item groups", ItemGroupsView.class, VaadinIcon.LIST)
                        .item("Jewellery shop", com.holonplatform.vaadin.flow.demo.jewellery.JewelleryInventoryView.class, VaadinIcon.SHOP)
                        )
                .group("Navigation", "icons/nav/menu.svg", g -> g
                        .item("AppShellLayout",   AppShellLayoutDemoView.class,   VaadinIcon.VIEWPORT)
                        .item("Breadcrumb",       BreadcrumbDemoView.class,       VaadinIcon.ARROW_RIGHT)
                        .item("SideNav",          SideNavDemoView.class,          VaadinIcon.MENU)
                        .item("Pagination",       PaginationDemoView.class,       VaadinIcon.ELLIPSIS_H)
                        .item("PageSizeSelector", PageSizeSelectorDemoView.class, VaadinIcon.LIST)
                        )
                .group("Tabs & Steppers", "icons/nav/folder.svg", g -> g
                        .item("Tab",             TabsDemoView.class,            VaadinIcon.FOLDER)
                        .item("LazyTabs",        LazyTabsDemoView.class,        VaadinIcon.FOLDER)
                        .item("TabSheet",        TabSheetDemoView.class,        VaadinIcon.FILE)
                        .item("FlowStepper",     FlowStepperDemoView.class,     VaadinIcon.PROGRESSBAR)
                        .item("TimelineStepper", TimelineStepperDemoView.class, VaadinIcon.CLOCK)
                        )
                .group("Data & Listings", "icons/nav/table.svg", g -> g
                        .item("Product CRUD (JPA)",      ProductCrudDemoView.class,         VaadinIcon.DATABASE)
                        .item("BeanListing",             BeanListingDemoView.class,         VaadinIcon.TABLE)
                        .item("ItemListing Matrix",      ItemListingMatrixDemoView.class,   VaadinIcon.TABLE)
                        .item("PropertyListing",         PropertyListingDemoView.class,     VaadinIcon.TABLE)
                        .item("KanbanBoard",             KanbanBoardDemoView.class,         VaadinIcon.TASKS)
                        .item("PawnItemGrid",            PawnItemGridDemoView.class,        VaadinIcon.MONEY)
                        .item("ListingBundle",           ListingBundleDemoView.class,       VaadinIcon.DATABASE)
                        .item("Threshold breakdowns",    ThresholdBreakdownListingDemoView.class, VaadinIcon.BAR_CHART)
                        .item("FilterPanel",             FilterPanelDemoView.class,         VaadinIcon.FILTER)
                        .item("Chart of Accounts",       ChartOfAccountsDemoView.class,     VaadinIcon.BOOK)
                        .item("MasterDetail (Products)", MasterDetailDemoV2.class,          VaadinIcon.SPLIT)
                        .item("MasterDetail (Customer 360)", CustomerMasterDetailMaterialView.class, VaadinIcon.OFFICE)
                        .item("MasterDetail (Bills AP)", BillsMasterDetailView.class,       VaadinIcon.FILE_TEXT)
                        .item("MasterDetail (Orders)",   OrdersMasterDetailView.class,      VaadinIcon.CART)
                        )
                .group("Forms & Input", "icons/nav/edit.svg", g -> g
                        .item("EntityFormPanel",   EntityFormPanelDemoView.class,          VaadinIcon.FORM)
                        .item("Wizard (Desktop)",  WizardDesktopDemoView.class,            VaadinIcon.USER)
                        .item("Wizard (Mobile)",   WizardMobileDemoView.class,             VaadinIcon.MOBILE)
                        .item("New Customer (CRM)", NewCustomerDemoView.class,             VaadinIcon.OFFICE)
                        .item("BeanInputForm",     BeanInputFormDemoView.class,            "vaadin:edit")
                        .item("PropertyInputForm", PropertyInputFormDemoView.class,        VaadinIcon.PENCIL)
                        .item("CollabFormSupport", CollaborationFormSupportDemoView.class, VaadinIcon.USERS)
                        .item("Inputs",            InputsDemoView.class,                   VaadinIcon.KEYBOARD)
                        .item("InputGroup",        InputGroupDemoView.class,               VaadinIcon.LIST_UL)
                        .item("InputOTP",          InputOTPDemoView.class,                 VaadinIcon.LOCK)
                        .item("IntegerField",      IntegerFieldDemoView.class,             VaadinIcon.PLUS)
                        .item("NumberField",       NumberFieldDemoView.class,              VaadinIcon.HASH)
                        .item("MultiSelect",       MultiSelectDemoView.class,              VaadinIcon.CHECK_SQUARE)
                        .item("SingleSelect",      SingleSelectDemoView.class,             VaadinIcon.DOT_CIRCLE)
                        .item("Select",            SelectDemoView.class,                   VaadinIcon.ANGLE_DOWN)
                        .item("ValidatableInput",  ValidatableInputDemoView.class,         VaadinIcon.CHECK)
                        .item("FormLayout",        FormLayoutDemoView.class,               VaadinIcon.FORM)
                        )
                .group("Feedback & Overlay", "icons/nav/bell.svg", g -> g
                        .item("Alert",          AlertDemoView.class,          VaadinIcon.WARNING)
                        .item("AlertDialog",    AlertDialogDemoView.class,    VaadinIcon.EXCLAMATION_CIRCLE)
                        .item("AlertModal",     AlertModalDemoView.class,     VaadinIcon.EXCLAMATION)
                        .item("Notification",   NotificationDemoView.class,   VaadinIcon.BELL)
                        .item("Dialog",         DialogDemoView.class,         VaadinIcon.MODAL)
                        .item("Popover",        PopoverDemoView.class,        VaadinIcon.COMMENT)
                        .item("Tooltip",        TooltipDemoView.class,        VaadinIcon.INFO_CIRCLE)
                        .item("Empty",          EmptyDemoView.class,          VaadinIcon.INBOX)
                        .item("BulkItemPicker", BulkItemPickerDemoView.class, VaadinIcon.PLUS_CIRCLE)
                        )
                .group("Content & Display", "icons/nav/file-text.svg", g -> g
                        .item("Highlight",          HighlightDemoView.class,          VaadinIcon.CHART)
                        .item("KeyValuePairs",      KeyValuePairsDemoView.class,      VaadinIcon.LIST)
                        .item("KeyValueList",       KeyValueListDemoView.class,       VaadinIcon.LIST_UL)
                        .item("HeroStrip",          HeroStripDemoView.class,          VaadinIcon.GRID_BIG)
                        .item("DoubleLabel",        DoubleLabelDemoView.class,        VaadinIcon.FONT)
                        .item("PriceList",          PriceListDemoView.class,          VaadinIcon.MONEY)
                        .item("TotalsCard",         TotalsCardDemoView.class,         VaadinIcon.FILE_TEXT)
                        .item("ListItem",           ListItemDemoView.class,           VaadinIcon.LIST_UL)
                        .item("LitRendererBuilder", LitRendererBuilderDemoView.class, VaadinIcon.CODE)
                        .item("MaterialHeader",     MaterialHeaderDemoView.class,     VaadinIcon.HEADER)
                        .item("MaterialAppBar",     MaterialAppBarDemoView.class,     VaadinIcon.VIEWPORT)
                        .item("GridToolbar",        GridToolbarDemoView.class,        VaadinIcon.TOOLBOX)
                        .item("ComponentView",      ComponentViewDemoView.class,      VaadinIcon.EYE)
                        .item("Label",              LabelDemoView.class,              VaadinIcon.FONT)
                        )
                .group("Buttons & Controls", "icons/nav/pointer.svg", g -> g
                        .item("Button",       ButtonDemoView.class,      VaadinIcon.CURSOR)
                        .item("ButtonGroup",  ButtonGroupDemoView.class, VaadinIcon.SLIDERS)
                        .item("NativeButton", NativeButtonDemoView.class,VaadinIcon.HAND)
                        .item("ContextMenu",  ContextMenuDemoView.class, VaadinIcon.ELLIPSIS_V)
                        .item("MenuBar",      MenuBarDemoView.class,     VaadinIcon.MENU)
                        .item("TransferList", TransferListDemoView.class,VaadinIcon.ARROWS)
                        .item("Fab",          FabDemoView.class,         VaadinIcon.PLUS_CIRCLE)
                        )
                .group("Rich Components", "icons/nav/line-chart.svg", g -> g
                        .item("ChartJs",  ChartJsDemoView.class,  VaadinIcon.LINE_CHART)
                        .item("Quill",    QuillDemoView.class,    VaadinIcon.EDIT)
                        .item("Calendar", CalendarDemoView.class, VaadinIcon.CALENDAR)
                        .item("BPMN",     BpmnDemoView.class,     VaadinIcon.SITEMAP)
                        .item("Invoice approval", InvoiceApprovalDemoView.class, VaadinIcon.FILE_TEXT)
                        .item("Onboarding", OnboardingDemoView.class, VaadinIcon.USER_CHECK)
                        .item("Carousel", CarouselDemoView.class, VaadinIcon.PICTURE)
                        .item("LiveChat", LiveChatDemoView.class, VaadinIcon.CHAT)
                        .item("AI assistant", AiAssistantDemoView.class, VaadinIcon.MAGIC)
                        )
                .group("Badges & Indicators", "icons/nav/tag.svg", g -> g
                        .item("Badge",       BadgeDemoView.class,       VaadinIcon.TAG)
                        .item("IconBadge",   IconBadgeDemoView.class,   VaadinIcon.CIRCLE)
                        .item("Tag",         TagDemoView.class,         VaadinIcon.TAGS)
                        .item("StatusBadge", StatusBadgeDemoView.class, VaadinIcon.DOT_CIRCLE)
                        .item("ArAgingBar",  ArAgingBarDemoView.class,  VaadinIcon.BAR_CHART)
                        .item("Chip",        ChipDemoView.class,        VaadinIcon.FILTER)
                        .item("Avatar",      AvatarDemoView.class,      VaadinIcon.USER)
                        .item("VaadinIcon",  VaadinIconDemoView.class,  VaadinIcon.STAR)
                        .item("Ribbons",     RibbonDemoView.class,      VaadinIcon.BOOKMARK)
                        )
                .group("Containers", "icons/nav/copy.svg", g -> g
                        .item("Card",                     CardDemoView.class,                     VaadinIcon.COPY)
                        .item("Panel",                    PanelDemoView.class,                    VaadinIcon.COG)
                        .item("MasterDetailConfigurator", MasterDetailConfiguratorDemoView.class, VaadinIcon.SPLIT)
                        .item("Details",       DetailsDemoView.class,       VaadinIcon.ANGLE_DOWN)
                        .item("Accordion",     AccordionDemoView.class,     VaadinIcon.ALIGN_JUSTIFY)
                        .item("LazyComponent", LazyComponentDemoView.class, VaadinIcon.HOURGLASS)
                        .item("Separator",     SeparatorDemoView.class,     VaadinIcon.MINUS)
                        .item("Dashboard",     DashboardDemoView.class,     VaadinIcon.DASHBOARD)
                        )
                .group("Patterns", "icons/nav/zap.svg", g -> g
                        .item("ViewComponent", ViewComponentDemoView.class, VaadinIcon.SITEMAP)
                        .item("Signals",       SignalsDemoView.class,       VaadinIcon.BOLT)
                        .item("Sign In",       SignInPageDemoView.class,    VaadinIcon.SIGN_IN)
                        .item("Sign Up",       SignUpPageDemoView.class,    VaadinIcon.USER)
                        .item("Forgot Password", ForgotPasswordPageDemoView.class, VaadinIcon.KEY)
                        .item("Reset Password", ResetPasswordPageDemoView.class, VaadinIcon.UNLOCK)
                        .item("Two Step Verification", TwoStepVerificationPageDemoView.class, VaadinIcon.SHIELD)
                        .item("Access Control Editor", AccessControlEditorDemoView.class, VaadinIcon.SHIELD)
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
                .exactTab(VaadinIcon.HOME, "Home", IndexView.class)
                .tab(VaadinIcon.USERS, "Customers", CustomersListView.class, "crm-customer")
                .tab(VaadinIcon.FILE_TEXT, "Quotes", QuotationsListView.class, "quotation")
                .tab(VaadinIcon.CART, "Sales", SalesOrdersListView.class, "sales-order")
                .tab(VaadinIcon.CUBE, "Orders", OrdersMasterDetailView.class);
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
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.addClassName("app-bar__search");
        return search;
    }

    private static Component createNotificationsButton() {
        var button = new Button(VaadinIcon.BELL.create());
        button.addThemeVariants(ButtonVariant.TERTIARY);
        Components.lazyContextMenu(button, menu -> {
            menu.addItem("\uD83D\uDD14 New release: Vaadin 25.2");
            menu.addItem("\u2705 Build passed -- 847 tests");
            menu.addItem("\uD83D\uDCE6 3 dependencies outdated");
        }).openOnClick();
        return button;
    }

    private static Component createLanguagesButton() {
        var button = new Button(VaadinIcon.GLOBE.create());
        button.addThemeVariants(ButtonVariant.TERTIARY);
        Components.lazyContextMenu(button, menu -> {
            menu.addItem("\uD83C\uDDFA\uD83C\uDDF8 English (US)");
            menu.addItem("\uD83C\uDDE9\uD83C\uDDEA Deutsch");
            menu.addItem("\uD83C\uDDEB\uD83C\uDDF7 Fran\u00E7ais");
            menu.addItem("\uD83C\uDDEF\uD83C\uDDF5 \u65E5\u672C\u8A9E");
        }).openOnClick();
        return button;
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
