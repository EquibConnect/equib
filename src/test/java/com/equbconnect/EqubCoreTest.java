package com.equbconnect;

import static org.junit.jupiter.api.Assertions.*;

import com.equbconnect.model.AuditEntry;
import com.equbconnect.model.Contribution;
import com.equbconnect.model.EqubGroup;
import com.equbconnect.model.Member;
import com.equbconnect.model.Payout;
import com.equbconnect.model.UserAccount;
import com.equbconnect.policy.PayoutPolicy;
import com.equbconnect.policy.RandomPayoutPolicy;
import com.equbconnect.policy.SequentialPayoutPolicy;
import com.equbconnect.security.IntegrityChecker;
import com.equbconnect.security.PasswordHasher;
import com.equbconnect.service.AuthService;
import com.equbconnect.service.ContributionService;
import com.equbconnect.service.MemberService;
import com.equbconnect.service.PayoutService;
import com.equbconnect.storage.JsonStorage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * JUnit 5 unit tests covering EqubConnect's core OOP models, business rules,
 * payment proof validation, payout rotation, persistence, and security features.
 */
class EqubCoreTest {

    @TempDir
    Path tempDir;

    @Test
    void passwordHashingUsesUniqueSaltAndRejectsWrongPassword() {
        PasswordHasher.HashedCredential c1 = PasswordHasher.createCredential("Secret@123");
        PasswordHasher.HashedCredential c2 = PasswordHasher.createCredential("Secret@123");

        assertNotEquals("Secret@123", c1.hash);
        assertNotEquals(c1.salt, c2.salt);
        assertNotEquals(c1.hash, c2.hash);
        assertTrue(PasswordHasher.verifyPassword("Secret@123", c1.hash, c1.salt, c1.iterations));
        assertFalse(PasswordHasher.verifyPassword("WrongPass", c1.hash, c1.salt, c1.iterations));
    }

    @Test
    void memberEqualityAndHashCodeUseUniqueId() {
        Member m1 = new Member("EQB-001", "Abebe Bikila", "+251-911-1", "a@aau.edu.et",
                "abebe", true, "2026-01-01", false);
        Member m2 = new Member("EQB-001", "Abebe B.", "+251-911-2", "ab@aau.edu.et",
                "abebe2", false, "2026-01-02", true);
        Member m3 = new Member("EQB-002", "Tigist Alemu", "+251-911-3", "t@aau.edu.et",
                "tigist", true, "2026-01-01", false);

        assertEquals(m1, m2);
        assertEquals(m1.hashCode(), m2.hashCode());
        assertNotEquals(m1, m3);
        assertTrue(m1.toString().contains("EQB-001"));
    }

    @Test
    void duplicateMemberIdIsRejectedAndExpectedPoolCalculated() {
        List<Member> members = new ArrayList<>();
        List<UserAccount> accounts = new ArrayList<>();
        MemberService service = new MemberService(members, accounts);

        service.registerMember("EQB-001", "Abebe", "+251-911-1", "a@aau.edu.et", "user1", "Pass@123");
        service.registerMember("EQB-002", "Tigist", "+251-911-2", "t@aau.edu.et", "user2", "Pass@123");

        assertThrows(IllegalArgumentException.class, () ->
                service.registerMember("EQB-001", "Duplicate", "+251-911-3", "d@aau.edu.et", "user3", "Pass@123"));

        EqubGroup group = new EqubGroup("GRP-1", "Test Equb", 1000.0, "Monthly", 1, 1, false, true);
        assertEquals(2000.0, group.calculateExpectedPool(service.getActiveMembers().size()), 0.001);
    }

