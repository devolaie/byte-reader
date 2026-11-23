package ovh.devolaie.bytereader.utility;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HexTest {
    private static final byte[] sequence = {0x01, 0x02, 0x03, (byte) 0xFF};

    @Test void plain() { assertEquals("010203FF", Hex.byteArrayToHexString(sequence)); }
    @Test void separated() { assertEquals("01 02 03 FF", Hex.byteArrayToHexString(sequence, " ")); }
    @Test void range() { assertEquals("02-03", Hex.byteArrayToHexString(sequence, 1, 2, "-")); }
    @Test void empty() { assertEquals("", Hex.byteArrayToHexString(new byte[0])); }
    @Test void roundTrip() { assertArrayEquals(sequence, Hex.hexStringToByteArray("01 02 03 ff")); }
    @Test void badRange() { assertThrows(IndexOutOfBoundsException.class, () -> Hex.byteArrayToHexString(sequence, 3, 2, "")); }
    @Test void badInput() {
        assertThrows(IllegalArgumentException.class, () -> Hex.hexStringToByteArray("010"));
        assertThrows(IllegalArgumentException.class, () -> Hex.hexStringToByteArray("0G"));
    }
}
