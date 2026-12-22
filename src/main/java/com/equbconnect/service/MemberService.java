package com.equbconnect.service;

import com.equbconnect.model.Member;
import com.equbconnect.model.UserAccount;
import com.equbconnect.security.PasswordHasher;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages Equb member registration, lookups, search, and active status.
 * Uses HashMap indexing for quick ID lookup alongside the primary ArrayList.
 */
public class MemberService {

    private final List<Member> members;
    private final List<UserAccount> accounts;

    public MemberService(List<Member> members, List<UserAccount> accounts) {
        this.members = members;
        this.accounts = accounts;
    }

    public List<Member> getAllMembers() {
        return new ArrayList<>(members);
    }

    public List<Member> getActiveMembers() {
        List<Member> active = new ArrayList<>();
        for (Member member : members) {
            if (member.isActive()) {
                active.add(member);
            }
        }
        return active;
    }

    /**
     * Demonstrates HashMap usage for fast member lookup by unique ID.
     */
    public Map<String, Member> getMemberMapById() {
        Map<String, Member> map = new HashMap<>();
        for (Member member : members) {
            map.put(member.getId().toUpperCase(), member);
        }
        return map;
    }

    public Member findById(String memberId) {
        if (memberId == null) {
            return null;
        }
        return getMemberMapById().get(memberId.trim().toUpperCase());
    }

    public Member findByUsername(String username) {
        if (username == null) {
            return null;
        }
        for (Member member : members) {
            if (member.getUsername().equalsIgnoreCase(username.trim())) {
                return member;
            }
        }
        return null;
    }

    /**
     * Registers a new Equb member and creates a hashed login account.
     * Rejects duplicate member IDs and duplicate usernames.
     */
    public Member registerMember(String memberId, String fullName, String phoneNumber,
                                 String email, String username, String initialPassword) {
        if (memberId == null || memberId.trim().isEmpty()) {
            throw new IllegalArgumentException("Member ID is required.");
        }
        String cleanId = memberId.trim().toUpperCase();
        if (findById(cleanId) != null) {
            throw new IllegalArgumentException("Duplicate member ID: " + cleanId + " already exists.");
        }
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username is required.");
        }
        String cleanUsername = username.trim().toLowerCase();
        for (UserAccount acc : accounts) {
            if (acc.getUsername().equalsIgnoreCase(cleanUsername)) {
                throw new IllegalArgumentException("Username '" + cleanUsername + "' is already taken.");
            }
        }
        if (initialPassword == null || initialPassword.length() < 6) {
            throw new IllegalArgumentException("Initial password must be at least 6 characters long.");
        }

        Member newMember = new Member(
                cleanId, fullName, phoneNumber, email, cleanUsername,
                true, LocalDate.now().toString(), false
        );
        members.add(newMember);

        PasswordHasher.HashedCredential credential = PasswordHasher.createCredential(initialPassword);
        UserAccount newAccount = new UserAccount(
                cleanUsername, "MEMBER", cleanId, fullName,
                credential.hash, credential.salt, credential.iterations, true
        );
        accounts.add(newAccount);
        return newMember;
    }

    /**
     * Enables or disables a member and their login account.
     */
    public Member setMemberActive(String memberId, boolean active) {
        Member member = findById(memberId);
        if (member == null) {
            throw new IllegalArgumentException("Member not found: " + memberId);
        }
        member.setActive(active);
        for (UserAccount acc : accounts) {
            if (acc.getPersonId().equalsIgnoreCase(member.getId())) {
                acc.setActive(active);
            }
        }
        return member;
    }
}
