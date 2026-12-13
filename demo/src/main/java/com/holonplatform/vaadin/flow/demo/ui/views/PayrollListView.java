package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.Map;

import com.holonplatform.vaadin.flow.demo.data.entity.PayrollRun;
import com.holonplatform.vaadin.flow.demo.data.service.PayrollService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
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

    public PayrollListView(PayrollService service) {
        super(definition(service));
    }

    static EntityListBuilder<PayrollRun> definition(PayrollService service) {
        return Components.entityList(PayrollRun.class, service)
                .route(PayrollListView.class)
                .detail(PayrollDetailView.class)
                .title("Payroll")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Time", IndexView.class), new BreadcrumbsItem("Payroll"))
                        .headline("Payroll runs", new Span(total + " total"))
                        .build())
                .filter("All", null)
                .filter("Draft", PayrollService.STATUS.eq(PayrollRun.STATUS_DRAFT))
                .filter("Paid", PayrollService.STATUS.eq(PayrollRun.STATUS_PAID))
                .columns("number", "periodStart", "status", "employees", "totalHours", "grossPay")
                .columnHeader("number", "Run")
                .columnHeader("periodStart", "Week")
                .columnHeader("totalHours", "Hours")
                .columnHeader("grossPay", "Gross pay")
                .searchPrompt("Search by run number…")
                .phoneSearchPrompt("Search payroll runs")
                .phoneRow(r -> new PhoneRow(UIUtils.initials("Payroll"), period(r), r.getNumber() + " · " + r.getEmployees() + " employees",
                        UIUtils.formatMoneyWhole(r.getGrossPay(), "EUR"), STATUS_TONES.get(r.getStatus())))
                .masterRow(r -> new MasterRow(period(r), r.getNumber() + " · " + r.getEmployees() + " employees",
                        UIUtils.formatMoney(r.getGrossPay(), "EUR"), STATUS_TONES.get(r.getStatus()), r.getStatus(),
                        STATUS_TONES.get(r.getStatus())))
                .idOf(PayrollRun::getId);
    }

    static String period(PayrollRun r) {
        return UIUtils.formatDateShort(r.getPeriodStart()) + " – " + UIUtils.formatDateShort(r.periodEnd());
    }
}
