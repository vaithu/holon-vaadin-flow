package com.holonplatform.vaadin.flow.demo.itemgroups;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.Map;
import java.util.List;
import java.math.BigDecimal;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.support.ColSpan;
import com.holonplatform.vaadin.flow.demo.itemgroups.ItemGroupDemoData.Group;
import com.holonplatform.vaadin.flow.demo.itemgroups.ItemGroupDemoData.Detail;
import com.holonplatform.vaadin.flow.demo.itemgroups.ItemGroupDemoData.Vendor;
import com.holonplatform.vaadin.flow.demo.itemgroups.ItemGroupDemoData.Sku;
import com.holonplatform.vaadin.flow.demo.itemgroups.ItemGroupDemoData.Tier;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.ComponentView;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv.GridEntry;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;

/**
 * Existing Holon components around a Vaadin TreeGrid; no separate phone component tree.
 * The master-detail selection signal updates the already-built detail, including cached tabs.
 */
@Route(value = "item-groups", layout = DemoMainLayout.class)
@PageTitle("Item groups - Inventory")
@StyleSheet("context://item-groups-demo.css")
public final class ItemGroupsView extends ComponentView implements BeforeEnterObserver {

    private static final Map<String, AccentColor> STATUS_TONES = Map.of(
            "Active", AccentColor.SUCCESS, "Low stock", AccentColor.WARNING, "Bundle", AccentColor.INFO);

    private final ValueSignal<String> kind = new ValueSignal<>("All");
    private final ValueSignal<Boolean> alphabetical = new ValueSignal<>(false);
    private final MasterDetailLayout<Group> layout;
    private final Signal<Group> selected;
    private final Signal<Detail> snapshot;

    public ItemGroupsView() {
        var mode = ViewModeContext.getCurrent();
        addClassName(CssClasses.CLASS_ITEM_GROUPS_DEMO);
        var filters = Components.chipGroup()
                .addChip("All", true).addChip("Sellable").addChip("Raw").addChip("Service").addChip("Bundle")
                .onSelect(e -> kind.set(e.getLabel()));
        filters.addClassName(CssClasses.CLASS_ITEM_GROUPS_FILTERS);

        var sort = Components.button().text(message("Sort", "sort")).secondary()
                .onClick(e -> alphabetical.set(!alphabetical.peek())).build();
        sort.getElement().bindAttribute("aria-pressed", alphabetical.map(String::valueOf));
        var actions = Components.layout().horizontal().spacing()
                .add(disabledAction("＋ Add group", "addGroup", true), sort)
                .styleName(CssClasses.CLASS_ITEM_GROUPS_ACTIONS).build();

        layout = Components.masterDetail(Group.class)
                .viewMode(mode)
                .withUrlSync(Group::id, ItemGroupDemoData::find)
                .withInitialItem(() -> java.util.Optional.of(ItemGroupDemoData.humidity()))
                .withAutoSelect()
                .master(m -> m
                        .materialHeader(h -> h.variant(MaterialHeader.Variant.SMALL)
                                .headline("Item groups")
                                .subtitle(Components.span().text("12 categories · 168 active SKUs · €8.46M value").build())
                                .details(actions))
                        .content(filters)
                        .tree(new ItemGroupDemoData(kind::peek, alphabetical::peek), t -> t
                                .ariaLabel("Item groups")
                                .label(g -> (g.parentId() == null ? g.icon() + " " : "") + g.name())
                                .trailing(g -> g.parentId() == null
                                        ? Components.statusBadge(String.valueOf(g.count()))
                                        : Components.span().text(String.valueOf(g.count())).build(), "80px")
                                .expanded(List.of(ItemGroupDemoData.find("sensors").orElseThrow(),
                                        ItemGroupDemoData.find("controllers").orElseThrow()))
                                .refreshOn(kind, g -> ItemGroupDemoData.matches(g, kind.peek()))
                                .refreshOn(alphabetical)))
                .build();
        selected = layout.selectionSignal();
        snapshot = Signal.cached(selected.map(ItemGroupDemoData::details));
        var active = statusBadge("Active");
        active.bindVisible(snapshot.map(d -> d.status() != null));
        Signal.effect(active, () -> {
            String status = snapshot.get().status();
            active.setText(status == null ? "" : status);
            AccentColor tone = status == null ? null : STATUS_TONES.get(status);
            active.setVariant(tone == null ? StatusBadge.Variant.DEFAULT : StatusBadge.Variant.valueOf(tone.name()));
        });

        // Configure the existing layout after obtaining its selection signal, not a second selection state.
        MasterDetailConfigurator.configure(layout, Group.class)
                .viewMode(mode)
                .withMobileDetail()
                .detail(d -> d
                        .materialHeader(h -> h.variant(MaterialHeader.Variant.SMALL)
                                .breadcrumb(text(g -> "Inventory › Item groups"
                                        + (g == null ? "" : " › " + snapshot.peek().parent() + " › " + g.title())))
                                .media(text(g -> g == null ? "" : g.icon()))
                                .headline(text(g -> g == null ? "Select a group" : g.title()))
                                .tags(text(g -> g == null ? "" : g.count() + " SKUs"), active)
                                .subtitle(detailText(Detail::description))
                                .trailing(disabledAction("✎ Edit", "edit", false),
                                        disabledAction("⋯", "more", false)))
                        .content(detail()));

        add(layout);
    }

