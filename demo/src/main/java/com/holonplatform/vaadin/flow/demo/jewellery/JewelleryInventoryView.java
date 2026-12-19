package com.holonplatform.vaadin.flow.demo.jewellery;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import java.util.Map;
import java.util.List;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Image;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.StringProperty;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@PageTitle("Inventory | Atelier jewellery")
@Route(value = "jewellery-inventory", layout = JewelleryShopLayout.class)
public final class JewelleryInventoryView extends EntityListView<JewelleryPiece> {

    static final Map<String, AccentColor> STATUS_TONES = Map.of(
            "Available", AccentColor.SUCCESS, "Reserved", AccentColor.INFO, "Inspection", AccentColor.WARNING);

    private final JewelleryDemoData data;

    public JewelleryInventoryView() {
        this(new JewelleryDemoData());
    }

    JewelleryInventoryView(JewelleryDemoData data) {
        this.data = data;
    }

    @Override
    protected EntityListBuilder<JewelleryPiece> define() {
        return Components.entityList(JewelleryPiece.class)
                .rows(data::fetch)
                .count(data::count)
                .positionOf(data::positionOf)
                .title("Inventory")
                .route(JewelleryInventoryView.class)
                .detail(JewelleryItemView.class)
                .header(total -> Components.materialHeader()
                        .headline("The collection")
                        .subtitle(Components.span().text(total + " pieces / "
                                + UIUtils.formatMoneyCompact(data.stockValue(), "EUR") + " retail stock").build())
                        .build())
                .advancedFilters(false)
                .chips("All pieces", null)
                .chips("Rings", new JewelleryDemoData.CategoryFilter("Rings"))
                .chips("Necklaces", new JewelleryDemoData.CategoryFilter("Necklaces"))
                .chips("Bangles", new JewelleryDemoData.CategoryFilter("Bangles"))
                .on(DesktopListPresentation.<JewelleryPiece>builder()
                    .columns("id", "name", "category", "purity", "weight", "price", "status")
                    .columnHeader("id", "Stock code")
                    .columnHeader("weight", "Weight (g)")
                    .columnHeader("price", "Retail price (EUR)")
                .build())

                .searchPrompt("Search name, stock code or purity")

                .on(PhoneListPresentation.<JewelleryPiece>builder()
                    .row(p -> new PhoneRow("", p.getName(), p.description(),
                        money(p), null, p.getStatus(), STATUS_TONES.get(p.getStatus())))
                    .mediaRows(JewelleryInventoryView::mediaRow, EntityListBuilder.MediaPresentation.COVER)
                    .sortOption("Stock code", null)
                    .sortOption("Price: low to high", NumericProperty.bigDecimalType("price").asc())
                    .sortOption("Price: high to low", NumericProperty.bigDecimalType("price").desc())
                    .sortOption("Name", StringProperty.create("name").asc())
                .build())

                .resultLabel("pieces")

                .idOf(JewelleryPiece::getId)
                .layout(l -> l.title().search().filters().caption().rows());
    }

    static EntityListBuilder.MediaRow mediaRow(JewelleryPiece piece) {
        return new EntityListBuilder.MediaRow(piece.getImage(), piece.getName(),
                piece.getId() + " / " + piece.getCategory(), piece.getStatus(), STATUS_TONES.get(piece.getStatus()),
                List.of(new EntityListBuilder.MediaMetric("Retail price", money(piece)),
                        new EntityListBuilder.MediaMetric("Net weight", piece.getWeight().stripTrailingZeros().toPlainString() + " g"),
                        new EntityListBuilder.MediaMetric("Purity", piece.getPurity() + " gold")));
    }

    static Image productImage(JewelleryPiece piece) {
        Image image = new Image(piece.getImage(), "Illustration of " + piece.getName());
        image.setWidth("100%");
        return image;
    }

    static StatusBadge badge(JewelleryPiece piece) {
        StatusBadge.Variant variant = switch (STATUS_TONES.get(piece.getStatus())) {
            case SUCCESS -> StatusBadge.Variant.SUCCESS;
            case INFO -> StatusBadge.Variant.INFO;
            case WARNING -> StatusBadge.Variant.WARNING;
            default -> StatusBadge.Variant.DEFAULT;
        };
        return Components.statusBadge(piece.getStatus(), variant);
    }

    static String money(JewelleryPiece piece) {
        return UIUtils.formatMoney(piece.getPrice(), "EUR");
    }
}
