package com.campus.lostandfound.network;

import com.campus.lostandfound.exception.InvalidItemDataException;
import com.campus.lostandfound.exception.ItemNotFoundException;
import com.campus.lostandfound.exception.UnauthorizedActionException;
import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.model.User;
import com.campus.lostandfound.model.UserAccount;
import com.campus.lostandfound.model.UserRole;
import com.campus.lostandfound.service.MatchDetectorService;
import com.campus.lostandfound.service.PasswordHasher;
import com.campus.lostandfound.storage.FileItemRepository;
import com.campus.lostandfound.storage.FileUserRepository;
import com.campus.lostandfound.storage.ItemRepository;
import com.campus.lostandfound.storage.UserRepository;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Multi-threaded TCP server coordinating shared lost &amp; found items,
 * background report/match processing, and real-time broadcasts across clients.
 */
public class LostAndFoundServer {
    private static final Logger LOGGER = Logger.getLogger(LostAndFoundServer.class.getName());
    public static final int DEFAULT_PORT = 5555;
    private static final int LOGIN_TIMEOUT_SECONDS = 15;

    private final int port;
    private final ItemRepository repository;
    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher = new PasswordHasher();
    private final MatchDetectorService matchDetector = new MatchDetectorService();
    private final CopyOnWriteArrayList<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private final BlockingQueue<ServerTask> taskQueue = new LinkedBlockingQueue<>();

    private final ExecutorService clientExecutor = Executors.newCachedThreadPool();
    private final ExecutorService processorExecutor = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService maintenanceExecutor = Executors.newSingleThreadScheduledExecutor();

    private ServerSocket serverSocket;
    private Thread acceptorThread;
    private volatile boolean running = false;

    private record ServerTask(ClientHandler source, NetworkMessage message) {
    }

    public LostAndFoundServer(int port, Path itemsFile, Path usersFile) throws IOException {
        this.port = port;
        this.repository = new FileItemRepository(itemsFile);
        this.userRepository = new FileUserRepository(usersFile);
    }

    public synchronized void start() throws IOException {
        if (running) {
            return;
        }
        serverSocket = new ServerSocket(port);
        running = true;

        // 1. Background processor thread for handling reports, claims, and match notifications
        processorExecutor.submit(this::processTaskLoop);

        // 2. Scheduled background thread for periodic persistence and dead client cleanup
        maintenanceExecutor.scheduleAtFixedRate(this::runMaintenance, 30, 30, TimeUnit.SECONDS);

        // 3. Socket acceptor thread for incoming client connections
        acceptorThread = new Thread(this::acceptLoop, "Server-Acceptor");
        acceptorThread.setDaemon(true);
        acceptorThread.start();

        LOGGER.info("Campus Lost & Found Server started on port " + port);
    }

