package com.campus.lostandfound.model;

import com.campus.lostandfound.exception.InvalidClaimException;
import com.campus.lostandfound.exception.InvalidItemDataException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Abstract base entity representing any lost or found campus item.
 * Demonstrates abstraction, encapsulation, inheritance, and polymorphism via {@link Reportable}.
 */
public abstract class Item implements Reportable {
    private static final long serialVersionUID = 1L;
    protected static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final String HIDDEN = "Only the admin can see this.";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int PICKUP_ID_COUNT = 1_000_000; // 6 digits

    private final String id; // used inside the program, every client knows it
    private String pickupId; // 6 digits as text, so zeros at the start are kept; set by the server
    private String name;
    private ItemCategory category;
    private String description;
    private String location;
    private ItemStatus status;
    private User reporter;
    private final LocalDateTime reportedAt;
    private final List<OwnershipClaim> claims;

    protected Item(String name, ItemCategory category, String description, String location,
                   ItemStatus initialStatus, User reporter) {
        this.id = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        setName(name);
        setCategory(category);
        setDescription(description);
        setLocation(location);
        if (initialStatus == null) {
            throw new InvalidItemDataException("Initial item status cannot be null.");
        }
        if (reporter == null) {
            throw new InvalidItemDataException("Reporter user cannot be null.");
        }
        this.status = initialStatus;
        this.reporter = reporter;
        this.reportedAt = LocalDateTime.now();
        this.claims = new ArrayList<>();
    }

    @Override
    public String getId() {
        return id;
    }

    /**
     * The 6-digit ID of the item. The server sends it only to the admin and to the student
     * whose request is approved; for everybody else it is null.
     */
    public String getPickupId() {
        return pickupId;
    }

    public void setPickupId(String pickupId) {
        this.pickupId = pickupId;
    }

