package com.holonplatform.vaadin.flow.spring.boot.test.demo.customers;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.ChecklistPanel;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityFormPanel;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;

/**
 * Mockup {@code customer-new.html} / {@code customer-new.mobile.html}: one draft bean, one {@link EntityFormPanel} per
 * section card. {@code onValueChange} drives the live preview, {@code checklist} the "Required to save" panel.
 */
@Route(value = "customers-demo/new", layout = CrmLayout.class)
public class NewCustomerView extends Div {

	private final Customer draft = draft();
	/** Live-preview renderers of the composition currently built (desktop or phone). */
	private final List<Consumer<Customer>> previews = new ArrayList<>();

	public NewCustomerView() {
		addClassName("ep-page");
		setSizeFull();
		add(ResponsiveDiv.modeSwitch().desktop(this::desktop).mobile(this::mobile).fullHeight().build());
	}

	// ── desktop / tablet ────────────────────────────────────────────────────

	private Component desktop() {
		ChecklistPanel checklist = checklist();
		Div body = Components.div().styleName("ep-new__form").build();
		return Components.div().styleName("ep-newpage")
				.add(Components.header("New customer")
						.breadcrumb(new BreadcrumbItem("CRM", CustomerListView.class),
								new BreadcrumbItem("Customers", CustomerListView.class), new BreadcrumbItem("New customer"))
						.prefix(thumb())
						.heading("New customer", HeadingLevel.H1)
						.suffix(StatusBadge.of("DRAFT", StatusBadge.Variant.WARNING))
						.subtitle("auto-saves every 4 s · will assign " + draft.getNumber() + " on save · owner " + draft.getOwner())
						.secondaryAction("Cancel", null, this::cancel)
						.secondaryAction("Save draft", null, null)
						.primaryAction("Create customer", null, this::create)
						.styleName("ep-head")
						.build())
				.add(tabs(body, checklist))
				.add(Components.div().styleName("ep-new")
						.add(body)
						.add(Components.div().styleName("ep-new__aside")
								.add(card(VaadinIcon.EYE, "Live preview", "How it will appear",
										Components.div().add(previewCard(), previewFacts()).build()),
										card(VaadinIcon.CHECK_CIRCLE_O, "Required to save", null, checklist))
								.build())
						.build())
				.add(footer("Saved 2 s ago · will auto-save again in 2 s", "Create customer"))
				.build();
	}

	// ── phone ───────────────────────────────────────────────────────────────

	private Component mobile() {
		ChecklistPanel checklist = checklist();
		Div body = Components.div().styleName("ep-new__form").build();
		return Components.div().styleName("ep-mobile").styleName("ep-mnew")
				.add(Components.header("New customer")
						.back(this::cancel)
						.subtitle("CRM › Customers › New")
						.iconAction(VaadinIcon.CHECK, "Create customer", this::create)
						.styleName("ep-mbar").styleName("ep-mbar--crumb").styleName("ep-mbar--create")
						.build())
				.add(Components.heroStrip()
						.variant(HeroStrip.Variant.DARK)
						.header(h -> h.thumbIcon(VaadinIcon.USER.create()).ribbon("NEW").name("New customer")
								.meta("will assign " + draft.getNumber() + " · owner " + draft.getOwner()))
						.tag("● DRAFT", HeroStrip.TagVariant.WARN)
						.tag("auto-save 4s", HeroStrip.TagVariant.PRIM)
						.tag("live preview", HeroStrip.TagVariant.OK)
						.cell(x -> x.header("Fields OK").content(String.valueOf(requiredDone())).footer("of 6 req"))
						.cell(x -> x.header("Saved").content("2s ago").footer("in 2s"))
						.cell(x -> x.header("#").content(draft.getNumber().substring(draft.getNumber().length() - 4))
								.footer("reserved"))
						.styleName("ep-hero").styleName("ep-hero--new")
						.build())
				.add(tabs(body, checklist))
				.add(body)
				.add(footer("Saved 2 s ago", "✓ Create"))
				.build();
	}

	// ── entity-specific: sections, preview, actions ─────────────────────────

	private Component tabs(Div container, ChecklistPanel checklist) {
		var tabs = Components.lazyTabs()
				.withEagerTab("Company", 0, Components.div().styleName("ep-sections")
						.add(card(VaadinIcon.BUILDING_O, "Company", "+ From lead", form(checklist)
								.properties("number", "name", "brand", "tradingAs", "vat", "duns", "website")
								.required("name", "Legal name is required")
								.required("vat", "VAT ID is required")
								.fullRow("tradingAs")
								.field("number", i -> i.setReadOnly(true))
								.responsiveSteps(s -> s.breakpoint("0", 1).breakpoint("600px", 3))
								.build()))
						.add(card(VaadinIcon.MAP_MARKER, "Address", "+ Multiple", form(checklist)
								.properties("street", "postalCode", "city", "state", "country")
								.required("street", "Street is required")
								.required("postalCode", "Postal code is required")
								.required("city", "City is required")
								.required("country", "Country is required")
								.fullRow("street")
								.responsiveSteps(s -> s.breakpoint("0", 1).breakpoint("500px", 2))
								.build()))
						.add(card(VaadinIcon.TAGS, "Classification", null, form(checklist)
								.properties("tier", "region", "area", "industry", "source", "owner", "status")
								.bind("tier", Input.singleOptionSelect(String.class).label("Tier")
										.items("T1", "T2", "T3", "Prospect").styleName("ep-seg").build())
								.fullRow("tier")
								.responsiveSteps(s -> s.breakpoint("0", 1).breakpoint("500px", 2).breakpoint("800px", 3))
								.build()))
						.build())
				.withLazyTab("Contacts", 0, () -> placeholder("Contacts"))
				.withLazyTab("Banking", () -> placeholder("Banking"))
				.withLazyTab("Workflow", () -> placeholder("Workflow"))
				.withContainer(container)
				.build();
		tabs.addClassName("ep-tabs");
		checklist.addItem("Primary contact (recommended)", ChecklistPanel.ItemState.CURRENT);
		return tabs;
	}

