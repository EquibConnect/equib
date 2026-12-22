package com.equbconnect.storage;

import com.equbconnect.model.AuditEntry;
import com.equbconnect.model.Contribution;
import com.equbconnect.model.EqubGroup;
import com.equbconnect.model.Member;
import com.equbconnect.model.PaymentProof;
import com.equbconnect.model.Payout;
import com.equbconnect.model.UserAccount;
import com.equbconnect.security.IntegrityChecker;
import com.equbconnect.security.PasswordHasher;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles all persistent JSON file I/O on the server.
 *
 * Key Guarantees:
 * - Creates data/ and data/payment-proofs/ automatically.
 * - Seeds sample academic demonstration data ONLY on a fresh install (never overwrites existing data).
 * - Reports corrupted JSON files with a clear StorageException and refuses to overwrite them silently.
 * - Updates SHA-256 checksums in integrity.json whenever protected data is legitimately saved by the server.
 */
public class JsonStorage {

    public static final String MEMBERS_FILE = "members.json";
    public static final String ACCOUNTS_FILE = "accounts.json";
    public static final String GROUPS_FILE = "equb-groups.json";
    public static final String CONTRIBUTIONS_FILE = "contributions.json";
    public static final String PAYOUTS_FILE = "payouts.json";
    public static final String AUDIT_LOG_FILE = "audit-log.json";
    public static final String INTEGRITY_FILE = "integrity.json";
    public static final String PROOFS_DIR_NAME = "payment-proofs";

    public static final List<String> PROTECTED_FILES = Arrays.asList(
            MEMBERS_FILE, ACCOUNTS_FILE, GROUPS_FILE,
            CONTRIBUTIONS_FILE, PAYOUTS_FILE, AUDIT_LOG_FILE
    );

    // Tiny valid 1x1 PNG fallback used if Graphics2D isn't available when creating a sample receipt
    private static final String FALLBACK_PNG_BASE64 =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";

    private final Path dataDir;
    private final Path proofsDir;
    private final Gson gson;

    private List<Member> members = new ArrayList<>();
    private List<UserAccount> accounts = new ArrayList<>();
    private List<EqubGroup> groups = new ArrayList<>();
    private List<Contribution> contributions = new ArrayList<>();
    private List<Payout> payouts = new ArrayList<>();
    private List<AuditEntry> auditLog = new ArrayList<>();
    private Map<String, String> integrityChecksums = new LinkedHashMap<>();

    public JsonStorage(Path dataDir) {
        this.dataDir = dataDir;
        this.proofsDir = dataDir.resolve(PROOFS_DIR_NAME);
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    /**
     * Initializes directories, seeds demo data on first run, loads all JSON files,
     * and returns the startup IntegrityChecker report.
     */
    public IntegrityChecker.IntegrityReport initializeAndLoad(IntegrityChecker integrityChecker)
            throws StorageException {
        try {
            Files.createDirectories(dataDir);
            Files.createDirectories(proofsDir);
        } catch (IOException ex) {
            throw new StorageException("Failed to create data directories at " + dataDir, ex);
        }

        boolean hasAnyCoreFile = false;
        for (String fileName : PROTECTED_FILES) {
            if (Files.exists(dataDir.resolve(fileName))) {
                hasAnyCoreFile = true;
                break;
            }
        }

        if (!hasAnyCoreFile) {
            seedSampleData(integrityChecker);
            saveAllDataAndChecksums(integrityChecker);
            System.out.println("[EqubConnect Server] Fresh data directory detected. Seeded sample Ethiopian Equb data.");
        } else {
            loadAllFiles();
        }

        return integrityChecker.verifyAll(integrityChecksums, auditLog);
    }

    /**
     * Loads every JSON file, throwing a clear error without overwriting if any file is corrupted.
     */
    private void loadAllFiles() throws StorageException {
        members = readListFile(MEMBERS_FILE, new TypeToken<List<Member>>() {}.getType());
        accounts = readListFile(ACCOUNTS_FILE, new TypeToken<List<UserAccount>>() {}.getType());
        groups = readListFile(GROUPS_FILE, new TypeToken<List<EqubGroup>>() {}.getType());
        contributions = readListFile(CONTRIBUTIONS_FILE, new TypeToken<List<Contribution>>() {}.getType());
        payouts = readListFile(PAYOUTS_FILE, new TypeToken<List<Payout>>() {}.getType());
        auditLog = readListFile(AUDIT_LOG_FILE, new TypeToken<List<AuditEntry>>() {}.getType());
        integrityChecksums = readMapFile(INTEGRITY_FILE);
    }

    private <T> List<T> readListFile(String fileName, Type type) throws StorageException {
        Path path = dataDir.resolve(fileName);
        if (!Files.exists(path)) {
            return new ArrayList<>();
        }
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            if (json.trim().isEmpty()) {
                throw new StorageException("Corrupted data file (empty): " + path +
                        ". Refusing to overwrite. Please inspect or restore it.");
            }
            List<T> loaded = gson.fromJson(json, type);
            if (loaded == null) {
                throw new StorageException("Corrupted data file (null JSON): " + path +
                        ". Refusing to overwrite.");
            }
            return loaded;
        } catch (JsonSyntaxException ex) {
            throw new StorageException("Corrupted JSON syntax in " + path +
                    ". Refusing to overwrite existing records! Details: " + ex.getMessage(), ex);
        } catch (IOException ex) {
            throw new StorageException("Failed to read " + path + ": " + ex.getMessage(), ex);
        }
    }

