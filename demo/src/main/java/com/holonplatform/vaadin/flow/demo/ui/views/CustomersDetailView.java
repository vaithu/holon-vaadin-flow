package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;


import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.entity.CustomerModel;
import java.util.function.Function;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.DesktopDetailPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.builders.PhoneDetailPresentation;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.UI;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.util.List;

/**
 * CRM customer master-detail. The framework's {@link EntityDetailBuilder} provides the phone flow and the desktop
 * split; the master is the list declared in {@link CustomersListView}. This class declares only what is specific
 * to a customer.
 */
@PageTitle("Customer — CRM")
@Route(value = "crm-customers/:id", layout = DemoMainLayout.class)
public final class CustomersDetailView extends EntityDetailView<Customer> {

    private final CustomerService service;

    public CustomersDetailView(CustomerService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Customer> define() {
        Function<Customer, AccentColor> statusTone = c -> CustomersListView.STATUS_TONES.get(c.getStatus());
        return Components.entityDetail(Customer.class)
                .masterList(m -> m
                        .rows(service::fetch)
                        .count(service::count)
                        .positionOf(service::positionOf)
                        .defaultSort(CustomerModel.CREATED_AT, QuerySort.SortDirection.DESCENDING)
                        .idOf(Customer::getId)
                        .searchPrompt("Search by name, VAT, city, contact…")
                        .masterTitle("Customers", () -> Components.button().icon(LucideIcon.PLUS)
                                .text("New")
                                .tertiary().ariaLabel("New customer").build())
                        .masterRow(c -> new MasterRow(c.getName(), c.getNumber() + " · " + c.getCity(),
                                c.settled() ? "Settled" : UIUtils.formatMoney(c.getOpenAr(), "EUR"),
                                c.overdue() ? AccentColor.ERROR : c.settled() ? AccentColor.SUCCESS : null,
                                c.overdue() ? c.getOverdueDays() + "d overdue" : c.getStatus(),
                                statusTone.apply(c)))
                        .chips("All", null)
                        .chips("Active", CustomerModel.STATUS.eq(Customer.STATUS_ACTIVE))
                        .chips("Overdue", CustomerModel.OVERDUE_DAYS.gt(0))
                        .chips("Churn-risk", CustomerModel.STATUS.eq(Customer.STATUS_CHURN_RISK)))
                .backLinkLabel("Customers", CustomersListView.class)
                .collapsibleMaster()
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .detailContent(d -> d
                        .breadcrumbPrefix(new BreadcrumbsItem("CRM", IndexView.class),
                                new BreadcrumbsItem("Customers", CustomersListView.class))
                        .header(c -> Components.materialHeader()
                                .media(Components.avatar(c.getName()).build())
                                .headline(c.getName())
                                .subtitle(new Span(c.getNumber() + " · " + c.getCity() + " · " + c.getRegion()))
                                .tags(Components.statusBadge(c.getTier()),
                                        Components.statusBadge(c.getStatus(), statusVariant(
                                                statusTone.apply(c))))
                                .build())
                        .heroStrip(CustomersDetailView::hero)
                        .panel("Account", CustomersDetailView::account)
                        .panel("Financials", CustomersDetailView::financials)
                        .on(PhoneDetailPresentation.<Customer>builder()
                                .tile(LucideIcon.FILE_TEXT, "New quote",
                                        c -> UI.getCurrent().navigate(QuotationsFormView.class))
                                .build())
                        .on(DesktopDetailPresentation.<Customer>builder()
                                .iconAction(LucideIcon.PRINTER, "Print",
                                        c -> UI.getCurrent().getPage().executeJs("window.print()"))
                                .build())
                        .action(ActionType.PRIMARY, "New quote", LucideIcon.FILE_TEXT,
                                c -> UI.getCurrent().navigate(QuotationsFormView.class)));
    }

    private static StatusBadge.Variant statusVariant(AccentColor tone) {
        if (tone == null) {
            return StatusBadge.Variant.DEFAULT;
        }
        return switch (tone) {
            case SUCCESS -> StatusBadge.Variant.SUCCESS;
            case WARNING -> StatusBadge.Variant.WARNING;
            case ERROR -> StatusBadge.Variant.DANGER;
            case INFO -> StatusBadge.Variant.INFO;
            default -> StatusBadge.Variant.DEFAULT;
        };
    }

    private static KeyValueList account(Customer customer) {
        return Components.keyValueList().asFields()
                .addItem("Legal name", display(customer.getLegalName()))
                .addItem("VAT ID", display(customer.getVatId()))
                .addItem("Industry", display(customer.getIndustry()))
                .addItem("Region", display(customer.getRegion()))
                .addItem("Account owner", display(customer.getOwner()));
    }

    private static HeroStrip hero(Customer customer) {
        return Components.heroStrip().variant(HeroStrip.Variant.DARK).summary().fullWidth()
                .cells(List.of(
                        new HeroStrip.Cell("Outstanding", UIUtils.formatMoney(customer.openArOrZero(), "EUR"),
                                customer.overdue() ? customer.getOverdueDays() + " days overdue / follow-up needed"
                                        : customer.settled() ? "Settled / no outstanding balance" : "No overdue balance",
                                false, HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Open orders", String.valueOf(customer.getOpenOrders()), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("ARR", UIUtils.formatMoneyCompact(customer.getArr(), "EUR"), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Contacts", String.valueOf(customer.getContacts()), null, false,
                                HeroStrip.ValueVariant.DEFAULT)))
                .build();
    }

    private static KeyValueList financials(Customer customer) {
        KeyValueList list = Components.keyValueList().asFields();
        KeyValueItem outstanding = new KeyValueItem("Outstanding",
                UIUtils.formatMoney(customer.getOpenAr(), "EUR"));
        if (customer.overdue()) {
            outstanding.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE_DANGER);
        }
        return list.addItem(outstanding)
                .addItem("ARR", UIUtils.formatMoney(customer.getArr(), "EUR"))
                .addItem("Payment terms", display(customer.getPaymentTerms()))
                .addItem("Open orders", String.valueOf(customer.getOpenOrders()))
                .addItem("Contacts", String.valueOf(customer.getContacts()));
    }

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }
}
