package com.equbconnect;

import com.equbconnect.network.EqubServer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Entry point for running the EqubConnect Central TCP Server.
 * Run with: mvn exec:java
 */
public class ServerMain {

    public static void main(String[] args) {
        System.out.println("====================================================");
        System.out.println("         EQUBCONNECT CENTRAL SERVER (JAVA 21)       ");
        System.out.println("====================================================");

        Properties config = loadServerConfig();
        try {
            EqubServer server = new EqubServer(config);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n[EqubConnect Server] Shutting down...");
                server.stop();
            }));
            server.start();
        } catch (Exception ex) {
            System.err.println("[EqubConnect Server] Startup failed: " + ex.getMessage());
            ex.printStackTrace();
            System.exit(1);
        }
    }

    private static Properties loadServerConfig() {
        Properties props = new Properties();
        Path configPath = Path.of("config/server.properties");
        if (Files.exists(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                props.load(in);
                System.out.println("[EqubConnect Server] Loaded config from " + configPath.toAbsolutePath());
            } catch (IOException ex) {
                System.err.println("[EqubConnect Server] Could not read server.properties, using defaults: "
                        + ex.getMessage());
            }
        } else {
            System.out.println("[EqubConnect Server] config/server.properties not found. Using default settings.");
        }
        return props;
    }
}