	/** The shared part of every section form: same draft, live preview, required-field checklist, no footer. */
	private EntityFormPanel.BeanBuilder<Customer> form(ChecklistPanel checklist) {
		return Components.entityFormPanel(Customer.class)
				.autoLabels(true)
				.withBean(draft)
				.onValueChange(c -> previews.forEach(p -> p.accept(c)))
				.checklist(checklist)
				.noFooter();
	}

	private ChecklistPanel checklist() {
		previews.clear();
		ChecklistPanel checklist = Components.checklistPanel();
		checklist.addClassName("ep-checks");
		return checklist;
	}

	private static Component card(VaadinIcon icon, String title, String link, Component content) {
		var header = Components.panel().header().prefix(icon.create()).heading(title);
		if (link != null) {
			header.link(link, null);
		}
		return header.add().content(content).card().build();
	}

	private Component previewCard() {
		Avatar avatar = Components.avatar(draft.getName()).build();
		Span name = Components.span().styleName("ep-preview__name").build();
		Span meta = Components.span().styleName("ep-preview__meta").build();
		Div tags = Components.div().styleName("ep-preview__tags").build();
		live(c -> {
			avatar.setName(c.getName());
			avatar.setAbbreviation(c.getInitials());
			name.setText((blank(c.getBrand()) ? "Untitled customer" : c.getBrand()) + ("T1".equals(c.getTier()) ? " ★" : ""));
			meta.setText(join(c.getNumber(), c.getVat(), c.getCity()));
			tags.removeAll();
			Stream.of(c.getTierText(), c.getLocation(), c.getIndustry()).filter(t -> !blank(t))
					.forEach(t -> tags.add(Components.span().text(t).styleName("tag").build()));
		});
		return Components.div().styleName("ep-preview")
				.add(avatar, Components.div().styleName("ep-preview__body").add(name, meta, tags).build())
				.build();
	}

	private Component previewFacts() {
		Div facts = Components.div().build();
		live(c -> {
			facts.removeAll();
			var kv = Components.keyValueList()
					.addItem("Owner", c.getOwner())
					.addItem("Source", c.getSource())
					.addItem("Status", c.getStatus())
					.addItem("Created", "on save · in 1.2 s");
			kv.addClassName("ep-kv");
			facts.add(kv);
		});
		return facts;
	}

	private void live(Consumer<Customer> preview) {
		previews.add(preview);
		preview.accept(draft);
	}

	private Component footer(String status, String createLabel) {
		StickyActionBar footer = Components.stickyActionBar()
				.setStatus(status, StickyActionBar.Variant.SUCCESS)
				.addAction(Components.button().text("Cancel").tertiary().withClickListener(e -> cancel()).build(),
						Components.button().text("Save draft").build(),
						Components.button().text(createLabel).primary().withClickListener(e -> create()).build());
		footer.addClassName("ep-footer");
		return footer;
	}

	private void create() {
		if (requiredDone() < 6) {
			Components.notification().text("Fill in the required fields first").build().open();
			return;
		}
		draft.setStatusText(draft.getStatus());
		draft.setLastActivity("just now");
		UI.getCurrent().navigate("customers-demo/" + Customers.add(draft).getId());
	}

	private long requiredDone() {
		return Stream.of(draft.getName(), draft.getVat(), draft.getStreet(), draft.getPostalCode(), draft.getCity(),
				draft.getCountry()).filter(s -> !blank(s)).count();
	}

	private void cancel() {
		UI.getCurrent().navigate(CustomerListView.class);
	}

	private static Component thumb() {
		return Components.div().styleName("ep-thumb").styleName("ep-thumb--new")
				.add(VaadinIcon.BUILDING.create(), Components.span().text("NEW").build()).build();
	}

	private static Component placeholder(String what) {
		return Components.panel().emptyState(what + " can be added after the customer is created").card().build();
	}

	private static Customer draft() {
		Customer c = new Customer();
		c.setNumber(String.format("C-2026-%04d", 300 + Customers.all().size() + 1));
		c.setName("Helix Robotics SE");
		c.setBrand("Helix Robotics");
		c.setTradingAs("Helix Robotics — Industrial Automation Division");
		c.setVat("DE 284 720 91");
		c.setDuns("31-742-9912");
		c.setWebsite("https://helix-robotics.de");
		c.setStreet("Landsberger Straße 410");
		c.setPostalCode("81241");
		c.setCity("Munich");
		c.setState("Bayern");
		c.setCountry("Germany (DE)");
		c.setRegion("EMEA");
		c.setArea("DACH");
		c.setIndustry("Industrial robotics");
		c.setSource("Inbound · referral");
		c.setOwner("Elena Lindqvist");
		c.setStatus("Active");
		c.setTier("T1");
		c.setPaymentTerms("Net 30");
		c.setSepaMandate("Pending");
		return c;
	}

	private static String join(String... parts) {
		return Stream.of(parts).filter(s -> !blank(s)).reduce((a, b) -> a + " · " + b).orElse("—");
	}

	private static boolean blank(String s) {
		return s == null || s.isBlank();
	}
}
