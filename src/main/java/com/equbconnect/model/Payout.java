package com.equbconnect.model;

/**
 * Permanent record of a confirmed Equb payout draw for a specific cycle and round.
 */
public class Payout {

    private String payoutId;
    private int cycleNumber;
    private int roundNumber;
    private String recipientMemberId;
    private String recipientMemberName;
    private double amount;
    private String policyUsed;
    private String confirmedBy;
    private String payoutDate;
    private boolean confirmed;

    public Payout() {
        // Default constructor required by Gson.
    }

    public Payout(String payoutId, int cycleNumber, int roundNumber, String recipientMemberId,
                  String recipientMemberName, double amount, String policyUsed,
                  String confirmedBy, String payoutDate, boolean confirmed) {
        this.payoutId = payoutId;
        this.cycleNumber = cycleNumber;
        this.roundNumber = roundNumber;
        this.recipientMemberId = recipientMemberId;
        this.recipientMemberName = recipientMemberName;
        this.amount = amount;
        this.policyUsed = policyUsed;
        this.confirmedBy = confirmedBy;
        this.payoutDate = payoutDate;
        this.confirmed = confirmed;
    }

    public String getPayoutId() {
        return payoutId;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public String getRecipientMemberId() {
        return recipientMemberId;
    }

    public String getRecipientMemberName() {
        return recipientMemberName;
    }

    public double getAmount() {
        return amount;
    }

    public String getPolicyUsed() {
        return policyUsed;
    }

    public String getConfirmedBy() {
        return confirmedBy;
    }

    public String getPayoutDate() {
        return payoutDate;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public void setConfirmed(boolean confirmed) {
        this.confirmed = confirmed;
    }

    public void setConfirmedBy(String confirmedBy) {
        this.confirmedBy = confirmedBy;
    }

    public void setPayoutDate(String payoutDate) {
        this.payoutDate = payoutDate;
    }

    @Override
    public String toString() {
        return "Cycle " + cycleNumber + " Round " + roundNumber + ": " +
                recipientMemberName + " (" + String.format("%.2f ETB", amount) + ")";
    }
}
