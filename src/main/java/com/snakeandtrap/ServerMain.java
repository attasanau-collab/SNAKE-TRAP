package com.snakeandtrap;

import com.snakeandtrap.network.GameServer;
import com.snakeandtrap.util.GameLogger;
import com.snakeandtrap.util.NetworkConfig;

import java.util.Scanner;

/**
 * Standalone dedicated TCP Multiplayer Server entrypoint for LAN / Wi-Fi hosting.
 * Run with: java -cp target/snake-and-trap-1.0.0.jar com.snakeandtrap.ServerMain [port]
 */
public final class ServerMain {

    public static void main(String[] args) {
        int port = NetworkConfig.DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {}
        }

        GameServer server = new GameServer(port);
        try {
            server.start();
            System.out.println("==================================================");
            System.out.println("  SNAKE & TRAP — DEDICATED MULTIPLAYER SERVER");
            System.out.println("  LAN IP : " + NetworkConfig.getLocalLanAddress());
            System.out.println("  Port   : " + server.getBoundPort());
            System.out.println("  Type 'exit' or press Ctrl+C to stop server.");
            System.out.println("==================================================");

            Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
            try (Scanner scanner = new Scanner(System.in)) {
                while (server.isRunning() && scanner.hasNextLine()) {
                    String cmd = scanner.nextLine().trim();
                    if ("exit".equalsIgnoreCase(cmd) || "quit".equalsIgnoreCase(cmd)) {
                        break;
                    }
                }
            }
            server.stop();
        } catch (Exception e) {
            GameLogger.error("SERVER-MAIN", "Failed to start server: " + e.getMessage(), e);
        }
    }
}
