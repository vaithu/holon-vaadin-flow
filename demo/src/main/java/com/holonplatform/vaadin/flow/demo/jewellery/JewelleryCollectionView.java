package com.holonplatform.vaadin.flow.demo.jewellery;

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

    public JewelleryCollectionView() {
        super(definition(new JewelleryDemoData()));
    }

    static EntityListBuilder<JewelleryPiece> definition(JewelleryDemoData data) {
        return JewelleryInventoryView.definition(data)
                .title("Collection")
                .route(JewelleryCollectionView.class)
                .header(total -> Components.materialHeader().headline("Collection")
                        .subtitle(Components.span().text("Stock health / read-only sample").build()).build())
                .mediaRows(JewelleryInventoryView::mediaRow, EntityListBuilder.MediaPresentation.THUMBNAIL)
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
