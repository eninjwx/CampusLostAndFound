package com.campus.lostandfound.network;

import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.model.User;
import com.campus.lostandfound.model.UserRole;
import javafx.application.Platform;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Multi-threaded TCP client managing server communication, background message listening,
 * and background notification processing for the JavaFX UI.
 */
public class NetworkClient {
    private static final Logger LOGGER = Logger.getLogger(NetworkClient.class.getName());

    private final String host;
    private final int port;
    private final String clientName;
    private final Executor uiExecutor;

    private Socket socket;
    private ObjectOutputStream outputStream;
    private ObjectInputStream inputStream;
    private volatile boolean connected = false;

    private final ExecutorService senderExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService notificationWorker = Executors.newSingleThreadExecutor();
    private final BlockingQueue<String> notificationQueue = new LinkedBlockingQueue<>();
    private Thread listenerThread;

    private BiConsumer<User, UserRole> onLoginSuccess;
    private Consumer<String> onLoginFailed;
    private Runnable onClaimAccepted;
    private Consumer<String> onClaimRefused;
    private final AtomicBoolean waitingForClaimAnswer = new AtomicBoolean(false);
    private Consumer<List<Item>> onAllItemsReceived;
    private Consumer<Item> onItemAdded;
    private Consumer<Item> onItemUpdated;
    private Consumer<String> onItemDeleted;
    private Consumer<String> onNotification;
    private Consumer<String> onError;
    private Runnable onDisconnected;

    public NetworkClient(String host, int port, String clientName) {
        this(host, port, clientName, Platform::runLater);
    }

    /**
     * Callbacks run on the given executor; programs without JavaFX pass their own.
     */
    public NetworkClient(String host, int port, String clientName, Executor uiExecutor) {
        this.host = host;
        this.port = port;
        this.clientName = clientName;
        this.uiExecutor = uiExecutor;
    }

    public void setOnLoginSuccess(BiConsumer<User, UserRole> callback) {
        this.onLoginSuccess = callback;
    }

    public void setOnLoginFailed(Consumer<String> callback) {
        this.onLoginFailed = callback;
    }

    public void setOnClaimAccepted(Runnable callback) {
        this.onClaimAccepted = callback;
    }

    /**
     * Receives the reason. Also called when the connection is lost before the server answers.
     */
    public void setOnClaimRefused(Consumer<String> callback) {
        this.onClaimRefused = callback;
    }

    public void setOnAllItemsReceived(Consumer<List<Item>> callback) {
        this.onAllItemsReceived = callback;
    }

    public void setOnItemAdded(Consumer<Item> callback) {
        this.onItemAdded = callback;
    }

    public void setOnItemUpdated(Consumer<Item> callback) {
        this.onItemUpdated = callback;
    }

    /**
     * Receives the id of the deleted item.
     */
    public void setOnItemDeleted(Consumer<String> callback) {
        this.onItemDeleted = callback;
    }

    public void setOnNotification(Consumer<String> callback) {
        this.onNotification = callback;
    }

    public void setOnError(Consumer<String> callback) {
        this.onError = callback;
    }

    public void setOnDisconnected(Runnable callback) {
        this.onDisconnected = callback;
    }

    public void connect() throws IOException {
        socket = new Socket(host, port);
        outputStream = new ObjectOutputStream(socket.getOutputStream());
        outputStream.flush();
        inputStream = new ObjectInputStream(socket.getInputStream());
        connected = true;

        // Background thread 1: Socket listener reading incoming broadcasts
        listenerThread = new Thread(this::listenLoop, "Client-Socket-Listener");
        listenerThread.setDaemon(true);
        listenerThread.start();

        // Background thread 2: Notification processor delivering alerts safely to JavaFX UI
        notificationWorker.submit(this::processNotificationsLoop);
    }

    private void listenLoop() {
        try {
            while (connected && !socket.isClosed()) {
                Object obj = inputStream.readObject();
                if (obj instanceof NetworkMessage msg) {
                    handleServerMessage(msg);
                }
            }
        } catch (EOFException | SocketException e) {
            LOGGER.info("Disconnected from server.");
        } catch (IOException | ClassNotFoundException e) {
            LOGGER.log(Level.WARNING, "Network listener error.", e);
        } finally {
            connected = false;
            refuseWaitingClaim("Connection was lost before the server answered. Log in again and check your claims.");
            if (onDisconnected != null) {
                uiExecutor.execute(onDisconnected);
            }
        }
    }

