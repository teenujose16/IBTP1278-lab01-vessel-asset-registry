

package com.vesselregistry.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ImoNumberTest {

    @ParameterizedTest
    @ValueSource(strings = {"9074729", "9319466", "9134270", "9337626"})
    void acceptsValidSevenDigitImoNumbers(String raw) {
        ImoNumber imo = new ImoNumber(raw);
        assertEquals(raw, imo.value());
        assertEquals("IMO " + raw, imo.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"IMO 9074729", "imo 9074729", "  IMO9074729  "})
    void normalizesOptionalImoPrefixAndWhitespace(String raw) {
        ImoNumber imo = new ImoNumber(raw);
        assertEquals("9074729", imo.value());
        assertEquals(new ImoNumber("9074729"), imo);
    }

    @Test
    void rejectsNullValue() {
        assertThrows(NullPointerException.class, () -> new ImoNumber(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "123456", "12345678", "907472A", "IMO ABCDEFG"})
    void rejectsMalformedImoNumbers(String raw) {
        assertThrows(IllegalArgumentException.class, () -> new ImoNumber(raw));
    }

    @ParameterizedTest
    @ValueSource(strings = {"9074728", "9319465", "9134271"})
    void rejectsInvalidCheckDigit(String raw) {
        assertThrows(IllegalArgumentException.class, () -> new ImoNumber(raw));
    }
}
