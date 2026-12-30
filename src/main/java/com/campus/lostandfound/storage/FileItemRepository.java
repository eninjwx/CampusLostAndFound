package com.campus.lostandfound.storage;

import com.campus.lostandfound.exception.InvalidItemDataException;
import com.campus.lostandfound.exception.ItemNotFoundException;
import com.campus.lostandfound.model.FoundItem;
import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemCategory;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.LostItem;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.model.User;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Thread-safe file-backed repository storing serialized {@link Item} collections on disk.
 * Callers always get copies made under the lock, never the live objects.
 */
public class FileItemRepository implements ItemRepository {
    private static final Logger LOGGER = Logger.getLogger(FileItemRepository.class.getName());

    private final Path storagePath;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final List<Item> items = new ArrayList<>();

    public FileItemRepository(Path storagePath) throws IOException {
        this.storagePath = storagePath;
        loadFromDisk();
    }

    @Override
    public List<Item> findAll() {
        lock.readLock().lock();
        try {
            return copyAll(items);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<Item> findById(String itemId) {
        lock.readLock().lock();
        try {
            return items.stream()
                    .filter(item -> item.getId().equalsIgnoreCase(itemId))
                    .findFirst()
                    .map(Item::copy);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<Item> search(String query, ItemCategory category, ItemStatus status) {
        lock.readLock().lock();
        try {
            String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            List<Item> result = new ArrayList<>();
            for (Item item : items) {
                boolean matchesText = normalized.isEmpty()
                        || item.getName().toLowerCase(Locale.ROOT).contains(normalized)
                        || item.getDescription().toLowerCase(Locale.ROOT).contains(normalized)
                        || item.getLocation().toLowerCase(Locale.ROOT).contains(normalized);
                boolean matchesCategory = category == null || item.getCategory() == category;
                boolean matchesStatus = status == null || item.getStatus() == status;
                if (matchesText && matchesCategory && matchesStatus) {
                    result.add(item);
                }
            }
            return copyAll(result);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Item save(Item item) {
        if (item == null || !item.validateReport()) {
            throw new IllegalArgumentException("Invalid item report cannot be saved.");
        }
        lock.writeLock().lock();
        try {
            items.removeIf(existing -> existing.getId().equals(item.getId()));
            Item saved = item.copy();
            items.add(0, saved);
            assignMissingPickupIds();
            persistInternal();
            return saved.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item updateStatus(String itemId, ItemStatus newStatus) {
        lock.writeLock().lock();
        try {
            Item item = findByIdInternal(itemId);
            item.changeStatus(newStatus);
            persistInternal();
            return item.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item addClaim(String itemId, OwnershipClaim claim) {
        lock.writeLock().lock();
        try {
            Item item = findByIdInternal(itemId);
            item.addClaim(claim);
            persistInternal();
            return item.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item approveClaim(String itemId, String claimId) {
        lock.writeLock().lock();
        try {
            Item item = findByIdInternal(itemId);
            item.approveClaim(claimId);
            persistInternal();
            return item.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item rejectClaim(String itemId, String claimId) {
        lock.writeLock().lock();
        try {
            Item item = findByIdInternal(itemId);
            item.rejectClaim(claimId);
            persistInternal();
            return item.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item setSecretQuestion(String itemId, String question, String answer) {
        lock.writeLock().lock();
        try {
            if (!(findByIdInternal(itemId) instanceof FoundItem item)) {
                throw new InvalidItemDataException("Only found items can have a secret question.");
            }
            item.setSecretQuestion(question, answer);
            persistInternal();
            return item.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item completeHandover(String itemId, String claimId, String pickupId) {
        lock.writeLock().lock();
        try {
            Item item = findByIdInternal(itemId);
            item.completeHandover(claimId, pickupId);
            persistInternal();
            return item.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Item delete(String itemId) {
        lock.writeLock().lock();
        try {
            Item item = findByIdInternal(itemId);
            items.remove(item);
            persistInternal();
            return item;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void persist() {
        lock.writeLock().lock();
        try {
            persistInternal();
        } finally {
            lock.writeLock().unlock();
        }
    }

    private List<Item> copyAll(List<Item> source) {
        List<Item> copies = new ArrayList<>();
        for (Item item : source) {
            copies.add(item.copy());
        }
        return copies;
    }

    private Item findByIdInternal(String itemId) {
        return items.stream()
                .filter(i -> i.getId().equalsIgnoreCase(itemId))
                .findFirst()
                .orElseThrow(() -> new ItemNotFoundException(itemId));
    }

    /**
     * Every item gets its own ID. Items from files of older versions get one when the server starts.
     * Returns true if an ID was added.
     */
    private boolean assignMissingPickupIds() {
        Set<String> usedIds = new HashSet<>();
        for (Item item : items) {
            usedIds.add(item.getPickupId());
        }
        boolean changed = false;
        for (Item item : items) {
            if (item.getPickupId() == null) {
                String newId = Item.randomPickupId();
                while (!usedIds.add(newId)) {
                    newId = Item.randomPickupId();
                }
                item.setPickupId(newId);
                changed = true;
            }
        }
        return changed;
    }

    private void loadFromDisk() throws IOException {
        lock.writeLock().lock();
        try {
            if (Files.exists(storagePath)) {
                try (ObjectInputStream ois = new ObjectInputStream(Files.newInputStream(storagePath))) {
                    for (Object obj : (List<?>) ois.readObject()) {
                        items.add((Item) obj);
                    }
                } catch (IOException | ClassNotFoundException | ClassCastException e) {
                    // Stop here instead of replacing the real items with the sample ones.
                    throw new IOException("Items file could not be read: " + storagePath, e);
                }
            } else {
                seedInitialData();
            }
            if (assignMissingPickupIds()) {
                persistInternal();
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void persistInternal() {
        try {
            Path parent = storagePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path tempFile = storagePath.resolveSibling(storagePath.getFileName() + ".tmp");
            try (ObjectOutputStream oos = new ObjectOutputStream(Files.newOutputStream(tempFile))) {
                oos.writeObject(new ArrayList<>(items));
            }
            Files.move(tempFile, storagePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // Fallback non-atomic move if filesystem does not support ATOMIC_MOVE
            try {
                Path tempFile = storagePath.resolveSibling(storagePath.getFileName() + ".tmp");
                if (Files.exists(tempFile)) {
                    Files.move(tempFile, storagePath, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException fallbackEx) {
                LOGGER.log(Level.SEVERE, "Failed to persist items to disk.", fallbackEx);
            }
        }
    }

    private void seedInitialData() {
        items.clear();
        User alice = new User("Ayşe Yılmaz", "22010401", "ayse.yilmaz@baskent.edu.tr", "Computer Engineering");
        User mehmet = new User("Mehmet Demir", "22010455", "mehmet.demir@baskent.edu.tr", "Electrical Engineering");
        User security = new User("Kampüs Güvenlik", "SEC-01", "guvenlik@baskent.edu.tr", "Campus Security");

        items.add(new LostItem(
                "Laptop Charger",
                ItemCategory.ELECTRONICS,
                "White MacBook Air USB-C 35W adapter with a small blue sticker.",
                "Central Library - 2nd Floor Study Hall",
                alice,
                "Today 11:30",
                "Coffee treat"
        ));
        FoundItem mouse = new FoundItem(
                "Mouse",
                ItemCategory.ELECTRONICS,
                "Blue Logitech wireless mouse left next to projector desk.",
                "Engineering Building - Room B204",
                mehmet,
                "Engineering Security Desk",
                true
        );
        mouse.setSecretQuestion("What brand is it?", "Logitech");
        items.add(mouse);
        items.add(new FoundItem(
                "Student ID Card",
                ItemCategory.DOCUMENTS_ID,
                "Student card inside a red Başkent lanyard holder.",
                "Main Cafeteria - Near Exit",
                security,
                "Main Gate Security Office",
                true
        ));
        items.add(new LostItem(
                "Backpack",
                ItemCategory.BAGS_WALLETS,
                "Black North Face backpack with CSE343 notebook and silver thermos.",
                "Sports Hall Entrance",
                mehmet,
                "Yesterday 16:45",
                "Urgent - lecture notes inside"
        ));
    }
}
