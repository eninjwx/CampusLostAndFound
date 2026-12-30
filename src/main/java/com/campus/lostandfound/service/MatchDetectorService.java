package com.campus.lostandfound.service;

import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemStatus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Background matching service that detects potential LOST <-> FOUND pairs
 * based on category and keyword similarity.
 */
public class MatchDetectorService {

    /**
     * Finds opposite-type active items whose category and name/description keywords overlap.
     */
    public List<Item> findPotentialMatches(Item newItem, List<Item> existingItems) {
        List<Item> matches = new ArrayList<>();
        if (newItem == null || existingItems == null || newItem.getStatus() == ItemStatus.RETURNED) {
            return matches;
        }

        Set<String> newTokens = tokenize(newItem.getName() + " " + newItem.getDescription());
        for (Item candidate : existingItems) {
            if (candidate.getId().equals(newItem.getId())) {
                continue;
            }
            if (candidate.getStatus() == ItemStatus.RETURNED
                    || candidate.getStatus() == ItemStatus.READY_FOR_PICKUP) {
                continue;
            }
            // Match LOST against FOUND and vice versa
            if (candidate.getReportType().equals(newItem.getReportType())) {
                continue;
            }
            if (candidate.getCategory() != newItem.getCategory()) {
                continue;
            }
            Set<String> candidateTokens = tokenize(candidate.getName() + " " + candidate.getDescription());
            candidateTokens.retainAll(newTokens);
            if (!candidateTokens.isEmpty()) {
                matches.add(candidate);
            }
        }
        return matches;
    }

    private Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return new HashSet<>();
        }
        String[] parts = text.toLowerCase(Locale.ROOT).split("[^a-z0-9ğüşöçıİĞÜŞÖÇ]+");
        Set<String> tokens = new HashSet<>();
        Arrays.stream(parts)
                .filter(p -> p.length() >= 3)
                .forEach(tokens::add);
        return tokens;
    }
}
