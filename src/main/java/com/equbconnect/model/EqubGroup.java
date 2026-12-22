package com.equbconnect.model;

/**
 * Represents the configuration and live rotation state of an Ethiopian Equb group.
 */
public class EqubGroup {

    private String groupId;
    private String groupName;
    private double contributionAmount; // Amount in ETB each active member pays per round
    private String frequency;          // Weekly, Bi-Weekly, or Monthly
    private int currentCycle;
    private int currentRound;
    private boolean cycleComplete;
    private boolean active;

    public EqubGroup() {
        // Default constructor required by Gson.
    }

    public EqubGroup(String groupId, String groupName, double contributionAmount,
                     String frequency, int currentCycle, int currentRound,
                     boolean cycleComplete, boolean active) {
        setGroupId(groupId);
        setGroupName(groupName);
        setContributionAmount(contributionAmount);
        setFrequency(frequency);
        setCurrentCycle(currentCycle);
        setCurrentRound(currentRound);
        this.cycleComplete = cycleComplete;
        this.active = active;
    }

    /**
     * Business rule: Expected pool = Contribution amount * Number of active participants.
     */
    public double calculateExpectedPool(int activeParticipantCount) {
        if (activeParticipantCount < 0) {
            throw new IllegalArgumentException("Active participant count cannot be negative.");
        }
        return contributionAmount * activeParticipantCount;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        if (groupId == null || groupId.trim().isEmpty()) {
            throw new IllegalArgumentException("Group ID cannot be empty.");
        }
        this.groupId = groupId.trim();
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        if (groupName == null || groupName.trim().isEmpty()) {
            throw new IllegalArgumentException("Group name cannot be empty.");
        }
        this.groupName = groupName.trim();
    }

    public double getContributionAmount() {
        return contributionAmount;
    }

    public void setContributionAmount(double contributionAmount) {
        if (contributionAmount <= 0) {
            throw new IllegalArgumentException("Contribution amount must be greater than zero ETB.");
        }
        this.contributionAmount = contributionAmount;
    }

    public String getFrequency() {
        return frequency;
    }

    public void setFrequency(String frequency) {
        if (frequency == null || frequency.trim().isEmpty()) {
            throw new IllegalArgumentException("Frequency cannot be empty.");
        }
        this.frequency = frequency.trim();
    }

    public int getCurrentCycle() {
        return currentCycle;
    }

    public void setCurrentCycle(int currentCycle) {
        if (currentCycle < 1) {
            throw new IllegalArgumentException("Cycle number must be at least 1.");
        }
        this.currentCycle = currentCycle;
    }

    public int getCurrentRound() {
        return currentRound;
    }

    public void setCurrentRound(int currentRound) {
        if (currentRound < 1) {
            throw new IllegalArgumentException("Round number must be at least 1.");
        }
        this.currentRound = currentRound;
    }

    public boolean isCycleComplete() {
        return cycleComplete;
    }

    public void setCycleComplete(boolean cycleComplete) {
        this.cycleComplete = cycleComplete;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return groupName + " (" + String.format("%.2f ETB", contributionAmount) + " / " + frequency + ")";
    }
}
