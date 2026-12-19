package com.holonplatform.vaadin.flow.demo.ui.formmode;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.Components;

/**
 * The two form-mode demo entities. {@link DemoContact} has 5 fields and so edits in a sheet; {@link DemoEmployee}
 * has 12 and so edits on a page. Both declare their form once, as an {@link EntityFormDefinition}.
 */
@Configuration
public class FormModeDemoConfig {

    @Bean
    DemoStore<DemoContact> contactStore() {
        DemoStore<DemoContact> store = new DemoStore<>(DemoContact::getId, DemoContact::setId,
                c -> c.fullName() + " " + c.getCompany());
        store.save(contact("Ada", "Lovelace", "ada@example.com", "+44 20 7946 0001", "Analytical Engines"));
        store.save(contact("Grace", "Hopper", "grace@example.com", "+1 555 0102", "Navy Labs"));
        store.save(contact("Alan", "Turing", "alan@example.com", "+44 20 7946 0003", "Bletchley Ltd"));
        return store;
    }

    @Bean
    DemoStore<DemoEmployee> employeeStore() {
        DemoStore<DemoEmployee> store = new DemoStore<>(DemoEmployee::getId, DemoEmployee::setId,
                e -> e.fullName() + " " + e.getDepartment());
        store.save(employee("Maria", "Schmidt", "Engineering"));
        store.save(employee("Elena", "Lindqvist", "Finance"));
        return store;
    }

    /** 5 fields: opens in a sheet. */
    public static EntityFormDefinition<DemoContact> contactForm(DemoStore<DemoContact> store) {
        return EntityFormDefinition.of(DemoContact.class, DemoContact::new, form -> form
                        .entityLabel("contact")
                        .returnToList("Contacts", ContactsListView.class)
                        .formStep("Contact", "Who they are", s -> s.fields("firstName", "lastName", "company"))
                        .formStep("Reach", "How to contact them", s -> s.fields("email", "phone")))
                .resource("contacts")
                .load(store::findById)
                .save(c -> saveContact(store, c));
    }

    /** The write itself refuses a user without the permission, so a bypassed UI cannot change data. */
    static String saveContact(DemoStore<DemoContact> store, DemoContact contact) {
        DemoAccess.requireToSave(contact.getId() == null);
        store.save(contact);
        return null;
    }

    /** Installs the application-wide access policy, once. */
    @Bean
    org.springframework.beans.factory.InitializingBean demoAccessPolicy() {
        return DemoAccess::install;
    }

    /** 12 fields: opens on a page. */
    public static EntityFormDefinition<DemoEmployee> employeeForm(DemoStore<DemoEmployee> store) {
        return EntityFormDefinition.of(DemoEmployee.class, DemoEmployee::new, form -> form
                        .entityLabel("employee")
                        .returnToList("Employees", EmployeesListView.class)
                        .formStep("Person", "Name and contact",
                                s -> s.fields("firstName", "lastName", "email", "phone"))
                        .formStep("Work", "Role and reporting line",
                                s -> s.fields("jobTitle", "department", "manager"))
                        .formStep("Address", "Where they live",
                                s -> s.fields("street", "city", "postalCode", "country")))
                .load(store::findById)
                .pages(EmployeeFormView.class, EmployeeFormView.class)
                .save(e -> {
                    store.save(e);
                    return null;
                });
    }

    private static DemoContact contact(String first, String last, String email, String phone, String company) {
        DemoContact c = new DemoContact();
        c.setFirstName(first);
        c.setLastName(last);
        c.setEmail(email);
        c.setPhone(phone);
        c.setCompany(company);
        return c;
    }

    private static DemoEmployee employee(String first, String last, String department) {
        DemoEmployee e = new DemoEmployee();
        e.setFirstName(first);
        e.setLastName(last);
        e.setDepartment(department);
        e.setEmail(first.toLowerCase() + "@example.com");
        e.setCity("Stockholm");
        return e;
    }
}
