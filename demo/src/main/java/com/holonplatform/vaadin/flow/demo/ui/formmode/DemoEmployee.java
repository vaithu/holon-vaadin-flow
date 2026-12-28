package com.holonplatform.vaadin.flow.demo.ui.formmode;

/** Demo entity with 12 input fields: at or above the default threshold of 10, so create and edit open a page. */
public class DemoEmployee {

    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String jobTitle;
    private String department;
    private String manager;
    private String street;
    private String city;
    private String postalCode;
    private String country;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String v) { this.firstName = v; }
    public String getLastName() { return lastName; }
    public void setLastName(String v) { this.lastName = v; }
    public String getEmail() { return email; }
    public void setEmail(String v) { this.email = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { this.phone = v; }
    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String v) { this.jobTitle = v; }
    public String getDepartment() { return department; }
    public void setDepartment(String v) { this.department = v; }
    public String getManager() { return manager; }
    public void setManager(String v) { this.manager = v; }
    public String getStreet() { return street; }
    public void setStreet(String v) { this.street = v; }
    public String getCity() { return city; }
    public void setCity(String v) { this.city = v; }
    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String v) { this.postalCode = v; }
    public String getCountry() { return country; }
    public void setCountry(String v) { this.country = v; }

    public String fullName() {
        return (firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName);
    }
}
