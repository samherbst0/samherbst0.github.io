package com.samherbst.weighttracker.validation;

import java.time.LocalDate;

/**
 * Validates weight and date input before anything reaches the database.
 *
 * <p>The original app only caught {@code NumberFormatException}, so it accepted negative
 * weights, a weight of 5,000 lb, and the strings "NaN" and "Infinity" (which
 * {@link Double#parseDouble} parses without error). It also allowed entries dated in the
 * future. Each case now gets its own error code so the user sees a specific message.
 */
public final class WeightValidator {

    /** Lowest weight accepted, in pounds. */
    public static final double MIN_POUNDS = 50.0;
    /** Highest weight accepted, in pounds. */
    public static final double MAX_POUNDS = 1000.0;

    public enum WeightError {
        EMPTY,
        NOT_A_NUMBER,
        TOO_LOW,
        TOO_HIGH
    }

    public enum DateError {
        MISSING,
        IN_FUTURE
    }

    private WeightValidator() {
        // Static utility class.
    }

    /**
     * Parses and range-checks a weight typed by the user. Used for both daily entries
     * and the goal weight, so both follow the same rules.
     */
    public static ValidationResult<Double, WeightError> validateWeight(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return ValidationResult.invalid(WeightError.EMPTY);
        }
        double weight;
        try {
            weight = Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return ValidationResult.invalid(WeightError.NOT_A_NUMBER);
        }
        if (Double.isNaN(weight) || Double.isInfinite(weight)) {
            return ValidationResult.invalid(WeightError.NOT_A_NUMBER);
        }
        if (weight < MIN_POUNDS) {
            return ValidationResult.invalid(WeightError.TOO_LOW);
        }
        if (weight > MAX_POUNDS) {
            return ValidationResult.invalid(WeightError.TOO_HIGH);
        }
        return ValidationResult.valid(weight);
    }

    /**
     * Checks an entry date. {@code today} is passed in rather than read from the clock so
     * tests can pin it and the result does not depend on when the test runs.
     */
    public static ValidationResult<LocalDate, DateError> validateDate(LocalDate date, LocalDate today) {
        if (date == null) {
            return ValidationResult.invalid(DateError.MISSING);
        }
        if (date.isAfter(today)) {
            return ValidationResult.invalid(DateError.IN_FUTURE);
        }
        return ValidationResult.valid(date);
    }
}