    @Test
    void paymentProofValidationAndManualApprovalFlow() throws Exception {
        List<Member> members = new ArrayList<>();
        List<UserAccount> accounts = new ArrayList<>();
        List<Contribution> contributions = new ArrayList<>();
        MemberService memberService = new MemberService(members, accounts);
        Member m = memberService.registerMember("EQB-001", "Bereket", "+251-911-1",
                "b@aau.edu.et", "bereket", "Pass@123");
        EqubGroup group = new EqubGroup("GRP-1", "Test Equb", 1000.0, "Monthly", 1, 1, false, true);

        ContributionService contribService = new ContributionService(
                contributions, memberService, tempDir.resolve("proofs"), 1024L);

        String smallPng = Base64.getEncoder().encodeToString("PNGDATA".getBytes(StandardCharsets.UTF_8));
        Contribution submitted = contribService.submitPaymentProof(group, m, 1, "receipt.png", smallPng);
        assertEquals(Contribution.STATUS_PENDING, submitted.getStatus());

        // Reject invalid file extension
        assertThrows(IllegalArgumentException.class, () ->
                contribService.submitPaymentProof(group, m, 1, "virus.exe", smallPng));

        // Reject oversized file (> 1024 bytes)
        String bigData = Base64.getEncoder().encodeToString(new byte[2048]);
        assertThrows(IllegalArgumentException.class, () ->
                contribService.submitPaymentProof(group, m, 1, "huge.jpg", bigData));

        // Manual rejection then approval
        contribService.reviewProof(submitted.getContributionId(), false, "Blurry photo", "treasurer");
        assertEquals(Contribution.STATUS_REJECTED, submitted.getStatus());

        contribService.reviewProof(submitted.getContributionId(), true, "Verified", "treasurer");
        assertEquals(Contribution.STATUS_PAID, submitted.getStatus());
        assertEquals(1000.0, contribService.calculateCollectedAmount(1, 1), 0.001);
    }

    @Test
    void payoutPoliciesAndCycleRulesPreventDuplicateWinners() {
        List<Member> members = new ArrayList<>();
        List<UserAccount> accounts = new ArrayList<>();
        List<Contribution> contributions = new ArrayList<>();
        List<Payout> payouts = new ArrayList<>();

        MemberService memberService = new MemberService(members, accounts);
        memberService.registerMember("EQB-001", "One", "+251-1", "1@aau.edu.et", "u1", "Pass@123");
        memberService.registerMember("EQB-002", "Two", "+251-2", "2@aau.edu.et", "u2", "Pass@123");

        EqubGroup group = new EqubGroup("GRP-1", "Test Equb", 500.0, "Monthly", 1, 1, false, true);
        ContributionService contribService = new ContributionService(
                contributions, memberService, tempDir.resolve("proofs"), 1024L * 1024L);
        PayoutService payoutService = new PayoutService(payouts, memberService, contribService);

        // Polymorphism check
        PayoutPolicy randomPolicy = new RandomPayoutPolicy();
        PayoutPolicy sequentialPolicy = new SequentialPayoutPolicy();
        assertEquals("EQB-001", sequentialPolicy.selectNextRecipient(memberService.getActiveMembers()).getId());
        assertNotNull(randomPolicy.selectNextRecipient(memberService.getActiveMembers()));

        // Round 1 draw (sequential -> EQB-001) and confirm
        Payout draw1 = payoutService.startDraw(group, "SEQUENTIAL", "treasurer");
        assertEquals("EQB-001", draw1.getRecipientMemberId());
        payoutService.confirmPendingPayout(group, "treasurer");
        assertEquals(2, group.getCurrentRound());
        assertTrue(payoutService.hasConfirmedPayoutForRound(1, 1));

        // Cannot start new cycle while EQB-002 has not won yet
        assertThrows(IllegalStateException.class, () -> payoutService.startNewCycle(group));

        // Round 2 draw MUST exclude EQB-001 and select EQB-002
        Payout draw2 = payoutService.startDraw(group, "RANDOM", "treasurer");
        assertEquals("EQB-002", draw2.getRecipientMemberId());
        payoutService.confirmPendingPayout(group, "treasurer");
        assertTrue(group.isCycleComplete());

        // Now new cycle can start and resets eligibility
        payoutService.startNewCycle(group);
        assertEquals(2, group.getCurrentCycle());
        assertEquals(1, group.getCurrentRound());
        assertEquals(2, payoutService.getEligibleMembers().size());
    }

