package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import java.util.Map;

import com.holonplatform.vaadin.flow.demo.data.entity.PayrollRun;
import com.holonplatform.vaadin.flow.demo.data.service.PayrollService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Payroll runs list: one run per week, declared with the framework's list builder. */
@PageTitle("Payroll")
@Route(value = "payroll", layout = DemoMainLayout.class)
public final class PayrollListView extends EntityListView<PayrollRun> {

    static final Map<String, AccentColor> STATUS_TONES = Map.of(PayrollRun.STATUS_PAID, AccentColor.SUCCESS);

    private final PayrollService service;

    public PayrollListView(PayrollService service) {
        this.service = service;
    }

    @Override
    protected EntityListBuilder<PayrollRun> define() {
        return Components.entityList(PayrollRun.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(PayrollListView.class)
                .detail(PayrollDetailView.class)
                .title("Payroll")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Time", IndexView.class), new BreadcrumbsItem("Payroll"))
                        .headline("Payroll runs", new Span(total + " total"))
                        .build())
                .chips("All", null)
                .chips("Draft", PayrollService.STATUS.eq(PayrollRun.STATUS_DRAFT))
                .chips("Paid", PayrollService.STATUS.eq(PayrollRun.STATUS_PAID))
                .on(DesktopListPresentation.<PayrollRun>builder()
                    .columns("number", "periodStart", "status", "employees", "totalHours", "grossPay")
                    .columnHeader("number", "Run")
                    .columnHeader("periodStart", "Week")
                    .columnHeader("totalHours", "Hours")
                    .columnHeader("grossPay", "Gross pay")
                .build())

                .searchPrompt("Search by run number…")

                .on(PhoneListPresentation.<PayrollRun>builder()
                    .row(r -> new PhoneRow(UIUtils.initials("Payroll"), period(r), r.getNumber() + " · " + r.getEmployees() + " employees",
                        UIUtils.formatMoneyWhole(r.getGrossPay(), "EUR"), STATUS_TONES.get(r.getStatus())))
                .build())

                .idOf(PayrollRun::getId);
    }

    static String period(PayrollRun r) {
        return UIUtils.formatDateShort(r.getPeriodStart()) + " – " + UIUtils.formatDateShort(r.periodEnd());
    }
}
