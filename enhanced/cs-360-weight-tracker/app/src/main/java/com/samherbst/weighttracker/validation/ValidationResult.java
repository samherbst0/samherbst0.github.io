package com.samherbst.weighttracker.validation;

/**
 * The outcome of validating one piece of user input: either a parsed value or an error
 * code, never both. Error codes are enums rather than display strings so validators stay
 * free of Android resources and can be unit tested on the JVM. The UI layer maps each
 * code to a localized message.
 *
 * @param <T> type of the parsed value
 * @param <E> enum of possible errors
 */
public final class ValidationResult<T, E extends Enum<E>> {

    private final T value;
    private final E error;

    private ValidationResult(T value, E error) {
        this.value = value;
        this.error = error;
    }

    public static <T, E extends Enum<E>> ValidationResult<T, E> valid(T value) {
        return new ValidationResult<>(value, null);
    }

    public static <T, E extends Enum<E>> ValidationResult<T, E> invalid(E error) {
        if (error == null) {
            throw new IllegalArgumentException("error must not be null");
        }
        return new ValidationResult<>(null, error);
    }

    public boolean isValid() {
        return error == null;
    }

    /** The parsed value; only meaningful when {@link #isValid()} is true. */
    public T getValue() {
        return value;
    }

    /** The error code; null when the input was valid. */
    public E getError() {
        return error;
    }
}
