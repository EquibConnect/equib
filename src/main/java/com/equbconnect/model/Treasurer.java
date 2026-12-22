package com.equbconnect.model;

/**
 * Represents the Equb Treasurer responsible for reviewing payment proofs,
 * approving/rejecting contributions, running payout draws, and confirming payouts.
 *
 * OOP Concept: Inheritance (extends Person).
 */
public class Treasurer extends Person {

    private String assignedSince;

    public Treasurer() {
        // Default constructor required by Gson.
    }

    public Treasurer(String id, String fullName, String phoneNumber, String email, String assignedSince) {
        super(id, fullName, phoneNumber, email);
        setAssignedSince(assignedSince);
    }

    @Override
    public String getRole() {
        return "TREASURER";
    }

    public String getAssignedSince() {
        return assignedSince;
    }

    public void setAssignedSince(String assignedSince) {
        if (assignedSince == null || assignedSince.trim().isEmpty()) {
            throw new IllegalArgumentException("Assigned date cannot be empty.");
        }
        this.assignedSince = assignedSince.trim();
    }
}
