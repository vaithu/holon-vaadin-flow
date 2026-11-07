package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AvatarPicker;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityFormPanel;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Tone;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityCreationView;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * CRM "New customer" page. Desktop and tablet use the step-card form of the mockup; a phone gets the
 * {@link MobileDetail} screen of {@code CustomersMobileView} with a sticky Discard / Save bar. Both persist through
 * {@link CustomerService}.
 */
@PageTitle("New customer — CRM")
@Route(value = "crm-customers-new", layout = DemoMainLayout.class)
@StyleSheet("context://form-utils.css")
@StyleSheet("context://" + MobileDetail.STYLESHEET)
public final class CustomersNewView extends EntityCreationView {

    private static final List<String> TIERS = List.of("T1", "T2", "T3");
    private static final List<String> STATUSES = List.of(Customer.STATUS_ACTIVE, Customer.STATUS_ONBOARDING, Customer.STATUS_TRIAL);
    private static final List<String> TERMS = List.of("Net 15", "Net 30", "Net 45", "Net 60");

    private final transient CustomerService service;
    private final boolean mobile = ViewModeContext.getCurrent().isMobile();
    private final Customer draft = new Customer();

    private final transient Input<String> nameInput = Input.string().label("Account name").clearButtonVisible(true).fullWidth().build();
    private final transient Input<String> legalInput = Input.string().label("Legal name").clearButtonVisible(true).fullWidth().build();
    private final transient Input<String> industryInput = Input.string().label("Industry").fullWidth().build();
    private final transient Input<String> cityInput = Input.string().label("City").fullWidth().build();
    private final transient Input<String> regionInput = Input.string().label("Region").fullWidth().build();
    private final transient Input<String> vatInput = Input.string().label("VAT ID").fullWidth().build();
    private final transient Input<String> termsInput = Input.singleSelect(String.class).label("Payment terms").items(TERMS).fullWidth()
            .build();
    private final transient Input<String> tierInput = Input.singleSelect(String.class).label("Tier").items(TIERS).fullWidth().build();
    private final transient Input<String> statusInput = Input.singleSelect(String.class).label("Status").items(STATUSES).fullWidth()
            .build();
    private final transient Input<String> ownerInput = Input.string().label("Account owner").fullWidth().build();

    private transient EntityFormPanel<Customer> organization;
    private transient EntityFormPanel<Customer> address;
    private transient EntityFormPanel<Customer> financial;
    private transient EntityFormPanel<Customer> assignment;

    public CustomersNewView(CustomerService service) {
        this.service = service;
        draft.setTier("T2");
        draft.setStatus(Customer.STATUS_ONBOARDING);
        draft.setPaymentTerms("Net 30");
        buildPanels();
        if (mobile) {
            add(phone());
        } else {
            configureCreation();
        }
    }

    // ---------------------------------------------------------------- phone

    private Component phone() {
        Div root = MobileDetail.root(true);
        root.add(MobileDetail.screen(MobileDetail.topBar(MobileDetail.backButton("Customers", this::toList), null), formBody()),
                MobileDetail.stickyActions(Components.button().text("Discard").withClickListener(e -> toList()).build(),
                        Components.button().text("Save customer").withClickListener(e -> saveMobile()).build()));
        return root;
    }

    private Component formBody() {
        Div cards = MobileDetail.stack(steps().toArray(Component[]::new));
        return MobileDetail.stack(
                MobileDetail.title("New customer"),
                MobileDetail.statusRow(MobileDetail.tag("Unsaved draft", Tone.WARNING)),
                MobileDetail.hint("Required fields are marked with *"),
                cards);
    }

    private void saveMobile() {
        boolean valid = organization.validate();
        valid &= address.validate();
        valid &= financial.validate();
        valid &= assignment.validate();
        if (!valid) {
            return;
        }
        collect();
        if (!persist()) {
            Notification.show("A customer with this name already exists");
            return;
        }
        toList();
    }

    private void toList() {
        getUI().ifPresent(ui -> ui.navigate(CustomersListView.class));
    }

    // -------------------------------------------------------------- desktop

    @Override
    protected String entityLabel() {
        return "customer";
    }

    @Override
    protected BreadcrumbsItem listCrumb() {
        return new BreadcrumbsItem("Customers", CustomersListView.class);
    }

    @Override
    protected List<FormStepCard> steps() {
        AvatarPicker avatar = Components.avatarPicker("New customer").bindNameSource(nameInput);
        return List.of(
                Components.formStepCard().title("Organization").subtitle("The legal entity you're adding")
                        .content(avatar, organization).build(),
                Components.formStepCard().title("Address").subtitle("Where the customer is located").content(address).build(),
                Components.formStepCard().title("Financial & tax").subtitle("Invoicing setup · required for bill generation")
                        .content(financial).build(),
                Components.formStepCard().title("Assignment & plan").subtitle("Who's responsible and what tier")
                        .content(assignment).build());
    }

    private void buildPanels() {
        organization = panel("name", "legalName", "industry")
                .bind("name", nameInput).bind("legalName", legalInput).bind("industry", industryInput)
                .required("name", "Account name is required").build();
        address = panel("city", "region").bind("city", cityInput).bind("region", regionInput)
                .required("city", "City is required").build();
        financial = panel("vatId", "paymentTerms").bind("vatId", vatInput).bind("paymentTerms", termsInput).build();
        assignment = panel("tier", "status", "owner").bind("tier", tierInput).bind("status", statusInput)
                .bind("owner", ownerInput).required("tier", "Tier is required").required("status", "Status is required").build();
        organization.setBean(draft);
        address.setBean(draft);
        financial.setBean(draft);
        assignment.setBean(draft);
    }

    private EntityFormPanel.BeanBuilder<Customer> panel(String... properties) {
        return EntityFormPanel.bean(Customer.class).properties(properties).autoLabels(true)
                .responsiveSteps(steps -> steps.mobile(1).tablet(2).desktop(3)).noFooter();
    }

    @Override
    protected String displayName() {
        return nameInput.getValue();
    }

    @Override
    protected void onNameChange(Runnable callback) {
        nameInput.addValueChangeListener(e -> callback.run());
    }

    @Override
    protected boolean save() {
        collect();
        return persist();
    }

    @Override
    protected void onSaved() {
        toList();
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        if (!mobile) {
            super.beforeLeave(event);
        }
    }

    // --------------------------------------------------------------- shared

    private void collect() {
        draft.setName(nameInput.getValue());
        draft.setLegalName(legalInput.getValue());
        draft.setIndustry(industryInput.getValue());
        draft.setCity(cityInput.getValue());
        draft.setRegion(regionInput.getValue());
        draft.setVatId(vatInput.getValue());
        draft.setPaymentTerms(termsInput.getValue());
        draft.setTier(tierInput.getValue());
        draft.setStatus(statusInput.getValue());
        draft.setOwner(ownerInput.getValue());
    }

    private boolean persist() {
        if (service.existsByName(draft.getName())) {
            return false;
        }
        draft.setNumber(service.nextNumber());
        if (isBlank(draft.getLegalName())) {
            draft.setLegalName(draft.getName());
        }
        service.save(draft);
        return true;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