    private Component detail() {
        var banner = Components.alert(Alert.Variant.INFO)
                .description("")
                .build();
        banner.getDescription().bindText(snapshot.map(d -> d.insight() == null ? "" : "💡 " + d.insight()));
        banner.bindVisible(snapshot.map(d -> d.insight() != null));
        var tabs = Components.lazyTabs().cacheEnabled()
                .withLazyTab(message("Items", "tab.items"), this::items)
                .withLazyTab(message("Pricing", "tab.pricing"), () -> panel("Pricing rules", tiers()))
                .withLazyTab(message("Inventory", "tab.inventory"), this::attributes)
                .withLazyTab(message("Vendors", "tab.vendors"), this::vendors)
                .withLazyTab(message("Documents", "tab.documents"), () -> unavailable("Documents"))
                .withLazyTab(message("Activity", "tab.activity"), () -> unavailable("Activity"));
        return Responsive.flex().column().gapM().styleName(CssClasses.CLASS_ITEM_GROUPS_DETAIL)
                .add(banner, tabs.build(), tabs.getContentContainer()).build();
    }

    private Component items() {
        var stats = Components.heroStrip().responsive().build();
        Signal.effect(stats, () -> {
            Detail d = snapshot.get();
            stats.setCells(List.of(
                    new HeroStrip.Cell("Active SKUs", d.group() == null ? "—" : String.valueOf(d.group().count()),
                            delta(d.summary().skuChange(), " QTD"), false, HeroStrip.ValueVariant.DEFAULT),
                    new HeroStrip.Cell("On-hand value", money(d.summary().onHandValue()),
                            delta(d.summary().monthlyGrowth(), "% MoM"), false, HeroStrip.ValueVariant.OK),
                    new HeroStrip.Cell("Sales (90d)", money(d.summary().sales90d()),
                            delta(d.summary().yearlyGrowth(), "% YoY"), false, HeroStrip.ValueVariant.OK),
                    new HeroStrip.Cell("Gross margin", percent(d.summary().grossMargin()),
                            delta(d.summary().marginChange(), " pp"), false, HeroStrip.ValueVariant.ALERT),
                    new HeroStrip.Cell("Below reorder", display(d.summary().belowReorder()),
                            d.summary().belowReorder() == null ? "Reference data" : "Re-order now",
                            false, HeroStrip.ValueVariant.ALERT)));
        });
        var main = Responsive.flex().column().gapM().add(
                Components.panel().withoutPadding()
                        .header().headline("SKUs in this group")
                        .trailing(disabledAction("⤓ CSV", "csv", false),
                                disabledAction("＋ Add SKU", "addSku", false)).add()
                        .content(skus()).build(),
                Components.panel().withoutPadding()
                        .header().headline("Pricing rules")
                        .trailing(disabledLink("＋ Add tier", "addTier")).add()
                        .content(tiers()).build()).build();
        var side = Responsive.flex().column().gapM().add(attributes(), vendors(), related()).build();
        var columns = Responsive.grid().mobile(12).desktop(12).gapM()
                .add(GridEntry.of(main).base(ColSpan.COL_12).desktop(ColSpan.COL_8),
                        GridEntry.of(side).base(ColSpan.COL_12).desktop(ColSpan.COL_4))
                .styleName(CssClasses.CLASS_ITEM_GROUPS_COLUMNS).build();
        return Responsive.flex().column().gapM().add(stats, columns).build();
    }

