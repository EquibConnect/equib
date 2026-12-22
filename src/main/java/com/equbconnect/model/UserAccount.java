package com.equbconnect.model;

/**
 * Stores authentication credentials for a user account on the server.
 * Plain-text passwords are NEVER stored — only a random salt and PBKDF2 hash.
 */
public class UserAccount {

    private String username;
    private String role;         // ADMINISTRATOR, TREASURER, or MEMBER
    private String personId;     // Links to Member.id, Treasurer.id, or Administrator.id
    private String fullName;
    private String passwordHash; // Base64-encoded PBKDF2WithHmacSHA256 derived key
    private String passwordSalt; // Base64-encoded random 16-byte salt
    private int iterations;
    private boolean active;

    public UserAccount() {
        // Default constructor required by Gson.
    }

    public UserAccount(String username, String role, String personId, String fullName,
                       String passwordHash, String passwordSalt, int iterations, boolean active) {
        setUsername(username);
        setRole(role);
        setPersonId(personId);
        setFullName(fullName);
        this.passwordHash = passwordHash;
        this.passwordSalt = passwordSalt;
        this.iterations = iterations;
        this.active = active;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be empty.");
        }
        this.username = username.trim().toLowerCase();
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        if (role == null || role.trim().isEmpty()) {
            throw new IllegalArgumentException("Role cannot be empty.");
        }
        this.role = role.trim().toUpperCase();
    }

    public String getPersonId() {
        return personId;
    }

    public void setPersonId(String personId) {
        if (personId == null || personId.trim().isEmpty()) {
            throw new IllegalArgumentException("Person ID cannot be empty.");
        }
        this.personId = personId.trim();
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Full name cannot be empty.");
        }
        this.fullName = fullName.trim();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    public void setPasswordSalt(String passwordSalt) {
        this.passwordSalt = passwordSalt;
    }

    public int getIterations() {
        return iterations;
    }

    public void setIterations(int iterations) {
        this.iterations = iterations;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
