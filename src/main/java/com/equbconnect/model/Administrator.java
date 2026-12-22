package com.equbconnect.model;

/**
 * Represents the Equb Administrator responsible for registering members,
 * configuring the Equb group, viewing audit logs, and checking data integrity.
 *
 * OOP Concept: Inheritance (extends Person).
 */
public class Administrator extends Person {

    private String officeTitle;

    public Administrator() {
        // Default constructor required by Gson.
    }

    public Administrator(String id, String fullName, String phoneNumber, String email, String officeTitle) {
        super(id, fullName, phoneNumber, email);
        setOfficeTitle(officeTitle);
    }

    @Override
    public String getRole() {
        return "ADMINISTRATOR";
    }

    public String getOfficeTitle() {
        return officeTitle;
    }

    public void setOfficeTitle(String officeTitle) {
        if (officeTitle == null || officeTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("Office title cannot be empty.");
        }
        this.officeTitle = officeTitle.trim();
    }
}
