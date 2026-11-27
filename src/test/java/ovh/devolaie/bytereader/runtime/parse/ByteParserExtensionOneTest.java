package ovh.devolaie.bytereader.runtime.parse;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.compiler.DescriptorParser;
import ovh.devolaie.bytereader.compiler.LayoutCompiler;
import ovh.devolaie.bytereader.exception.ByteParseException;
import ovh.devolaie.bytereader.model.compiled.CompiledLayout;
import ovh.devolaie.bytereader.model.descriptor.DescNode;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ByteParserExtensionOneTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().enable(JsonReadFeature.ALLOW_HEXADECIMAL_NUMBERS).build();

    private static CompiledLayout compile(String json) {
        try {
            JsonNode nodes = MAPPER.readTree(json);
            List<DescNode> descs = DescriptorParser.parseArray(nodes);
            return LayoutCompiler.compile("test", descs);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // u24

    @Test
    void readU24Le() {
        var def = compile("""
            [{"type":"u24_le","name":"v"}]
        """);
        // bytes:: 0x11, 0x22, 0x33 -> LE:: 0x332211
        byte[] data = {0x11, 0x22, 0x33};
        var r = ByteParser.parse(def, data);
        assertEquals(0x332211, r.slots()[def.resolveSlot("v")]);
    }

    @Test void readU24Be() {
        var def = compile("""
            [{"type":"u24_be","name":"v"}]
        """);
        // bytes:: 0x11, 0x22, 0x33 -> BE:: 0x112233
        byte[] data = {0x11, 0x22, 0x33};
        var r = ByteParser.parse(def, data);
        assertEquals(0x112233, r.slots()[def.resolveSlot("v")]);
    }

    @Test void u24TruncatedThrows() {
        var def = compile("""
            [{"type":"u24_le","name":"v"}]
        """);
        byte[] data = {0x11, 0x22};
        assertThrows(ByteParseException.class, () -> ByteParser.parse(def, data));
    }

    // u64be
    @Test void readU64Be(){
        var def = compile("""
            [{"type":"u64_be","name":"v"}]
        """);
        // bytes:: 01 23 45 67 89 AB CD EF -> BE:: 0x0123456789ABCDEF
        byte[] data = {0x01, 0x23, 0x45, 0x67, (byte) 0x89, (byte) 0xAB, (byte) 0xCD, (byte) 0xEF};
        var r = ByteParser.parse(def, data);
        assertEquals(0x0123456789ABCDEFL, r.slots()[def.resolveSlot("v")]);
    }

    @Test void reverseU64BeEndsAtCursor(){
        var def = compile("""
            [
              {"type":"skip", "length":"8"},
              {"type":"reverse", "body":[{"type":"u64_be","name":"v"}]}
            ]
        """);
        byte[] data = {0x01, 0x23, 0x45, 0x67, (byte) 0x89, (byte) 0xAB, (byte) 0xCD, (byte) 0xEF};
        var r = ByteParser.parse(def, data);
        assertEquals(0x0123456789ABCDEFL, r.slots()[def.resolveSlot("v")]);
    }

    // peek

    @Test void peekDoesNotAdvanceCursor() {
        var def = compile("""
            [
              {"type":"peek", "body":[{"type":"u8","name":"marker"}]},
              {"type":"u8", "name":"real"}
            ]
        """);
        byte[] data = {0x42};
        var r = ByteParser.parse(def, data);
        assertEquals(0x42, r.slots()[def.resolveSlot("marker")]);
        assertEquals(0x42, r.slots()[def.resolveSlot("real")]);
    }

    @Test void peekWithMultipleBodyNodes() {
        var def = compile("""
            [
              {"type":"peek", "body":[
                {"type":"u8","name":"a"},
                {"type":"u8","name":"b"},
                {"type":"u8","name":"c"}
              ]},
              {"type":"u8","name":"first"}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33};
        var r = ByteParser.parse(def, data);
        assertEquals(0x11, r.slots()[def.resolveSlot("a")]);
        assertEquals(0x22, r.slots()[def.resolveSlot("b")]);
        assertEquals(0x33, r.slots()[def.resolveSlot("c")]);
        assertEquals(0x11, r.slots()[def.resolveSlot("first")]);
    }

    @Test void peekWithSkipInside() {
        var def = compile("""
            [
              {"type":"peek", "body":[
                {"type":"skip", "length":"1"},
                {"type":"u8","name":"second"}
              ]}
            ]
        """);
        byte[] data = {0x11, 0x22};
        var r = ByteParser.parse(def, data);
        assertEquals(0x22, r.slots()[def.resolveSlot("second")]);
    }

    @Test void peekTruncatedBodyThrows() {
        var def = compile("""
            [{"type":"peek", "body":[{"type":"u32","name":"v"}]}]
        """);
        byte[] data = {0x01, 0x02};
        assertThrows(ByteParseException.class, () -> ByteParser.parse(def, data));
    }

    // reverse

    @Test void reverseReadsBackward() {
        var def = compile("""
            [
              {"type":"skip", "length":"4"},
              {"type":"reverse", "body":[{"type":"u8","name":"last"}]}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertEquals(0x44, r.slots()[def.resolveSlot("last")]);
    }

    @Test void reverseU16LeEndsAtCursor() {
        var def = compile("""
            [
              {"type":"skip", "length":"4"},
              {"type":"reverse", "body":[{"type":"u16_le","name":"v"}]}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertEquals(0x4433, r.slots()[def.resolveSlot("v")]);
    }

    @Test void reverseMovesCursorBackward() {
        var def = compile("""
            [
              {"type":"skip", "length":"4"},
              {"type":"reverse", "body":[{"type":"u16_le","name":"back"}]},
              {"type":"u16_le","name":"fwd"}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertEquals(0x4433, r.slots()[def.resolveSlot("back")]);
        assertEquals(0x4433, r.slots()[def.resolveSlot("fwd")]);
    }

    @Test void reverseMultipleBodyNodes() {
        var def = compile("""
            [
              {"type":"skip", "length":"3"},
              {"type":"reverse", "body":[
                {"type":"u8","name":"c"},
                {"type":"u8","name":"b"},
                {"type":"u8","name":"a"}
              ]}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33};
        var r = ByteParser.parse(def, data);
        assertEquals(0x33, r.slots()[def.resolveSlot("c")]);
        assertEquals(0x22, r.slots()[def.resolveSlot("b")]);
        assertEquals(0x11, r.slots()[def.resolveSlot("a")]);
    }

    @Test void reverseVarint() {
        var def = compile("""
            [
              {"type":"skip", "length":"4"},
              {"type":"reverse", "body":[{"type":"varint","name":"v"}]}
            ]
        """);
        byte[] data = {0x00, 0x00, (byte)0xAC, 0x02};
        var r = ByteParser.parse(def, data);
        assertEquals(300, r.slots()[def.resolveSlot("v")]);
    }

    @Test void reverseVarintSingleByte() {
        var def = compile("""
            [
              {"type":"skip", "length":"2"},
              {"type":"reverse", "body":[{"type":"varint","name":"v"}]}
            ]
        """);
        byte[] data = {0x11, 0x7F};
        var r = ByteParser.parse(def, data);
        assertEquals(0x7F, r.slots()[def.resolveSlot("v")]);
    }

    @Test void reverseSkipMovesBackward() {
        var def = compile("""
            [
              {"type":"skip", "length":"4"},
              {"type":"reverse", "body":[
                {"type":"skip", "length":"1"},
                {"type":"u8","name":"v"}
              ]}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertEquals(0x33, r.slots()[def.resolveSlot("v")]);
    }

    @Test void reversePastStartThrows() {
        var def = compile("""
            [{"type":"reverse", "body":[{"type":"u32","name":"v"}]}]
        """);
        byte[] data = {0x01, 0x02};
        assertThrows(ByteParseException.class, () -> ByteParser.parse(def, data));
    }

    // when

    @Test void whenConditionTrueRunsThen() {
        var def = compile("""
            [
              {"type":"u8","name":"flag"},
              {"type":"when", "if":"flag", "then":[{"type":"u8","name":"x"}]}
            ]
        """);
        byte[] data = {0x01, 0x42};
        var r = ByteParser.parse(def, data);
        assertEquals(0x42, r.slots()[def.resolveSlot("x")]);
    }

    @Test void whenConditionFalseSkipsThen() {
        var def = compile("""
            [
              {"type":"u8","name":"flag"},
              {"type":"when", "if":"flag", "then":[{"type":"u8","name":"x"}]},
              {"type":"u8","name":"y"}
            ]
        """);
        byte[] data = {0x00, 0x42};
        var r = ByteParser.parse(def, data);
        assertEquals(0, r.slots()[def.resolveSlot("x")]);
        assertEquals(0x42, r.slots()[def.resolveSlot("y")]);
    }

    @Test void whenDoesNotConsumeBytesWhenFalse() {
        var def = compile("""
            [
              {"type":"u8","name":"flag"},
              {"type":"when", "if":"flag == 5", "then":[{"type":"u32","name":"x"}]},
              {"type":"u8","name":"y"}
            ]
        """);
        byte[] data = {0x00, 0x11};
        var r = ByteParser.parse(def, data);
        assertEquals(0x11, r.slots()[def.resolveSlot("y")]);
    }

    @Test void whenWithCompoundCondition() {
        var def = compile("""
            [
              {"type":"u8","name":"a"},
              {"type":"u8","name":"b"},
              {"type":"when", "if":"a > 5 && b < 10", "then":[{"type":"u8","name":"v"}]}
            ]
        """);
        byte[] data = {0x0A, 0x05, 0x42};
        var r = ByteParser.parse(def, data);
        assertEquals(0x42, r.slots()[def.resolveSlot("v")]);
    }

    @Test void whenWithArithmeticCondition() {
        var def = compile("""
            [
              {"type":"u8","name":"n"},
              {"type":"when", "if":"n * 2", "then":[{"type":"u8","name":"v"}]}
            ]
        """);
        byte[] data = {0x03, 0x42};
        var r = ByteParser.parse(def, data);
        assertEquals(0x42, r.slots()[def.resolveSlot("v")]);
    }

    // combination tests
    @Test void anchorThenReverseReadsAnchorBytes() {
        var def = compile("""
            [
              {"type":"anchor", "bytes":[0x01, 0x02], "then":[
                {"type":"reverse", "body":[{"type":"u16_le","name":"prev"}]}
              ]}
            ]
        """);
        byte[] data = {
                0x11, 0x11, 0x11, 0x11,
                0x22, 0x33,
                0x01, 0x02
        };
        var r = ByteParser.parse(def, data);
        assertEquals(0x0201, r.slots()[def.resolveSlot("prev")]);
    }

    @Test void peekComposedWithReverseReadsBackwardWithoutAdvancing() {
        var def = compile("""
            [
              {"type":"skip", "length":"3"},
              {"type":"peek", "body":[
                {"type":"reverse", "body":[{"type":"u8","name":"prev"}]}
              ]},
              {"type":"u8","name":"forward"}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertEquals(0x33, r.slots()[def.resolveSlot("prev")]);
        assertEquals(0x44, r.slots()[def.resolveSlot("forward")]);
    }

    @Test void peekInsideReverseCanReadForward() {
        var def = compile("""
        [
          {"type":"skip", "length":"3"},
          {"type":"reverse", "body":[
            {"type":"peek", "body":[{"type":"u8","name":"ahead"}]},
            {"type":"u8","name":"real"}
          ]}
        ]
    """);
        byte[] data = {(byte)0xAA, (byte)0xBB, (byte)0xCC, (byte)0xDD, (byte)0xEE};
        var r = ByteParser.parse(def, data);
        assertEquals(0xDD, r.slots()[def.resolveSlot("ahead")]);
        assertEquals(0xCC, r.slots()[def.resolveSlot("real")]);
    }

    // primitive:: bytes | runtime
    @Test void readBytesHappyPath() {
        var def = compile("""
            [{"type":"bytes", "length":"3", "name":"data"}]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        byte[] got = (byte[]) r.refSlots()[def.resolveSlot("data")];
        assertArrayEquals(new byte[]{0x11, 0x22, 0x33}, got);
    }

    @Test void readBytesAdvancesCursor() {
        var def = compile("""
            [
              {"type":"bytes", "length":"2", "name":"a"},
              {"type":"u8", "name":"b"}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33};
        var r = ByteParser.parse(def, data);
        assertArrayEquals(new byte[]{0x11, 0x22},
                (byte[]) r.refSlots()[def.resolveSlot("a")]);
        assertEquals(0x33, r.slots()[def.resolveSlot("b")]);
    }

    @Test void readBytesWithLengthFromSlot() {
        var def = compile("""
            [
              {"type":"u8", "name":"n"},
              {"type":"bytes", "length":"n", "name":"data"}
            ]
        """);
        byte[] data = {0x03, (byte)0xAA, (byte)0xBB, (byte)0xCC, (byte)0xDD};
        var r = ByteParser.parse(def, data);
        assertArrayEquals(new byte[]{(byte)0xAA, (byte)0xBB, (byte)0xCC},
                (byte[]) r.refSlots()[def.resolveSlot("data")]);
    }

    @Test void readBytesWithArithmeticLength() {
        var def = compile("""
            [
              {"type":"u8", "name":"n"},
              {"type":"bytes", "length":"n * 2", "name":"data"}
            ]
        """);
        byte[] data = {0x02, 0x11, 0x22, 0x33, 0x44, 0x55};
        var r = ByteParser.parse(def, data);
        assertArrayEquals(new byte[]{0x11, 0x22, 0x33, 0x44},
                (byte[]) r.refSlots()[def.resolveSlot("data")]);
    }

    @Test void readBytesZeroLength() {
        var def = compile("""
            [{"type":"bytes", "length":"0", "name":"data"}]
        """);
        var r = ByteParser.parse(def, new byte[]{0x11});
        assertArrayEquals(new byte[0], (byte[]) r.refSlots()[def.resolveSlot("data")]);
    }

    @Test void readBytesPastEndThrows() {
        var def = compile("""
            [{"type":"bytes", "length":"5", "name":"data"}]
        """);
        assertThrows(ByteParseException.class,
                () -> ByteParser.parse(def, new byte[]{0x11, 0x22}));
    }

    @Test void readBytesNegativeLengthThrows() {
        var def = compile("""
            [{"type":"bytes", "length":"0 - 1", "name":"data"}]
        """);
        assertThrows(ByteParseException.class,
                () -> ByteParser.parse(def, new byte[]{0x11}));
    }

    @Test void readBytesInsidePeek() {
        var def = compile("""
            [
              {"type":"peek", "body":[{"type":"bytes","length":"2","name":"peeked"}]},
              {"type":"u8","name":"first"}
            ]
        """);
        byte[] data = {0x11, 0x22};
        var r = ByteParser.parse(def, data);
        assertArrayEquals(new byte[]{0x11, 0x22},
                (byte[]) r.refSlots()[def.resolveSlot("peeked")]);
        assertEquals(0x11, r.slots()[def.resolveSlot("first")]);
    }

    @Test void readBytesInsideReverse() {
        var def = compile("""
            [
              {"type":"skip","length":"4"},
              {"type":"reverse", "body":[
                {"type":"bytes", "length":"2", "name":"tail"}
              ]}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertArrayEquals(new byte[]{0x33, 0x44},
                (byte[]) r.refSlots()[def.resolveSlot("tail")]);
    }

    @Test void readBytesInsideReverseMovesCursorBackward() {
        var def = compile("""
            [
              {"type":"skip","length":"4"},
              {"type":"reverse", "body":[
                {"type":"bytes", "length":"2", "name":"tail"}
              ]},
              {"type":"u16_le","name":"prev"}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33, 0x44};
        var r = ByteParser.parse(def, data);
        assertArrayEquals(new byte[]{0x33, 0x44},
                (byte[]) r.refSlots()[def.resolveSlot("tail")]);
        assertEquals(0x4433, r.slots()[def.resolveSlot("prev")]);
    }

    // anchor with status | runtime
    @Test void anchorStatusSuccess() {
        var def = compile("""
            [
              {"type":"anchor", "name":"status", "bytes":[0xAA,0xBB],
               "then":[{"type":"u8","name":"x"}]},
              {"type":"u8","name":"after"}
            ]
        """);
        byte[] data = {0x00, 0x00, (byte)0xAA, (byte)0xBB, 0x42, (byte)0x99};
        var r = ByteParser.parse(def, data);
        assertEquals(1, r.slots()[def.resolveSlot("status")]);
        assertEquals(0x42, r.slots()[def.resolveSlot("x")]);
        assertEquals(0x00, r.slots()[def.resolveSlot("after")]);
    }

    @Test void anchorStatusNotFound() {
        var def = compile("""
            [
              {"type":"anchor", "name":"status", "bytes":[0xDE,0xAD],
               "then":[{"type":"u8","name":"x"}]},
              {"type":"u8","name":"after"}
            ]
        """);
        byte[] data = {0x11, 0x22, 0x33};
        var r = ByteParser.parse(def, data);
        assertEquals(-1, r.slots()[def.resolveSlot("status")]);
        assertEquals(0, r.slots()[def.resolveSlot("x")]);
        assertEquals(0x11, r.slots()[def.resolveSlot("after")]);
    }

    @Test void anchorStatusOutOfBounds() {
        var def = compile("""
        [
          {"type":"skip", "length":"2"},
          {"type":"anchor", "name":"status", "bytes":[0xAA,0xBB,0xCC],
           "maxScan":64, "then":[{"type":"u8","name":"x"}]}
        ]
    """);
        byte[] data = {0x00, 0x00, 0x11, 0x22};
        var r = ByteParser.parse(def, data);
        assertEquals(0, r.slots()[def.resolveSlot("status")]);
    }

    @Test void anchorWithoutStatusStillThrows() {
        var def = compile("""
            [{"type":"anchor", "bytes":[0xDE,0xAD],
              "then":[{"type":"u8","name":"x"}]}]
        """);
        byte[] data = {0x11, 0x22, 0x33};
        assertThrows(ByteParseException.class,
                () -> ByteParser.parse(def, data));
    }

    @Test void anchorStatusUsableWithWhen() {
        var def = compile("""
            [
              {"type":"anchor", "name":"status", "bytes":[0xAA],
               "then":[{"type":"u8","name":"val"}]},
              {"type":"when", "if":"status == 1", "then":[
                {"type":"u8","name":"next"}
              ]}
            ]
        """);
        byte[] data = {(byte)0xAA, 0x42, (byte)0x99};
        var r = ByteParser.parse(def, data);
        assertEquals(1, r.slots()[def.resolveSlot("status")]);
        assertEquals(0x42, r.slots()[def.resolveSlot("val")]);
        assertEquals(0xAA, r.slots()[def.resolveSlot("next")]);
    }

    @Test void anchorFalsePositiveReportsNotFound() {
        var def = compile("""
            [
              {"type":"anchor", "name":"status", "bytes":[0xAA],
               "maxScan":16, "then":[{"type":"u32", "name":"x"}]}
            ]
        """);
        byte[] data = {(byte)0xAA, 0x11};
        var r = ByteParser.parse(def, data);
        assertEquals(-1, r.slots()[def.resolveSlot("status")]);
    }

    @Test void anchorStatusDoesNotAffectBodyFailure() {
        var def = compile("""
            [
              {"type":"anchor", "name":"status", "bytes":[0xAA],
               "maxScan":16, "then":[{"type":"u32", "name":"x"}]}
            ]
        """);
        byte[] data = {(byte)0xAA, 0x11, (byte)0xAA, 0x22};
        var r = ByteParser.parse(def, data);
        assertEquals(-1, r.slots()[def.resolveSlot("status")]);
    }
}
