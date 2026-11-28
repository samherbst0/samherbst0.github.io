package com.samherbst.weighttracker.validation;

import com.samherbst.weighttracker.validation.WeightValidator.DateError;
import com.samherbst.weighttracker.validation.WeightValidator.WeightError;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WeightValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 11);

    private static WeightError errorFor(String input) {
        return WeightValidator.validateWeight(input).getError();
    }

    @Test
    public void acceptsNormalWeight() {
        ValidationResult<Double, WeightError> result = WeightValidator.validateWeight("172.5");
        assertTrue(result.isValid());
        assertEquals(172.5, result.getValue(), 0.0);
    }

    @Test
    public void trimsSurroundingWhitespace() {
        assertEquals(180.0, WeightValidator.validateWeight("  180  ").getValue(), 0.0);
    }

    @Test
    public void acceptsExactBoundaries() {
        assertTrue(WeightValidator.validateWeight("50").isValid());
        assertTrue(WeightValidator.validateWeight("1000").isValid());
    }

    @Test
    public void rejectsJustOutsideBoundaries() {
        assertEquals(WeightError.TOO_LOW, errorFor("49.9"));
        assertEquals(WeightError.TOO_HIGH, errorFor("1000.1"));
    }

    @Test
    public void rejectsTheMilestoneOneDemoValue() {
        // The code review showed the original app saving 5,000 lb.
        assertEquals(WeightError.TOO_HIGH, errorFor("5000"));
    }

    @Test
    public void rejectsNegativeAndZero() {
        assertEquals(WeightError.TOO_LOW, errorFor("-150"));
        assertEquals(WeightError.TOO_LOW, errorFor("0"));
    }

    @Test
    public void rejectsEmptyInput() {
        assertEquals(WeightError.EMPTY, errorFor(""));
        assertEquals(WeightError.EMPTY, errorFor("   "));
        assertEquals(WeightError.EMPTY, errorFor(null));
    }

    @Test
    public void rejectsNonNumericInput() {
        assertEquals(WeightError.NOT_A_NUMBER, errorFor("abc"));
        assertEquals(WeightError.NOT_A_NUMBER, errorFor("17o"));
        assertEquals(WeightError.NOT_A_NUMBER, errorFor("1.2.3"));
    }

    @Test
    public void rejectsNaNAndInfinityThatParseDoubleAccepts() {
        // Double.parseDouble("NaN") and ("Infinity") succeed, so the original app's
        // try/catch let them through.
        assertEquals(WeightError.NOT_A_NUMBER, errorFor("NaN"));
        assertEquals(WeightError.NOT_A_NUMBER, errorFor("Infinity"));
        assertEquals(WeightError.NOT_A_NUMBER, errorFor("-Infinity"));
    }

    @Test
    public void invalidResultHasNoValue() {
        ValidationResult<Double, WeightError> result = WeightValidator.validateWeight("abc");
        assertFalse(result.isValid());
        assertNull(result.getValue());
    }

    @Test
    public void acceptsTodayAndPastDates() {
        assertTrue(WeightValidator.validateDate(TODAY, TODAY).isValid());
        assertTrue(WeightValidator.validateDate(TODAY.minusYears(1), TODAY).isValid());
    }

    @Test
    public void rejectsFutureDate() {
        assertEquals(DateError.IN_FUTURE,
                WeightValidator.validateDate(TODAY.plusDays(1), TODAY).getError());
    }

    @Test
    public void rejectsMissingDate() {
        assertEquals(DateError.MISSING, WeightValidator.validateDate(null, TODAY).getError());
    }
}
