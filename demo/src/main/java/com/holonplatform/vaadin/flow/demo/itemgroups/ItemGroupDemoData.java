package com.holonplatform.vaadin.flow.demo.itemgroups;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import com.vaadin.flow.data.provider.QuerySortOrder;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.function.SerializableSupplier;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator.HierarchicalDataSource;

/**
 * Read-only fixtures transcribed from item-groups.html, not an inventory datastore.
 * Counts in the reference are independent display figures, not reconciled totals.
 */
public final class ItemGroupDemoData implements HierarchicalDataSource<ItemGroupDemoData.Group> {

    private final SerializableSupplier<String> kind;
    private final SerializableSupplier<Boolean> alphabetical;

    public record Group(String id, String parentId, String name, String title, String icon,
            int count, String kind) implements Serializable {
    }

    public record Summary(BigDecimal onHandValue, BigDecimal sales90d,
            BigDecimal grossMargin, Integer belowReorder, Integer skuChange, BigDecimal monthlyGrowth,
            BigDecimal yearlyGrowth, BigDecimal marginChange) implements Serializable {}

    public record Attributes(String uom, Boolean trackInventory, String tax, String warehouse,
            String vendor, String compliance, LocalDate created, LocalDate reviewed) implements Serializable {}

    public record Vendor(String name, int skuCount, BigDecimal share) implements Serializable {}

    public record Related(String id, String title, int skuCount) implements Serializable {}

    public record Detail(Group group, String parent, String description, String status, String insight,
            Summary summary, Attributes attributes, List<Vendor> vendors, List<Related> related) implements Serializable {}

    public record Sku(String sku, String name, String uom, int onHand, BigDecimal price,
            String vendor, String status) implements Serializable {
        public String getSku() { return sku; }
        public String getName() { return name; }
        public String getUom() { return uom; }
        public int getOnHand() { return onHand; }
        public BigDecimal getPrice() { return price; }
        public String getVendor() { return vendor; }
        public String getStatus() { return status; }
    }

    public record Tier(int quantity, Integer toQuantity, BigDecimal unit, BigDecimal discount, BigDecimal margin,
            String appliesTo) implements Serializable {
        public String quantityLabel() { return toQuantity == null ? quantity + "+" : quantity + " \u2013 " + toQuantity; }
        public int getQuantity() { return quantity; }
        public BigDecimal getUnit() { return unit; }
        public BigDecimal getDiscount() { return discount; }
        public BigDecimal getMargin() { return margin; }
        public String getAppliesTo() { return appliesTo; }
    }

    private static final List<Group> GROUPS = List.of(
            new Group("all", null, "All items", "All items", "\uD83D\uDCE6", 168, "All"),
            new Group("sensors", null, "Sensors", "Sensors", "\uD83C\uDF21", 38, "Sellable"),
            new Group("SEN-TEMP", "sensors", "Temperature", "Temperature sensors", "", 12, "Sellable"),
            new Group("SEN-HUM", "sensors", "Humidity", "Humidity sensors", "\uD83D\uDCA7", 9, "Sellable"),
            new Group("SEN-PRES", "sensors", "Pressure", "Pressure sensors", "", 7, "Sellable"),
            new Group("SEN-GAS", "sensors", "Gas", "Gas sensors", "", 6, "Sellable"),
            new Group("SEN-MOT", "sensors", "Motion", "Motion sensors", "", 4, "Sellable"),
            new Group("controllers", null, "Controllers", "Controllers", "\uD83C\uDF9B", 22, "Sellable"),
            new Group("microcontroller", "controllers", "Microcontroller", "Microcontroller", "", 10, "Sellable"),
            new Group("gateway", "controllers", "Gateway", "Gateway", "", 8, "Sellable"),
            new Group("plc", "controllers", "PLC", "PLC", "", 4, "Sellable"),
            new Group("robotics", null, "Robotics", "Robotics", "\uD83E\uDD16", 14, "Sellable"),
            new Group("cables", null, "Cables & connectors", "Cables & connectors", "\uD83D\uDD0C", 46, "Raw"),
            new Group("power", null, "Power", "Power", "\uD83D\uDD0B", 19, "Raw"),
            new Group("consumables", null, "Consumables", "Consumables", "\uD83E\uDDF0", 28, "Raw"),
            new Group("services", null, "Services", "Services", "\uD83D\uDEE0", 11, "Service"),
            new Group("bundles", null, "Bundles", "Bundles", "\uD83D\uDCE6", 6, "Bundle"),
            new Group("discontinued", null, "Discontinued", "Discontinued", "\uD83C\uDFF7", 14, "Sellable"));

