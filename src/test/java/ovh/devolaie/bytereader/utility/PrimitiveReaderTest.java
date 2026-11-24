package ovh.devolaie.bytereader.utility;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.ByteParseException;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class PrimitiveReaderTest {

    // fixed width variables

    @Test
    void u8ReadsUnsigned() {
        assertEquals(0xFF, PrimitiveReader.u8(new byte[]{(byte) 0xFF}, 0));
    }

    @Test void u16le() {
        assertEquals(0xBEEF, PrimitiveReader.u16le(new byte[]{(byte) 0xEF, (byte) 0xBE}, 0));
    }

    @Test void u16leFromOffset() {
        assertEquals(0xBEEF, PrimitiveReader.u16le(new byte[]{0, 0, (byte) 0xEF, (byte) 0xBE}, 2));
    }

    @Test void u32le() {
        assertEquals(0xDEADBEEFL,
                PrimitiveReader.u32le(new byte[]{
                        (byte) 0xEF, (byte) 0xBE, (byte) 0xAD, (byte) 0xDE
                }, 0));
    }

    @Test void u64le() {
        long expected = 0x0123456789ABCDEFL;
        byte[] data = new byte[]{
                (byte) 0xEF, (byte) 0xCD, (byte) 0xAB, (byte) 0x89,
                0x67, 0x45, 0x23, 0x01
        };
        assertEquals(expected, PrimitiveReader.u64le(data, 0));
    }

    @Test void u16be() {
        assertEquals(0xBEEF, PrimitiveReader.u16be(new byte[]{(byte) 0xBE, (byte) 0xEF}, 0));
    }

    @Test void u32be() {
        assertEquals(0xDEADBEEFL,
                PrimitiveReader.u32be(new byte[]{
                        (byte) 0xDE, (byte) 0xAD, (byte) 0xBE, (byte) 0xEF
                }, 0));
    }

    @Test void u64be(){
        long expected = 0x0123456789ABCDEFL;
        byte[] data = new byte[]{
                0x01, 0x23, 0x45, 0x67, (byte) 0x89, (byte) 0xAB, (byte) 0xCD, (byte) 0xEF
        };
        assertEquals(expected, PrimitiveReader.u64be(data, 0));
    }

    @Test void u64beFromOffset(){
        long expected = 0x0123456789ABCDEFL;
        byte[] data = new byte[]{
                0, 0, 0x01, 0x23, 0x45, 0x67, (byte) 0x89, (byte) 0xAB, (byte) 0xCD, (byte) 0xEF
        };
        assertEquals(expected, PrimitiveReader.u64be(data, 2));
    }

    @Test void u64beTopBitSet(){
        byte[] data = new byte[]{(byte) 0x80, 0, 0, 0, 0, 0, 0, 0};
        assertEquals(Long.MIN_VALUE, PrimitiveReader.u64be(data, 0));
    }

    @Test void u64beTruncatedThrows(){
        assertThrows(ByteParseException.class,
                () -> PrimitiveReader.u64be(new byte[7], 0));
    }

    @Test void truncatedFixedWidthThrows() {
        assertThrows(ByteParseException.class,
                () -> PrimitiveReader.u32le(new byte[]{0x01, 0x02}, 0));
    }

    // varint

    @Test void varintSingleByte() {
        var r = PrimitiveReader.varint(new byte[]{0x0E}, 0);
        assertEquals(14, r.value());
        assertEquals(1, r.bytesConsumed());
    }

    @Test void varintTwoBytes() {
        // LEB128(203) = 0xCB 0x01
        var r = PrimitiveReader.varint(new byte[]{(byte) 0xCB, 0x01}, 0);
        assertEquals(203, r.value());
        assertEquals(2, r.bytesConsumed());
    }

    @Test void varintThreeBytes() {
        // value 16384
        // 16384 = 0x4000 = 0b100000000000000
        // LEB128: 0x80 0x80 0x01
        var r = PrimitiveReader.varint(new byte[]{(byte) 0x80, (byte) 0x80, 0x01}, 0);
        assertEquals(16384, r.value());
        assertEquals(3, r.bytesConsumed());
    }

    @Test void varintZero() {
        var r = PrimitiveReader.varint(new byte[]{0x00}, 0);
        assertEquals(0, r.value());
        assertEquals(1, r.bytesConsumed());
    }

    @Test void varintFromOffset() {
        var r = PrimitiveReader.varint(new byte[]{0, 0, 0x0E}, 2);
        assertEquals(14, r.value());
        assertEquals(1, r.bytesConsumed());
    }

    @Test void varintTruncatedThrows() {
        // should continue, but no more bytes
        assertThrows(ByteParseException.class,
                () -> PrimitiveReader.varint(new byte[]{(byte) 0x80}, 0));
    }

    @Test void varintTooLongThrows() {
        // 11 bytes | all continuation | max is 10 bytes
        byte[] data = new byte[11];
        for (int i = 0; i < 10; i++) data[i] = (byte) 0x80;
        data[10] = 0x01;
        assertThrows(ByteParseException.class,
                () -> PrimitiveReader.varint(data, 0));
    }

    // strings

    @Test void stringUtf8() {
        // len=5, "hello"
        byte[] data = new byte[]{5, 'h', 'e', 'l', 'l', 'o'};
        var r = PrimitiveReader.stringUtf8(data, 0);
        assertEquals("hello", r.value());
        assertEquals(6, r.bytesConsumed());
    }

    @Test void stringUtf8Empty() {
        byte[] data = new byte[]{0};
        var r = PrimitiveReader.stringUtf8(data, 0);
        assertEquals("", r.value());
        assertEquals(1, r.bytesConsumed());
    }

    @Test void stringUtf8Multibyte() {
        // "é" -> 0xC3 0xA9 -> 2 bytes character
        byte[] data = new byte[]{2, (byte) 0xC3, (byte) 0xA9};
        var r = PrimitiveReader.stringUtf8(data, 0);
        assertEquals("é", r.value());
        assertEquals(3, r.bytesConsumed());
    }

    @Test void stringUtf8TruncatedThrows() {
        // len=10 with 3 body bytes
        byte[] data = new byte[]{10, 'a', 'b', 'c'};
        assertThrows(ByteParseException.class,
                () -> PrimitiveReader.stringUtf8(data, 0));
    }

    @Test void stringUtf16le() {
        // len=5 (code units)
        // each code unit -> 2 bytes
        byte[] data = new byte[]{
                5,
                'h', 0, 'e', 0, 'l', 0, 'l', 0, 'o', 0
        };
        var r = PrimitiveReader.stringUtf16le(data, 0);
        assertEquals("hello", r.value());
        assertEquals(11, r.bytesConsumed());
    }

    @Test void stringUtf16leTruncatedThrows() {
        // len=3 -> 6 bytes -> only 2 bytes available
        byte[] data = new byte[]{3, 'a', 0};
        assertThrows(ByteParseException.class,
                () -> PrimitiveReader.stringUtf16le(data, 0));
    }

    @Test void stringRoundTrip() {
        String original = "Hello, world!";
        byte[] utf8 = original.getBytes(StandardCharsets.UTF_8);
        byte[] data = new byte[1 + utf8.length];
        data[0] = (byte) utf8.length;
        System.arraycopy(utf8, 0, data, 1, utf8.length);

        var r = PrimitiveReader.stringUtf8(data, 0);
        assertEquals(original, r.value());
    }
}
