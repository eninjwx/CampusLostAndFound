package com.campus.lostandfound.model;

/**
 * Supported categories for campus items.
 */
public enum ItemCategory {
    ELECTRONICS("Electronics"),
    DOCUMENTS_ID("ID & Documents"),
    BAGS_WALLETS("Bags & Wallets"),
    KEYS("Keys"),
    CLOTHING("Clothing & Accessories"),
    BOOKS_STATIONERY("Books & Stationery"),
    OTHER("Other");

    private final String displayName;

    ItemCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