    private void processNotificationsLoop() {
        while (connected || !notificationQueue.isEmpty()) {
            try {
                String notice = notificationQueue.take();
                if (onNotification != null) {
                    uiExecutor.execute(() -> onNotification.accept(notice));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void handleServerMessage(NetworkMessage msg) {
        switch (msg.getType()) {
            case LOGIN_SUCCESS -> {
                if (onLoginSuccess != null) {
                    uiExecutor.execute(() -> onLoginSuccess.accept(msg.getUser(), msg.getRole()));
                }
            }
            case LOGIN_FAILED -> {
                if (onLoginFailed != null) {
                    uiExecutor.execute(() -> onLoginFailed.accept(msg.getMessage()));
                }
            }
            case CLAIM_ACCEPTED -> {
                if (waitingForClaimAnswer.getAndSet(false) && onClaimAccepted != null) {
                    uiExecutor.execute(onClaimAccepted);
                }
            }
            case CLAIM_REFUSED -> refuseWaitingClaim(msg.getMessage());
            case ALL_ITEMS_RESPONSE -> {
                if (onAllItemsReceived != null && msg.getItems() != null) {
                    uiExecutor.execute(() -> onAllItemsReceived.accept(msg.getItems()));
                }
            }
            case ITEM_ADDED -> {
                if (onItemAdded != null && msg.getItem() != null) {
                    uiExecutor.execute(() -> onItemAdded.accept(msg.getItem()));
                }
                if (msg.getMessage() != null) {
                    notificationQueue.offer(msg.getMessage());
                }
            }
            case ITEM_UPDATED -> {
                if (onItemUpdated != null && msg.getItem() != null) {
                    uiExecutor.execute(() -> onItemUpdated.accept(msg.getItem()));
                }
                if (msg.getMessage() != null) {
                    notificationQueue.offer(msg.getMessage());
                }
            }
            case ITEM_DELETED -> {
                if (onItemDeleted != null) {
                    uiExecutor.execute(() -> onItemDeleted.accept(msg.getItemId()));
                }
                if (msg.getMessage() != null) {
                    notificationQueue.offer(msg.getMessage());
                }
            }
            case NOTIFICATION -> {
                if (msg.getMessage() != null) {
                    notificationQueue.offer(msg.getMessage());
                }
            }
            case ERROR -> {
                if (onError != null && msg.getMessage() != null) {
                    uiExecutor.execute(() -> onError.accept(msg.getMessage()));
                }
            }
            default -> {
            }
        }
    }

    /**
     * Must be the first request after connect(); the answer arrives in onLoginSuccess or onLoginFailed.
     */
    public void login(String studentId, String password, boolean adminLogin) {
        sendAsync(NetworkMessage.login(studentId, password, adminLogin));
    }

    /**
     * Makes sure every sent claim gets exactly one answer, even without a connection.
     */
    private void refuseWaitingClaim(String reason) {
        if (waitingForClaimAnswer.getAndSet(false) && onClaimRefused != null) {
            uiExecutor.execute(() -> onClaimRefused.accept(reason));
        }
    }

    public void requestSyncAll() {
        sendAsync(NetworkMessage.syncAll(clientName));
    }

    public void sendNewItem(Item item) {
        sendAsync(NetworkMessage.reportItem(clientName, item));
    }

    public void sendStatusUpdate(String itemId, ItemStatus newStatus) {
        sendAsync(NetworkMessage.updateStatus(clientName, itemId, newStatus));
    }

    public void sendOwnershipClaim(String itemId, OwnershipClaim claim) {
        waitingForClaimAnswer.set(true);
        sendAsync(NetworkMessage.submitClaim(clientName, itemId, claim));
    }

    public void sendApproveClaim(String itemId, String claimId) {
        sendAsync(NetworkMessage.approveClaim(clientName, itemId, claimId));
    }

    public void sendDeleteItem(String itemId) {
        sendAsync(NetworkMessage.deleteItem(clientName, itemId));
    }

    public void sendRejectClaim(String itemId, String claimId) {
        sendAsync(NetworkMessage.rejectClaim(clientName, itemId, claimId));
    }

    public void sendSecretQuestion(String itemId, String question, String answer) {
        sendAsync(NetworkMessage.setQuestion(clientName, itemId, question, answer));
    }

    /**
     * itemId and claimId are the internal ones; pickupId is the 6-digit ID told by the student.
     */
    public void sendHandover(String itemId, String claimId, String pickupId) {
        sendAsync(NetworkMessage.completeHandover(clientName, itemId, claimId, pickupId));
    }

    private void sendAsync(NetworkMessage msg) {
        if (!connected) {
            refuseWaitingClaim("Not connected to server.");
            if (onError != null) {
                uiExecutor.execute(() -> onError.accept("Not connected to server."));
            }
            return;
        }
        senderExecutor.submit(() -> {
            synchronized (this) {
                try {
                    outputStream.reset();
                    outputStream.writeObject(msg);
                    outputStream.flush();
                } catch (IOException e) {
                    LOGGER.log(Level.WARNING, "Failed to send request to server.", e);
                    refuseWaitingClaim("Your claim could not be sent. Log in again and try once more.");
                    if (onError != null) {
                        uiExecutor.execute(() -> onError.accept("Failed to send data: " + e.getMessage()));
                    }
                }
            }
        });
    }

    public boolean isConnected() {
        return connected;
    }

    public void disconnect() {
        connected = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        senderExecutor.shutdownNow();
        notificationWorker.shutdownNow();
    }
}
