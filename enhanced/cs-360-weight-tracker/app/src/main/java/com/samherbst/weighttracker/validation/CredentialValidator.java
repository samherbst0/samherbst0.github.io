package com.samherbst.weighttracker.validation;

import java.util.regex.Pattern;

/**
 * Validates usernames and passwords.
 *
 * <p>New accounts get the full rules. Login only checks that both fields are filled in,
 * so accounts created before these rules existed (with shorter passwords) can still sign
 * in after the database migration.
 */
public final class CredentialValidator {

    public static final int USERNAME_MIN = 3;
    public static final int USERNAME_MAX = 30;
    public static final int PASSWORD_MIN = 8;
    /**
     * Upper bound keeps one request from making the hasher do unbounded work, and stays
     * well above any password a person would type.
     */
    public static final int PASSWORD_MAX = 128;

    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9._-]+");

    public enum CredentialError {
        USERNAME_EMPTY,
        USERNAME_LENGTH,
        USERNAME_CHARACTERS,
        PASSWORD_EMPTY,
        PASSWORD_TOO_SHORT,
        PASSWORD_TOO_LONG
    }

    private CredentialValidator() {
        // Static utility class.
    }

    /** Returns the first problem with a new account's credentials, or null if valid. */
    public static CredentialError validateNewAccount(String username, String password) {
        CredentialError usernameError = validateUsername(username);
        if (usernameError != null) {
            return usernameError;
        }
        if (password == null || password.isEmpty()) {
            return CredentialError.PASSWORD_EMPTY;
        }
        if (password.length() < PASSWORD_MIN) {
            return CredentialError.PASSWORD_TOO_SHORT;
        }
        if (password.length() > PASSWORD_MAX) {
            return CredentialError.PASSWORD_TOO_LONG;
        }
        return null;
    }

    /** Login only requires both fields; see the class comment for why. */
    public static CredentialError validateLogin(String username, String password) {
        if (username == null || username.trim().isEmpty()) {
            return CredentialError.USERNAME_EMPTY;
        }
        if (password == null || password.isEmpty()) {
            return CredentialError.PASSWORD_EMPTY;
        }
        if (password.length() > PASSWORD_MAX) {
            return CredentialError.PASSWORD_TOO_LONG;
        }
        return null;
    }

    static CredentialError validateUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            return CredentialError.USERNAME_EMPTY;
        }
        String trimmed = username.trim();
        if (trimmed.length() < USERNAME_MIN || trimmed.length() > USERNAME_MAX) {
            return CredentialError.USERNAME_LENGTH;
        }
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            return CredentialError.USERNAME_CHARACTERS;
        }
        return null;
    }
}
