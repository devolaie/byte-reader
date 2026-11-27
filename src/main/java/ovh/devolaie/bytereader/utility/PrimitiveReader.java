package ovh.devolaie.bytereader.utility;

import ovh.devolaie.bytereader.exception.ByteParseException;

import java.nio.charset.StandardCharsets;

public final class PrimitiveReader {
    private PrimitiveReader(){}

    // little endian integers
    public static long u8(byte[] data, int pos){
        require(data, pos, 1);
        return data[pos] & 0xFFL;
    }

    public static long u16le(byte[] data, int pos){
        require(data, pos, 2);
        return(data[pos] & 0xFFL)
                | ((data[pos + 1] & 0xFFL) << 8);
    }

    public static long u24le(byte[] data, int pos){
        require(data, pos, 3);
        return  (data[pos] & 0xFFL)
                | ((data[pos + 1] & 0xFFL) << 8)
                | ((data[pos + 2] & 0xFFL) << 16);
    }

    public static long u32le(byte[] data, int pos){
        require(data, pos, 4);
        return  (data[pos] & 0xFFL)
                | ((data[pos + 1] & 0xFFL) << 8)
                | ((data[pos + 2] & 0xFFL) << 16)
                | ((data[pos + 3] & 0xFFL) << 24);
    }

    public static long u64le(byte[] data, int pos){
        require(data, pos, 8);
        long v = 0;
        for(int i = 7; i >= 0; i--){
            v = (v << 8) | (data[pos + i] & 0xFFL);
        }
        return v;
    }

    // big endian integers
    public static long u16be(byte[] data, int pos){
        require(data, pos, 2);
        return  ((data[pos] & 0xFFL) << 8)
                | (data[pos + 1] & 0xFFL);
    }

    public static long u24be(byte[] data, int pos){
        require(data, pos, 3);
        return  ((data[pos] & 0xFFL) << 16)
                | ((data[pos + 1] & 0xFFL) << 8)
                | (data[pos + 2] & 0xFFL);
    }

    public static long u32be(byte[] data, int pos){
        require(data, pos, 4);
        return  ((data[pos] & 0xFFL) << 24)
                | ((data[pos + 1] & 0xFFL) << 16)
                | ((data[pos + 2] & 0xFFL) << 8)
                | (data[pos + 3] & 0xFFL);
    }

    public static long u64be(byte[] data, int pos){
        require(data, pos, 8);
        long v = 0;
        for(int i = 0; i < 8; i++){
            v = (v << 8) | (data[pos + i] & 0xFFL);
        }
        return v;
    }

    // varint -- LEB128 | unsigned | up to 64 bits
    public static VarintResult varint(byte[] data, int pos){
        long value = 0L;
        int shift = 0;
        int count = 0;

        while(true){
            require(data, pos + count, 1);
            int b = data[pos + count] & 0xFF;
            count++;

            value |= (long) (b & 0x7F) << shift;
            if((b & 0x80) == 0)
                return new VarintResult(value, count);

            shift += 7;

            if(count >= 10)
                throw new ByteParseException("varint exceeds 10 bytes at pos " + pos);
        }
    }

    // backwards varint attempt
    public static VarintResult varintBack(byte[] data, int pos){
        if (pos <= 0) throw new ByteParseException("varintBack at pos " + pos + " has no room");

        int i = pos - 1;
        while (i > 0 && (data[i - 1] & 0x80) != 0) i--;

        VarintResult r = varint(data, i);
        int expectedEnd = i + r.bytesConsumed();
        if (expectedEnd != pos) {
            throw new ByteParseException(
                    "varintBack misaligned: start at " + i + " consumes "
                            + r.bytesConsumed() + " bytes, ends at " + expectedEnd
                            + ", expected " + pos);
        }
        return new VarintResult(r.value(), pos - i);
    }

    public record VarintResult(long value, int bytesConsumed){}

    // strings
    public static StringResult stringUtf8(byte[] data, int pos){
        VarintResult len = varint(data, pos);
        int bodyStart = pos + len.bytesConsumed();
        int bodyLen = (int) len.value();
        require(data, bodyStart, bodyLen);
        String value = new String(data, bodyStart, bodyLen, StandardCharsets.UTF_8);

        return new StringResult(value, len.bytesConsumed() + bodyLen);
    }

    public static StringResult stringUtf16le(byte[] data, int pos){
        VarintResult len = varint(data, pos);
        int bodyStart = pos + len.bytesConsumed();
        int byteLen = (int) len.value() * 2;
        require(data, bodyStart, byteLen);
        String value = new String(data, bodyStart, byteLen, StandardCharsets.UTF_16LE);

        return new StringResult(value, len.bytesConsumed() + byteLen);
    }

    public record StringResult(String value, int bytesConsumed){}


    // bounds check
    private static void require(byte[] data, int pos, int needed){
        if(pos < 0 || needed < 0 || pos + needed > data.length)
            throw new ByteParseException(
                    "need " + needed + " bytes at pos " + pos
                    + " but data length is " + data.length
            );
    }
}
