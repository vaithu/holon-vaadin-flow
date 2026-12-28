package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.ComparisonMatrix;
import com.iyensoft.vaadin.flow.components.Components;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.TableRow;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Procurement RFQ mockup rendered with the domain-agnostic ComparisonMatrix.
 */
@PageTitle("Comparison Matrix - Holon Demo")
@Route(value = "comparison-matrix", layout = DemoMainLayout.class)
@StyleSheet("context://comparison-matrix-demo.css")
public class ComparisonMatrixDemoView extends Div {

    public ComparisonMatrixDemoView() {
        addClassNames(CssClasses.CLASS_APP_VIEW, CssClasses.CLASS_COMPARISON_MATRIX_DEMO);

        Div card = new Div();
        card.addClassName(CssClasses.CLASS_COMPARISON_DEMO_CARD);
        Div heading = new Div();
        heading.addClassName(CssClasses.CLASS_COMPARISON_DEMO_HEADING);
        heading.add(new Span("Vendor comparison matrix"),
                new Span("Customize scoring weights"));

        card.add(heading, createMatrix());
        add(new H1("ComparisonMatrix"), card);
    }

    static ComparisonMatrix createMatrix() {
        ComparisonMatrix matrix = Components.comparisonMatrix()
                .heading("Criteria")
                .column(vendor("PT", "PrahaTech s.r.o.", "CZ · preferred", "★ 4.6/5 · 8 wins", "teal"))
                .column(vendor("HR", "Helix Robotics", "DE · approved", "★ 4.2/5 · 5 wins", "violet"))
                .column(vendor("BG", "BioGenetics Lab", "DE · new vendor", "★ 3.8/5 · 1 win", "pink"))
                .column(vendor("?", "Cumbre Mining", "CL · not quoted", "★ 3.4/5 · 2 wins", "muted"))
                .styleName(CssClasses.CLASS_RFQ_MATRIX)
                .build();
        var headers = matrix.getTable().getHeaderRows().getFirst().getHeaderCells();
        headers.get(1).addClassName(CssClasses.CLASS_WIN);
        headers.get(4).addClassName(CssClasses.CLASS_CLOSED);

        row(matrix, "Quote ref", "PT-QUO-2026-0488", "HR-QUO-2026-1212", "BG-QUO-2026-0092", "—");
        row(matrix, "Submitted", "Jun 18 09:42", "Jun 19 16:08", "Jun 20 11:30", "overdue 2d")
                .addClassName(CssClasses.CLASS_SUBMITTED);
        mark(row(matrix, "Response time", "6d", "7d", "8d", "— (didn't respond)"), 1,
                CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR, 4, CssClasses.CLASS_W);
        row(matrix, "Valid until", "Jul 18", "Jul 12", "Jun 30", "—");

        TableRow price = row(matrix, "PT-SEN-T2 unit price", "€84.20", "€80.50", "€86.00", "not quoted");
        price.addClassName(CssClasses.CLASS_ROW_BEST);
        mark(price, 1, CssClasses.CLASS_B + " " + CssClasses.CLASS_BEST_CELL,
                2, CssClasses.CLASS_B, 4, CssClasses.CLASS_W);
        mark(row(matrix, "Volume discount", "−5%", "—", "−3%", "—"), 1,
                CssClasses.CLASS_POSITIVE, 3, CssClasses.CLASS_POSITIVE);
        mark(row(matrix, "Lead time", "10–14 days", "12–16 days", "21–28 days", "—"),
                1, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR, 3, CssClasses.CLASS_W);
        mark(row(matrix, "Min order qty", "50 units", "100 units", "25 units", "—"),
                1, CssClasses.CLASS_B, 3, CssClasses.CLASS_STAR);
        mark(row(matrix, "Payment terms", "Net 14 (2/10)", "Net 30", "Net 45", "—"),
                1, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR);
        mark(row(matrix, "Incoterm", "DDP", "DAP", "EXW", "—"), 1,
                CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR);
        mark(row(matrix, "Quality cert.", "ISO 9001 · CE", "ISO 9001 · CE · ATEX", "ISO 13485", "—"),
                2, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR);
        mark(row(matrix, "Historical defect rate", "0.4%", "0.8%", "1.6%", "—"),
                1, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR, 3, CssClasses.CLASS_W);
        mark(row(matrix, "CO₂ footprint", "12 kg/u", "18 kg/u", "28 kg/u", "—"),
                1, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR, 3, CssClasses.CLASS_W);
        mark(row(matrix, "Customs / origin", "EU (CZ)", "EU (DE)", "EU (DE)", "CL (LATAM)"),
                2, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR);
        mark(row(matrix, "References provided", "3 (Helix, Lumen, BioGen)", "2", "1", "0"),
                1, CssClasses.CLASS_B + " " + CssClasses.CLASS_STAR, 4, CssClasses.CLASS_W);

        TableRow total = row(matrix, "TOTAL · all lines", "€42,612.00", "€40,168.00", "€43,820.00", "—");
        total.addClassNames(CssClasses.CLASS_ROW_BEST, CssClasses.CLASS_TOTAL_ROW);
        mark(total, 1, CssClasses.CLASS_BEST_CELL, 2, CssClasses.CLASS_B, 4, CssClasses.CLASS_W);
        mark(row(matrix, "vs. budget (€42k)", "+€612 (+1.5%)", "−€1,832 (−4.4%)",
                "+€1,820 (+4.3%)", "—"), 1, CssClasses.CLASS_W, 2, CssClasses.CLASS_B, 3, CssClasses.CLASS_W);
        mark(row(matrix, "Cash discount (2/10)", "−€852", "—", "—", "—"), 1, CssClasses.CLASS_B);

        Button awardPo = Components.button().text(Localizable.of("Award → PO", "rfq.demo.awardPo"))
                .icon(LucideIcon.CHECK).styleName(CssClasses.CLASS_AWARD_PO).onClick(e -> demoAction()).build();
        Button award = Components.button().text(Localizable.of("Award", "rfq.demo.award"))
                .styleName(CssClasses.CLASS_AWARD_ALT).onClick(e -> demoAction()).build();
        Button reject = Components.button().text(Localizable.of("Reject", "rfq.demo.reject"))
                .styleName(CssClasses.CLASS_REJECT).onClick(e -> demoAction()).build();
        Button closed = Components.button().text(Localizable.of("Closed", "rfq.demo.closed"))
                .enabled(false).styleName(CssClasses.CLASS_REJECT).build();
        matrix.addRow("Award", awardPo, award, reject, closed).addClassName(CssClasses.CLASS_AWARD_ROW);
        return matrix;
    }

