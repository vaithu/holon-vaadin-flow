package com.holonplatform.vaadin.flow.spring.boot.test.demo.customers;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.RowVariant;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.StatusVariant;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.ArAgingBar;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.builders.HeroStripBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;

/**
 * Mockup {@code customer-detail.html} (desktop/tablet: customer rail + detail pane, selected customer
 * highlighted) and {@code customer-detail.mobile.html} (phone: pushed detail page) in one class.
 */
@Route(value = "customers-demo/:id", layout = CrmLayout.class)
public class CustomerDetailView extends Div implements BeforeEnterObserver {

	private Customer customer;
	private final Div detailBody = Components.div().styleName("ep-detail").build();

	public CustomerDetailView() {
		addClassName("ep-page");
		setSizeFull();
	}

	@Override
	public void beforeEnter(BeforeEnterEvent event) {
		customer = event.getRouteParameters().get("id").flatMap(Customers::find).orElse(null);
		if (customer == null) {
			event.forwardTo(CustomerListView.class);
			return;
		}
		removeAll();
		add(ResponsiveDiv.modeSwitch().desktop(this::desktop).mobile(this::mobile).fullHeight().build());
	}

	// ── desktop / tablet: master rail + detail pane ─────────────────────────

	private Component desktop() {
		MasterDetailLayout<Customer> masterDetail = Components.masterDetail(Customer.class)
				.viewMode(ViewMode.DESKTOP)
				.master(m -> m
						.header(h -> h.heading("Customers").count(String.valueOf(Customers.all().size())))
						.listing(l -> l
								.items(Customers::all, Customers::searchText)
								.chips(Customers.RAIL_CHIPS)
								.columns("name")
								.search("Search customer #, name, VAT…")
								.viewModeSupplier(() -> ViewMode.MOBILE)
								.mobileViewColumn(LitRendererBuilder.<Customer>mobileListItem()
										.withRootVariant(c -> c == customer ? RowVariant.SELECTED : RowVariant.NONE)
										.withNumber(Customer::getNumber)
										.withWhen(c -> c == Customers.all().get(0) ? "updated " + c.getLastActivity()
												: c.getLastActivity())
										.withVendor(Customer::getDisplayName)
										.withMetaRef(c -> c.getCity() + " · " + c.getVat() + " · " + c.getContacts()
												+ (c.getContacts() == 1 ? " contact" : " contacts"))
										.withAmount(c -> Customer.money(c.getOpenAr()) + " open")
										.withStatus(Customer::getStatusText, CustomerDetailView::statusVariant)
										.build())
								.emptyState()
								.noResultsState())
						.selectionKey(Customer::getId))
				.lazyDetail(d -> d.content(detailBody).withDetailSync(this::showDetail))
				.build();
		masterDetail.addClassName("ep-md");
		masterDetail.setDesktopMasterWidth("340px");
		masterDetail.addAttachListener(e -> masterDetail.selectItem(customer));
		return masterDetail;
	}

	private void showDetail(Customer c) {
		if (c == null) {
			return;
		}
		customer = c;
		getUI().ifPresent(ui -> ui.getPage().getHistory().replaceState(null, "customers-demo/" + c.getId()));

		Div tabContent = Components.div().styleName("ep-tab-content").build();
		var tabs = Components.lazyTabs()
				.withEagerTab("Overview", 0, overview(c))
				.withLazyTab("Orders", c.getOpenOrders(), () -> placeholder("Orders"))
				.withLazyTab("Invoices", 12, () -> placeholder("Invoices"))
				.withLazyTab("Activity", 42, () -> placeholder("Activity"))
				.withLazyTab("Files", 6, () -> placeholder("Files"))
				.withContainer(tabContent)
				.build();
		tabs.addClassName("ep-tabs");

		detailBody.removeAll();
		detailBody.add(Components.header(c.getName())
				.breadcrumb(new BreadcrumbItem("CRM", CustomerListView.class),
						new BreadcrumbItem("Customers", CustomerListView.class),
						new BreadcrumbItem(c.getNumber() + " · " + c.getShortName()))
				.heading(identity(c))
				.iconAction(VaadinIcon.PRINT, "Print", null)
				.iconAction(VaadinIcon.COPY_O, "Duplicate", null)
				.iconAction(VaadinIcon.DOWNLOAD_ALT, "Export 360", null)
				.secondaryAction("Send via WhatsApp", VaadinIcon.COMMENT_O, null)
				.primaryAction("Re-send dunning", VaadinIcon.ENVELOPE_O, null)
				.styleName("ep-dhead")
				.build(), tabs, tabContent);
	}

