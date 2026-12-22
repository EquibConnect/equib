package com.equbconnect.network;

import com.equbconnect.model.AuditEntry;
import com.equbconnect.model.Contribution;
import com.equbconnect.model.EqubGroup;
import com.equbconnect.model.Member;
import com.equbconnect.model.Payout;
import com.equbconnect.security.IntegrityChecker;
import com.equbconnect.service.AuthService;
import com.equbconnect.service.ContributionService;
import com.equbconnect.service.MemberService;
import com.equbconnect.service.PayoutService;
import com.equbconnect.storage.JsonStorage;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Sequential TCP Socket JSON server that acts as the single central authority for EqubConnect.
 *
 * Academic Design Note:
 * This server intentionally processes ONE client request at a time in a simple loop:
 * accept() -> read JSON request -> verify role -> run service -> write JSON response -> close.
 * Uses standard Java ServerSocket/Socket (no TLS setup required) for easy classroom LAN demos.
 * Limitation: Traffic is unencrypted plain TCP, and large uploads briefly queue other requests.
 */
public class EqubServer {

    private final Properties config;
    private final Gson gson = new Gson();
    private final JsonStorage storage;
    private final IntegrityChecker integrityChecker;
    private final AuthService authService;
    private final MemberService memberService;
    private final ContributionService contributionService;
    private final PayoutService payoutService;

    private volatile boolean running;
    private ServerSocket serverSocket;

    public EqubServer(Properties config) throws Exception {
        this.config = config;

        Path dataDir = Path.of(config.getProperty("data.dir", "data"));
        long maxMb = Long.parseLong(config.getProperty("proof.maxSizeMb", "5"));
        long maxBytes = maxMb * 1024L * 1024L;

        this.storage = new JsonStorage(dataDir);
        this.integrityChecker = new IntegrityChecker(dataDir, JsonStorage.PROTECTED_FILES);
        IntegrityChecker.IntegrityReport startupReport = storage.initializeAndLoad(integrityChecker);

        this.authService = new AuthService(storage.getAccounts());
        this.memberService = new MemberService(storage.getMembers(), storage.getAccounts());
        this.contributionService = new ContributionService(
                storage.getContributions(), memberService, storage.getProofsDir(), maxBytes);
        this.payoutService = new PayoutService(storage.getPayouts(), memberService, contributionService);

        // Make sure current round has contribution entries for all active members
        EqubGroup group = storage.getPrimaryGroup();
        contributionService.ensureContributionsForCurrentRound(group);

        System.out.println("[EqubConnect Server] Loaded group: " + group);
        System.out.println("[EqubConnect Server] Startup integrity check: " + startupReport.getStatusLabel());
        for (String issue : startupReport.getIssues()) {
            System.out.println("  WARNING: " + issue);
        }
    }

