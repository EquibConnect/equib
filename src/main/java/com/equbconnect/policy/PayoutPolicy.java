package com.equbconnect.policy;

import com.equbconnect.model.Member;
import java.util.List;

/**
 * Strategy interface for selecting the next Equb payout recipient.
 *
 * OOP Concepts Demonstrated:
 * - Abstraction: Defines WHAT must happen (pick one eligible member) without fixing HOW.
 * - Polymorphism: PayoutService can swap RandomPayoutPolicy and SequentialPayoutPolicy
 *   seamlessly through this single interface.
 */
public interface PayoutPolicy {

    /**
     * Returns the display name of this payout selection strategy.
     */
    String getPolicyName();

    /**
     * Selects one member from the non-empty list of eligible members.
     */
    Member selectNextRecipient(List<Member> eligibleMembers);
}
