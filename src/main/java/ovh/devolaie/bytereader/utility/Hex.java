package ovh.devolaie.bytereader.utility;

public final class Hex {
    private static final char[] DIGITS = "0123456789ABCDEF".toCharArray();

    private Hex() {}

    /** {@code {0x01, 0x02, 0xFF}} becomes {@code "0102FF"}. */
    public static String byteArrayToHexString(byte[] bytes) {
        return byteArrayToHexString(bytes, 0, bytes.length, "");
    }

    /** same, but with a separator between bytes: {@code ("01 02 FF")} for {@code " "} separator. */
    public static String byteArrayToHexString(byte[] bytes, String separator) {
        return byteArrayToHexString(bytes, 0, bytes.length, separator);
    }

    /** {@code length} bytes starting at {@code offset}, separated by {@code separator}. */
    public static String byteArrayToHexString(byte[] bytes, int offset, int length, String separator) {
        if (offset < 0 || length < 0 || offset + length > bytes.length)
            throw new IndexOutOfBoundsException("offset=" + offset + " length=" + length + " array=" + bytes.length);
        if (length == 0) return "";
        StringBuilder sb = new StringBuilder(length * (2 + separator.length()));
        for (int i = 0; i < length; i++) {
            if (i > 0) sb.append(separator);
            int b = bytes[offset + i] & 0xFF;
            sb.append(DIGITS[b >>> 4]).append(DIGITS[b & 0x0F]);
        }
        return sb.toString();
    }

    /** reverse: {@code "0102FF"} or {@code "01 02 FF"} (spaces are ignored) becomes bytes. */
    public static byte[] hexStringToByteArray(String hex) {
        String h = hex.replace(" ", "");
        if (h.length() % 2 != 0) throw new IllegalArgumentException("odd number of hex digits: " + hex);
        byte[] out = new byte[h.length() / 2];
        for (int i = 0; i < out.length; i++) {
            int hi = Character.digit(h.charAt(2 * i), 16), lo = Character.digit(h.charAt(2 * i + 1), 16);
            if (hi < 0 || lo < 0) throw new IllegalArgumentException("not a hex digit near index " + 2 * i + " in: " + hex);
            out[i] = (byte) ((hi << 4) | lo);
        }
        return out;
    }
}
