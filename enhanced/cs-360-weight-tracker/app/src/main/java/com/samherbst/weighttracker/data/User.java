package com.samherbst.weighttracker.data;

/** A stored account. Holds the password hash, never the password. */
public final class User {

    private final long id;
    private final String username;
    private final String passwordHash;
    private final String smsPhone;

    public User(long id, String username, String passwordHash, String smsPhone) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.smsPhone = smsPhone == null ? "" : smsPhone;
    }

    public long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    /** Digits only, or an empty string when SMS alerts are off. */
    public String getSmsPhone() {
        return smsPhone;
    }
}
