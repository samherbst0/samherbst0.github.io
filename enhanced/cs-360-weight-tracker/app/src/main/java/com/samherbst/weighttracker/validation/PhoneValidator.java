package com.samherbst.weighttracker.validation;

/**
 * Validates the phone number a user enters for goal-reached SMS alerts.
 *
 * <p>The original app sent every alert to a hard-coded test number ("5559991234"). The
 * number is now a per-user setting. A blank value is valid and means "no SMS"; the app
 * then shows an in-app message instead.
 */
public final class PhoneValidator {

    /** Fewest digits accepted (a 10-digit North American number). */
    public static final int MIN_DIGITS = 10;
    /** Most digits accepted (the E.164 maximum). */
    public static final int MAX_DIGITS = 15;

    public enum PhoneError {
        INVALID_CHARACTERS,
        WRONG_LENGTH
    }

    private PhoneValidator() {
        // Static utility class.
    }

    /**
     * Strips common formatting (spaces, dashes, dots, parentheses, a leading +) and
     * returns the digits only. Blank input returns an empty string, meaning SMS is off.
     */
    public static ValidationResult<String, PhoneError> normalize(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return ValidationResult.valid("");
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("+")) {
            trimmed = trimmed.substring(1);
        }
        String digits = trimmed.replaceAll("[\\s().-]", "");
        if (!digits.matches("\\d+")) {
            return ValidationResult.invalid(PhoneError.INVALID_CHARACTERS);
        }
        if (digits.length() < MIN_DIGITS || digits.length() > MAX_DIGITS) {
            return ValidationResult.invalid(PhoneError.WRONG_LENGTH);
        }
        return ValidationResult.valid(digits);
    }
}
