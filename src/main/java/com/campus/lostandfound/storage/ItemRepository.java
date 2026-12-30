package com.campus.lostandfound.storage;

import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemCategory;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.OwnershipClaim;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for storing, querying, and updating campus lost and found items.
 */
public interface ItemRepository {

    List<Item> findAll();

    Optional<Item> findById(String itemId);

    List<Item> search(String query, ItemCategory category, ItemStatus status);

    /**
     * Saves the item, gives it a new 6-digit ID if it has none yet, and returns a copy of the saved item.
     */
    Item save(Item item);

    Item updateStatus(String itemId, ItemStatus newStatus);

    Item addClaim(String itemId, OwnershipClaim claim);

    Item approveClaim(String itemId, String claimId);

    Item rejectClaim(String itemId, String claimId);

    Item setSecretQuestion(String itemId, String question, String answer);

    Item completeHandover(String itemId, String claimId, String pickupId);

    /**
     * Deletes the item together with its claims and returns the deleted item.
     */
    Item delete(String itemId);

    void persist();
}
