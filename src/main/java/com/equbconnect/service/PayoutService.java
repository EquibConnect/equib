package com.equbconnect.service;

import com.equbconnect.model.EqubGroup;
import com.equbconnect.model.Member;
import com.equbconnect.model.Payout;
import com.equbconnect.policy.PayoutPolicy;
import com.equbconnect.policy.RandomPayoutPolicy;
import com.equbconnect.policy.SequentialPayoutPolicy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages Equb payout eligibility, draw execution, confirmation, history,
 * and cycle transitions.
 *
 * OOP Concept: Polymorphism — delegates recipient selection to a PayoutPolicy
 * implementation (RandomPayoutPolicy by default, or SequentialPayoutPolicy).
 */
public class PayoutService {

    private final List<Payout> payouts;
    private final MemberService memberService;
    private final ContributionService contributionService;

    private PayoutPolicy activePolicy;
    private Payout pendingDraw;

    public PayoutService(List<Payout> payouts, MemberService memberService,
                         ContributionService contributionService) {
        this.payouts = payouts;
        this.memberService = memberService;
        this.contributionService = contributionService;
        this.activePolicy = new RandomPayoutPolicy();
    }

    public PayoutPolicy getActivePolicy() {
        return activePolicy;
    }

    /**
     * Switches the payout selection strategy through the PayoutPolicy interface.
     */
    public PayoutPolicy selectPolicyByKey(String policyKey) {
        if ("SEQUENTIAL".equalsIgnoreCase(policyKey)) {
            this.activePolicy = new SequentialPayoutPolicy();
        } else {
            this.activePolicy = new RandomPayoutPolicy();
        }
        return this.activePolicy;
    }

    public Payout getPendingDraw() {
        return pendingDraw;
    }

    public List<Payout> getPayoutHistory() {
        return new ArrayList<>(payouts);
    }

    /**
     * Returns all active members who have NOT yet received the payout in the current cycle.
     */
    public List<Member> getEligibleMembers() {
        List<Member> eligible = new ArrayList<>();
        for (Member member : memberService.getActiveMembers()) {
            if (!member.isHasReceivedPayoutInCycle()) {
                eligible.add(member);
            }
        }
        return eligible;
    }

    /**
     * Checks whether the specified cycle and round already have a confirmed payout.
     * Business rule: A confirmed payout can NEVER be rerolled.
     */
    public boolean hasConfirmedPayoutForRound(int cycleNumber, int roundNumber) {
        for (Payout payout : payouts) {
            if (payout.getCycleNumber() == cycleNumber
                    && payout.getRoundNumber() == roundNumber
                    && payout.isConfirmed()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Executes a payout draw using the selected PayoutPolicy and holds the result
     * as pending until the Treasurer confirms it.
     */
    public Payout startDraw(EqubGroup group, String policyKey, String startedBy) {
        if (group.isCycleComplete()) {
            throw new IllegalStateException("Cycle " + group.getCurrentCycle() +
                    " is already complete. Start a new cycle to begin drawing again.");
        }
        if (hasConfirmedPayoutForRound(group.getCurrentCycle(), group.getCurrentRound())) {
            throw new IllegalStateException("Round " + group.getCurrentRound() +
                    " already has a confirmed payout and cannot be rerolled.");
        }

        List<Member> eligible = getEligibleMembers();
        if (eligible.isEmpty()) {
            throw new IllegalStateException("No eligible members remain in Cycle " +
                    group.getCurrentCycle() + ". Start a new cycle.");
        }

        if (policyKey != null && !policyKey.trim().isEmpty()) {
            selectPolicyByKey(policyKey);
        }

        Member selected = activePolicy.selectNextRecipient(eligible);
        int activeCount = memberService.getActiveMembers().size();
        double expectedPool = group.calculateExpectedPool(activeCount);
        String payoutId = "PAY-C" + group.getCurrentCycle() + "R" + group.getCurrentRound() +
                "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        this.pendingDraw = new Payout(
                payoutId,
                group.getCurrentCycle(),
                group.getCurrentRound(),
                selected.getId(),
                selected.getFullName(),
                expectedPool,
                activePolicy.getPolicyName(),
                startedBy,
                LocalDate.now().toString(),
                false
        );
        return this.pendingDraw;
    }

    /**
     * Permanently confirms and records the pending payout, marks the recipient as paid out
     * for this cycle, and advances the group to the next round (or completes the cycle).
     */
    public Payout confirmPendingPayout(EqubGroup group, String confirmedBy) {
        if (pendingDraw == null) {
            throw new IllegalStateException("No pending draw to confirm. Click 'Start Draw' first.");
        }
        if (hasConfirmedPayoutForRound(group.getCurrentCycle(), group.getCurrentRound())) {
            pendingDraw = null;
            throw new IllegalStateException("This round already has a confirmed payout.");
        }

        Member recipient = memberService.findById(pendingDraw.getRecipientMemberId());
        if (recipient == null) {
            throw new IllegalStateException("Selected recipient no longer exists: " +
                    pendingDraw.getRecipientMemberId());
        }
        if (recipient.isHasReceivedPayoutInCycle()) {
            pendingDraw = null;
            throw new IllegalStateException(recipient.getFullName() +
                    " has already received the payout during Cycle " + group.getCurrentCycle() + ".");
        }

        // Record permanently
        pendingDraw.setConfirmed(true);
        pendingDraw.setConfirmedBy(confirmedBy);
        pendingDraw.setPayoutDate(LocalDate.now().toString());
        payouts.add(pendingDraw);

        // Mark recipient ineligible for remaining rounds of this cycle
        recipient.setHasReceivedPayoutInCycle(true);

        Payout confirmed = pendingDraw;
        pendingDraw = null;

        // Advance round or complete cycle if every active member has now won
        List<Member> remaining = getEligibleMembers();
        if (remaining.isEmpty()) {
            group.setCycleComplete(true);
        } else {
            group.setCurrentRound(group.getCurrentRound() + 1);
            contributionService.ensureContributionsForCurrentRound(group);
        }
        return confirmed;
    }

    /**
     * Starts a fresh Equb cycle ONLY after the current cycle has finished.
     */
    public EqubGroup startNewCycle(EqubGroup group) {
        List<Member> remaining = getEligibleMembers();
        if (!group.isCycleComplete() && !remaining.isEmpty()) {
            throw new IllegalStateException("Cannot start a new cycle while " + remaining.size() +
                    " eligible member(s) have not yet received a payout in Cycle " +
                    group.getCurrentCycle() + ".");
        }
        if (pendingDraw != null) {
            throw new IllegalStateException("Confirm the pending payout before starting a new cycle.");
        }

        for (Member member : memberService.getAllMembers()) {
            member.setHasReceivedPayoutInCycle(false);
        }
        group.setCurrentCycle(group.getCurrentCycle() + 1);
        group.setCurrentRound(1);
        group.setCycleComplete(false);
        contributionService.ensureContributionsForCurrentRound(group);
        return group;
    }

    public Payout getLatestConfirmedPayout() {
        if (payouts.isEmpty()) {
            return null;
        }
        return payouts.get(payouts.size() - 1);
    }
}
