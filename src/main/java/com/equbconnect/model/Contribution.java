package com.equbconnect.model;

/**
 * Links one Equb member to their payment requirement and proof for a specific cycle and round.
 */
public class Contribution {

    public static final String STATUS_UNPAID = "UNPAID";
    public static final String STATUS_PENDING = "PENDING_APPROVAL";
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_REJECTED = "REJECTED";

    private String contributionId;
    private String memberId;
    private String memberName;
    private int cycleNumber;
    private int roundNumber;
    private double expectedAmount;
    private String status;
    private PaymentProof paymentProof;
    private String paidDate;
    private String reviewerNote;

    public Contribution() {
        // Default constructor required by Gson.
    }

    public Contribution(String contributionId, String memberId, String memberName,
                        int cycleNumber, int roundNumber, double expectedAmount, String status) {
        setContributionId(contributionId);
        setMemberId(memberId);
        setMemberName(memberName);
        this.cycleNumber = cycleNumber;
        this.roundNumber = roundNumber;
        setExpectedAmount(expectedAmount);
        setStatus(status);
        this.reviewerNote = "";
    }

    public String getContributionId() {
        return contributionId;
    }

    public void setContributionId(String contributionId) {
        if (contributionId == null || contributionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Contribution ID cannot be empty.");
        }
        this.contributionId = contributionId.trim();
    }

    public String getMemberId() {
        return memberId;
    }

    public void setMemberId(String memberId) {
        if (memberId == null || memberId.trim().isEmpty()) {
            throw new IllegalArgumentException("Member ID cannot be empty.");
        }
        this.memberId = memberId.trim();
    }

    public String getMemberName() {
        return memberName;
    }

    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public void setCycleNumber(int cycleNumber) {
        this.cycleNumber = cycleNumber;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(int roundNumber) {
        this.roundNumber = roundNumber;
    }

    public double getExpectedAmount() {
        return expectedAmount;
    }

    public void setExpectedAmount(double expectedAmount) {
        if (expectedAmount <= 0) {
            throw new IllegalArgumentException("Expected amount must be positive.");
        }
        this.expectedAmount = expectedAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            throw new IllegalArgumentException("Contribution status cannot be empty.");
        }
        this.status = status.trim().toUpperCase();
    }

    public PaymentProof getPaymentProof() {
        return paymentProof;
    }

    public void setPaymentProof(PaymentProof paymentProof) {
        this.paymentProof = paymentProof;
    }

    public String getPaidDate() {
        return paidDate;
    }

    public void setPaidDate(String paidDate) {
        this.paidDate = paidDate;
    }

    public String getReviewerNote() {
        return reviewerNote;
    }

    public void setReviewerNote(String reviewerNote) {
        this.reviewerNote = reviewerNote == null ? "" : reviewerNote.trim();
    }

    @Override
    public String toString() {
        return memberId + " R" + roundNumber + " - " + status + " (" + String.format("%.2f ETB", expectedAmount) + ")";
    }
}
