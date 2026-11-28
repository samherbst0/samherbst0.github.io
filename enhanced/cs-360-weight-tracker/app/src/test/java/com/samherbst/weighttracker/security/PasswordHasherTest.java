package com.samherbst.weighttracker.security;

import org.junit.Test;

import java.security.SecureRandom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class PasswordHasherTest {

    // A low iteration count keeps the suite fast. The format and logic are the same as in
    // production; only the work factor differs.
    private final PasswordHasher hasher = new PasswordHasher(1_000, new SecureRandom());

    @Test
    public void hash_neverContainsThePassword() {
        String stored = hasher.hash("correct horse battery");
        assertFalse(stored.contains("correct horse battery"));
    }

    @Test
    public void hash_hasFourPartFormatWithIterationCount() {
        String[] parts = hasher.hash("password123").split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2_sha256", parts[0]);
        assertEquals("1000", parts[1]);
    }

    @Test
    public void verify_acceptsCorrectPassword() {
        String stored = hasher.hash("password123");
        assertTrue(hasher.verify("password123", stored));
    }

    @Test
    public void verify_rejectsWrongPassword() {
        String stored = hasher.hash("password123");
        assertFalse(hasher.verify("password124", stored));
        assertFalse(hasher.verify("Password123", stored));
        assertFalse(hasher.verify("", stored));
    }

    @Test
    public void samePassword_getsDifferentSaltAndHash() {
        // Random per-user salt: two users with the same password must not share a hash.
        assertNotEquals(hasher.hash("same-password"), hasher.hash("same-password"));
    }

    @Test
    public void verify_usesIterationCountStoredInTheHash() {
        // A hash made with one work factor still verifies after the default changes.
        String oldHash = new PasswordHasher(500, new SecureRandom()).hash("legacy-pass");
        assertTrue(hasher.verify("legacy-pass", oldHash));
    }

    @Test
    public void verify_returnsFalseForMalformedOrNullInput() {
        assertFalse(hasher.verify("pw", null));
        assertFalse(hasher.verify(null, hasher.hash("pw")));
        assertFalse(hasher.verify("pw", ""));
        assertFalse(hasher.verify("pw", "pw"));                        // a v1 plain-text value
        assertFalse(hasher.verify("pw", "md5$1000$abc$def"));          // unknown algorithm
        assertFalse(hasher.verify("pw", "pbkdf2_sha256$x$abc$def"));   // bad iteration count
        assertFalse(hasher.verify("pw", "pbkdf2_sha256$0$abc$def"));   // zero iterations
        assertFalse(hasher.verify("pw", "pbkdf2_sha256$1000$!!!$def")); // bad Base64
    }

    @Test
    public void constantTimeEquals_comparesContentAndLength() {
        assertTrue(PasswordHasher.constantTimeEquals(new byte[]{1, 2, 3}, new byte[]{1, 2, 3}));
        assertFalse(PasswordHasher.constantTimeEquals(new byte[]{1, 2, 3}, new byte[]{1, 2, 4}));
        assertFalse(PasswordHasher.constantTimeEquals(new byte[]{1, 2}, new byte[]{1, 2, 3}));
        assertFalse(PasswordHasher.constantTimeEquals(null, new byte[]{1}));
    }

    @Test
    public void defaultWorkFactor_meetsOwaspRecommendation() {
        assertTrue(PasswordHasher.DEFAULT_ITERATIONS >= 600_000);
    }

    @Test(expected = IllegalArgumentException.class)
    public void constructor_rejectsNonPositiveIterations() {
        new PasswordHasher(0, new SecureRandom());
    }
}
