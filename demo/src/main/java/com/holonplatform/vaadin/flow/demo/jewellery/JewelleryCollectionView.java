package com.holonplatform.vaadin.flow.demo.jewellery;

import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@PageTitle("Collection | Atelier jewellery")
@Route(value = "jewellery-collection", layout = JewelleryShopLayout.class)
public final class JewelleryCollectionView extends EntityListView<JewelleryPiece> {

    private final JewelleryDemoData data;

    public JewelleryCollectionView() {
        this.data = new JewelleryDemoData();
    }

    @Override
    protected EntityListBuilder<JewelleryPiece> define() {
        return new JewelleryInventoryView(data).define()
                .title("Collection")
                .route(JewelleryCollectionView.class)
                .header(total -> Components.materialHeader().headline("Collection")
                        .subtitle(Components.span().text("Stock health / read-only sample").build()).build())
                .on(PhoneListPresentation.<JewelleryPiece>builder()
                        .mediaRows(JewelleryInventoryView::mediaRow, EntityListBuilder.MediaPresentation.THUMBNAIL).build())
                .layout(l -> l.title().add(() -> summary(data)).search().filters().caption().rows());
    }

    private static Component summary(JewelleryDemoData data) {
        return Components.heroStrip().variant(HeroStrip.Variant.DARK).summary().fullWidth()
                .cell(c -> c.header("Total retail stock")
                        .content(UIUtils.formatMoneyCompact(data.stockValue(), "EUR"))
                        .footer(data.count(null) + " individually tracked pieces"))
                .cell(c -> c.header("Available").content(String.valueOf(data.countStatus("Available"))))
                .cell(c -> c.header("Reserved").content(String.valueOf(data.countStatus("Reserved"))))
                .cell(c -> c.header("Inspection").content(String.valueOf(data.countStatus("Inspection"))))
                .build();
    }
}