    @Test
    void storagePersistsAcrossRestartAndDetectsTampering() throws Exception {
        Path dataDir = tempDir.resolve("data");
        IntegrityChecker checker = new IntegrityChecker(dataDir, JsonStorage.PROTECTED_FILES);
        JsonStorage storage1 = new JsonStorage(dataDir);

        IntegrityChecker.IntegrityReport initialReport = storage1.initializeAndLoad(checker);
        assertTrue(initialReport.isVerified());
        assertEquals(10, storage1.getMembers().size());
        assertEquals(2, storage1.getPayouts().size());

        // Verify no plain-text passwords stored in accounts.json
        String accountsRaw = Files.readString(dataDir.resolve(JsonStorage.ACCOUNTS_FILE), StandardCharsets.UTF_8);
        assertFalse(accountsRaw.contains("Admin@123"));
        assertFalse(accountsRaw.contains("Member@123"));

        // Simulated restart loads cleanly and remains verified
        JsonStorage storage2 = new JsonStorage(dataDir);
        IntegrityChecker checker2 = new IntegrityChecker(dataDir, JsonStorage.PROTECTED_FILES);
        assertTrue(storage2.initializeAndLoad(checker2).isVerified());

        // Tamper with members.json externally
        Path membersPath = dataDir.resolve(JsonStorage.MEMBERS_FILE);
        String original = Files.readString(membersPath, StandardCharsets.UTF_8);
        Files.writeString(membersPath, original.replace("Abebe Bikila", "Tampered Name"), StandardCharsets.UTF_8);

        IntegrityChecker.IntegrityReport tamperedReport = storage2.reverifyFromDisk(checker2);
        assertFalse(tamperedReport.isVerified());
        assertEquals(IntegrityChecker.STATUS_WARNING, tamperedReport.getStatusLabel());

        // Corrupted JSON must throw StorageException instead of silently overwriting
        Files.writeString(membersPath, "{ broken json", StandardCharsets.UTF_8);
        JsonStorage storage3 = new JsonStorage(dataDir);
        assertThrows(JsonStorage.StorageException.class, () -> storage3.initializeAndLoad(checker2));
        assertEquals("{ broken json", Files.readString(membersPath, StandardCharsets.UTF_8));
    }

    @Test
    void authServiceEnforcesRbacAndValidatesPasswords() throws Exception {
        Path dataDir = tempDir.resolve("rbac-data");
        IntegrityChecker checker = new IntegrityChecker(dataDir, JsonStorage.PROTECTED_FILES);
        JsonStorage storage = new JsonStorage(dataDir);
        storage.initializeAndLoad(checker);

        AuthService auth = new AuthService(storage.getAccounts());
        AuthService.SessionInfo admin = auth.login("admin", "Admin@123");
        AuthService.SessionInfo member = auth.login("member5", "Member@123");

        assertThrows(SecurityException.class, () -> auth.login("admin", "WrongPassword"));
        assertDoesNotThrow(() -> auth.requireRole(admin.getToken(), "ADMINISTRATOR"));
        assertThrows(SecurityException.class, () -> auth.requireRole(member.getToken(), "TREASURER"));

        // Verify hash-chain tamper detection on AuditEntry
        List<AuditEntry> logCopy = new ArrayList<>(storage.getAuditLog());
        assertTrue(checker.verifyAll(storage.getIntegrityChecksums(), logCopy).isVerified());
        AuditEntry originalFirst = logCopy.get(0);
        logCopy.set(0, new AuditEntry(
                originalFirst.getTimestamp(), "hacker", originalFirst.getAction(),
                originalFirst.getRelatedRecordId(), originalFirst.getDetails(),
                originalFirst.getPreviousHash(), originalFirst.getCurrentHash()));
        assertFalse(checker.verifyAll(storage.getIntegrityChecksums(), logCopy).isVerified());
    }
}
