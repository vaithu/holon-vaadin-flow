package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.PayrollRun;
import com.holonplatform.vaadin.flow.demo.data.service.PayrollService;
import com.holonplatform.vaadin.flow.demo.data.service.PayrollService.Pay;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Payroll run detail: totals, the pay of each employee, and marking the run as paid. */
@PageTitle("Payroll run")
@Route(value = "payroll-detail", layout = DemoMainLayout.class)
public final class PayrollDetailView extends EntityDetailView<PayrollRun> {

    public PayrollDetailView(PayrollService service) {
        super(definition(service));
    }

    static EntityDetailBuilder<PayrollRun> definition(PayrollService service) {
        return Components.entityDetail(PayrollListView.definition(service))
                .lookup(id -> service.findById(Long.parseLong(id)))
                .initial(service::findFirst)
                .breadcrumb(new BreadcrumbsItem("Time", IndexView.class),
                        new BreadcrumbsItem("Payroll", PayrollListView.class))
                .header(r -> Components.materialHeader()
                        .headline(PayrollListView.period(r))
                        .subtitle(new Span(r.getNumber()))
                        .tags(Components.statusBadge(r.getStatus(), PayrollRun.STATUS_PAID.equals(r.getStatus())
                                ? StatusBadge.Variant.SUCCESS : StatusBadge.Variant.DEFAULT))
                        .build())
                .hero(r -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Gross pay", UIUtils.formatMoney(r.getGrossPay(), "EUR"), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Employees", String.valueOf(r.getEmployees()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Hours", UIUtils.formatDecimal(r.getTotalHours()) + " h", null, false,
                                        HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Payslips", r -> payslips(service, r))
                .primaryAction("Mark paid", VaadinIcon.CHECK, r -> markPaid(service, r))
                .tile(VaadinIcon.CHECK, "Mark paid", r -> markPaid(service, r));
    }

    private static Component payslips(PayrollService service, PayrollRun r) {
        KeyValueList list = Components.keyValueList();
        List<Pay> pays = service.payslips(r.getPeriodStart());
        for (Pay p : pays) {
            String detail = UIUtils.formatDecimal(p.hours()) + " h × " + UIUtils.formatMoneyWhole(p.rate(), "EUR")
                    + (p.overtime().signum() > 0 ? " · " + UIUtils.formatDecimal(p.overtime()) + " h overtime" : "");
            list.addItem(p.employee() + " · " + detail, UIUtils.formatMoney(p.gross(), "EUR"));
        }
        if (pays.isEmpty()) {
            list.addItem("No approved timesheets", "—");
        }
        return list;
    }

    private static void markPaid(PayrollService service, PayrollRun r) {
        if (service.markPaid(r)) {
            Notification.show("Payroll run " + r.getNumber() + " marked as paid");
            UI.getCurrent().getPage().reload();
        } else {
            Notification.show("Only a draft run can be marked as paid");
        }
    }
}
