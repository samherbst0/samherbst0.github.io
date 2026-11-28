package com.samherbst.weighttracker.data;

/**
 * Data access for accounts. View models depend on this interface, not on SQLite, so
 * tests can substitute an in-memory fake. Methods block on I/O and must be called from
 * a background thread.
 */
public interface UserRepository {

    /** Returned by {@link #createUser} when the username is already taken. */
    long USERNAME_TAKEN = -1;

    /** Inserts a user and returns the new ID, or {@link #USERNAME_TAKEN}. */
    long createUser(String username, String passwordHash);

    /** Returns the user with this username, or null if there is none. */
    User findByUsername(String username);

    /** Returns the user with this ID, or null if there is none. */
    User findById(long userId);

    /** Stores the SMS alert number; an empty string turns SMS alerts off. */
    void updateSmsPhone(long userId, String phoneDigits);
}
