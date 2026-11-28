package com.samherbst.weighttracker.validation;

import com.samherbst.weighttracker.validation.CredentialValidator.CredentialError;
import com.samherbst.weighttracker.validation.PhoneValidator.PhoneError;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CredentialAndPhoneValidatorTest {

    private static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    // ---- New accounts ----

    @Test
    public void newAccount_acceptsValidCredentials() {
        assertNull(CredentialValidator.validateNewAccount("sam.h", "longenough"));
    }

    @Test
    public void newAccount_enforcesUsernameRules() {
        assertEquals(CredentialError.USERNAME_EMPTY, CredentialValidator.validateNewAccount("", "longenough"));
        assertEquals(CredentialError.USERNAME_LENGTH, CredentialValidator.validateNewAccount("ab", "longenough"));
        assertEquals(CredentialError.USERNAME_LENGTH,
                CredentialValidator.validateNewAccount(repeat('a', 31), "longenough"));
        assertEquals(CredentialError.USERNAME_CHARACTERS,
                CredentialValidator.validateNewAccount("sam herbst", "longenough"));
        assertEquals(CredentialError.USERNAME_CHARACTERS,
                CredentialValidator.validateNewAccount("sam';--", "longenough"));
    }

    @Test
    public void newAccount_enforcesPasswordLength() {
        assertEquals(CredentialError.PASSWORD_EMPTY, CredentialValidator.validateNewAccount("sam", ""));
        assertEquals(CredentialError.PASSWORD_TOO_SHORT, CredentialValidator.validateNewAccount("sam", "1234567"));
        assertNull(CredentialValidator.validateNewAccount("sam", "12345678"));
        assertNull(CredentialValidator.validateNewAccount("sam", repeat('x', 128)));
        assertEquals(CredentialError.PASSWORD_TOO_LONG,
                CredentialValidator.validateNewAccount("sam", repeat('x', 129)));
    }

    // ---- Login ----

    @Test
    public void login_allowsShortPasswordsFromBeforeTheRules() {
        // Accounts created in version 1 had no minimum length and must still sign in.
        assertNull(CredentialValidator.validateLogin("demo", "abc"));
    }

    @Test
    public void login_requiresBothFields() {
        assertEquals(CredentialError.USERNAME_EMPTY, CredentialValidator.validateLogin("  ", "pw"));
        assertEquals(CredentialError.PASSWORD_EMPTY, CredentialValidator.validateLogin("demo", ""));
    }

    // ---- Phone ----

    @Test
    public void phone_blankMeansSmsOff() {
        ValidationResult<String, PhoneError> result = PhoneValidator.normalize("  ");
        assertNull(result.getError());
        assertEquals("", result.getValue());
    }

    @Test
    public void phone_stripsFormatting() {
        assertEquals("5551234567", PhoneValidator.normalize("(555) 123-4567").getValue());
        assertEquals("15551234567", PhoneValidator.normalize("+1 555.123.4567").getValue());
    }

    @Test
    public void phone_rejectsLettersAndBadLengths() {
        assertEquals(PhoneError.INVALID_CHARACTERS, PhoneValidator.normalize("555-CALL-NOW").getError());
        assertEquals(PhoneError.WRONG_LENGTH, PhoneValidator.normalize("555-1234").getError());
        assertEquals(PhoneError.WRONG_LENGTH, PhoneValidator.normalize("1234567890123456").getError());
    }
}