    /**
     * Starts listening for TCP client connections.
     */
    public void start() throws Exception {
        String host = config.getProperty("server.host", "0.0.0.0");
        int port = Integer.parseInt(config.getProperty("server.port", "5050"));

        this.serverSocket = new ServerSocket(port, 50, InetAddress.getByName(host));
        this.running = true;

        System.out.println("[EqubConnect Server] Server listening on " + host + ":" + port + " (Plain TCP)");
        System.out.println("[EqubConnect Server] Processing mode: Sequential (one request at a time)");
        System.out.println("[EqubConnect Server] Press Ctrl+C to stop the server.");

        while (running) {
            try (Socket clientSocket = serverSocket.accept()) {
                clientSocket.setSoTimeout(15000);
                handleSingleClientRequest(clientSocket);
            } catch (IOException ex) {
                if (running) {
                    System.err.println("[EqubConnect Server] Client connection error: " + ex.getMessage());
                }
            }
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // Closing during shutdown
            }
        }
    }

    private void handleSingleClientRequest(Socket socket) throws IOException {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        String rawLine = reader.readLine();
        if (rawLine == null || rawLine.trim().isEmpty()) {
            return;
        }

        Response response;
        try {
            Request request = gson.fromJson(rawLine, Request.class);
            if (request == null || request.getAction() == null) {
                response = Response.error("Malformed request: action is missing.");
            } else {
                response = processRequest(request);
            }
        } catch (JsonSyntaxException ex) {
            response = Response.error("Invalid JSON request format.");
        } catch (SecurityException ex) {
            response = Response.error(ex.getMessage());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            response = Response.error(ex.getMessage());
        } catch (Exception ex) {
            System.err.println("[EqubConnect Server] Unexpected error: " + ex.getMessage());
            response = Response.error("Server error: " + ex.getMessage());
        }

        writer.write(gson.toJson(response));
        writer.newLine();
        writer.flush();
    }

    /**
     * Routes each request action to its service method after enforcing RBAC.
     */
    Response processRequest(Request request) throws Exception {
        String action = request.getAction().trim().toUpperCase();
        String token = request.getToken();
        JsonObject payload = request.getPayload();

        return switch (action) {
            case "PING" -> handlePing();
            case "LOGIN" -> handleLogin(payload);
            case "LOGOUT" -> handleLogout(token);
            case "GET_DASHBOARD" -> handleGetDashboard(token);
            case "GET_MEMBERS" -> handleGetMembers(token);
            case "ADD_MEMBER" -> handleAddMember(token, payload);
            case "SET_MEMBER_ACTIVE" -> handleSetMemberActive(token, payload);
            case "UPDATE_GROUP" -> handleUpdateGroup(token, payload);
            case "GET_CONTRIBUTIONS" -> handleGetContributions(token);
            case "SUBMIT_PROOF" -> handleSubmitProof(token, payload);
            case "GET_PROOF_FILE" -> handleGetProofFile(token, payload);
            case "REVIEW_PROOF" -> handleReviewProof(token, payload);
            case "GET_ROTATION" -> handleGetRotation(token);
            case "START_DRAW" -> handleStartDraw(token, payload);
            case "CONFIRM_PAYOUT" -> handleConfirmPayout(token);
            case "START_NEW_CYCLE" -> handleStartNewCycle(token);
            case "GET_AUDIT_REPORT" -> handleGetAuditReport(token, false);
            case "REVERIFY_INTEGRITY" -> handleGetAuditReport(token, true);
            default -> Response.error("Unknown server action: " + action);
        };
    }

    private Response handlePing() {
        JsonObject data = new JsonObject();
        data.addProperty("status", "ONLINE");
        data.addProperty("groupName", storage.getPrimaryGroup().getGroupName());
        data.addProperty("integrityStatus", integrityChecker.getLastReport().getStatusLabel());
        return Response.ok("Connected to EqubConnect server.", data);
    }

    private Response handleLogin(JsonObject payload) throws JsonStorage.StorageException {
        String username = getString(payload, "username");
        String password = getString(payload, "password");
        AuthService.SessionInfo session = authService.login(username, password);

        appendAuditAndSave(session.getUsername(), "LOGIN_SUCCESS", session.getPersonId(),
                "User logged in with role " + session.getRole() + ".");

        JsonObject data = new JsonObject();
        data.addProperty("token", session.getToken());
        data.addProperty("username", session.getUsername());
        data.addProperty("role", session.getRole());
        data.addProperty("personId", session.getPersonId());
        data.addProperty("fullName", session.getFullName());
        return Response.ok("Login successful. Welcome, " + session.getFullName() + "!", data);
    }

    private Response handleLogout(String token) throws JsonStorage.StorageException {
        try {
            AuthService.SessionInfo session = authService.requireSession(token);
            authService.logout(token);
            appendAuditAndSave(session.getUsername(), "LOGOUT", session.getPersonId(), "User logged out.");
        } catch (SecurityException ignored) {
            // Already logged out
        }
        return Response.ok("Logged out successfully.");
    }

    private Response handleGetDashboard(String token) {
        AuthService.SessionInfo session = authService.requireSession(token);
        EqubGroup group = storage.getPrimaryGroup();
        List<Member> allMembers = memberService.getAllMembers();
        List<Member> activeMembers = memberService.getActiveMembers();

        double expectedPool = group.calculateExpectedPool(activeMembers.size());
        double collected = contributionService.calculateCollectedAmount(group.getCurrentCycle(), group.getCurrentRound());
        double outstanding = Math.max(0.0, expectedPool - collected);

        JsonObject data = new JsonObject();
        data.add("group", gson.toJsonTree(group));
        data.addProperty("totalMembers", allMembers.size());
        data.addProperty("activeMembers", activeMembers.size());
        data.addProperty("contributionAmount", group.getContributionAmount());
        data.addProperty("expectedPool", expectedPool);
        data.addProperty("collectedAmount", collected);
        data.addProperty("outstandingAmount", outstanding);
        data.addProperty("eligibleCount", payoutService.getEligibleMembers().size());
        data.addProperty("integrityStatus", integrityChecker.getLastReport().getStatusLabel());

        Payout pending = payoutService.getPendingDraw();
        if (pending != null) {
            data.addProperty("nextRecipientLabel", pending.getRecipientMemberName() + " (Pending Confirmation)");
        } else {
            Payout latest = payoutService.getLatestConfirmedPayout();
            data.addProperty("nextRecipientLabel", latest == null
                    ? "Not drawn yet"
                    : "Pending Draw (Last: " + latest.getRecipientMemberName() + ")");
        }

        // If logged in as a member, attach their personal summary
        if ("MEMBER".equals(session.getRole())) {
            Member self = memberService.findById(session.getPersonId());
            if (self != null) {
                data.add("currentMember", gson.toJsonTree(self));
                Contribution myContrib = contributionService.findContribution(
                        self.getId(), group.getCurrentCycle(), group.getCurrentRound());
                if (myContrib != null) {
                    data.add("myCurrentContribution", gson.toJsonTree(myContrib));
                }
            }
        }

        // Recent 6 audit entries (newest first)
        List<AuditEntry> audit = storage.getAuditLog();
        int fromIndex = Math.max(0, audit.size() - 6);
        List<AuditEntry> recent = new java.util.ArrayList<>(audit.subList(fromIndex, audit.size()));
        Collections.reverse(recent);
        data.add("recentActivities", gson.toJsonTree(recent));

        return Response.ok("Dashboard loaded.", data);
    }

    private Response handleGetMembers(String token) {
        AuthService.SessionInfo session = authService.requireSession(token);
        JsonObject data = new JsonObject();
        data.add("group", gson.toJsonTree(storage.getPrimaryGroup()));
        if ("MEMBER".equals(session.getRole())) {
            Member self = memberService.findById(session.getPersonId());
            JsonArray list = new JsonArray();
            if (self != null) {
                list.add(gson.toJsonTree(self));
            }
            data.add("members", list);
        } else {
            data.add("members", gson.toJsonTree(memberService.getAllMembers()));
        }
        return Response.ok("Members retrieved.", data);
    }

    private Response handleAddMember(String token, JsonObject payload) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "ADMINISTRATOR");
        String memberId = getString(payload, "memberId");
        String fullName = getString(payload, "fullName");
        String phone = getString(payload, "phoneNumber");
        String email = getString(payload, "email");
        String username = getString(payload, "username");
        String password = getString(payload, "password");

        Member added = memberService.registerMember(memberId, fullName, phone, email, username, password);
        contributionService.ensureContributionsForCurrentRound(storage.getPrimaryGroup());

        appendAuditAndSave(session.getUsername(), "MEMBER_ADDED", added.getId(),
                "Registered new member " + added.getFullName() + " (username: " + added.getUsername() + ").");

        JsonObject data = new JsonObject();
        data.add("member", gson.toJsonTree(added));
        return Response.ok("Member " + added.getFullName() + " registered successfully.", data);
    }

    private Response handleSetMemberActive(String token, JsonObject payload) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "ADMINISTRATOR");
        String memberId = getString(payload, "memberId");
        boolean active = payload.has("active") && payload.get("active").getAsBoolean();

        Member updated = memberService.setMemberActive(memberId, active);
        if (active) {
            contributionService.ensureContributionsForCurrentRound(storage.getPrimaryGroup());
        }
        appendAuditAndSave(session.getUsername(), active ? "MEMBER_ACTIVATED" : "MEMBER_DEACTIVATED",
                updated.getId(), "Set active=" + active + " for " + updated.getFullName() + ".");

        JsonObject data = new JsonObject();
        data.add("member", gson.toJsonTree(updated));
        return Response.ok("Member status updated.", data);
    }

    private Response handleUpdateGroup(String token, JsonObject payload) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "ADMINISTRATOR");
        EqubGroup group = storage.getPrimaryGroup();
        String groupName = getString(payload, "groupName");
        String frequency = getString(payload, "frequency");
        double amount = payload.get("contributionAmount").getAsDouble();

        group.setGroupName(groupName);
        group.setContributionAmount(amount);
        group.setFrequency(frequency);

        for (Contribution c : contributionService.getContributionsForRound(
                group.getCurrentCycle(), group.getCurrentRound())) {
            if (Contribution.STATUS_UNPAID.equals(c.getStatus())
                    || Contribution.STATUS_REJECTED.equals(c.getStatus())) {
                c.setExpectedAmount(amount);
            }
        }

        appendAuditAndSave(session.getUsername(), "GROUP_UPDATED", group.getGroupId(),
                "Updated group '" + groupName + "' to " + String.format("%.2f ETB", amount) + " (" + frequency + ").");

        JsonObject data = new JsonObject();
        data.add("group", gson.toJsonTree(group));
        return Response.ok("Equb group settings updated.", data);
    }

    private Response handleGetContributions(String token) {
        AuthService.SessionInfo session = authService.requireSession(token);
        EqubGroup group = storage.getPrimaryGroup();
        contributionService.ensureContributionsForCurrentRound(group);

        List<Contribution> list;
        if ("MEMBER".equals(session.getRole())) {
            list = contributionService.getContributionsForMember(session.getPersonId());
        } else {
            list = contributionService.getContributionsForRound(group.getCurrentCycle(), group.getCurrentRound());
        }

        double expectedPool = group.calculateExpectedPool(memberService.getActiveMembers().size());
        double collected = contributionService.calculateCollectedAmount(group.getCurrentCycle(), group.getCurrentRound());

        JsonObject data = new JsonObject();
        data.add("group", gson.toJsonTree(group));
        data.addProperty("expectedPool", expectedPool);
        data.addProperty("collectedAmount", collected);
        data.addProperty("outstandingAmount", Math.max(0.0, expectedPool - collected));
        data.add("contributions", gson.toJsonTree(list));
        return Response.ok("Contributions retrieved.", data);
    }

    private Response handleSubmitProof(String token, JsonObject payload) throws Exception {
        AuthService.SessionInfo session = authService.requireRole(token, "MEMBER");
        Member member = memberService.findById(session.getPersonId());
        if (member == null) {
            throw new IllegalArgumentException("Member profile not found.");
        }

        int roundNumber = payload.get("roundNumber").getAsInt();
        String fileName = getString(payload, "fileName");
        String fileDataBase64 = getString(payload, "fileDataBase64");

        Contribution updated = contributionService.submitPaymentProof(
                storage.getPrimaryGroup(), member, roundNumber, fileName, fileDataBase64);

        appendAuditAndSave(session.getUsername(), "PROOF_SUBMITTED", updated.getPaymentProof().getProofId(),
                member.getFullName() + " uploaded '" + updated.getPaymentProof().getFileName() +
                        "' for Round " + roundNumber + ".");

        JsonObject data = new JsonObject();
        data.add("contribution", gson.toJsonTree(updated));
        return Response.ok("Payment proof uploaded! Status is now PENDING_APPROVAL until treasurer review.", data);
    }

    private Response handleGetProofFile(String token, JsonObject payload) throws IOException {
        AuthService.SessionInfo session = authService.requireSession(token);
        String contributionId = getString(payload, "contributionId");
        Contribution contribution = contributionService.findById(contributionId);
        if (contribution == null) {
            throw new IllegalArgumentException("Contribution not found: " + contributionId);
        }
        if ("MEMBER".equals(session.getRole())
                && !contribution.getMemberId().equalsIgnoreCase(session.getPersonId())) {
            throw new SecurityException("Access denied: you can only view your own payment proof.");
        }

        byte[] bytes = contributionService.readProofFileBytes(contribution);
        JsonObject data = new JsonObject();
        data.addProperty("fileName", contribution.getPaymentProof().getFileName());
        data.addProperty("extension", ContributionService.extractExtension(
                contribution.getPaymentProof().getFileName()));
        data.addProperty("fileDataBase64", Base64.getEncoder().encodeToString(bytes));
        return Response.ok("Payment proof file loaded.", data);
    }

    private Response handleReviewProof(String token, JsonObject payload) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "TREASURER");
        String contributionId = getString(payload, "contributionId");
        boolean approve = payload.get("approve").getAsBoolean();
        String note = payload.has("note") ? payload.get("note").getAsString() : "";

        Contribution updated = contributionService.reviewProof(
                contributionId, approve, note, session.getUsername());

        String auditAction = approve ? "PROOF_APPROVED" : "PROOF_REJECTED";
        appendAuditAndSave(session.getUsername(), auditAction, updated.getPaymentProof().getProofId(),
                (approve ? "Approved" : "Rejected") + " proof for " + updated.getMemberName() +
                        " (Round " + updated.getRoundNumber() + "). Note: " + updated.getReviewerNote());

        JsonObject data = new JsonObject();
        data.add("contribution", gson.toJsonTree(updated));
        return Response.ok(approve
                ? "Payment approved and marked as PAID."
                : "Payment proof rejected.", data);
    }

    private Response handleGetRotation(String token) {
        authService.requireSession(token);
        EqubGroup group = storage.getPrimaryGroup();
        List<Member> eligible = payoutService.getEligibleMembers();
        List<Member> active = memberService.getActiveMembers();

        JsonObject data = new JsonObject();
        data.add("group", gson.toJsonTree(group));
        data.addProperty("expectedPool", group.calculateExpectedPool(active.size()));
        data.addProperty("activePolicy", payoutService.getActivePolicy().getPolicyName());
        data.addProperty("roundAlreadyConfirmed",
                payoutService.hasConfirmedPayoutForRound(group.getCurrentCycle(), group.getCurrentRound()));
        data.add("eligibleMembers", gson.toJsonTree(eligible));
        data.add("payoutHistory", gson.toJsonTree(payoutService.getPayoutHistory()));
        if (payoutService.getPendingDraw() != null) {
            data.add("pendingDraw", gson.toJsonTree(payoutService.getPendingDraw()));
        }
        return Response.ok("Rotation data loaded.", data);
    }

    private Response handleStartDraw(String token, JsonObject payload) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "TREASURER");
        String policyKey = payload.has("policy") ? payload.get("policy").getAsString() : "RANDOM";

        Payout pending = payoutService.startDraw(storage.getPrimaryGroup(), policyKey, session.getUsername());
        appendAuditAndSave(session.getUsername(), "PAYOUT_DRAW_STARTED", pending.getPayoutId(),
                "Selected " + pending.getRecipientMemberName() + " using " + pending.getPolicyUsed() +
                        " (awaiting confirmation).");

        JsonObject data = new JsonObject();
        data.add("pendingDraw", gson.toJsonTree(pending));
        return Response.ok("Draw selected " + pending.getRecipientMemberName() +
                ". Please review and confirm the payout.", data);
    }

    private Response handleConfirmPayout(String token) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "TREASURER");
        Payout confirmed = payoutService.confirmPendingPayout(storage.getPrimaryGroup(), session.getUsername());

        appendAuditAndSave(session.getUsername(), "PAYOUT_CONFIRMED", confirmed.getPayoutId(),
                "Confirmed Cycle " + confirmed.getCycleNumber() + " Round " + confirmed.getRoundNumber() +
                        " payout of " + String.format("%.2f ETB", confirmed.getAmount()) +
                        " to " + confirmed.getRecipientMemberName() + ".");

        JsonObject data = new JsonObject();
        data.add("confirmedPayout", gson.toJsonTree(confirmed));
        data.add("group", gson.toJsonTree(storage.getPrimaryGroup()));
        return Response.ok("Payout confirmed permanently for " + confirmed.getRecipientMemberName() + "!", data);
    }

    private Response handleStartNewCycle(String token) throws JsonStorage.StorageException {
        AuthService.SessionInfo session = authService.requireRole(token, "TREASURER", "ADMINISTRATOR");
        EqubGroup updated = payoutService.startNewCycle(storage.getPrimaryGroup());

        appendAuditAndSave(session.getUsername(), "NEW_CYCLE_STARTED", updated.getGroupId(),
                "Started Cycle " + updated.getCurrentCycle() + ", Round 1. All members reset to eligible.");

        JsonObject data = new JsonObject();
        data.add("group", gson.toJsonTree(updated));
        return Response.ok("Started Cycle " + updated.getCurrentCycle() + "!", data);
    }

    private Response handleGetAuditReport(String token, boolean forceReverify) throws JsonStorage.StorageException {
        authService.requireRole(token, "ADMINISTRATOR", "TREASURER");
        IntegrityChecker.IntegrityReport report = forceReverify
                ? storage.reverifyFromDisk(integrityChecker)
                : integrityChecker.getLastReport();

        JsonObject data = new JsonObject();
        data.addProperty("verified", report.isVerified());
        data.addProperty("statusLabel", report.getStatusLabel());
        data.addProperty("checkedAt", report.getCheckedAt());
        data.add("issues", gson.toJsonTree(report.getIssues()));

        List<AuditEntry> reversed = new java.util.ArrayList<>(storage.getAuditLog());
        Collections.reverse(reversed);
        data.add("auditEntries", gson.toJsonTree(reversed));
        data.addProperty("serverPort", Integer.parseInt(config.getProperty("server.port", "5050")));
        return Response.ok("Security and audit report loaded.", data);
    }

    private void appendAuditAndSave(String username, String action, String recordId, String details)
            throws JsonStorage.StorageException {
        integrityChecker.appendAuditEntry(storage.getAuditLog(), username, action, recordId, details);
        storage.saveAllDataAndChecksums(integrityChecker);
    }

    private String getString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString();
    }

    public JsonStorage getStorage() {
        return storage;
    }

    public IntegrityChecker getIntegrityChecker() {
        return integrityChecker;
    }
}
