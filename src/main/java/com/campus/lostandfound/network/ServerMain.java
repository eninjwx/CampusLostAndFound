package com.campus.lostandfound.network;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

/**
 * Standalone entry point to run the Campus Lost &amp; Found TCP server separately
 * so multiple JavaFX clients can connect and share real-time reports.
 */
public class ServerMain {

    public static void main(String[] args) throws InterruptedException {
        int port = LostAndFoundServer.DEFAULT_PORT;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        Path dataFile = Path.of("data", "campus_items.dat");
        Path usersFile = Path.of("data", "users.dat");

        try {
            LostAndFoundServer server = new LostAndFoundServer(port, dataFile, usersFile);
            server.start();
            System.out.println("====================================================");
            System.out.println(" Campus Lost & Found Server running on port " + port);
            System.out.println(" Data file: " + dataFile.toAbsolutePath());
            System.out.println(" Type 'exit' and press Enter to stop the server.");
            System.out.println("====================================================");

            try (Scanner scanner = new Scanner(System.in)) {
                while (scanner.hasNextLine()) {
                    if ("exit".equalsIgnoreCase(scanner.nextLine().trim())) {
                        server.stop();
                        return;
                    }
                }
            }
            // Console input ended without 'exit' (e.g. Ctrl+D): keep serving until the process is stopped.
            new CountDownLatch(1).await();
        } catch (IOException e) {
            System.err.println("Could not start server on port " + port + ": " + e.getMessage());
        }
    }
}
