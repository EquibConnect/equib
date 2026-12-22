package com.equbconnect.model;

/**
 * Abstract base class representing any person who interacts with EqubConnect.
 *
 * OOP Concepts Demonstrated:
 * - Abstraction: Person cannot be instantiated directly; subclasses supply role-specific behavior.
 * - Encapsulation: Private fields are modified only through validated setter methods.
 * - Inheritance: Member, Treasurer, and Administrator inherit shared identity attributes.
 */
public abstract class Person {

    private String id;
    private String fullName;
    private String phoneNumber;
    private String email;

    protected Person() {
        // Default constructor required by Gson during JSON deserialization.
    }

    protected Person(String id, String fullName, String phoneNumber, String email) {
        setId(id);
        setFullName(fullName);
        setPhoneNumber(phoneNumber);
        setEmail(email);
    }

    /**
     * Subclasses must return their exact EqubConnect role name.
     */
    public abstract String getRole();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("ID cannot be empty.");
        }
        this.id = id.trim();
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Full name cannot be empty.");
        }
        this.fullName = fullName.trim();
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Phone number cannot be empty.");
        }
        this.phoneNumber = phoneNumber.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || email.trim().isEmpty() || !email.contains("@")) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        this.email = email.trim();
    }

    @Override
    public String toString() {
        return fullName + " (" + id + " - " + getRole() + ")";
    }
}
