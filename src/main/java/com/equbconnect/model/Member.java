package com.equbconnect.model;

import java.util.Objects;

/**
 * Represents a participating Equb member who contributes each round
 * and is eligible to receive the pooled payout once per cycle.
 *
 * OOP Concepts Demonstrated:
 * - Inheritance: Extends abstract class Person.
 * - Object class overrides: Overrides toString(), equals(), and hashCode()
 *   using the unique member ID (getId()).
 */
public class Member extends Person {

    private String username;
    private boolean active;
    private String joinedDate;
    private boolean hasReceivedPayoutInCycle;

    public Member() {
        // Default constructor required by Gson.
    }

    public Member(String id, String fullName, String phoneNumber, String email,
                  String username, boolean active, String joinedDate, boolean hasReceivedPayoutInCycle) {
        super(id, fullName, phoneNumber, email);
        setUsername(username);
        this.active = active;
        setJoinedDate(joinedDate);
        this.hasReceivedPayoutInCycle = hasReceivedPayoutInCycle;
    }

    @Override
    public String getRole() {
        return "MEMBER";
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be empty.");
        }
        this.username = username.trim().toLowerCase();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getJoinedDate() {
        return joinedDate;
    }

    public void setJoinedDate(String joinedDate) {
        if (joinedDate == null || joinedDate.trim().isEmpty()) {
            throw new IllegalArgumentException("Joined date cannot be empty.");
        }
        this.joinedDate = joinedDate.trim();
    }

    public boolean isHasReceivedPayoutInCycle() {
        return hasReceivedPayoutInCycle;
    }

    public void setHasReceivedPayoutInCycle(boolean hasReceivedPayoutInCycle) {
        this.hasReceivedPayoutInCycle = hasReceivedPayoutInCycle;
    }

    /**
     * Two Member objects represent the same Equb participant if they share the same member ID.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Member other)) {
            return false;
        }
        return Objects.equals(getId(), other.getId());
    }

    /**
     * Whenever equals() is overridden, hashCode() must match so collections like HashMap
     * and HashSet behave correctly.
     */
    @Override
    public int hashCode() {
        return Objects.hash(getId());
    }

    /**
     * Provides a clear, human-readable label for UI lists and log messages.
     */
    @Override
    public String toString() {
        String payoutTag = hasReceivedPayoutInCycle ? "Paid Out" : "Eligible";
        return getId() + " - " + getFullName() + " [" + payoutTag + "]";
    }
}