    private static final List<Sku> SKUS = List.of(
            sku("PT-SEN-H1", "Humidity sensor H1 \u00b7 industrial", "PCS", 312, "89", "PrahaTech", "Active"),
            sku("PT-SEN-H2", "Humidity sensor H2 \u00b7 vacuum-grade", "PCS", 48, "184", "PrahaTech", "Active"),
            sku("PT-SEN-H3", "Humidity sensor H3 \u00b7 pro", "PCS", 22, "269", "PrahaTech", "Low stock"),
            sku("HLX-HUM-02", "HLX humidity module", "PCS", 140, "72", "Helix Robotics", "Active"),
            sku("GEN-HUM-A1", "Generic analog humidity cell", "PCS", 820, "12", "Vesuvio Foods", "Active"),
            sku("GEN-HUM-D1", "Digital humidity + temp combo", "PCS", 12, "34", "Vesuvio Foods", "Low stock"),
            sku("SRV-CAL-HUM", "Humidity-calibration (per probe)", "PCS", 0, "45", "\u2014", "Service"),
            sku("PT-SEN-H1-RC", "Recalibrated H1 (refurb.)", "PCS", 14, "58", "PrahaTech", "Refurb"),
            sku("PT-SEN-H1-BULK", "H1 bulk 50-pack", "PK", 36, "3840", "PrahaTech", "Bundle"));

    private static final List<Tier> TIERS = List.of(
            tier(1, 49, "89", "0", "37.2", "STARTER + SMB"),
            tier(50, 199, "79", "-11", "29.1", "Any segment"),
            tier(200, 499, "72", "-19", "21.4", "GOLD + PLATINUM"),
            tier(500, null, "64", "-28", "12.8", "PLATINUM only"));

    private static final Summary UNKNOWN_SUMMARY = new Summary(null, null, null, null, null, null, null, null);
    private static final Attributes UNKNOWN_ATTRIBUTES = new Attributes(null, null, null, null, null, null, null, null);
    private static final Map<String, Detail> DETAILS = Map.of("SEN-HUM",
            new Detail(humidity(), "Sensors",
                    "Relative & absolute humidity probes for HVAC, cleanroom, and process control. Group code SEN-HUM.",
                    "Active", "AI \u00b7 3 SKUs (PT-SEN-H1, H2-vac, H3-pro) account for 68% of revenue "
                            + "in this group. See pricing rules below for margin improvement opportunities.",
                    new Summary(new BigDecimal("428000"), new BigDecimal("1840000"), new BigDecimal("37.2"),
                            2, 1, new BigDecimal("8.4"), new BigDecimal("22"), new BigDecimal("-1.4")),
                    new Attributes("PCS", true, "VAT 19% DE", "WH-A Berlin", "PrahaTech \u00b7 preferred",
                            "CE \u00b7 REACH", LocalDate.of(2022, 9, 14), LocalDate.of(2026, 4, 2)),
                    List.of(new Vendor("PrahaTech", 8, new BigDecimal("62")),
                            new Vendor("Helix Robotics", 3, new BigDecimal("14")),
                            new Vendor("Vesuvio Foods", 2, new BigDecimal("8")),
                            new Vendor("Cumbre Mining", 1, new BigDecimal("3"))),
                    List.of(new Related("SEN-TEMP", "Temperature sensors", 12),
                            new Related("SEN-PRES", "Pressure sensors", 7),
                            new Related(null, "Sensors \u00b7 accessories", 8))));

    private static final Map<String, List<Sku>> GROUP_SKUS = Map.of(
            "all", SKUS, "sensors", SKUS, "SEN-HUM", SKUS);
    private static final Map<String, List<Tier>> GROUP_TIERS = Map.of("SEN-HUM", TIERS);

    public ItemGroupDemoData(SerializableSupplier<String> kind, SerializableSupplier<Boolean> alphabetical) {
        this.kind = Objects.requireNonNull(kind);
        this.alphabetical = Objects.requireNonNull(alphabetical);
    }

    private static Tier tier(int from, Integer to, String unit, String discount, String margin, String appliesTo) {
        return new Tier(from, to, new BigDecimal(unit), new BigDecimal(discount), new BigDecimal(margin), appliesTo);
    }

