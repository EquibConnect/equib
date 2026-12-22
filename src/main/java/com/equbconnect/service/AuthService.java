package com.equbconnect.service;

import com.equbconnect.model.UserAccount;
import com.equbconnect.security.PasswordHasher;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages authentication (PBKDF2 password verification), active session tokens,
 * and simple role-based access control (RBAC) on the server.
 */
public class AuthService {

    private final List<UserAccount> accounts;
    private final Map<String, SessionInfo> activeSessions = new HashMap<>();

    public AuthService(List<UserAccount> accounts) {
        this.accounts = accounts;
    }

    /**
     * Authenticates a user and returns a new session containing a random UUID token.
     */
    public SessionInfo login(String username, String plainPassword) {
        if (username == null || username.trim().isEmpty() || plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Username and password are required.");
        }
        String normalizedUser = username.trim().toLowerCase();
        UserAccount account = findAccountByUsername(normalizedUser);
        if (account == null || !account.isActive()) {
            throw new SecurityException("Invalid username or password.");
        }

        boolean matches = PasswordHasher.verifyPassword(
                plainPassword,
                account.getPasswordHash(),
                account.getPasswordSalt(),
                account.getIterations()
        );
        if (!matches) {
            throw new SecurityException("Invalid username or password.");
        }

        String token = UUID.randomUUID().toString();
        SessionInfo session = new SessionInfo(
                token,
                account.getUsername(),
                account.getRole(),
                account.getPersonId(),
                account.getFullName()
        );
        activeSessions.put(token, session);
        return session;
    }

    public void logout(String token) {
        if (token != null) {
            activeSessions.remove(token);
        }
    }

    /**
     * Ensures the request carries a valid logged-in session token.
     */
    public SessionInfo requireSession(String token) {
        if (token == null || token.trim().isEmpty()) {
            throw new SecurityException("Authentication required. Please log in first.");
        }
        SessionInfo session = activeSessions.get(token);
        if (session == null) {
            throw new SecurityException("Session expired or invalid. Please log in again.");
        }
        return session;
    }

    /**
     * Ensures the logged-in user holds one of the permitted roles.
     */
    public SessionInfo requireRole(String token, String... allowedRoles) {
        SessionInfo session = requireSession(token);
        for (String role : allowedRoles) {
            if (session.getRole().equalsIgnoreCase(role)) {
                return session;
            }
        }
        throw new SecurityException("Access denied: role " + session.getRole() +
                " is not allowed to perform this action.");
    }

    public UserAccount findAccountByUsername(String username) {
        if (username == null) {
            return null;
        }
        String target = username.trim().toLowerCase();
        for (UserAccount account : accounts) {
            if (account.getUsername().equalsIgnoreCase(target)) {
                return account;
            }
        }
        return null;
    }

    /**
     * Represents an authenticated user session stored in server memory.
     */
    public static final class SessionInfo {
        private final String token;
        private final String username;
        private final String role;
        private final String personId;
        private final String fullName;

        public SessionInfo(String token, String username, String role, String personId, String fullName) {
            this.token = token;
            this.username = username;
            this.role = role;
            this.personId = personId;
            this.fullName = fullName;
        }

        public String getToken() {
            return token;
        }

        public String getUsername() {
            return username;
        }

        public String getRole() {
            return role;
        }

        public String getPersonId() {
            return personId;
        }

        public String getFullName() {
            return fullName;
        }
    }
}
