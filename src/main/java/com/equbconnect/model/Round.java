package com.equbconnect.model;

/**
 * Summarizes the state of a single round inside an Equb cycle.
 */
public class Round {

    private int cycleNumber;
    private int roundNumber;
    private double expectedPool;
    private double collectedAmount;
    private String payoutRecipientId;
    private String payoutRecipientName;
    private boolean completed;

    public Round() {
        // Default constructor required by Gson.
    }

    public Round(int cycleNumber, int roundNumber, double expectedPool, double collectedAmount,
                 String payoutRecipientId, String payoutRecipientName, boolean completed) {
        this.cycleNumber = cycleNumber;
        this.roundNumber = roundNumber;
        this.expectedPool = expectedPool;
        this.collectedAmount = collectedAmount;
        this.payoutRecipientId = payoutRecipientId;
        this.payoutRecipientName = payoutRecipientName;
        this.completed = completed;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public double getExpectedPool() {
        return expectedPool;
    }

    public double getCollectedAmount() {
        return collectedAmount;
    }

    public String getPayoutRecipientId() {
        return payoutRecipientId;
    }

    public String getPayoutRecipientName() {
        return payoutRecipientName;
    }

    public boolean isCompleted() {
        return completed;
    }
}
