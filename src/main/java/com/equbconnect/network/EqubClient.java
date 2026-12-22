package com.equbconnect.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Standard TCP socket client used by the JavaFX desktop application to communicate with EqubServer.
 * Always use this class inside a JavaFX Task so the UI thread never freezes.
 */
public class EqubClient {

    private final Gson gson = new Gson();
    private String host;
    private int port;
    private int timeoutMs;

    public EqubClient() {
        Properties props = loadClientProperties();
        this.host = props.getProperty("server.host", "127.0.0.1");
        this.port = Integer.parseInt(props.getProperty("server.port", "5050"));
        this.timeoutMs = Integer.parseInt(props.getProperty("client.timeoutMs", "10000"));
    }

    public EqubClient(String host, int port) {
        this.host = host;
        this.port = port;
        this.timeoutMs = 10000;
    }

    private Properties loadClientProperties() {
        Properties props = new Properties();
        Path configPath = Path.of("config/client.properties");
        if (Files.exists(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                props.load(in);
            } catch (IOException ex) {
                System.err.println("[EqubConnect Client] Could not load config/client.properties: " + ex.getMessage());
            }
        }
        return props;
    }

    public void updateServerEndpoint(String host, int port) {
        this.host = host.trim();
        this.port = port;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    /**
     * Sends one JSON Request over a TCP socket and returns the parsed Response.
     */
    public Response sendRequest(String action, String token, JsonObject payload) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);

            BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            Request request = new Request(action, token, payload);
            writer.write(gson.toJson(request));
            writer.newLine();
            writer.flush();

            String responseLine = reader.readLine();
            if (responseLine == null || responseLine.trim().isEmpty()) {
                return Response.error("Server closed the connection without sending a response.");
            }
            Response response = gson.fromJson(responseLine, Response.class);
            return response == null ? Response.error("Received empty response from server.") : response;
        }
    }
}