    private void acceptLoop() {
        while (running && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, this);
                clients.add(handler);
                clientExecutor.submit(handler);
                maintenanceExecutor.schedule(() -> closeIfNotLoggedIn(handler), LOGIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                LOGGER.info("Accepted client: " + clientSocket.getRemoteSocketAddress()
                        + " (Total clients: " + clients.size() + ")");
            } catch (IOException e) {
                if (running) {
                    LOGGER.log(Level.WARNING, "Error accepting client connection.", e);
                }
            }
        }
    }

    private void closeIfNotLoggedIn(ClientHandler handler) {
        if (!handler.isLoggedIn()) {
            handler.close();
        }
    }

    /**
     * Checks a LOGIN message. Runs on the client's own thread, because hashing is slow on purpose
     * and must not delay the requests of the other users.
     */
    void login(ClientHandler client, NetworkMessage msg) {
        UserAccount account = userRepository.findByStudentId(msg.getStudentId()).orElse(null);
        if (account == null
                || !passwordHasher.matches(msg.getPassword(), account.getSalt(), account.getPasswordHash())) {
            String idName = msg.isAdminLogin() ? "User name" : "Student ID";
            client.sendMessage(NetworkMessage.loginFailed(idName + " or password is incorrect."));
        } else if (msg.isAdminLogin() && account.getRole() != UserRole.ADMIN) {
            client.sendMessage(NetworkMessage.loginFailed("This account is not an admin account."));
        } else if (!msg.isAdminLogin() && account.getRole() == UserRole.ADMIN) {
            client.sendMessage(NetworkMessage.loginFailed("Please use the admin login for this account."));
        } else {
            client.sendMessage(NetworkMessage.loginSuccess(account.getUser(), account.getRole()));
            client.setAccount(account);
            client.sendMessage(NetworkMessage.notification("Connected to Campus Lost & Found Server."));
            // The item list goes through the queue, so it cannot overtake or miss a broadcast.
            enqueueClientRequest(client, NetworkMessage.syncAll(null));
        }
    }

    public void enqueueClientRequest(ClientHandler source, NetworkMessage message) {
        if (message != null) {
            taskQueue.offer(new ServerTask(source, message));
        }
    }

    private void processTaskLoop() {
        while (running) {
            try {
                ServerTask task = taskQueue.take();
                handleTask(task.source(), task.message());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Unexpected error in server task processor.", e);
            }
        }
    }

    private void handleTask(ClientHandler source, NetworkMessage msg) {
        try {
            switch (msg.getType()) {
                case SYNC_ALL -> {
                    List<Item> visibleItems = repository.findAll().stream()
                            .map(item -> visibleTo(source, item))
                            .toList();
                    source.sendMessage(NetworkMessage.allItemsResponse(visibleItems));
                }

                case REPORT_ITEM -> {
                    Item received = msg.getItem();
                    if (received == null || repository.findById(received.getId()).isPresent()) {
                        throw new InvalidItemDataException("This report is missing or was already sent.");
                    }
                    received.startAsNewReport(source.getUser());
                    Item newItem = repository.save(received);
                    String notice = String.format("New %s report: %s",
                            newItem.getReportType(),
                            newItem.getName());
                    broadcastItem(MessageType.ITEM_ADDED, newItem, notice);

                    // Background smart match check between LOST and FOUND reports
                    List<Item> matches = matchDetector.findPotentialMatches(newItem, repository.findAll());
                    for (Item match : matches) {
                        String matchNotice = String.format(
                                "Potential Match Alert: '%s' (%s) may match '%s' (%s at %s)!",
                                newItem.getName(), newItem.getReportType(),
                                match.getName(), match.getReportType(), match.getLocation()
                        );
                        sendToAdmins(NetworkMessage.notification(matchNotice));
                    }
                }

                case UPDATE_STATUS -> {
                    requireAdmin(source);
                    Item updated = repository.updateStatus(msg.getItemId(), msg.getStatus());
                    String notice = String.format("Status updated: '%s' is now %s (by %s)",
                            updated.getName(),
                            updated.getStatus().getDisplayName(),
                            source.getUser().getFullName());
                    broadcastItem(MessageType.ITEM_UPDATED, updated, notice);
                }

                case SUBMIT_CLAIM -> submitClaim(source, msg);

                case APPROVE_CLAIM -> {
                    requireAdmin(source);
                    Item updated = repository.approveClaim(msg.getItemId(), msg.getClaimId());
                    String notice = String.format("Ownership claim approved! '%s' is ready for pickup.",
                            updated.getName());
                    broadcastItem(MessageType.ITEM_UPDATED, updated, notice);
                }

                case SET_QUESTION -> {
                    requireAdmin(source);
                    Item updated = repository.setSecretQuestion(msg.getItemId(),
                            msg.getSecretQuestion(), msg.getSecretAnswer());
                    broadcastItem(MessageType.ITEM_UPDATED, updated,
                            String.format("The secret question of '%s' was updated.", updated.getName()));
                }

                case COMPLETE_HANDOVER -> {
                    requireAdmin(source);
                    Item updated = repository.completeHandover(msg.getItemId(),
                            msg.getClaimId(), msg.getPickupId());
                    broadcastItem(MessageType.ITEM_UPDATED, updated,
                            String.format("'%s' was handed over to its owner.", updated.getName()));
                }

                case REJECT_CLAIM -> {
                    requireAdmin(source);
                    Item updated = repository.rejectClaim(msg.getItemId(), msg.getClaimId());
                    User claimant = updated.getClaims().stream()
                            .filter(c -> c.getClaimId().equals(msg.getClaimId()))
                            .findFirst().orElseThrow().getClaimant();
                    sendClaimUpdate(updated, claimant,
                            String.format("Ownership claim on '%s' was rejected.", updated.getName()));
                }

                case DELETE_ITEM -> {
                    Item item = repository.findById(msg.getItemId())
                            .orElseThrow(() -> new ItemNotFoundException(msg.getItemId()));
                    if (!source.isAdmin() && !item.canBeDeletedBy(source.getUser())) {
                        throw new UnauthorizedActionException("You can delete only your own lost reports.");
                    }
                    repository.delete(item.getId());
                    broadcast(NetworkMessage.itemDeleted(item.getId(),
                            String.format("'%s' was deleted.", item.getName())));
                }

                default -> source.sendMessage(NetworkMessage.error("Unsupported request type: " + msg.getType()));
            }
        } catch (RuntimeException ex) {
            source.sendMessage(NetworkMessage.error(ex.getMessage()));
        }
    }

    private void runMaintenance() {
        try {
            clients.removeIf(c -> !c.isActive());
            repository.persist();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Background maintenance error.", e);
        }
    }

    /**
     * Saves the claim and answers the sender with CLAIM_ACCEPTED, or with CLAIM_REFUSED and the reason.
     */
    private void submitClaim(ClientHandler source, NetworkMessage msg) {
        try {
            if (msg.getClaim() == null) {
                throw new InvalidItemDataException("The claim is missing.");
            }
            // Rebuilt here, so the claimant is always the logged-in user.
            OwnershipClaim claim = new OwnershipClaim(msg.getItemId(), source.getUser(),
                    msg.getClaim().getProofDescription(), msg.getClaim().getContactNote(),
                    msg.getClaim().getQuestionAnswer());
            Item updated = repository.addClaim(msg.getItemId(), claim);
            String notice = String.format("New ownership claim on '%s' by %s",
                    updated.getName(),
                    claim.getClaimant().getFullName());
            sendClaimUpdate(updated, claim.getClaimant(), notice);
            source.sendMessage(NetworkMessage.claimAccepted(updated.getId()));
        } catch (RuntimeException ex) {
            source.sendMessage(NetworkMessage.claimRefused(msg.getItemId(), ex.getMessage()));
        }
    }

    private void requireAdmin(ClientHandler client) {
        if (!client.isAdmin()) {
            throw new UnauthorizedActionException("Only an admin can do this.");
        }
    }

    /**
     * Admins see everything; other users get a copy without the item ID, the item details and other people's claims.
     */
    private Item visibleTo(ClientHandler client, Item item) {
        return client.isAdmin() ? item : item.copyFor(client.getUser());
    }

    /**
     * Match alerts contain details of both items, so students do not get them.
     */
    private void sendToAdmins(NetworkMessage message) {
        for (ClientHandler client : clients) {
            if (client.isAdmin()) {
                client.sendMessage(message);
            }
        }
    }

    private void broadcast(NetworkMessage message) {
        for (ClientHandler client : clients) {
            if (client.isLoggedIn()) {
                client.sendMessage(message);
            }
        }
    }

    private void broadcastItem(MessageType type, Item item, String notice) {
        for (ClientHandler client : clients) {
            if (client.isLoggedIn()) {
                client.sendMessage(NetworkMessage.itemBroadcast(type, visibleTo(client, item), notice));
            }
        }
    }

    /**
     * Claim news goes only to the admins and to the person who made the claim.
     */
    private void sendClaimUpdate(Item item, User claimant, String notice) {
        for (ClientHandler client : clients) {
            if (client.isAdmin() || (client.isLoggedIn() && client.getUser().equals(claimant))) {
                client.sendMessage(NetworkMessage.itemBroadcast(
                        MessageType.ITEM_UPDATED, visibleTo(client, item), notice));
            }
        }
    }

    public void removeClient(ClientHandler handler) {
        clients.remove(handler);
    }

    public int getConnectedClientCount() {
        return clients.size();
    }

    public boolean isRunning() {
        return running;
    }

    public synchronized void stop() {
        running = false;
        repository.persist();
        for (ClientHandler client : clients) {
            client.close();
        }
        clients.clear();
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
        clientExecutor.shutdownNow();
        processorExecutor.shutdownNow();
        maintenanceExecutor.shutdownNow();
    }
}
