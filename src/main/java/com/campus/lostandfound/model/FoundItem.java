package com.campus.lostandfound.model;

import com.campus.lostandfound.exception.InvalidClaimException;
import com.campus.lostandfound.exception.InvalidItemDataException;

/**
 * Concrete entity representing an item found on campus and registered for return.
 */
public class FoundItem extends Item {
    private static final long serialVersionUID = 1L;

    private String storageLocation;
    private boolean handedToSecurity;
    private String secretQuestion; // null if the admin did not add a question
    private String secretAnswer;

    public FoundItem(String name, ItemCategory category, String description, String location,
                     User reporter, String storageLocation, boolean handedToSecurity) {
        super(name, category, description, location, ItemStatus.FOUND, reporter);
        setStorageLocation(storageLocation);
        this.handedToSecurity = handedToSecurity;
    }

    public String getStorageLocation() {
        return storageLocation;
    }

    public final void setStorageLocation(String storageLocation) {
        if (storageLocation == null || storageLocation.trim().isEmpty()) {
            throw new InvalidItemDataException("Storage/drop-off location is required for a found item.");
        }
        this.storageLocation = storageLocation.trim();
    }

    public boolean isHandedToSecurity() {
        return handedToSecurity;
    }

    public void setHandedToSecurity(boolean handedToSecurity) {
        this.handedToSecurity = handedToSecurity;
    }

    /**
     * Optional question by the admin that only the real owner can answer, for example "What color is the sticker?".
     * Two empty texts remove the question. It cannot change while requests with answers to the old one are waiting.
     */
    public void setSecretQuestion(String question, String answer) {
        boolean noQuestion = question == null || question.isBlank();
        boolean noAnswer = answer == null || answer.isBlank();
        if (noQuestion != noAnswer) {
            throw new InvalidItemDataException("Write both the secret question and its answer, or leave both empty.");
        }
        if (getStatus() != ItemStatus.FOUND || hasPendingClaim()) {
            throw new InvalidItemDataException("The question can change only while the item is Found and has no waiting requests.");
        }
        this.secretQuestion = noQuestion ? null : question.trim();
        this.secretAnswer = noAnswer ? null : answer.trim();
    }

    public String getSecretQuestion() {
        return secretQuestion;
    }

    public String getSecretAnswer() {
        return secretAnswer;
    }

    @Override
    public void addClaim(OwnershipClaim claim) {
        if (secretQuestion != null && claim != null && claim.getQuestionAnswer().isEmpty()) {
            throw new InvalidClaimException("Please answer the secret question.");
        }
        super.addClaim(claim);
    }

    @Override
    public String getReportType() {
        return "FOUND";
    }

    @Override
    protected void hideSpecificDetails(String text) {
        this.storageLocation = text;
        this.handedToSecurity = false;
    }

    @Override
    protected void hideSecretAnswer() {
        this.secretAnswer = null; // the question stays visible
    }

    @Override
    public void startAsNewReport(User loggedInUser) {
        super.startAsNewReport(loggedInUser);
        this.secretQuestion = null; // only the admin adds a question
        this.secretAnswer = null;
    }

    @Override
    public String getSpecificDetails() {
        return "Stored At: " + storageLocation
                + " | Security Desk: " + (handedToSecurity ? "Yes" : "No (Held by Finder)");
    }
}
