package ovh.devolaie.bytereader.runtime.parse;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.compiler.DescriptorParser;
import ovh.devolaie.bytereader.compiler.LayoutCompiler;
import ovh.devolaie.bytereader.exception.ByteParseException;
import ovh.devolaie.bytereader.model.compiled.CompiledLayout;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

public class ByteParserTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().enable(JsonReadFeature.ALLOW_HEXADECIMAL_NUMBERS).build();

    private static CompiledLayout compile(String json) {
        try {
            JsonNode node = MAPPER.readTree(json);
            return LayoutCompiler.compile("test", DescriptorParser.parseArray(node));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // primitive reading

    @Test
    void parseVarintField() {
        var def = compile("""
            [{"type":"varint","name":"sourceId"}]
        """);
        byte[] data = {42};
        var r = ByteParser.parse(def, data);
        assertEquals(42, r.slots()[def.resolveSlot("sourceId")]);
    }

    @Test void parseMultiByteVarint() {
        var def = compile("""
            [{"type":"varint","name":"value"}]
        """);
        // 200 = LEB128 0xC8 0x01
        byte[] data = {(byte) 0xC8, 0x01};
        var r = ByteParser.parse(def, data);
        assertEquals(200, r.slots()[def.resolveSlot("value")]);
    }

    @Test void parseU16Le() {
        var def = compile("""
            [{"type":"u16","name":"tag"}]
        """);
        byte[] data = {(byte) 0xEF, (byte) 0xBE};
        var r = ByteParser.parse(def, data);
        assertEquals(0xBEEF, r.slots()[def.resolveSlot("tag")]);
    }

    @Test void parseU32Le() {
        var def = compile("""
            [{"type":"u32","name":"value"}]
        """);
        byte[] data = {(byte) 0xEF, (byte) 0xBE, (byte) 0xAD, (byte) 0xDE};
        var r = ByteParser.parse(def, data);
        assertEquals(0xDEADBEEFL, r.slots()[def.resolveSlot("value")]);
    }

    @Test void parseUtf8String() {
        var def = compile("""
            [{"type":"string_utf8","name":"label"}]
        """);
        byte[] data = {5, 'h', 'e', 'l', 'l', 'o'};
        var r = ByteParser.parse(def, data);
        assertEquals("hello", r.refSlots()[def.resolveSlot("label")]);
    }

    // unnamed fields

    @Test void unnamedFieldIsReadAndDiscarded() {
        var def = compile("""
            [
              {"type":"varint","name":"a"},
              {"type":"u8"},
              {"type":"varint","name":"b"}
            ]
        """);
        byte[] data = {10, 0x20, 20};
        var r = ByteParser.parse(def, data);
        assertEquals(10, r.slots()[def.resolveSlot("a")]);
        assertEquals(20, r.slots()[def.resolveSlot("b")]);
    }

    // skip operator

    @Test void skipLiteral() {
        var def = compile("""
            [
              {"type":"varint","name":"a"},
              {"type":"skip","length":"3"},
              {"type":"varint","name":"b"}
            ]
        """);
        byte[] data = {10, (byte) 0xAA, (byte) 0xBB, (byte) 0xCC, 20};
        var r = ByteParser.parse(def, data);
        assertEquals(10, r.slots()[def.resolveSlot("a")]);
        assertEquals(20, r.slots()[def.resolveSlot("b")]);
    }

    @Test void skipExpression() {
        var def = compile("""
            [
              {"type":"varint","name":"skipLen"},
              {"type":"skip","length":"skipLen"},
              {"type":"varint","name":"value"}
            ]
        """);
        byte[] data = {4, 0, 0, 0, 0, 99};
        var r = ByteParser.parse(def, data);
        assertEquals(99, r.slots()[def.resolveSlot("value")]);
    }

    @Test void skipPastEndThrows() {
        var def = compile("""
            [
              {"type":"varint","name":"n"},
              {"type":"skip","length":"n"}
            ]
        """);
        byte[] data = {10};  // fewer bytes than needed
        assertThrows(ByteParseException.class,
                () -> ByteParser.parse(def, data));
    }

    // switch operator

    @Test void switchCase5() {
        var def = compile("""
            [
              {"type":"varint","name":"header"},
              {"type":"switch","name":"kind","expression":"header & 0x0F",
               "cases":{
                 "5":[{"type":"u8","name":"flags"}],
                 "6":[{"type":"skip","length":"2"},{"type":"u8","name":"flags"}]
               }}
            ]
        """);
        byte[] data = {0x15, 0x03};
        var r = ByteParser.parse(def, data);
        assertEquals(0x15, r.slots()[def.resolveSlot("header")]);
        assertEquals(5, r.slots()[def.resolveSlot("kind")]);
        assertEquals(3, r.slots()[def.resolveSlot("flags")]);
    }

    @Test void switchCase6() {
        var def = compile("""
            [
              {"type":"varint","name":"header"},
              {"type":"switch","name":"kind","expression":"header & 0x0F",
               "cases":{
                 "5":[{"type":"u8","name":"flags"}],
                 "6":[{"type":"skip","length":"2"},{"type":"u8","name":"flags"}]
               }}
            ]
        """);
        byte[] data = {0x16, (byte) 0xAA, (byte) 0xBB, 0x07};
        var r = ByteParser.parse(def, data);
        assertEquals(0x16, r.slots()[def.resolveSlot("header")]);
        assertEquals(6, r.slots()[def.resolveSlot("kind")]);
        assertEquals(7, r.slots()[def.resolveSlot("flags")]);
    }

    @Test void switchDefault() {
        var def = compile("""
            [
              {"type":"varint","name":"header"},
              {"type":"switch","name":"kind","expression":"header & 0x0F",
               "cases":{
                 "5":[{"type":"u8","name":"flags"}],
                 "default":[{"type":"skip","length":"1"},{"type":"u8","name":"other"}]}
               }
            ]
        """);
        byte[] data = {0x03, (byte) 0xAA, 0x42};
        var r = ByteParser.parse(def, data);
        assertEquals(3, r.slots()[def.resolveSlot("kind")]);
        assertEquals(0x42, r.slots()[def.resolveSlot("other")]);
    }

    @Test void switchBranchCanUseDiscriminant(){
        var def = compile("""
            [
              {"type":"u8","name":"header"},
              {"type":"switch","name":"kind","expression":"header >> 4",
               "cases":{
                 "2":[{"type":"skip","length":"kind"},{"type":"u8","name":"v"}]
               }}
            ]
        """);
        // header=0x20 -> kind=2 -> skip 2 bytes -> v=0x09
        byte[] data = {0x20, (byte) 0xAA, (byte) 0xBB, 0x09};
        var r = ByteParser.parse(def, data);
        assertEquals(2, r.slots()[def.resolveSlot("kind")]);
        assertEquals(9, r.slots()[def.resolveSlot("v")]);
    }

    // repeat operator

    @Test void repeatNoCollect() {
        var def = compile("""
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","body":[{"type":"varint","name":"x"}]}
            ]
        """);
        byte[] data = {3, 10, 20, 30};
        var r = ByteParser.parse(def, data);
        // slot "x" holds the last iteration
        assertEquals(30, r.slots()[def.resolveSlot("x")]);
    }

    @Test void repeatWithCollect() {
        var def = compile("""
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":"x",
               "body":[{"type":"varint","name":"x"}]}
            ]
        """);
        byte[] data = {3, 10, 20, 30};
        var r = ByteParser.parse(def, data);
        long[] xs = (long[]) r.refSlots()[def.resolveSlot("x")];
        assertArrayEquals(new long[]{10, 20, 30}, xs);
    }

    @Test void repeatWithMultipleCollect() {
        var def = compile("""
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":["a","b"],
               "body":[
                 {"type":"varint","name":"a"},
                 {"type":"varint","name":"b"}
               ]}
            ]
        """);
        byte[] data = {3, 1, 2, 3, 4, 5, 6};
        var r = ByteParser.parse(def, data);
        long[] as = (long[]) r.refSlots()[def.resolveSlot("a")];
        long[] bs = (long[]) r.refSlots()[def.resolveSlot("b")];
        assertArrayEquals(new long[]{1, 3, 5}, as);
        assertArrayEquals(new long[]{2, 4, 6}, bs);
    }

    @Test void repeatZeroIterations() {
        var def = compile("""
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":"x",
               "body":[{"type":"varint","name":"x"}]}
            ]
        """);
        byte[] data = {0};
        var r = ByteParser.parse(def, data);
        long[] xs = (long[]) r.refSlots()[def.resolveSlot("x")];
        assertArrayEquals(new long[0], xs);
    }

    // anchor operator

    @Test void anchorFindsPatternThenReads() {
        var def = compile("""
            [
              {"type":"varint","name":"length"},
              {"type":"u16","name":"tag"},
              {"type":"anchor","bytes":[0xAA,0xBB],"maxScan":32,
               "then":[{"type":"u8","name":"value"}]}
            ]
        """);
        // length=1, tag=0x1234, bytes, anchor AA BB 42
        byte[] data = {1, 0x34, 0x12, 0x00, 0x00, (byte) 0xAA, (byte) 0xBB, 42};
        var r = ByteParser.parse(def, data);
        assertEquals(1, r.slots()[def.resolveSlot("length")]);
        assertEquals(0x1234, r.slots()[def.resolveSlot("tag")]);
        assertEquals(42, r.slots()[def.resolveSlot("value")]);
    }

    @Test void anchorRestoresOuterCursor() {
        var def = compile("""
            [
              {"type":"anchor","bytes":[0xAA,0xBB],"maxScan":16,
               "then":[{"type":"u8","name":"inside"}]},
              {"type":"u8","name":"after"}
            ]
        """);
        // data: [pad][pad][AA][BB][0x42][0x99]
        // scan from pos=0, find 0xAA 0xBB and read 0x42
        // next operation reads pos=0 u8 -> 0x00
        byte[] data = {0x00, 0x00, (byte) 0xAA, (byte) 0xBB, 0x42, (byte) 0x99};
        var r = ByteParser.parse(def, data);
        assertEquals(0x42, r.slots()[def.resolveSlot("inside")]);
        assertEquals(0x00, r.slots()[def.resolveSlot("after")]);
    }

    @Test void anchorRetriesThenAtLaterMatch() {
        var def = compile("""
            [
              {"type":"anchor","bytes":[0xAA,0xBB],"maxScan":64,
               "then":[
                 {"type":"anchor","bytes":[0xCC,0xDD],"maxScan":4,
                  "then":[{"type":"u8","name":"value"}]}
               ]}
            ]
        """);
        byte[] data = {
                // fake 0xAA 0xBB
                (byte) 0xAA, (byte) 0xBB, 0x11, 0x22, 0x33, 0x44,
                // real hit 0xAA 0xBB
                (byte) 0xAA, (byte) 0xBB, (byte) 0xCC, (byte) 0xDD, (byte) 0x99
        };
        var r = ByteParser.parse(def, data);
        assertEquals(0x99, r.slots()[def.resolveSlot("value")]);
    }

    @Test void anchorNotFoundThrows() {
        var def = compile("""
            [
              {"type":"anchor","bytes":[0xAA,0xBB],"maxScan":4,
               "then":[{"type":"u8","name":"x"}]}
            ]
        """);
        byte[] data = {0x00, 0x00, 0x00, 0x00, 0x00};
        assertThrows(ByteParseException.class,
                () -> ByteParser.parse(def, data));
    }

    // exceptions

    @Test void truncatedInputThrows() {
        var def = compile("""
            [{"type":"u32","name":"value"}]
        """);
        byte[] data = {0x01, 0x02};
        assertThrows(ByteParseException.class,
                () -> ByteParser.parse(def, data));
    }

    @Test void parseOrNullReturnsNullOnFailure() {
        var def = compile("""
            [{"type":"u32","name":"value"}]
        """);
        byte[] data = {0x01, 0x02};
        assertNull(ByteParser.parseOrNull(def, data));
    }

    // sample record layout

    @Test void sampleRecordShape() {
        var def = compile("""
            [
              {"type":"varint","name":"length"},
              {"type":"u16","name":"tag"},
              {"type":"varint","name":"sourceId"},
              {"type":"varint","name":"destId"},
              {"type":"varint","name":"code"},
              {"type":"varint","name":"amount"}
            ]
        """);
        // length=7, tag=0xBEEF, source=100, dest=200, code=1000, amount=500
        byte[] data = {
                7,                              // length = 7 (varint, 1 byte)
                (byte) 0xEF, (byte) 0xBE,       // tag = 0xBEEF (u16le, 2 bytes)
                (byte) 100,                     // sourceId = 100 (varint, 1 byte)
                (byte) 0xC8, 0x01,              // destId = 200 (varint, 2 bytes)
                (byte) 0xE8, 0x07,              // code = 1000 (varint, 2 bytes)
                (byte) 0xF4, 0x03               // amount = 500 (varint, 2 bytes)
        };
        var r = ByteParser.parse(def, data);
        assertEquals(7, r.slots()[def.resolveSlot("length")]);
        assertEquals(0xBEEF, r.slots()[def.resolveSlot("tag")]);
        assertEquals(100, r.slots()[def.resolveSlot("sourceId")]);
        assertEquals(200, r.slots()[def.resolveSlot("destId")]);
        assertEquals(1000, r.slots()[def.resolveSlot("code")]);
        assertEquals(500, r.slots()[def.resolveSlot("amount")]);
    }
}
