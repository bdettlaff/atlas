package pl.atlas.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PinPolicyTest {

    @Test
    void pinWithFiveDigitsIsRejected() {
        assertTrue(PinPolicy.validatePin("12345".toCharArray()).isPresent());
    }

    @Test
    void pinWithSixDigitsIsAccepted() {
        assertFalse(PinPolicy.validatePin("123456".toCharArray()).isPresent());
    }

    @Test
    void pinWithEightDigitsIsAccepted() {
        assertFalse(PinPolicy.validatePin("12345678".toCharArray()).isPresent());
    }

    @Test
    void pinWithNineDigitsIsRejected() {
        assertTrue(PinPolicy.validatePin("123456789".toCharArray()).isPresent());
    }

    @Test
    void pinWithLetterIsRejected() {
        assertTrue(PinPolicy.validatePin("12a456".toCharArray()).isPresent());
    }

    @Test
    void nullOrEmptyPinIsRejected() {
        assertTrue(PinPolicy.validatePin(null).isPresent());
        assertTrue(PinPolicy.validatePin(new char[0]).isPresent());
    }

    @Test
    void masterWithSevenCharsIsRejected() {
        assertTrue(PinPolicy.validateMaster("abcdefg".toCharArray(), "123456".toCharArray()).isPresent());
    }

    @Test
    void masterWithEightCharsIsAccepted() {
        assertFalse(PinPolicy.validateMaster("abcdefgh".toCharArray(), "123456".toCharArray()).isPresent());
    }

    @Test
    void masterEqualToPinIsRejected() {
        assertTrue(PinPolicy.validateMaster("12345678".toCharArray(), "12345678".toCharArray()).isPresent());
    }
}
