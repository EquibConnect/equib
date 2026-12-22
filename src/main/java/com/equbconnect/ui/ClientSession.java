package com.equbconnect.ui;

import com.equbconnect.network.EqubClient;
import com.equbconnect.network.Response;
import com.google.gson.JsonObject;
import java.util.function.Consumer;
import javafx.concurrent.Task;

/**
 * Holds client-side session state after login and runs network requests
 * asynchronously using JavaFX Task so the UI never freezes.
 */
public class ClientSession {

    private final EqubClient client;
    private String token;
    private String username;
    private String role;
    private String personId;
    private String fullName;

    public ClientSession(EqubClient client) {
        this.client = client;
    }

    public void setAuthenticatedUser(String token, String username, String role,
                                     String personId, String fullName) {
        this.token = token;
        this.username = username;
        this.role = role;
        this.personId = personId;
        this.fullName = fullName;
    }

    public void clear() {
        this.token = null;
        this.username = null;
        this.role = null;
        this.personId = null;
        this.fullName = null;
    }

    public EqubClient getClient() {
        return client;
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

    public boolean isAdmin() {
        return "ADMINISTRATOR".equalsIgnoreCase(role);
    }

    public boolean isTreasurer() {
        return "TREASURER".equalsIgnoreCase(role);
    }

    public boolean isMember() {
        return "MEMBER".equalsIgnoreCase(role);
    }

    /**
     * Executes a server request on a background thread using JavaFX Task.
     * Callbacks run automatically back on the JavaFX Application Thread.
     */
    public void sendAsync(String action, JsonObject payload,
                          Consumer<Response> onSuccess, Consumer<String> onError) {
        Task<Response> task = new Task<>() {
            @Override
            protected Response call() throws Exception {
                return client.sendRequest(action, token, payload);
            }
        };

        task.setOnSucceeded(event -> {
            Response response = task.getValue();
            if (response != null && response.isSuccess()) {
                onSuccess.accept(response);
            } else {
                String message = response == null ? "No response from server." : response.getMessage();
                onError.accept(message);
            }
        });

        task.setOnFailed(event -> {
            Throwable ex = task.getException();
            String msg = ex == null ? "Network error." : ex.getMessage();
            onError.accept("Connection failed: " + msg);
        });

        Thread worker = new Thread(task, "equb-net-" + action.toLowerCase());
        worker.setDaemon(true);
        worker.start();
    }

    public static String formatEtb(double amount) {
        return String.format("%,.2f ETB", amount);
    }
}