    private Map<String, String> readMapFile(String fileName) throws StorageException {
        Path path = dataDir.resolve(fileName);
        if (!Files.exists(path)) {
            return new LinkedHashMap<>();
        }
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            Type type = new TypeToken<LinkedHashMap<String, String>>() {}.getType();
            Map<String, String> loaded = gson.fromJson(json, type);
            return loaded == null ? new LinkedHashMap<>() : loaded;
        } catch (JsonSyntaxException ex) {
            throw new StorageException("Corrupted JSON syntax in " + path +
                    ". Details: " + ex.getMessage(), ex);
        } catch (IOException ex) {
            throw new StorageException("Failed to read " + path + ": " + ex.getMessage(), ex);
        }
    }

    /**
     * Persists all data files and refreshes integrity.json checksums.
     */
    public void saveAllDataAndChecksums(IntegrityChecker integrityChecker) throws StorageException {
        try {
            writeJson(MEMBERS_FILE, members);
            writeJson(ACCOUNTS_FILE, accounts);
            writeJson(GROUPS_FILE, groups);
            writeJson(CONTRIBUTIONS_FILE, contributions);
            writeJson(PAYOUTS_FILE, payouts);
            writeJson(AUDIT_LOG_FILE, auditLog);

            integrityChecksums = integrityChecker.computeCurrentChecksums();
            writeJson(INTEGRITY_FILE, integrityChecksums);
        } catch (IOException ex) {
            throw new StorageException("Failed to save data files: " + ex.getMessage(), ex);
        }
    }

    private void writeJson(String fileName, Object data) throws IOException {
        Path target = dataDir.resolve(fileName);
        String json = gson.toJson(data);
        Files.writeString(target, json, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }

    /**
     * Reloads audit-log and integrity checksums from disk so an admin's live
     * "Re-verify Integrity" action detects external edits made while the server is running.
     */
    public IntegrityChecker.IntegrityReport reverifyFromDisk(IntegrityChecker integrityChecker)
            throws StorageException {
        List<AuditEntry> diskAudit = readListFile(AUDIT_LOG_FILE, new TypeToken<List<AuditEntry>>() {}.getType());
        Map<String, String> diskChecksums = readMapFile(INTEGRITY_FILE);
        return integrityChecker.verifyAll(diskChecksums, diskAudit);
    }

    /**
     * Seeds realistic Ethiopian Equb sample data for classroom demonstration.
     * Every password is hashed with PBKDF2WithHmacSHA256 + unique random salt.
     */
    private void seedSampleData(IntegrityChecker integrityChecker) {
        members = new ArrayList<>();
        accounts = new ArrayList<>();
        groups = new ArrayList<>();
        contributions = new ArrayList<>();
        payouts = new ArrayList<>();
        auditLog = new ArrayList<>();

        // 1. Equb Group: 1,000 ETB Monthly, currently at Cycle 1, Round 3
        EqubGroup group = new EqubGroup(
                "GRP-001", "Addis Unity Equb", 1000.00, "Monthly", 1, 3, false, true);
        groups.add(group);

        // 2. Administrator & Treasurer Accounts (demo passwords documented in README.md)
        PasswordHasher.HashedCredential adminCred = PasswordHasher.createCredential("Admin@123");
        accounts.add(new UserAccount("admin", "ADMINISTRATOR", "ADM-001",
                "Dr. Dawit Tesfaye", adminCred.hash, adminCred.salt, adminCred.iterations, true));

        PasswordHasher.HashedCredential treasurerCred = PasswordHasher.createCredential("Treasurer@123");
        accounts.add(new UserAccount("treasurer", "TREASURER", "TRS-001",
                "Selamawit Bekele", treasurerCred.hash, treasurerCred.salt, treasurerCred.iterations, true));

        // 3. Ten sample Ethiopian Equb members
        String[][] sampleMembers = {
                {"EQB-001", "Abebe Bikila",       "+251-911-100001", "abebe@aau.edu.et",   "member1",  "2026-01-05", "true"},
                {"EQB-002", "Tigist Alemu",       "+251-911-100002", "tigist@aau.edu.et",  "member2",  "2026-01-05", "true"},
                {"EQB-003", "Yonas Mekonnen",     "+251-911-100003", "yonas@aau.edu.et",   "member3",  "2026-01-06", "false"},
                {"EQB-004", "Meron Haile",        "+251-911-100004", "meron@aau.edu.et",   "member4",  "2026-01-06", "false"},
                {"EQB-005", "Bereket Girma",      "+251-911-100005", "bereket@aau.edu.et", "member5",  "2026-01-07", "false"},
                {"EQB-006", "Hanna Tadesse",      "+251-911-100006", "hanna@aau.edu.et",   "member6",  "2026-01-07", "false"},
                {"EQB-007", "Solomon Kebede",     "+251-911-100007", "solomon@aau.edu.et", "member7",  "2026-01-08", "false"},
                {"EQB-008", "Rahel Worku",        "+251-911-100008", "rahel@aau.edu.et",   "member8",  "2026-01-08", "false"},
                {"EQB-009", "Daniel Assefa",      "+251-911-100009", "daniel@aau.edu.et",  "member9",  "2026-01-09", "false"},
                {"EQB-010", "Bethlehem Desta",    "+251-911-100010", "beth@aau.edu.et",    "member10", "2026-01-09", "false"}
        };

        for (String[] row : sampleMembers) {
            boolean alreadyPaidOut = Boolean.parseBoolean(row[6]);
            Member member = new Member(row[0], row[1], row[2], row[3], row[4], true, row[5], alreadyPaidOut);
            members.add(member);

            PasswordHasher.HashedCredential memberCred = PasswordHasher.createCredential("Member@123");
            accounts.add(new UserAccount(row[4], "MEMBER", row[0], row[1],
                    memberCred.hash, memberCred.salt, memberCred.iterations, true));
        }

        // 4. Two prior confirmed payouts for Cycle 1 (Rounds 1 and 2)
        payouts.add(new Payout("PAY-C1R1", 1, 1, "EQB-001", "Abebe Bikila",
                10000.00, "RandomPayoutPolicy (SecureRandom)", "treasurer", "2026-02-28", true));
        payouts.add(new Payout("PAY-C1R2", 1, 2, "EQB-002", "Tigist Alemu",
                10000.00, "RandomPayoutPolicy (SecureRandom)", "treasurer", "2026-03-31", true));

        // 5. Round 3 contributions: 4 PAID, 2 PENDING_APPROVAL (with sample proof files), 4 UNPAID
        String sampleProofBytesPath = writeSampleProofFile("PRF-DEMO-005.png", "EQB-005", "Bereket Girma", 3, 1000.00);
        String sampleProofBytesPath2 = writeSampleProofFile("PRF-DEMO-006.png", "EQB-006", "Hanna Tadesse", 3, 1000.00);

        for (int i = 0; i < members.size(); i++) {
            Member m = members.get(i);
            String contribId = String.format("CTR-C1R3-%s", m.getId());
            Contribution c = new Contribution(contribId, m.getId(), m.getFullName(),
                    1, 3, 1000.00, Contribution.STATUS_UNPAID);

            if (i < 4) {
                c.setStatus(Contribution.STATUS_PAID);
                c.setPaidDate("2026-04-0" + (i + 2));
                c.setReviewerNote("Verified CBE bank transfer.");
                PaymentProof proof = new PaymentProof("PRF-DEMO-00" + (i + 1), m.getId(), 3,
                        "cbe_receipt_" + m.getId().toLowerCase() + ".png",
                        "", "2026-04-0" + (i + 1), 0L);
                proof.setVerificationStatus(PaymentProof.STATUS_APPROVED);
                proof.setTreasurerDecision("Verified CBE bank transfer.");
                proof.setDecidedBy("treasurer");
                proof.setDecidedDate("2026-04-0" + (i + 2));
                c.setPaymentProof(proof);
            } else if (i == 4) {
                c.setStatus(Contribution.STATUS_PENDING);
                long size = safeFileSize(sampleProofBytesPath);
                PaymentProof proof = new PaymentProof("PRF-DEMO-005", m.getId(), 3,
                        "telebirr_bereket_r3.png", sampleProofBytesPath, "2026-04-06", size);
                c.setPaymentProof(proof);
            } else if (i == 5) {
                c.setStatus(Contribution.STATUS_PENDING);
                long size = safeFileSize(sampleProofBytesPath2);
                PaymentProof proof = new PaymentProof("PRF-DEMO-006", m.getId(), 3,
                        "cbe_hanna_r3.png", sampleProofBytesPath2, "2026-04-07", size);
                c.setPaymentProof(proof);
            }
            contributions.add(c);
        }

        // 6. Initial hash-chained audit records
        integrityChecker.appendAuditEntry(auditLog, "system", "SERVER_INIT", "GRP-001",
                "Initialized Addis Unity Equb (1000.00 ETB, Monthly) with 10 sample members.");
        integrityChecker.appendAuditEntry(auditLog, "treasurer", "PAYOUT_CONFIRMED", "PAY-C1R1",
                "Confirmed Round 1 payout of 10000.00 ETB to Abebe Bikila (EQB-001).");
        integrityChecker.appendAuditEntry(auditLog, "treasurer", "PAYOUT_CONFIRMED", "PAY-C1R2",
                "Confirmed Round 2 payout of 10000.00 ETB to Tigist Alemu (EQB-002).");
    }

    private String writeSampleProofFile(String fileName, String memberId, String fullName,
                                        int roundNumber, double amount) {
        Path target = proofsDir.resolve(fileName);
        try {
            // Try creating a readable sample receipt image; fall back to minimal PNG bytes if headless AWT fails
            byte[] pngBytes = createSampleReceiptPng(memberId, fullName, roundNumber, amount);
            Files.write(target, pngBytes);
            return target.toString();
        } catch (Exception ex) {
            try {
                Files.write(target, Base64.getDecoder().decode(FALLBACK_PNG_BASE64));
                return target.toString();
            } catch (IOException ignored) {
                return "";
            }
        }
    }

    private byte[] createSampleReceiptPng(String memberId, String fullName, int roundNumber, double amount)
            throws IOException {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
                520, 280, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        g.setColor(new java.awt.Color(248, 250, 252));
        g.fillRect(0, 0, 520, 280);
        g.setColor(new java.awt.Color(15, 23, 42));
        g.fillRect(0, 0, 520, 58);
        g.setColor(java.awt.Color.WHITE);
        g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 20));
        g.drawString("DEMO PAYMENT RECEIPT", 24, 36);
        g.setColor(new java.awt.Color(30, 41, 59));
        g.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 15));
        g.drawString("Equb Group: Addis Unity Equb", 24, 96);
        g.drawString("Member: " + fullName + " (" + memberId + ")", 24, 128);
        g.drawString("Round: Cycle 1 - Round " + roundNumber, 24, 160);
        g.drawString(String.format("Amount Paid: %.2f ETB", amount), 24, 192);
        g.setColor(new java.awt.Color(37, 99, 235));
        g.drawString("Note: Academic sample proof for classroom review.", 24, 236);
        g.dispose();

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private long safeFileSize(String path) {
        if (path == null || path.isEmpty()) {
            return 0L;
        }
        try {
            return Files.size(Path.of(path));
        } catch (IOException ex) {
            return 0L;
        }
    }

    public Path getDataDir() {
        return dataDir;
    }

    public Path getProofsDir() {
        return proofsDir;
    }

    public List<Member> getMembers() {
        return members;
    }

    public List<UserAccount> getAccounts() {
        return accounts;
    }

    public List<EqubGroup> getGroups() {
        return groups;
    }

    public EqubGroup getPrimaryGroup() {
        if (groups.isEmpty()) {
            throw new IllegalStateException("No Equb group is configured on the server.");
        }
        return groups.get(0);
    }

    public List<Contribution> getContributions() {
        return contributions;
    }

    public List<Payout> getPayouts() {
        return payouts;
    }

    public List<AuditEntry> getAuditLog() {
        return auditLog;
    }

    public Map<String, String> getIntegrityChecksums() {
        return integrityChecksums;
    }

    /**
     * Checked exception thrown when JSON storage fails or detects corrupted files.
     */
    public static class StorageException extends Exception {
        public StorageException(String message) {
            super(message);
        }

        public StorageException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
