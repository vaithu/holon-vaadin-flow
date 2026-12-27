package com.holonplatform.vaadin.flow.demo.jewellery;

import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsDataset;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsOptions;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.Sheet;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.Component;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@PageTitle("Piece | Atelier jewellery")
@Route(value = "jewellery-inventory-item", layout = JewelleryShopLayout.class)
public final class JewelleryItemView extends EntityDetailView<JewelleryPiece> {

    private final JewelleryDemoData data;

    public JewelleryItemView() {
        this.data = new JewelleryDemoData();
    }

    @Override
    protected EntityDetailBuilder<JewelleryPiece> define() {
        return Components.entityDetail(new JewelleryInventoryView(data).define())
                .entityLookup(data::find)
                .initialEntity(data::first)
                .masterHeading("Inventory")
                .masterRowContent(p -> new MasterRow(p.getName(), p.getId() + " / " + p.description(),
                        JewelleryInventoryView.money(p), null, p.getStatus(),
                        JewelleryInventoryView.STATUS_TONES.get(p.getStatus())))
                .coverMedia(JewelleryInventoryView::productImage)
                .header(p -> Components.materialHeader()
                        .headline(p.getName())
                        .subtitle(Components.span().text(p.getId() + " / " + p.description()).build())
                        .tags(JewelleryInventoryView.badge(p)).build())
                .heroStrip(p -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cell(c -> c.header("Retail price").content(JewelleryInventoryView.money(p)))
                        .cell(c -> c.header("Net weight").content(p.getWeight().toPlainString() + " g"))
                        .cell(c -> c.header("Purity").content(p.getPurity())).build())
                .panel("Stock information", p -> Components.keyValueList().asFields()
                        .addItem("Stock code", p.getId()).addItem("Category", p.getCategory())
                        .addItem("Status", p.getStatus()).addItem("Location", "Main showroom")
                        .addItem("Data source", "Illustrative fixtures / no stock mutations"))
                .tab("Valuation", JewelleryItemView::valuation)
                .tab("Certificates", JewelleryItemView::certificates)
                .detailFooter(p -> Components.layout().horizontal()
                        .styleName(CssClasses.CLASS_UI_WIDTH_FULL).spacing()
                        .addAndExpand(Components.layout().vertical()
                                .styleName(CssClasses.CLASS_UI_WIDTH_FULL)
                                .add(Components.span().text("Retail price").build(),
                                        Components.span().text(JewelleryInventoryView.money(p)).build()).build())
                        .add(Components.button().text("Price breakdown").primary()
                                .onClick(e -> openValuation(p)).build()).build())
                .action(ActionType.MENU, "View sample certificate", LucideIcon.FILE_TEXT,
                        JewelleryItemView::openCertificate)
                .detailLayout(l -> l.hero().panels());
    }

    private static Component valuation(JewelleryPiece piece) {
        return Components.layout().vertical().spacing().styleName(CssClasses.CLASS_UI_WIDTH_FULL)
                .add(Responsive.statRow(
                        Components.highlight("Metal",
                                UIUtils.formatMoneyWhole(piece.metalValue(), "EUR")).build(),
                        Components.highlight("Craft / stones",
                                UIUtils.formatMoneyWhole(piece.craftsmanshipValue(), "EUR")).build(),
                        Components.highlight("Retail",
                                UIUtils.formatMoneyWhole(piece.getPrice(), "EUR")).build())
                        .minTileWidth(90).build(),
                        Components.card().width("100%")
                                .title(Components.span().text("Price composition"))
                                .subtitle(Components.span().text("EUR / illustrative values").build())
                                .add(ChartJs.builder().type(ChartType.BAR)
                                .ariaLabel("Illustrative price composition: metal "
                                        + UIUtils.formatMoneyWhole(piece.metalValue(), "EUR") + ", craft / stones "
                                        + UIUtils.formatMoneyWhole(piece.craftsmanshipValue(), "EUR") + ", retail "
                                        + UIUtils.formatMoneyWhole(piece.getPrice(), "EUR"))
                                .categories("Metal", "Craft / stones", "Retail")
                                .series(ChartJsDataset.builder().label("EUR")
                                        .data(piece.metalValue(), piece.craftsmanshipValue(), piece.getPrice()).build())
                                .options(ChartJsOptions.builder().legend(false)
                                        .nestedProperty("scales.x.grid.display", false)
                                        .nestedProperty("scales.x.border.display", false)
                                        .nestedProperty("scales.y.border.display", false).build())
                                .height("220px").width("100%").build()).build(),
                        Components.keyValueList().asFields()
                                .addItem("Sample metal rate", UIUtils.formatMoney(new java.math.BigDecimal("92"), "EUR") + " / g")
                                .addItem("Calculation", "Weight x sample rate; not a live gold quotation")
                                .addItem("Craft / stones", "Retail less sample metal value")
                                .addItem("Appraisal status", "Demonstration only / not a certified valuation"),
                        Components.button().text("View price breakdown").onClick(e -> openValuation(piece)).build())
                .build();
    }

    private static Component certificates(JewelleryPiece piece) {
        return Components.layout().vertical().spacing().styleName(CssClasses.CLASS_UI_WIDTH_FULL)
                .add(Components.highlight("Document status", "Sample only")
                                .details(Components.span().text("No genuine hallmark or laboratory certificate is supplied.").build())
                                .build(),
                        Components.card().width("100%")
                                .headerPrefix(LucideIcon.FILE_TEXT.create())
                                .title(Components.span().text("Hallmark record"))
                                .subtitle(Components.span().text(piece.getId() + " / " + piece.getPurity() + " gold").build())
                                .headerSuffix(Components.button().icon(LucideIcon.CHEVRON_RIGHT)
                                        .ariaLabel("View sample certificate").tertiary()
                                        .onClick(e -> openCertificate(piece)).build()).build(),
                        Components.card().width("100%")
                                .headerPrefix(LucideIcon.FILE_TEXT.create())
                                .title(Components.span().text("Stone assessment"))
                                .subtitle(Components.span().text("Not supplied / requires an independent laboratory").build())
                                .build())
                .build();
    }

    private static void openValuation(JewelleryPiece piece) {
        Sheet sheet = Components.sheet(Sheet.Side.BOTTOM).title("Price breakdown")
                .description(piece.getName() + " / illustrative values")
                .content(Components.keyValueList().asFields()
                        .addItem("Metal value", UIUtils.formatMoney(piece.metalValue(), "EUR"))
                        .addItem("Craftsmanship / stones", UIUtils.formatMoney(piece.craftsmanshipValue(), "EUR"))
                        .addItem("Retail price", JewelleryInventoryView.money(piece))
                        .addItem("Basis", "Fixed sample rate, not market data"))
                .build();
        sheet.setFooter(Components.footer().actions(
                Components.button().text("Close breakdown").primary().onClick(e -> sheet.close()).build()).build());
        sheet.open();
    }

    private static void openCertificate(JewelleryPiece piece) {
        Sheet sheet = Components.sheet(Sheet.Side.BOTTOM).title("Sample hallmark record")
                .description("Demonstration only / not a certificate of authenticity")
                .content(Components.keyValueList().asFields()
                        .addItem("Piece", piece.getName()).addItem("Stock code", piece.getId())
                        .addItem("Declared purity", piece.getPurity())
                        .addItem("Declared weight", piece.getWeight().toPlainString() + " g")
                        .addItem("Verification", "Not independently verified"))
                .build();
        sheet.setFooter(Components.footer().actions(
                Components.button().text("Close record").primary().onClick(e -> sheet.close()).build()).build());
        sheet.open();
    }
}