    private static Div vendor(String initials, String name, String meta, String score, String color) {
        Div header = new Div();
        Div logo = new Div();
        logo.addClassNames(CssClasses.CLASS_V_LOGO, CssClasses.CLASS_LOGO + color);
        logo.setText(initials);
        Div title = new Div();
        title.addClassName(CssClasses.CLASS_V_NAME);
        title.setText(name);
        Div subtitle = new Div();
        subtitle.addClassName(CssClasses.CLASS_V_META);
        subtitle.setText(meta);
        Div rating = new Div();
        rating.addClassName(CssClasses.CLASS_V_SCORE);
        rating.setText(score);
        header.add(logo, title, subtitle, rating);
        return header;
    }

    private static TableRow row(ComparisonMatrix matrix, String label, String... values) {
        TableRow row = matrix.addRow(label, values);
        for (int i = 0; i < values.length; i++) {
            if ("—".equals(values[i])) {
                row.getDataCells().get(i).addClassName(CssClasses.CLASS_DASH);
            }
        }
        return row;
    }

    private static void mark(TableRow row, int firstColumn, String firstClasses) {
        styleCell(row, firstColumn, firstClasses);
    }

    private static void mark(TableRow row, int firstColumn, String firstClasses,
                             int secondColumn, String secondClasses) {
        styleCell(row, firstColumn, firstClasses);
        styleCell(row, secondColumn, secondClasses);
    }

    private static void mark(TableRow row, int firstColumn, String firstClasses,
                             int secondColumn, String secondClasses, int thirdColumn, String thirdClasses) {
        styleCell(row, firstColumn, firstClasses);
        styleCell(row, secondColumn, secondClasses);
        styleCell(row, thirdColumn, thirdClasses);
    }

    private static void styleCell(TableRow row, int column, String classes) {
        var cell = row.getDataCells().get(column - 1);
        for (String className : classes.split(" ")) {
            cell.addClassName(className);
        }
        if (cell.getClassNames().contains(CssClasses.CLASS_STAR)) {
            Span star = new Span("★");
            star.addClassName(CssClasses.CLASS_STAR_ICON);
            star.getElement().setAttribute("aria-label", "Best in category");
            cell.add(star);
        }
    }

    private static void demoAction() {
        Notification.show("Demo only — no award decision was saved.");
    }
}