	private Component overview(Customer c) {
		return Components.div().styleName("ep-overview")
				.add(metrics(c))
				.add(Components.panel()
						.header().heading("Account & terms").link("Edit", null).add()
						.content(Components.span().text("Bill to").styleName("ep-label").build(), billTo(c),
								Components.entityFormPanel(Customer.class)
										.autoLabels(true)
										.properties("number", "vat", "status", "tier", "region", "industry", "paymentTerms",
												"sepaMandate", "owner", "source", "website")
										.bind("status", select("Status", Customer::getStatus))
										.bind("tier", select("Tier", Customer::getTier))
										.bind("region", select("Region", Customer::getRegion))
										.bind("paymentTerms", select("Payment terms", Customer::getPaymentTerms))
										.responsiveSteps(s -> s.breakpoint("0", 1).breakpoint("520px", 2).breakpoint("780px", 3))
										.withBean(c)
										.noFooter()
										.build())
						.card().build())
				.add(Components.panel()
						.header().heading("Addresses").link("+ Add address", null).add()
						.content(Components.div().styleName("ep-tiles")
								.add(address("Billing · primary", c.getName(), c),
										address("Ship-to · warehouse", c.getShortName() + " DC " + c.getCity(), c))
								.build())
						.card().build())
				.add(aging())
				.build();
	}

	// ── phone: pushed page ──────────────────────────────────────────────────

	private Component mobile() {
		Customer c = customer;
		return Components.div().styleName("ep-mobile").styleName("ep-mdetail")
				.add(Components.header(c.getShortName())
						.back(CustomerListView.class)
						.subtitle("CRM › Customers › " + c.getNumber())
						.iconAction(VaadinIcon.SHARE, "Share", null)
						.iconAction(VaadinIcon.ELLIPSIS_DOTS_H, "More", null)
						.styleName("ep-mbar").styleName("ep-mbar--crumb")
						.build())
				.add(hero(c))
				.add(Components.div().styleName("ep-quick")
						.add(quick(VaadinIcon.PHONE, "Call"), quick(VaadinIcon.ENVELOPE_O, "Email"),
								quick(VaadinIcon.COMMENT_O, "WhatsApp"), quick(VaadinIcon.ELLIPSIS_DOTS_V, "More"))
						.build())
				.add(Components.panel()
						.header().prefix(VaadinIcon.CREDIT_CARD.create()).heading("Account & terms").link("Edit", null).add()
						.content(billTo(c), Components.keyValueList()
								.addItem("Tier", c.getTierText() + ("T1".equals(c.getTier()) ? " Strategic" : ""))
								.addItem("Region", c.getLocation())
								.addItem("Industry", c.getIndustry())
								.addItem("Payment terms", c.getPaymentTerms())
								.addItem("SEPA mandate", c.getSepaMandate())
								.addItem("Owner", c.getOwner())
								.addItem("Source", c.getSource()))
						.card().build())
				.add(aging())
				.build();
	}

	// ── entity-specific pieces ──────────────────────────────────────────────

	/** Light identity block: thumb + tier ribbon, name ★, mono meta, tag pills. */
	private static HeroStrip identity(Customer c) {
		HeroStripBuilder hero = Components.heroStrip()
				.header(h -> h.thumbIcon(VaadinIcon.BUILDING_O.create()).ribbon(c.getTier().startsWith("T") ? c.getTier() : null)
						.name(c.getName()).starred(c.isStarred())
						.meta(c.getNumber() + " · created 2024-08-12 · since 1.9 yr · " + c.getContacts()
								+ " contacts · owner " + c.getOwner()));
		return tags(hero, c).styleName("ep-identity").build();
	}

	/** Phone hero: dark identity + 4 metric cells, full bleed. */
	private static HeroStrip hero(Customer c) {
		HeroStripBuilder hero = Components.heroStrip()
				.variant(HeroStrip.Variant.DARK)
				.header(h -> h.thumbIcon(VaadinIcon.BUILDING_O.create()).ribbon(c.getTier().startsWith("T") ? c.getTier() : null)
						.name(c.getShortName()).starred(c.isStarred())
						.meta(c.getNumber() + " · " + c.getCity() + " · since 1.9 yr"));
		return cells(tags(hero, c), c, true).styleName("ep-hero").build();
	}

	/** Navy 360° strip under the tabs. */
	private static HeroStrip metrics(Customer c) {
		return cells(Components.heroStrip().variant(HeroStrip.Variant.DARK), c, false).styleName("ep-strip").build();
	}

