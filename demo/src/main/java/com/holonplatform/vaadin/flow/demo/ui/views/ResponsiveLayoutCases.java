package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.support.ColSpan;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.internal.utility.JustifyContent;
import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.IconBadge;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv.GridEntry;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.HighlightBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Real-world responsive layout cases shared by {@link ResponsiveLayoutsDemoView} (which shows each
 * case in phone / tablet / desktop frames) and {@link ResponsiveLayoutsPreviewView} (the standalone
 * page loaded inside each frame, so real viewport media queries apply).
 */
final class ResponsiveLayoutCases {

    record Case(String id, String title, String description, String code,
            Function<ProductService, Component> factory) {
    }

    private static Function<ProductService, Component> plain(Supplier<Component> supplier) {
        return service -> supplier.get();
    }

    static final List<Case> ALL = List.of(
            new Case("users-stats", "Admin stats row (statRow + wideLast)",
                    "Four counters wrap by available width; leftovers on the last row stretch, so there are "
                            + "never empty cells. The 'Seats used' tile is a full row below desktop and sits "
                            + "inline with the others from desktop upwards.",
                    """
                            Responsive.statRow(users, active, invited, deactivated)
                                    .wideLast(seats)
                                    .build();
                            // fluid: flex-wrap, children flex: 1 1 180px
                            // seats: fluid-wide lg:fluid-auto
                            """,
                    plain(ResponsiveLayoutCases::usersStats)),
            new Case("dashboard", "Dashboard (grid + asymmetric split)",
                    "Stacked on phone and tablet; 8/12 main + 4/12 sidebar from desktop. "
                            + "KPI row on top is a fluid statRow.",
                    """
                            Responsive.grid().columns(1, 1, 12)
                                    .add(GridEntry.of(main).base(ColSpan.COL_FULL).desktop(ColSpan.COL_8),
                                         GridEntry.of(side).base(ColSpan.COL_FULL).desktop(ColSpan.COL_4))
                                    .build();
                            // main: col-span-full lg:col-span-8
                            """,
                    plain(ResponsiveLayoutCases::dashboard)),
            new Case("product-gallery", "Product gallery (fluid, minCardWidth)",
                    "Seven cards, no breakpoints: each keeps at least 220px and the last row stretches "
                            + "instead of leaving a gap.",
                    """
                            Responsive.fluid().minCardWidth(220).gapM()
                                    .add(cards)
                                    .build();
                            """,
                    plain(ResponsiveLayoutCases::productGallery)),
            new Case("profile-form", "Profile form (columns + multi-breakpoint spans)",
                    "1 column on phone, 2 on tablet, 3 on desktop. Six fields fill both the 2- and 3-column "
                            + "grids evenly; Address spans a full row from tablet up and notes always take the "
                            + "full row.",
                    """
                            Responsive.grid().columns(1, 2, 3)
                                    .add(firstName, lastName, email, phone, city, country)
                                    .add(GridEntry.of(address)
                                            .span(ViewMode.TABLET, ColSpan.COL_2)
                                            .span(ViewMode.DESKTOP, ColSpan.COL_3))
                                    .add(GridEntry.of(notes).base(ColSpan.COL_FULL))
                                    .build();
                            """,
                    plain(ResponsiveLayoutCases::profileForm)),
            new Case("feature-mosaic", "Feature mosaic (different span per breakpoint)",
                    "2 → 4 → 6 columns. Each tile gets its own span per breakpoint so the grid is "
                            + "always completely filled.",
                    """
                            Responsive.grid().columns(2, 4, 6)
                                    .add(GridEntry.of(a).base(ColSpan.COL_2).span(ViewMode.TABLET, 2)
                                                        .span(ViewMode.DESKTOP, 4),
                                         GridEntry.of(b).span(ViewMode.TABLET, 2).span(ViewMode.DESKTOP, 2),
                                         GridEntry.of(c).span(ViewMode.DESKTOP, 2),
                                         GridEntry.of(d).span(ViewMode.DESKTOP, 2),
                                         GridEntry.of(e).span(ViewMode.TABLET, 2).span(ViewMode.DESKTOP, 2))
                                    .build();
                            """,
                    plain(ResponsiveLayoutCases::featureMosaic)),
            new Case("grid-cards", "Grid ↔ cards (one ListingBundle)",
                    "A single Grid: normal columns from tablet up, and a card-style column on phones "
                            + "(mobileViewColumn). One data provider, nothing hidden, no extra DOM.",
                    """
                            Components.listing(Product.class)
                                    .columns("name", "category", "price", "active")   // desktop
                                    .mobileViewHeader(header)                          // phone
                                    .mobileViewColumn(Components.<Product>mobileGridColumnLit()
                                            .withAvatarAsPrimary(Product::getName)
                                            .withSecondaryText(Product::getCategory)
                                            .withTertiaryText(p -> String.valueOf(p.getPrice()))
                                            .build())
                                    .fetch(service::fetch)
                                    .build();
                            Responsive.cardsOnMobile(bundle.listing(), wrapper);
                            """,
                    ResponsiveLayoutCases::gridCards));

