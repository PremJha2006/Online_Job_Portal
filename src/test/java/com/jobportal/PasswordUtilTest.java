package com.jobportal;

import com.jobportal.security.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class PasswordUtilTest {

    @Test
    void hashPassword_usesPbkdf2WithUniqueRandomSalts() {
        String h1 = PasswordUtil.hashPassword("SecurePass123");
        String h2 = PasswordUtil.hashPassword("SecurePass123");

        assertNotNull(h1);
        assertTrue(h1.startsWith("pbkdf2_sha256$65536$"));
        assertNotEquals(h1, h2, "Salted hashes of identical passwords must differ");
        assertTrue(PasswordUtil.verifyPassword("SecurePass123", h1));
        assertFalse(PasswordUtil.verifyPassword("WrongPass123", h1));
        assertFalse(PasswordUtil.needsRehash(h1));
    }

    @Test
    void verifyPassword_supportsLegacyUnsaltedSha256AndFlagsRehash() {
        String legacySha256 = PasswordUtil.legacyUnsaltedSha256ForMigrationTest("LegacyPass1");
        assertTrue(PasswordUtil.needsRehash(legacySha256));
        assertTrue(PasswordUtil.verifyPassword("LegacyPass1", legacySha256));
        assertFalse(PasswordUtil.verifyPassword("OtherPass1", legacySha256));
    }

    @Test
    void verifyPassword_handlesNullAndEmptyInputsSafely() {
        String hash = PasswordUtil.hashPassword("ValidPass9");
        assertFalse(PasswordUtil.verifyPassword(null, hash));
        assertFalse(PasswordUtil.verifyPassword("", hash));
        assertFalse(PasswordUtil.verifyPassword("ValidPass9", null));
        assertFalse(PasswordUtil.verifyPassword("ValidPass9", "malformed$hash"));
    }

    @Test
    void validateStrength_enforcesLengthLettersAndDigits() {
        assertNotNull(PasswordUtil.validateStrength("short1"));
        assertNotNull(PasswordUtil.validateStrength("onlyletters"));
        assertNotNull(PasswordUtil.validateStrength("12345678"));
        assertNull(PasswordUtil.validateStrength("StrongPass1"));
    }
}
