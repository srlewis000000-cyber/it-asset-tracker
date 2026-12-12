package com.slewis.assettracker.model;

import java.util.regex.Pattern;

/** Someone who can be issued equipment or report a problem. */
public class Employee {
    // simple sanity check, not a full RFC 5322 validator
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[A-Za-z]{2,}$");

    private Integer id;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final String department;
    private boolean active;

    public Employee(String firstName, String lastName, String email, String department) {
        this(null, firstName, lastName, email, department, true);
    }

    public Employee(Integer id, String firstName, String lastName, String email, String department, boolean active) {
        this.id = id;
        this.firstName = Text.required(firstName, "First name");
        this.lastName = Text.required(lastName, "Last name");
        String cleanEmail = Text.required(email, "Email").toLowerCase();
        if (!EMAIL.matcher(cleanEmail).matches()) {
            throw new IllegalArgumentException("'" + email + "' is not a valid email address.");
        }
        this.email = cleanEmail;
        this.department = Text.required(department, "Department");
        this.active = active;
    }

    public Integer getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public String getDepartment() { return department; }
    public boolean isActive() { return active; }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public void setId(int id) {
        if (this.id != null) {
            throw new IllegalStateException("Employee already has id " + this.id);
        }
        this.id = id;
    }

    public void deactivate() {
        this.active = false;
    }

    @Override
    public String toString() {
        return "#" + id + " " + getFullName() + " (" + department + (active ? "" : ", inactive") + ")";
    }
}
