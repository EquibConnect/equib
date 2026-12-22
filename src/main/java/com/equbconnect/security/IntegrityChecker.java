package com.equbconnect.security;

import com.equbconnect.model.AuditEntry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides demonstration-level tamper detection for EqubConnect using SHA-256:
 * 1. A hash chain across every AuditEntry in audit-log.json.
 * 2. SHA-256 file checksums for all protected JSON data files stored in integrity.json.
 *
 * Important Academic Note:
 * This detects accidental corruption or casual editing of a data file or audit record.
 * It does NOT guarantee protection against an attacker who has full server access and
 * rewrites both the data files and integrity.json together.
 */
public class IntegrityChecker {

    public static final String STATUS_VERIFIED = "INTEGRITY VERIFIED";
    public static final String STATUS_WARNING = "INTEGRITY WARNING";
    public static final String GENESIS_HASH = "GENESIS";

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path dataDir;
    private final List<String> protectedFileNames;
    private IntegrityReport lastReport;

    public IntegrityChecker(Path dataDir, List<String> protectedFileNames) {
        this.dataDir = dataDir;
        this.protectedFileNames = new ArrayList<>(protectedFileNames);
        this.lastReport = new IntegrityReport(true, STATUS_VERIFIED, nowString(), new ArrayList<>());
    }

    /**
     * Appends a new hash-chained entry to the supplied audit log list.
     */
    public AuditEntry appendAuditEntry(List<AuditEntry> auditLog, String username,
                                       String action, String relatedRecordId, String details) {
        String previousHash = GENESIS_HASH;
        if (!auditLog.isEmpty()) {
            previousHash = auditLog.get(auditLog.size() - 1).getCurrentHash();
        }
        String timestamp = nowString();
        String safeUser = username == null ? "system" : username;
        String safeRecordId = relatedRecordId == null ? "-" : relatedRecordId;
        String safeDetails = details == null ? "" : details;

        String rawInput = timestamp + "|" + safeUser + "|" + action + "|" +
                safeRecordId + "|" + safeDetails + "|" + previousHash;
        String currentHash = HashUtil.sha256Hex(rawInput);

        AuditEntry entry = new AuditEntry(
                timestamp, safeUser, action, safeRecordId, safeDetails, previousHash, currentHash);
        auditLog.add(entry);
        return entry;
    }

    /**
     * Computes fresh SHA-256 checksums for all protected JSON files that currently exist.
     */
    public Map<String, String> computeCurrentChecksums() throws IOException {
        Map<String, String> checksums = new LinkedHashMap<>();
        for (String fileName : protectedFileNames) {
            Path filePath = dataDir.resolve(fileName);
            if (Files.exists(filePath)) {
                checksums.put(fileName, HashUtil.sha256FileHex(filePath));
            }
        }
        return checksums;
    }

    /**
     * Verifies both the stored JSON file checksums and the audit-log hash chain.
     */
    public IntegrityReport verifyAll(Map<String, String> storedChecksums,
                                     List<AuditEntry> auditLog) {
        List<String> issues = new ArrayList<>();

        // 1. Verify file checksums against integrity.json
        for (String fileName : protectedFileNames) {
            Path filePath = dataDir.resolve(fileName);
            String expectedHash = storedChecksums == null ? null : storedChecksums.get(fileName);

            if (expectedHash == null && !Files.exists(filePath)) {
                continue;
            }
            if (expectedHash != null && !Files.exists(filePath)) {
                issues.add("Missing protected file: " + fileName);
                continue;
            }
            if (expectedHash == null && Files.exists(filePath)) {
                issues.add("Protected file has no stored checksum: " + fileName);
                continue;
            }
            try {
                String actualHash = HashUtil.sha256FileHex(filePath);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    issues.add("Checksum mismatch detected in " + fileName +
                            " (file was modified outside the server).");
                }
            } catch (IOException ex) {
                issues.add("Could not read " + fileName + " during integrity check: " + ex.getMessage());
            }
        }

        // 2. Verify audit log hash chain
        String expectedPrevHash = GENESIS_HASH;
        for (int i = 0; i < auditLog.size(); i++) {
            AuditEntry entry = auditLog.get(i);
            if (!expectedPrevHash.equals(entry.getPreviousHash())) {
                issues.add("Audit log chain broken at entry #" + (i + 1) +
                        " (" + entry.getAction() + "): previousHash mismatch.");
            }
            String recalculatedHash = HashUtil.sha256Hex(entry.toHashInput());
            if (!recalculatedHash.equals(entry.getCurrentHash())) {
                issues.add("Audit log entry #" + (i + 1) +
                        " (" + entry.getAction() + ") hash mismatch: entry content was altered.");
            }
            expectedPrevHash = entry.getCurrentHash();
        }

        boolean verified = issues.isEmpty();
        String status = verified ? STATUS_VERIFIED : STATUS_WARNING;
        this.lastReport = new IntegrityReport(verified, status, nowString(), issues);
        return this.lastReport;
    }

    public IntegrityReport getLastReport() {
        return lastReport;
    }

    private String nowString() {
        return LocalDateTime.now().format(TS_FORMAT);
    }

    /**
     * Immutable result object describing the latest integrity verification run.
     */
    public static final class IntegrityReport {
        private final boolean verified;
        private final String statusLabel;
        private final String checkedAt;
        private final List<String> issues;

        public IntegrityReport(boolean verified, String statusLabel, String checkedAt, List<String> issues) {
            this.verified = verified;
            this.statusLabel = statusLabel;
            this.checkedAt = checkedAt;
            this.issues = new ArrayList<>(issues);
        }

        public boolean isVerified() {
            return verified;
        }

        public String getStatusLabel() {
            return statusLabel;
        }

        public String getCheckedAt() {
            return checkedAt;
        }

        public List<String> getIssues() {
            return new ArrayList<>(issues);
        }
    }
}