    public static String randomPickupId() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(PICKUP_ID_COUNT));
    }

    public String getName() {
        return name;
    }

    public final void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidItemDataException("Item name cannot be empty.");
        }
        this.name = name.trim();
    }

    public ItemCategory getCategory() {
        return category;
    }

    public final void setCategory(ItemCategory category) {
        if (category == null) {
            throw new InvalidItemDataException("Item category must be selected.");
        }
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public final void setDescription(String description) {
        if (description == null || description.trim().length() < 3) {
            throw new InvalidItemDataException("Description must be at least 3 characters.");
        }
        this.description = description.trim();
    }

    public String getLocation() {
        return location;
    }

    public final void setLocation(String location) {
        if (location == null || location.trim().isEmpty()) {
            throw new InvalidItemDataException("Campus location cannot be empty.");
        }
        this.location = location.trim();
    }

    public ItemStatus getStatus() {
        return status;
    }

    public void setStatus(ItemStatus status) {
        if (status == null) {
            throw new InvalidItemDataException("Item status cannot be null.");
        }
        this.status = status;
    }

    /**
     * Status change by the admin. A found item cannot be marked as returned here,
     * because that needs the item ID from the approved student.
     */
    public void changeStatus(ItemStatus newStatus) {
        if (newStatus == ItemStatus.READY_FOR_PICKUP) {
            throw new InvalidItemDataException("Approve a request to make an item ready for pickup.");
        }
        boolean needsId = getReportType().equals("FOUND") || status == ItemStatus.READY_FOR_PICKUP;
        if (newStatus == ItemStatus.RETURNED && needsId) {
            throw new InvalidItemDataException("This item can be returned only with its item ID.");
        }
        setStatus(newStatus);
        // The item is open again, so an earlier approval is no longer valid.
        for (OwnershipClaim claim : claims) {
            if (claim.getStatus() == ClaimStatus.APPROVED) {
                claim.setStatus(ClaimStatus.REJECTED);
            }
        }
    }

    @Override
    public User getReporter() {
        return reporter;
    }

    @Override
    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public String getFormattedReportedAt() {
        return reportedAt.format(DATE_FORMATTER);
    }

    public List<OwnershipClaim> getClaims() {
        return Collections.unmodifiableList(claims);
    }

    public void addClaim(OwnershipClaim claim) {
        if (claim == null) {
            throw new InvalidClaimException("Ownership claim cannot be null.");
        }
        if (this.status != ItemStatus.FOUND) {
            throw new InvalidClaimException("Only items with status Found can be claimed. This item is "
                    + this.status.getDisplayName() + ".");
        }
        if (claim.getClaimant().equals(this.reporter)) {
            throw new InvalidClaimException("You cannot claim an item that you reported yourself.");
        }
        for (OwnershipClaim existing : claims) {
            if (existing.getStatus() == ClaimStatus.PENDING && existing.getClaimant().equals(claim.getClaimant())) {
                throw new InvalidClaimException("You already have a pending claim for this item.");
            }
        }
        this.claims.add(claim);
    }

    /**
     * Approves one claim and rejects all others. From now on this student can see the item ID.
     */
    public void approveClaim(String claimId) {
        OwnershipClaim target = findPendingClaim(claimId);
        for (OwnershipClaim claim : claims) {
            claim.setStatus(ClaimStatus.REJECTED);
        }
        target.setStatus(ClaimStatus.APPROVED);
        this.status = ItemStatus.READY_FOR_PICKUP;
    }

    /**
     * The claim that is approved now, or null. An approval counts only while the item is
     * ready for pickup or returned. Files of older versions can also contain earlier approvals,
     * so the newest one is used.
     */
    public OwnershipClaim getApprovedClaim() {
        OwnershipClaim approved = null;
        if (status == ItemStatus.READY_FOR_PICKUP || status == ItemStatus.RETURNED) {
            for (OwnershipClaim claim : claims) {
                if (claim.getStatus() == ClaimStatus.APPROVED) {
                    approved = claim;
                }
            }
        }
        return approved;
    }

    /**
     * The approved student tells the item ID to the admin when picking up the item.
     * The ID never changes, so knowing it is not enough: the given claim must still be the approved one.
     */
    public void completeHandover(String claimId, String enteredId) {
        if (status != ItemStatus.READY_FOR_PICKUP) {
            throw new InvalidClaimException("This item is not waiting for pickup.");
        }
        OwnershipClaim approved = getApprovedClaim();
        if (approved == null || !approved.getClaimId().equals(claimId)) {
            throw new InvalidClaimException("This request is not approved. The item was not returned.");
        }
        if (pickupId == null || !pickupId.equals(enteredId)) {
            throw new InvalidClaimException("Wrong item ID. The item was not returned.");
        }
        this.status = ItemStatus.RETURNED;
    }

    /**
     * Rejects one pending claim. The item status stays the same, so new claims are still possible.
     */
    public void rejectClaim(String claimId) {
        findPendingClaim(claimId).setStatus(ClaimStatus.REJECTED);
    }

    protected boolean hasPendingClaim() {
        return claims.stream().anyMatch(claim -> claim.getStatus() == ClaimStatus.PENDING);
    }

    private OwnershipClaim findPendingClaim(String claimId) {
        OwnershipClaim claim = claims.stream()
                .filter(c -> c.getClaimId().equals(claimId))
                .findFirst()
                .orElseThrow(() -> new InvalidClaimException("Claim not found: " + claimId));
        if (claim.getStatus() != ClaimStatus.PENDING) {
            throw new InvalidClaimException("This claim is already " + claim.getStatus().getDisplayName() + ".");
        }
        return claim;
    }

    /**
     * Used by the server for a newly received report: the reporter is the logged-in user,
     * and any claims, status or item ID set by the client are dropped.
     */
    public void startAsNewReport(User loggedInUser) {
        this.reporter = loggedInUser;
        this.pickupId = null;
        this.claims.clear();
        this.status = ItemStatus.valueOf(getReportType()); // "LOST" or "FOUND"
    }

    /**
     * Returns an independent deep copy, so it can be sent or changed without touching this object.
     */
    public Item copy() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(this);
            }
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                return (Item) in.readObject();
            }
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("Item could not be copied.", e);
        }
    }

    /**
     * Returns the copy that a student may see. Claims of other people are always removed.
     * The details are hidden too, so nobody can use them to write a fake claim. Only the reporter
     * and the person whose claim is approved keep the details. Only the approved person
     * gets the item ID, not even the reporter.
     */
    public Item copyFor(User viewer) {
        Item copy = copy();
        copy.claims.removeIf(claim -> !claim.getClaimant().equals(viewer));
        copy.hideSecretAnswer();
        OwnershipClaim approvedClaim = getApprovedClaim();
        boolean approved = approvedClaim != null && approvedClaim.getClaimant().equals(viewer);
        if (!approved) {
            copy.pickupId = null;
        }
        if (!reporter.equals(viewer) && !approved) {
            copy.description = HIDDEN;
            copy.location = HIDDEN;
            copy.reporter = new User("Hidden", "hidden", "hidden@baskent.edu.tr", "");
            copy.hideSpecificDetails(HIDDEN);
        }
        return copy;
    }

    /**
     * Students may delete only their own lost reports, for example after finding the item.
     * Found items stay until the admin deletes them, because other people can have requests on them.
     */
    public boolean canBeDeletedBy(User student) {
        return getReportType().equals("LOST") && reporter.equals(student);
    }

    public boolean areDetailsHidden() {
        return HIDDEN.equals(description);
    }

    /**
     * Only found items have a secret answer, so there is nothing to hide by default.
     */
    protected void hideSecretAnswer() {
    }

    /**
     * Each subclass overwrites its own detail fields with the given text.
     */
    protected abstract void hideSpecificDetails(String text);

    @Override
    public boolean validateReport() {
        return name != null && !name.isBlank()
                && category != null
                && location != null && !location.isBlank()
                && reporter != null;
    }

    /**
     * Polymorphic detail string provided by concrete subclasses ({@link LostItem} and {@link FoundItem}).
     */
    public abstract String getSpecificDetails();

    @Override
    public String getReportSummary() {
        return String.format("[%s] %s (%s) - Location: %s | Status: %s | Reporter: %s",
                getReportType(), name, category.getDisplayName(), location,
                status.getDisplayName(), reporter.getFullName());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Item item)) return false;
        return Objects.equals(id, item.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
