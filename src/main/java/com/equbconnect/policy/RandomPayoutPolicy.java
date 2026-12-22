package com.equbconnect.policy;

import com.equbconnect.model.Member;
import java.security.SecureRandom;
import java.util.List;

/**
 * Default Equb payout selection strategy using Java's cryptographically strong SecureRandom.
 * Unlike java.util.Random, SecureRandom uses unpredictable system entropy, making the
 * draw fair and resistant to guessing.
 */
public class RandomPayoutPolicy implements PayoutPolicy {

    private final SecureRandom secureRandom;

    public RandomPayoutPolicy() {
        this.secureRandom = new SecureRandom();
    }

    @Override
    public String getPolicyName() {
        return "RandomPayoutPolicy (SecureRandom)";
    }

    @Override
    public Member selectNextRecipient(List<Member> eligibleMembers) {
        if (eligibleMembers == null || eligibleMembers.isEmpty()) {
            throw new IllegalStateException("No eligible members are available for the payout draw.");
        }
        int selectedIndex = secureRandom.nextInt(eligibleMembers.size());
        return eligibleMembers.get(selectedIndex);
    }
}
