package com.equbconnect.model;

/**
 * Metadata for an uploaded payment proof file stored on the server.
 * Note: Uploading proof does NOT automatically mark a payment as paid;
 * the Treasurer must manually review and approve or reject it.
 */
public class PaymentProof {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private String proofId;
    private String memberId;
    private int roundNumber;
    private String fileName;
    private String serverFilePath;
    private String submissionDate;
    private String verificationStatus;
    private String treasurerDecision;
    private String decidedBy;
    private String decidedDate;
    private long fileSizeBytes;

    public PaymentProof() {
        // Default constructor required by Gson.
    }

    public PaymentProof(String proofId, String memberId, int roundNumber, String fileName,
                        String serverFilePath, String submissionDate, long fileSizeBytes) {
        this.proofId = proofId;
        this.memberId = memberId;
        this.roundNumber = roundNumber;
        this.fileName = fileName;
        this.serverFilePath = serverFilePath;
        this.submissionDate = submissionDate;
        this.verificationStatus = STATUS_PENDING;
        this.treasurerDecision = "Awaiting treasurer review";
        this.decidedBy = "";
        this.decidedDate = "";
        this.fileSizeBytes = fileSizeBytes;
    }

    public String getProofId() {
        return proofId;
    }

    public String getMemberId() {
        return memberId;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public String getFileName() {
        return fileName;
    }

    public String getServerFilePath() {
        return serverFilePath;
    }

    public String getSubmissionDate() {
        return submissionDate;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public String getTreasurerDecision() {
        return treasurerDecision;
    }

    public void setTreasurerDecision(String treasurerDecision) {
        this.treasurerDecision = treasurerDecision == null ? "" : treasurerDecision.trim();
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public void setDecidedBy(String decidedBy) {
        this.decidedBy = decidedBy == null ? "" : decidedBy.trim();
    }

    public String getDecidedDate() {
        return decidedDate;
    }

    public void setDecidedDate(String decidedDate) {
        this.decidedDate = decidedDate == null ? "" : decidedDate.trim();
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }
}