    public static Detail details(Group group) {
        if (group == null) {
            return new Detail(null, "", "Choose an item group.", null, null, UNKNOWN_SUMMARY, UNKNOWN_ATTRIBUTES,
                    List.of(), List.of());
        }
        return DETAILS.getOrDefault(group.id(), new Detail(group,
                group.parentId() == null ? "Item groups" : find(group.parentId()).orElseThrow().title(),
                group.title() + " \u00b7 Read-only reference data", null, null, UNKNOWN_SUMMARY, UNKNOWN_ATTRIBUTES,
                List.of(), List.of()));
    }

    @Override
    public Stream<Group> fetch(Group parent, int offset, int limit) {
        return children(parent, kind.get(), alphabetical.get(), offset, limit);
    }

    @Override
    public int count(Group parent) {
        return childCount(parent, kind.get());
    }

    @Override
    public Object id(Group item) {
        return item.id();
    }

    @Override
    public Optional<Group> parent(Group item) {
        return item.parentId() == null ? Optional.empty() : Optional.of(find(item.parentId()).orElseThrow());
    }

    private static Sku sku(String sku, String name, String uom, int onHand, String price,
            String vendor, String status) {
        return new Sku(sku, name, uom, onHand, new BigDecimal(price), vendor, status);
    }

    public static Optional<Group> find(String id) {
        return GROUPS.stream().filter(g -> g.id().equals(id)).findFirst();
    }

    public static Group humidity() {
        return find("SEN-HUM").orElseThrow();
    }

    public static Stream<Group> children(Group parent, String kind, boolean alphabetical, int offset, int limit) {
        Stream<Group> rows = GROUPS.stream()
                .filter(g -> Objects.equals(g.parentId(), parent == null ? null : parent.id()))
                .filter(g -> matches(g, kind));
        if (alphabetical) {
            rows = rows.sorted(Comparator.comparing(Group::name, String.CASE_INSENSITIVE_ORDER));
        }
        return rows.skip(offset).limit(limit);
    }

    public static int childCount(Group parent, String kind) {
        return (int) children(parent, kind, false, 0, Integer.MAX_VALUE).count();
    }

    public static boolean matches(Group group, String kind) {
        return "All".equals(kind) || group.kind().equals(kind);
    }

    public static Stream<Sku> skus(Group group, String text, List<QuerySortOrder> sort, int offset, int limit) {
        if (group == null) {
            return Stream.empty();
        }
        String query = text == null ? "" : text.toLowerCase(Locale.ROOT);
        var rows = GROUP_SKUS.getOrDefault(group.id(), List.of()).stream()
                .filter(s -> (s.sku() + " " + s.name() + " " + s.vendor()).toLowerCase(Locale.ROOT).contains(query));
        return sorted(rows, sort, Map.of(
                "sku", Comparator.comparing(Sku::sku), "name", Comparator.comparing(Sku::name),
                "uom", Comparator.comparing(Sku::uom), "onHand", Comparator.comparingInt(Sku::onHand),
                "price", Comparator.comparing(Sku::price), "vendor", Comparator.comparing(Sku::vendor),
                "status", Comparator.comparing(Sku::status))).skip(offset).limit(limit);
    }

    public static Stream<Tier> tiers(Group group, String text, List<QuerySortOrder> sort, int offset, int limit) {
        if (group == null) {
            return Stream.empty();
        }
        String query = text == null ? "" : text.toLowerCase(Locale.ROOT);
        var rows = GROUP_TIERS.getOrDefault(group.id(), List.of()).stream()
                .filter(t -> (t.quantityLabel() + " " + t.unit() + " " + t.discount() + " "
                        + t.margin() + " " + t.appliesTo()).toLowerCase(Locale.ROOT).contains(query));
        return sorted(rows, sort, Map.of(
                "quantity", Comparator.comparingInt(Tier::quantity),
                "unit", Comparator.comparing(Tier::unit),
                "discount", Comparator.comparing(Tier::discount),
                "margin", Comparator.comparing(Tier::margin),
                "appliesTo", Comparator.comparing(Tier::appliesTo))).skip(offset).limit(limit);
    }

    private static <T> Stream<T> sorted(Stream<T> rows, List<QuerySortOrder> orders,
            Map<String, Comparator<T>> comparators) {
        var comparator = orders.stream().map(order -> {
            var column = Objects.requireNonNull(comparators.get(order.getSorted()),
                    "Unknown sort property: " + order.getSorted());
            return order.getDirection() == SortDirection.ASCENDING ? column : column.reversed();
        }).reduce(Comparator::thenComparing);
        return comparator.map(rows::sorted).orElse(rows);
    }

}
