package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.data.entity.BalanceSheetLine;
import com.holonplatform.vaadin.flow.demo.data.service.BalanceSheetService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ComponentView;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.Panel;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@PageTitle("Balance Sheet — Finance")
@Route(value = "balance-sheet", layout = DemoMainLayout.class)
public final class BalanceSheetReportView extends ComponentView {

    public BalanceSheetReportView(BalanceSheetService service) {
        addH2("Balance Sheet");
        add(Components.label()
                .text("As of June 30, 2026 · Compared with May 2026")
                .build());
        add(
                Components.button().text("Export").secondary().enabled(false).build(),
                Components.button().text("Lock period").primary().enabled(false).build());
        add(Components.alert(Alert.Variant.WARNING)
                .title("Sample figures do not reconcile")
                .description("Assets total €5,839,800, while liabilities (€1,905,600) plus equity "
                        + "(€3,940,800) total €5,846,400, a €6,600 difference. The callout's stated "
                        + "current assets (€2,894,580) also differs from the table's total current assets "
                        + "(€4,663,800). This demo preserves the source values; they are not validated accounts.")
                .build());
        add(Responsive.statRow(
                metric(service, "ASSETS", "TOTAL ASSETS", "Total assets", AccentColor.SUCCESS),
                metric(service, "LIABILITIES_EQUITY", "TOTAL LIABILITIES", "Total liabilities", AccentColor.INFO),
                metric(service, "LIABILITIES_EQUITY", "TOTAL EQUITY", "Total equity", AccentColor.WARNING),
                metric(service, "RATIOS", "Working capital", "Working capital", AccentColor.INFO))
                .minTileWidth(180)
                .build());
        add(Components.heroStrip()
                .variant(HeroStrip.Variant.WARNING)
                .cell(c -> c.header("Assets").content("€5,839,800"))
                .cell(c -> c.header("Liabilities + equity").content("€5,846,400"))
                .cell(c -> c.header("Difference").content("€6,600").footer("Sample is not balanced")
                        .valueVariant(HeroStrip.ValueVariant.ALERT))
                .build());

        var statements = Responsive.grid()
                .mobile(1)
                .desktop(2)
                .gapM()
                .add(
                        panel("Assets", statementListing(service, BalanceSheetService.ASSETS)),
                        panel("Liabilities & Equity", statementListing(service, BalanceSheetService.LIABILITIES_EQUITY)))
                .build();
        add(statements);
        add(panel("Key ratios", ratioListing(service)));
    }

    private static Highlight metric(BalanceSheetService service, String group,
            String account, String label, AccentColor accent) {
        BalanceSheetLine line = service.findLine(group, account).orElse(null);
        if (line == null) {
            return Components.highlight(label, "—")
                    .details(Components.span().text("No data").build())
                    .accentColor(accent)
                    .build();
        }
        return Components.highlight(label, line.getCurrentValue())
                .details(Components.span().text(line.getVarianceOrBenchmark() + " vs May").build())
                .accentColor(accent)
                .build();
    }

    private static Panel panel(String title, ListingBundle<BalanceSheetLine> listing) {
        return Components.panel().header(title).content(listing).build();
    }

    private static ListingBundle<BalanceSheetLine> statementListing(BalanceSheetService service, String group) {
        return Components.listing(BalanceSheetLine.class)
                .columns("code", "account", "currentValue", "priorValue", "varianceOrBenchmark")
                .columnHeader("code", "Code")
                .columnHeader("account", "Account")
                .columnHeader("currentValue", "Jun 2026")
                .columnHeader("priorValue", "May 2026")
                .columnHeader("varianceOrBenchmark", "Δ")
                .search("Search accounts")
                .rowVariants(BalanceSheetReportView::rowVariant)
                .rowAccent(ListingBundle.RowVariant.SECTION, AccentColor.INFO)
                .rowAccent(ListingBundle.RowVariant.SUBTOTAL, AccentColor.WARNING)
                .rowAccent(ListingBundle.RowVariant.TOTAL, AccentColor.SUCCESS)
                .summaryFooterAccent(AccentColor.SUCCESS)
                .summaryFooter(() -> service.statementSummary(group))
                .withListingPostProcessor(listing -> {
                    var grid = listing.getGrid();
                    grid.getColumnByKey("code").setWidth("4.5rem").setFlexGrow(0).setSortable(false);
                    grid.getColumnByKey("account").setWidth("18rem").setFlexGrow(1).setSortable(false)
                            .setTooltipGenerator(BalanceSheetLine::getAccount);
                    for (String key : new String[] {"currentValue", "priorValue", "varianceOrBenchmark"}) {
                        grid.getColumnByKey(key).setWidth("8rem").setFlexGrow(0)
                                .setTextAlign(ColumnTextAlign.END).setSortable(false);
                    }
                })
                .virtualScroll()
                .fetch((query, text, sort) -> service.fetch(query.getOffset(), query.getLimit(), text,
                        service.statementBodyFilter(group), sort))
                .build();
    }

    private static ListingBundle<BalanceSheetLine> ratioListing(BalanceSheetService service) {
        return Components.listing(BalanceSheetLine.class)
                .columns("account", "formula", "currentValue", "priorValue", "varianceOrBenchmark", "status")
                .columnHeader("account", "Ratio")
                .columnHeader("formula", "Formula")
                .columnHeader("currentValue", "Jun 2026")
                .columnHeader("priorValue", "May 2026")
                .columnHeader("varianceOrBenchmark", "Industry benchmark")
                .search("Search ratios")
                .rowVariants(BalanceSheetReportView::rowVariant)
                .virtualScroll()
                .fetch((query, text, sort) -> service.fetch(query.getOffset(), query.getLimit(), text,
                        BalanceSheetService.REPORT_GROUP.eq(BalanceSheetService.RATIOS), sort))
                .build();
    }

    private static ListingBundle.RowVariant rowVariant(BalanceSheetLine line) {
        return switch (line.getRowType()) {
            case "Section" -> ListingBundle.RowVariant.SECTION;
            case "Subtotal" -> ListingBundle.RowVariant.SUBTOTAL;
            case "Total" -> ListingBundle.RowVariant.TOTAL;
            default -> ListingBundle.RowVariant.STANDARD;
        };
    }
}
