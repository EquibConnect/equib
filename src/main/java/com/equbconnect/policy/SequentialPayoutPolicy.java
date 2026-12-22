package com.equbconnect.policy;

import com.equbconnect.model.Member;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Alternative payout selection strategy that picks the eligible member with the
 * lowest member ID first. Included to demonstrate polymorphism via PayoutPolicy.
 */
public class SequentialPayoutPolicy implements PayoutPolicy {

    @Override
    public String getPolicyName() {
        return "SequentialPayoutPolicy (Member ID Order)";
    }

    @Override
    public Member selectNextRecipient(List<Member> eligibleMembers) {
        if (eligibleMembers == null || eligibleMembers.isEmpty()) {
            throw new IllegalStateException("No eligible members are available for the payout draw.");
        }
        List<Member> sorted = new ArrayList<>(eligibleMembers);
        sorted.sort(Comparator.comparing(Member::getId));
        return sorted.get(0);
    }
}