    private ListingBundle<Sku> skus() {
        return Components.listing(Sku.class)
                .search("Search SKUs", "itemGroups.searchSkus")
                .columns("sku", "name", "uom", "onHand", "price", "vendor", "status")
                .columnHeader("sku", "SKU").columnHeader("name", "Name").columnHeader("uom", "UoM")
                .columnHeader("onHand", "On hand").columnHeader("price", "Price")
                .columnHeader("vendor", "Vendor").columnHeader("status", "Status")
                .withListingPostProcessor(listing -> listing.getAllColumns().forEach(column -> {
                    column.setFlexGrow("name".equals(column.getKey()) ? 1 : 0);
                    column.setWidth(switch (column.getKey()) {
                        case "sku" -> "126px";
                        case "name" -> "220px";
                        case "uom" -> "68px";
                        case "onHand" -> "94px";
                        case "price" -> "76px";
                        case "vendor" -> "120px";
                        default -> "100px";
                    });
                    if ("onHand".equals(column.getKey()) || "price".equals(column.getKey())) {
                        column.setTextAlign(ColumnTextAlign.END);
                    }
                    if ("price".equals(column.getKey())) {
                        column.setRenderer(com.vaadin.flow.data.renderer.LitRenderer.<Sku>of("${item.price}")
                                .withProperty("price", row -> UIUtils.formatMoneyWhole(row.price(), "EUR")));
                    } else if ("status".equals(column.getKey())) {
                        column.setRenderer(new com.vaadin.flow.data.renderer.ComponentRenderer<>(
                                row -> statusBadge(row.status())));
                    }
                }))
                .virtualScroll().emptyState().noResultsState()
                .fetch((query, search, sort) -> ItemGroupDemoData.skus(selected.peek(), search,
                        query.getSortOrders(), query.getOffset(), query.getLimit()))
                .build().refreshOn(selected);
    }

    private ListingBundle<Tier> tiers() {
        var bundle = Components.listing(Tier.class)
                .search("Search pricing rules", "itemGroups.searchPricing")
                .columns("quantity", "unit", "discount", "margin", "appliesTo")
                .columnHeader("quantity", "Quantity").columnHeader("unit", "Unit")
                .columnHeader("discount", "Discount").columnHeader("margin", "Margin")
                .columnHeader("appliesTo", "Applies to")
                .withListingPostProcessor(listing -> listing.getAllColumns().forEach(column ->
                        column.setRenderer(com.vaadin.flow.data.renderer.LitRenderer.<Tier>of("${item.value}")
                                .withProperty("value", row -> switch (column.getKey()) {
                                    case "quantity" -> row.quantityLabel();
                                    case "unit" -> UIUtils.formatMoney(row.unit(), "EUR");
                                    case "discount" -> percent(row.discount());
                                    case "margin" -> percent(row.margin());
                                    default -> row.appliesTo();
                                }))))
                .virtualScroll().emptyState().noResultsState()
                .fetch((query, search, sort) -> ItemGroupDemoData.tiers(selected.peek(),
                        search, query.getSortOrders(), query.getOffset(), query.getLimit()))
                .build().refreshOn(selected);
        bundle.addClassName(CssClasses.CLASS_ITEM_GROUPS_PRICING);
        return bundle;
    }

