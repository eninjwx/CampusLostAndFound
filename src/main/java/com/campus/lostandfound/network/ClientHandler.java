package com.campus.lostandfound.network;

import com.campus.lostandfound.model.User;
import com.campus.lostandfound.model.UserAccount;
import com.campus.lostandfound.model.UserRole;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles socket I/O for a single connected client on its own worker thread.
 */
public class ClientHandler implements Runnable {
    private static final Logger LOGGER = Logger.getLogger(ClientHandler.class.getName());

    private final Socket socket;
    private final LostAndFoundServer server;
    // Stays null until both streams are ready; sendMessage() skips this client until then.
    private volatile ObjectOutputStream outputStream;
    private volatile boolean active = true;
    // Null until this client has logged in.
    private volatile UserAccount account;

    public ClientHandler(Socket socket, LostAndFoundServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            // Opened here, on this client's own thread: ObjectInputStream waits for the client's first
            // bytes, and a silent client must not block the Server-Acceptor thread.
            // Always construct and flush ObjectOutputStream before ObjectInputStream to avoid header deadlock.
            ObjectOutputStream newOutputStream = new ObjectOutputStream(socket.getOutputStream());
            newOutputStream.flush();
            ObjectInputStream inputStream = new ObjectInputStream(socket.getInputStream());
            outputStream = newOutputStream;

            while (active && !socket.isClosed()) {
                Object obj = inputStream.readObject();
                if (obj instanceof NetworkMessage message) {
                    handleMessage(message);
                }
            }
        } catch (EOFException | SocketException e) {
            LOGGER.info("Client disconnected: " + socket.getRemoteSocketAddress());
        } catch (IOException | ClassNotFoundException e) {
            LOGGER.log(Level.WARNING, "Error reading from client " + socket.getRemoteSocketAddress(), e);
        } finally {
            close();
            server.removeClient(this);
        }
    }

    /**
     * Before login only LOGIN is accepted; after login requests go to the server's task queue.
     */
    private void handleMessage(NetworkMessage message) {
        if (isLoggedIn()) {
            server.enqueueClientRequest(this, message);
        } else if (message.getType() == MessageType.LOGIN) {
            server.login(this, message);
        } else {
            sendMessage(NetworkMessage.error("Please log in first."));
        }
    }

    public void setAccount(UserAccount account) {
        this.account = account;
    }

    public boolean isLoggedIn() {
        return account != null;
    }

    public User getUser() {
        return account.getUser();
    }

    public boolean isAdmin() {
        return isLoggedIn() && account.getRole() == UserRole.ADMIN;
    }

    /**
     * Thread-safe serialized send; resets object cache so updated items/claims are transmitted cleanly.
     */
    public synchronized void sendMessage(NetworkMessage message) {
        if (!active || outputStream == null || socket.isClosed()) {
            return;
        }
        try {
            outputStream.reset();
            outputStream.writeObject(message);
            outputStream.flush();
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to send message to client, closing connection.", e);
            close();
            server.removeClient(this);
        }
    }

    public boolean isActive() {
        return active && !socket.isClosed();
    }

    public void close() {
        active = false;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
