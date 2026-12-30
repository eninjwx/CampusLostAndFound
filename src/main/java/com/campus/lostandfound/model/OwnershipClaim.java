package com.campus.lostandfound.model;

import com.campus.lostandfound.exception.InvalidItemDataException;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Represents a user's ownership claim on a reported item.
 */
public class OwnershipClaim implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final String claimId;
    private final String itemId;
    private final User claimant;
    private final String proofDescription;
    private final String contactNote;
    private final String questionAnswer;
    private final LocalDateTime submittedAt;
    private ClaimStatus status;

    public OwnershipClaim(String itemId, User claimant, String proofDescription, String contactNote,
                          String questionAnswer) {
        if (itemId == null || itemId.isBlank()) {
            throw new InvalidItemDataException("Claim must reference a valid item ID.");
        }
        if (claimant == null) {
            throw new InvalidItemDataException("Claimant information is required.");
        }
        if (proofDescription == null || proofDescription.trim().length() < 5) {
            throw new InvalidItemDataException("Proof of ownership must be at least 5 characters.");
        }
        this.claimId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.itemId = itemId;
        this.claimant = claimant;
        this.proofDescription = proofDescription.trim();
        this.contactNote = contactNote == null ? "" : contactNote.trim();
        this.questionAnswer = questionAnswer == null ? "" : questionAnswer.trim();
        this.submittedAt = LocalDateTime.now();
        this.status = ClaimStatus.PENDING;
    }

    public String getClaimId() {
        return claimId;
    }

    public String getItemId() {
        return itemId;
    }

    public User getClaimant() {
        return claimant;
    }

    public String getProofDescription() {
        return proofDescription;
    }

    public String getContactNote() {
        return contactNote;
    }

    /**
     * The student's answer to the secret question of the item, or an empty text.
     */
    public String getQuestionAnswer() {
        return questionAnswer == null ? "" : questionAnswer; // null in files saved by older versions
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public ClaimStatus getStatus() {
        return status;
    }

    public void setStatus(ClaimStatus status) {
        if (status == null) {
            throw new InvalidItemDataException("Claim status cannot be null.");
        }
        this.status = status;
    }

    public String getFormattedDate() {
        return submittedAt.format(FMT);
    }

    @Override
    public String toString() {
        return "[" + claimId + "] " + claimant.getFullName() + " - " + status.getDisplayName()
                + " (" + getFormattedDate() + ")";
    }
}
