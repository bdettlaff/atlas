package pl.atlas.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashHasExpectedFormat() {
        String encoded = hasher.hash("482913".toCharArray());
        assertTrue(encoded.startsWith("pbkdf2-sha256:210000:"), encoded);
        assertTrue(hasher.isWellFormed(encoded));
    }

    @Test
    void roundTripVerifies() {
        String encoded = hasher.hash("482913".toCharArray());
        assertTrue(hasher.verify("482913".toCharArray(), encoded));
    }

    @Test
    void wrongSecretDoesNotVerify() {
        String encoded = hasher.hash("482913".toCharArray());
        assertFalse(hasher.verify("482914".toCharArray(), encoded));
    }

    @Test
    void equalInputsGetDistinctSalts() {
        assertNotEquals(hasher.hash("482913".toCharArray()), hasher.hash("482913".toCharArray()));
    }

    @Test
    void malformedEncodedReturnsFalse() {
        char[] secret = "482913".toCharArray();
        assertFalse(hasher.verify(secret, null));
        assertFalse(hasher.verify(secret, ""));
        assertFalse(hasher.verify(secret, "garbage"));
        assertFalse(hasher.verify(secret, "pbkdf2-sha256:abc:AAAA:AAAA"));
        assertFalse(hasher.verify(secret, "pbkdf2-sha256:1000:!!!:AAAA"));
        assertFalse(hasher.verify(secret, "pbkdf2-sha256:0:AAAA:AAAA"));
        assertFalse(hasher.verify(secret, "md5:1000:AAAA:AAAA"));
        assertFalse(hasher.verify(secret, "pbkdf2-sha256:1000:AAAA"));
    }

    @Test
    void iterationCountAboveCapIsRejected() {
        String valid = hasher.hash("482913".toCharArray());
        String[] parts = valid.split(":");
        String atCap = parts[0] + ":2100000:" + parts[2] + ":" + parts[3];
        String aboveCap = parts[0] + ":2100001:" + parts[2] + ":" + parts[3];
        assertTrue(hasher.isWellFormed(atCap));
        assertFalse(hasher.isWellFormed(aboveCap));
        assertFalse(hasher.verify("482913".toCharArray(), aboveCap));
    }
}