	private static HeroStripBuilder tags(HeroStripBuilder hero, Customer c) {
		boolean active = "Active".equals(c.getStatus()) || "Overdue".equals(c.getStatus());
		hero.tag(active ? "● Active" : c.getStatusText(), active ? HeroStrip.TagVariant.OK : HeroStrip.TagVariant.HOT);
		if (!"Prospect".equals(c.getTier())) {
			hero.tag("★ " + c.getTier() + ("T1".equals(c.getTier()) ? " Strategic" : ""), HeroStrip.TagVariant.PRI);
		}
		hero.tag(c.getLocation(), HeroStrip.TagVariant.PRIM);
		if (c.isStarred()) {
			hero.tag("VIP", HeroStrip.TagVariant.VIOLET);
		}
		if ("Overdue".equals(c.getStatus())) {
			hero.tag("⚠ " + c.getStatusText().replace("overdue", "AR overdue"), HeroStrip.TagVariant.WARN);
		}
		return hero;
	}

	private static HeroStripBuilder cells(HeroStripBuilder hero, Customer c, boolean phone) {
		hero.cell(x -> x.header(phone ? "Health" : "● Account health").content("A+").footer(phone ? "★ 4.7" : "★ 4.7 · 1.9 yr tenure"))
				.cell(x -> x.header("Open AR").content(Customer.money(c.getOpenAr()))
						.footer(phone ? "14d" : "1 invoice · 14d")
						.valueVariant(c.getOpenAr() > 10_000 ? HeroStrip.ValueVariant.ALERT : HeroStrip.ValueVariant.DEFAULT))
				.cell(x -> x.header(phone ? "Open SOs" : "Open orders").content(String.valueOf(c.getOpenOrders()))
						.footer(phone ? "€48.2K" : "€48.2K pending"))
				.cell(x -> x.header("ARR").content(c.getArr() == 0 ? "—" : Customer.money(c.getArr())).footer("+12%" + (phone ? "" : " YoY")));
		if (!phone) {
			hero.cell(x -> x.header("NPS").content("62").footer("promoter · Q2"));
		}
		return hero;
	}

	private static ArAgingBar aging() {
		return Components.arAgingBar()
				.title("AR aging")
				.segment("Current", "€8.4K", 62, ArAgingBar.Variant.SUCCESS)
				.segment("1-30d", "€2.4K", 18, ArAgingBar.Variant.INFO)
				.segment("31-60d", "€2.7K", 20, ArAgingBar.Variant.WARNING)
				.segment("90+d", "€0", 0, ArAgingBar.Variant.DANGER)
				.leftStat("DSO 34 days").centerStat("Collection 96.2%").rightStat("Next DD 13 Aug")
				.build();
	}

	private static Component billTo(Customer c) {
		return Components.div().styleName("ep-callout")
				.add(Components.avatar(c.getName()).abbreviation(c.getInitials()).build(),
						Components.div().styleName("ep-callout__body")
								.add(Components.span().text(c.getName()).styleName("ep-callout__title").build(),
										Components.span().text(c.getVat() + " · " + c.getStreet() + ", "
												+ c.getPostalCode() + " " + c.getCity()).styleName("ep-callout__meta").build())
								.build(),
						Components.span().text("View 360 →").styleName("ep-link").build())
				.build();
	}

	private static Component address(String title, String name, Customer c) {
		return Components.div().styleName("ep-tile")
				.add(Components.span().text(title).build(), Components.span().text(name).build(),
						Components.span().text(c.getStreet()).build(),
						Components.span().text(c.getPostalCode() + " " + c.getCity() + " · " + c.getCountry()).build())
				.build();
	}

	private static StatusVariant statusVariant(Customer c) {
		return switch (c.getStatus()) {
		case "Overdue" -> StatusVariant.AWAITING;
		case "Churn-risk" -> StatusVariant.OVERDUE;
		case "Active" -> StatusVariant.PAID;
		case "Trial" -> StatusVariant.APPROVED;
		default -> StatusVariant.DUE;
		};
	}

	/** Dropdown over the values already present in the data set. */
	private static Input<String> select(String label, java.util.function.Function<Customer, String> values) {
		return Input.singleSelect(String.class).label(label)
				.items(Customers.all().stream().map(values).distinct().sorted().toArray(String[]::new))
				.fullWidth().build();
	}

	private static Component placeholder(String what) {
		return Components.panel().emptyState(what + " for this customer").card().build();
	}

	private static Component quick(VaadinIcon icon, String label) {
		return Components.button().text(label).icon(icon).tertiary().styleName("ep-quick__btn").build();
	}
}
