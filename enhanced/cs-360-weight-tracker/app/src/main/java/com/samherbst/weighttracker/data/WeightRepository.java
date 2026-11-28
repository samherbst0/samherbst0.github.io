package com.samherbst.weighttracker.data;

import java.time.LocalDate;
import java.util.List;

/**
 * Data access for weight entries and goals. Every method takes the user ID so one user
 * can never read or change another user's data. Methods block on I/O and must be called
 * from a background thread.
 */
public interface WeightRepository {

    /** Inserts an entry and returns its ID. */
    long addWeight(long userId, LocalDate date, double weight);

    /** All of the user's entries, newest date first (ties: most recently added first). */
    List<WeightEntry> getWeights(long userId);

    /**
     * Deletes one entry. Returns false if it does not exist or belongs to another user;
     * the original app deleted by entry ID alone.
     */
    boolean deleteWeight(long userId, long weightId);

    /** The user's goal weight, or null if none is set. */
    Double getGoal(long userId);

    /** Creates or replaces the user's goal weight. */
    void setGoal(long userId, double goalWeight);
}