    private Component attributes() {
        var values = Components.keyValueList().asInventory();
        Map<String, SerializableFunction<Detail, String>> fields = new java.util.LinkedHashMap<>();
        fields.put("Code", d -> d.group() == null ? "—" : d.group().id());
        fields.put("Parent", Detail::parent);
        fields.put("UoM base", d -> d.attributes().uom());
        fields.put("Track inventory", d -> d.attributes().trackInventory() == null ? "—"
                : d.attributes().trackInventory() ? "Yes" : "No");
        fields.put("Default tax", d -> d.attributes().tax());
        fields.put("Default WH", d -> d.attributes().warehouse());
        fields.put("Default vendor", d -> d.attributes().vendor());
        fields.put("Compliance", d -> d.attributes().compliance());
        fields.put("Created", d -> d.attributes().created() == null ? "—" : UIUtils.formatDate(d.attributes().created()));
        fields.put("Last review", d -> d.attributes().reviewed() == null ? "—" : UIUtils.formatDate(d.attributes().reviewed()));
        fields.forEach((label, value) -> values.addItem(new KeyValueItem(label, detailText(value))));
        return panel("Group attributes", values);
    }

    private Component vendors() {
        var values = Components.keyValueList().asSupplier().bindItems(snapshot.map(Detail::vendors),
                Vendor::name, Vendor::name, v -> v.skuCount() + (v.skuCount() == 1 ? " SKU · " : " SKUs · ")
                        + percent(v.share()));
        return panel("Top vendors", values);
    }

    private Component related() {
        var rows = Responsive.flex().column().gapXS().build();
        rows.bindChildren(snapshot.map(d -> d.related().stream().map(ValueSignal::new).toList()), related -> {
            var r = related.peek();
            return Components.button().text(r.title() + " · " + r.skuCount() + " SKUs")
                    .secondary().enabled(r.id() != null)
                    .onClick(e -> layout.selectItem(ItemGroupDemoData.find(r.id()).orElseThrow())).build();
        });
        return panel("Related groups", rows);
    }

    private Component unavailable(String title) {
        return Components.empty().title(title)
                .description("No " + title.toLowerCase(java.util.Locale.ROOT)
                        + " were supplied in the reference mockup. This demo is read-only.")
                .build();
    }

    private Component panel(String title, Component content) {
        return Components.panel().header(title).content(content).build();
    }

    private static StatusBadge statusBadge(String status) {
        var tone = STATUS_TONES.get(status);
        return Components.statusBadge(status, tone == null ? StatusBadge.Variant.DEFAULT
                : StatusBadge.Variant.valueOf(tone.name()));
    }

    private Component disabledAction(String label, String key, boolean primary) {
        var builder = Components.button().text(message(label, key)).enabled(false)
                .tooltipText("Read-only reference demo; no inventory changes are saved.");
        return (primary ? builder.primary() : builder.secondary()).build();
    }

    private Component disabledLink(String label, String key) {
        return Components.button().text(message(label, key)).enabled(false).link()
                .tooltipText("Read-only reference demo; no inventory changes are saved.").build();
    }

    private com.vaadin.flow.component.html.Span text(SerializableFunction<Group, String> value) {
        return Components.span().bindText(selected.map(g -> Localizable.of(value.apply(g)))).build();
    }

    private Component detailText(SerializableFunction<Detail, String> value) {
        return Components.span().bindText(snapshot.map(d -> Localizable.of(display(value.apply(d))))).build();
    }

    private static String display(Object value) {
        return value == null ? "—" : value.toString();
    }

    private static String percent(BigDecimal value) {
        return value == null ? "—" : value.toPlainString() + "%";
    }

    private static String money(BigDecimal value) {
        return value == null ? "—" : UIUtils.formatMoneyCompact(value, "EUR");
    }

    private static String delta(Number value, String suffix) {
        return value == null ? "Reference data" : (value.doubleValue() > 0 ? "+" : "")
                + value.toString() + suffix;
    }

    private static Localizable message(String text, String key) {
        return Localizable.of(text, "itemGroups." + key);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        event.getLocation().getQueryParameters().getSingleParameter("id").ifPresent(id -> {
            if (ItemGroupDemoData.find(id).isEmpty()) {
                event.rerouteToError(NotFoundException.class, "No item group with id " + id);
            }
        });
    }
}
