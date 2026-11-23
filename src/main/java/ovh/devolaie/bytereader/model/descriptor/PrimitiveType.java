package ovh.devolaie.bytereader.model.descriptor;

public enum PrimitiveType {
    U8,
    U16_LE, U16_BE,
    U24_LE, U24_BE,
    U32_LE, U32_BE,
    U64_LE, U64_BE,
    VARINT,
    STRING_UTF8,
    STRING_UTF16LE
}
