package com.equbconnect.service;

import com.equbconnect.model.Contribution;
import com.equbconnect.model.EqubGroup;
import com.equbconnect.model.Member;
import com.equbconnect.model.PaymentProof;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Manages contribution records per cycle/round, payment proof file uploads,
 * and manual treasurer approval/rejection.
 */
public class ContributionService {

    public static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "pdf"));

    private final List<Contribution> contributions;
    private final MemberService memberService;
    private final Path proofsDir;
    private final long maxProofSizeBytes;

    public ContributionService(List<Contribution> contributions, MemberService memberService,
                               Path proofsDir, long maxProofSizeBytes) {
        this.contributions = contributions;
        this.memberService = memberService;
        this.proofsDir = proofsDir;
        this.maxProofSizeBytes = maxProofSizeBytes;
    }

    /**
     * Ensures every active member has a Contribution row for the current cycle and round.
     */
    public void ensureContributionsForCurrentRound(EqubGroup group) {
        for (Member member : memberService.getActiveMembers()) {
            Contribution existing = findContribution(member.getId(), group.getCurrentCycle(), group.getCurrentRound());
            if (existing == null) {
                String id = String.format("CTR-C%dR%d-%s",
                        group.getCurrentCycle(), group.getCurrentRound(), member.getId());
                Contribution created = new Contribution(
                        id, member.getId(), member.getFullName(),
                        group.getCurrentCycle(), group.getCurrentRound(),
                        group.getContributionAmount(), Contribution.STATUS_UNPAID
                );
                contributions.add(created);
            }
        }
    }

    public List<Contribution> getContributionsForRound(int cycleNumber, int roundNumber) {
        List<Contribution> result = new ArrayList<>();
        for (Contribution c : contributions) {
            if (c.getCycleNumber() == cycleNumber && c.getRoundNumber() == roundNumber) {
                result.add(c);
            }
        }
        return result;
    }

    public List<Contribution> getContributionsForMember(String memberId) {
        List<Contribution> result = new ArrayList<>();
        for (Contribution c : contributions) {
            if (c.getMemberId().equalsIgnoreCase(memberId)) {
                result.add(c);
            }
        }
        return result;
    }

    public Contribution findById(String contributionId) {
        for (Contribution c : contributions) {
            if (c.getContributionId().equalsIgnoreCase(contributionId)) {
                return c;
            }
        }
        return null;
    }

    public Contribution findContribution(String memberId, int cycleNumber, int roundNumber) {
        for (Contribution c : contributions) {
            if (c.getMemberId().equalsIgnoreCase(memberId)
                    && c.getCycleNumber() == cycleNumber
                    && c.getRoundNumber() == roundNumber) {
                return c;
            }
        }
        return null;
    }

    /**
     * Calculates total confirmed (PAID) ETB collected in the given cycle/round using Java Streams.
     */
    public double calculateCollectedAmount(int cycleNumber, int roundNumber) {
        return contributions.stream()
                .filter(c -> c.getCycleNumber() == cycleNumber && c.getRoundNumber() == roundNumber)
                .filter(c -> Contribution.STATUS_PAID.equals(c.getStatus()))
                .mapToDouble(Contribution::getExpectedAmount)
                .sum();
    }

    /**
     * Validates and stores an uploaded payment proof file, marking the contribution
     * as PENDING_APPROVAL until the Treasurer manually verifies it.
     */
    public Contribution submitPaymentProof(EqubGroup group, Member member, int roundNumber,
                                           String originalFileName, String base64FileData) throws IOException {
        if (member == null || !member.isActive()) {
            throw new IllegalArgumentException("Only active members can submit payment proofs.");
        }
        if (roundNumber != group.getCurrentRound()) {
            throw new IllegalArgumentException("Payment proof can only be submitted for the current round (" +
                    group.getCurrentRound() + ").");
        }
        if (originalFileName == null || originalFileName.trim().isEmpty()) {
            throw new IllegalArgumentException("A valid file name is required.");
        }
        if (base64FileData == null || base64FileData.trim().isEmpty()) {
            throw new IllegalArgumentException("Uploaded file content is empty.");
        }

        String extension = extractExtension(originalFileName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Invalid file type '." + extension +
                    "'. Allowed formats: JPG, JPEG, PNG, PDF.");
        }

        byte[] fileBytes;
        try {
            fileBytes = Base64.getDecoder().decode(base64FileData);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Corrupted file encoding received by server.");
        }

        if (fileBytes.length == 0) {
            throw new IllegalArgumentException("The selected file is empty.");
        }
        if (fileBytes.length > maxProofSizeBytes) {
            long maxMb = maxProofSizeBytes / (1024 * 1024);
            throw new IllegalArgumentException("File exceeds maximum allowed size of " + maxMb + " MB.");
        }

        ensureContributionsForCurrentRound(group);
        Contribution contribution = findContribution(member.getId(), group.getCurrentCycle(), roundNumber);
        if (contribution == null) {
            throw new IllegalStateException("Contribution record not found for member " + member.getId());
        }
        if (Contribution.STATUS_PAID.equals(contribution.getStatus())) {
            throw new IllegalStateException("Your contribution for Round " + roundNumber + " is already approved and paid.");
        }

        // Use a server-generated ID filename to prevent path-traversal attacks
        Files.createDirectories(proofsDir);
        String proofId = "PRF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String safeStoredName = proofId + "." + extension;
        Path destination = proofsDir.resolve(safeStoredName).normalize();
        if (!destination.startsWith(proofsDir.normalize())) {
            throw new SecurityException("Invalid proof destination path.");
        }
        Files.write(destination, fileBytes);

        // Clean display file name (strip any directory components from client OS)
        String displayFileName = Path.of(originalFileName).getFileName().toString();
        PaymentProof proof = new PaymentProof(
                proofId,
                member.getId(),
                roundNumber,
                displayFileName,
                destination.toString(),
                LocalDate.now().toString(),
                fileBytes.length
        );

        contribution.setPaymentProof(proof);
        contribution.setStatus(Contribution.STATUS_PENDING);
        contribution.setReviewerNote("Submitted on " + proof.getSubmissionDate() + ". Awaiting treasurer review.");
        return contribution;
    }

    /**
     * Allows the Treasurer to manually approve or reject a submitted payment proof.
     */
    public Contribution reviewProof(String contributionId, boolean approve, String note, String treasurerUsername) {
        Contribution contribution = findById(contributionId);
        if (contribution == null) {
            throw new IllegalArgumentException("Contribution not found: " + contributionId);
        }
        PaymentProof proof = contribution.getPaymentProof();
        if (proof == null) {
            throw new IllegalStateException("No payment proof has been submitted for this contribution.");
        }
        if (Contribution.STATUS_PAID.equals(contribution.getStatus())) {
            throw new IllegalStateException("This contribution is already approved as PAID.");
        }

        String today = LocalDate.now().toString();
        String finalNote = (note == null || note.trim().isEmpty())
                ? (approve ? "Payment verified by treasurer." : "Payment proof rejected. Please resubmit.")
                : note.trim();

        proof.setDecidedBy(treasurerUsername);
        proof.setDecidedDate(today);
        proof.setTreasurerDecision(finalNote);

        if (approve) {
            proof.setVerificationStatus(PaymentProof.STATUS_APPROVED);
            contribution.setStatus(Contribution.STATUS_PAID);
            contribution.setPaidDate(today);
        } else {
            proof.setVerificationStatus(PaymentProof.STATUS_REJECTED);
            contribution.setStatus(Contribution.STATUS_REJECTED);
            contribution.setPaidDate(null);
        }
        contribution.setReviewerNote(finalNote);
        return contribution;
    }

    /**
     * Reads the stored proof file bytes from disk so authorized users can preview it.
     */
    public byte[] readProofFileBytes(Contribution contribution) throws IOException {
        if (contribution == null || contribution.getPaymentProof() == null) {
            throw new IllegalArgumentException("No payment proof exists for this record.");
        }
        String storedPath = contribution.getPaymentProof().getServerFilePath();
        if (storedPath == null || storedPath.trim().isEmpty()) {
            throw new IllegalStateException("This demonstration proof record has no attached file on disk.");
        }
        Path path = Path.of(storedPath).normalize();
        if (!path.startsWith(proofsDir.normalize()) || !Files.exists(path)) {
            throw new IOException("Proof file not found on server: " + path.getFileName());
        }
        return Files.readAllBytes(path);
    }

    public static String extractExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot < 0 || lastDot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDot + 1).trim().toLowerCase();
    }
}
