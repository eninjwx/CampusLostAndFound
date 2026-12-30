package com.campus.lostandfound.model;

import com.campus.lostandfound.exception.InvalidItemDataException;

/**
 * Concrete entity representing an item lost by a student or staff member on campus.
 */
public class LostItem extends Item {
    private static final long serialVersionUID = 1L;

    private String lastSeenTime;
    private String rewardNote;

    public LostItem(String name, ItemCategory category, String description, String location,
                    User reporter, String lastSeenTime, String rewardNote) {
        super(name, category, description, location, ItemStatus.LOST, reporter);
        setLastSeenTime(lastSeenTime);
        setRewardNote(rewardNote);
    }

    public String getLastSeenTime() {
        return lastSeenTime;
    }

    public final void setLastSeenTime(String lastSeenTime) {
        if (lastSeenTime == null || lastSeenTime.trim().isEmpty()) {
            throw new InvalidItemDataException("Last seen time/date is required for a lost item.");
        }
        this.lastSeenTime = lastSeenTime.trim();
    }

    public String getRewardNote() {
        return rewardNote;
    }

    public final void setRewardNote(String rewardNote) {
        this.rewardNote = (rewardNote == null || rewardNote.isBlank()) ? "None" : rewardNote.trim();
    }

    @Override
    public String getReportType() {
        return "LOST";
    }

    @Override
    protected void hideSpecificDetails(String text) {
        this.lastSeenTime = text;
        this.rewardNote = text;
    }

    @Override
    public String getSpecificDetails() {
        return "Last Seen: " + lastSeenTime + " | Reward / Urgency: " + rewardNote;
    }
}