    private ResponsiveLayoutCases() {
    }

    static Optional<Case> find(String id) {
        return ALL.stream().filter(c -> c.id().equals(id)).findFirst();
    }

    // ── Cases ─────────────────────────────────────────────────────────────────

    private static Component usersStats() {
        return Responsive.statRow(
                        stat("Users", "2", "2 total", LucideIcon.USER, null, null),
                        stat("Active", "1", "Can sign in", LucideIcon.CHECK_CIRCLE, Alert.Variant.SUCCESS,
                                AccentColor.SUCCESS),
                        stat("Invited", "1", "Waiting to accept", LucideIcon.MAIL, null, null),
                        stat("Deactivated", "0", "Cannot sign in", LucideIcon.BAN, null, null))
                .wideLast(stat("Seats used", "2 / 3", "Active and invited users", LucideIcon.USERS, null, null))
                .build();
    }

    private static Component dashboard() {
        Component kpis = Responsive.statRow(
                stat("Revenue", "$28,340", "↑ 8.1% vs last month", LucideIcon.DOLLAR_SIGN, null, null),
                stat("Orders", "1,364", "↑ 3% vs last week", LucideIcon.SHOPPING_CART, null, null),
                stat("Refunds", "12", "↓ 2.4% vs last week", LucideIcon.REFRESH_CW, null, null)).build();

        Component main = panel("Sales over time", "Main content: chart or main listing goes here.", 220);
        Component side = panel("Recent activity", "Sidebar: activity feed, quick actions.", 220);

        Div wrapper = new Div();
        wrapper.addClassNames(CssClasses.CLASS_FLEX, CssClasses.CLASS_FLEX_COL, CssClasses.CLASS_GAP_M);
        wrapper.add(kpis, Responsive.grid().gapM().columns(1, 1, 12)
                .add(GridEntry.of(main).base(ColSpan.COL_FULL).desktop(ColSpan.COL_8),
                        GridEntry.of(side).base(ColSpan.COL_FULL).desktop(ColSpan.COL_4))
                .build());
        return wrapper;
    }

    private static Component productGallery() {
        ResponsiveDiv.FluidBuilder gallery = Responsive.fluid().minCardWidth(220).gapM();
        String[] names = { "Desk lamp", "Notebook", "Headphones", "Backpack", "Water bottle", "Keyboard", "Mouse" };
        for (String name : names) {
            gallery.add(productCard(name));
        }
        return gallery.build();
    }

    private static Component profileForm() {
        return Responsive.grid().gapM().columns(1, 2, 3)
                .add(field("First name"), field("Last name"), field("Email"), field("Phone"), field("City"),
                        field("Country"))
                .add(GridEntry.of(field("Address"))
                        .span(ViewMode.TABLET, ColSpan.COL_2)
                        .span(ViewMode.DESKTOP, ColSpan.COL_3))
                .add(GridEntry.of(notes()).base(ColSpan.COL_FULL))
                .build();
    }

