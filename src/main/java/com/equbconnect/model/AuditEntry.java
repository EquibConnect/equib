package com.equbconnect.model;

/**
 * Represents one tamper-evident entry in the server's hash-chained audit log.
 * Each entry stores the SHA-256 hash of the previous entry so edits to older
 * records break the chain and are immediately detected.
 */
public class AuditEntry {

    private String timestamp;
    private String username;
    private String action;
    private String relatedRecordId;
    private String details;
    private String previousHash;
    private String currentHash;

    public AuditEntry() {
        // Default constructor required by Gson.
    }

    public AuditEntry(String timestamp, String username, String action, String relatedRecordId,
                      String details, String previousHash, String currentHash) {
        this.timestamp = timestamp;
        this.username = username;
        this.action = action;
        this.relatedRecordId = relatedRecordId;
        this.details = details;
        this.previousHash = previousHash;
        this.currentHash = currentHash;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public String getUsername() {
        return username;
    }

    public String getAction() {
        return action;
    }

    public String getRelatedRecordId() {
        return relatedRecordId;
    }

    public String getDetails() {
        return details;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public String getCurrentHash() {
        return currentHash;
    }

    /**
     * Canonical string used when computing this entry's SHA-256 hash.
     */
    public String toHashInput() {
        return timestamp + "|" + username + "|" + action + "|" +
                relatedRecordId + "|" + details + "|" + previousHash;
    }
}
