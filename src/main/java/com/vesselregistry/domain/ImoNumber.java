package com.vesselregistry.domain;

import com.vesselregistry.exception.InvalidImoNumberException;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Value object representing a validated 7-digit IMO (International Maritime Organization)
 * ship identification number.
 *
 * <p>Accepts either 7 bare digits (e.g. {@code "9074729"}) or an {@code "IMO"} prefix
 * (e.g. {@code "IMO 9074729"}), normalizes {@link #value()} to the 7-digit form, and
 * verifies the standard weighted check digit.
 */
public record ImoNumber(String value) {

    private static final Pattern SEVEN_DIGITS = Pattern.compile("\\d{7}");

    public ImoNumber {
        Objects.requireNonNull(value, "IMO number must not be null");
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("IMO")) {
            normalized = normalized.substring(3).strip();
        }
        if (!SEVEN_DIGITS.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "IMO number must contain exactly 7 digits, got: " + value);
        }
        if (!hasValidCheckDigit(normalized)) {
            throw new IllegalArgumentException(
                    "IMO number failed check-digit validation: " + value);
        }
        value = normalized;
    }

    /**
     * Parses and validates an IMO number, throwing the checked {@link InvalidImoNumberException}
     * if the input is {@code null}, malformed, or fails the weighted check-digit rule.
     */
    public static ImoNumber parse(String raw) throws InvalidImoNumberException {
        if (raw == null) {
            throw new InvalidImoNumberException(null, "IMO number must not be null");
        }
        try {
            return new ImoNumber(raw);
        } catch (IllegalArgumentException ex) {
            throw new InvalidImoNumberException(raw, ex.getMessage(), ex);
        }
    }

    private static boolean hasValidCheckDigit(String digits) {
        int sum = 0;
        for (int i = 0; i < 6; i++) {
            int digit = digits.charAt(i) - '0';
            int weight = 7 - i;
            sum += digit * weight;
        }
        int expectedCheckDigit = sum % 10;
        int actualCheckDigit = digits.charAt(6) - '0';
        return expectedCheckDigit == actualCheckDigit;
    }

    @Override
    public String toString() {
        return "IMO " + value;
    }
}