    private static Component featureMosaic() {
        return Responsive.grid().gapM().columns(2, 4, 6)
                .add(GridEntry.of(tile("A — headline")).base(ColSpan.COL_2)
                                .span(ViewMode.TABLET, ColSpan.COL_2).span(ViewMode.DESKTOP, ColSpan.COL_4),
                        GridEntry.of(tile("B")).span(ViewMode.TABLET, ColSpan.COL_2)
                                .span(ViewMode.DESKTOP, ColSpan.COL_2),
                        GridEntry.of(tile("C")).span(ViewMode.DESKTOP, ColSpan.COL_2),
                        GridEntry.of(tile("D")).span(ViewMode.DESKTOP, ColSpan.COL_2),
                        GridEntry.of(tile("E")).span(ViewMode.TABLET, ColSpan.COL_2)
                                .span(ViewMode.DESKTOP, ColSpan.COL_2))
                .build();
    }

    private static Component gridCards(ProductService service) {
        ListingBundle<Product> bundle = Components.listing(Product.class)
                .columns("name", "category", "price", "active")
                .mobileViewHeader(Components.layout().horizontal().justifyContent(JustifyContent.BETWEEN)
                        .add(new Span("Product Name"), new Span("Price"))
                        .build())
                .mobileViewColumn(Components.<Product>mobileGridColumnLit()
                        .flexDirection(FlexDirection.ROW)
                        .withAvatarAsPrimary(Product::getName)
                        .withSecondaryText(Product::getCategory)
                        .withTertiaryText(p -> String.valueOf(p.getPrice()))
                        .build())
                .pageSizes(10, 25)
                .defaultPageSize(10)
                .search("Search products...")
                .fetch((query, text, filter, sort) ->
                        service.fetch(query.getOffset(), query.getLimit(), text, filter, sort))
                .build();
        Div wrapper = new Div();
        wrapper.addClassNames(CssClasses.CLASS_FLEX, CssClasses.CLASS_FLEX_COL, CssClasses.CLASS_GAP_M);
        for (Component part : new Component[] { bundle.header(), bundle.toolbar(), bundle.grid(), bundle.footer() }) {
            if (part != null) {
                wrapper.add(part);
            }
        }
        // cards on phones, regular columns otherwise: same grid, only column visibility changes
        Responsive.cardsOnMobile(bundle.listing(), wrapper);
        return wrapper;
    }

    // ── Building blocks ───────────────────────────────────────────────────────

    private static Component stat(String heading, String value, String detail, LucideIcon icon,
            Alert.Variant variant, AccentColor accent) {
        HighlightBuilder b = Highlight.builder(heading, value)
                .prefix(variant == null ? IconBadge.builder(icon.create()).build()
                        : IconBadge.builder(icon.create(), variant).build())
                .details(new Span(detail));
        if (accent != null) {
            b.accentColor(accent);
        }
        return b.build();
    }

    private static Component panel(String title, String text, int minHeight) {
        Div d = new Div(new H4(title), new Paragraph(text));
        d.addClassName(CssClasses.CLASS_RL_PANEL);
        d.getStyle().set("min-height", minHeight + "px");
        return d;
    }

    private static Component productCard(String name) {
        Div d = new Div(LucideIcon.IMAGE.create(), new Span(name));
        d.addClassName(CssClasses.CLASS_RL_PRODUCT);
        return d;
    }

    private static Component field(String label) {
        TextField f = new TextField(label);
        f.setWidthFull();
        return f;
    }

    private static Component notes() {
        TextArea a = new TextArea("Notes");
        a.setWidthFull();
        return a;
    }

    private static Component tile(String text) {
        Div d = new Div(new Span(text));
        d.addClassName(CssClasses.CLASS_RL_TILE);
        return d;
    }
}
