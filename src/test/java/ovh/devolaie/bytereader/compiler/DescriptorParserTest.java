package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ovh.devolaie.bytereader.exception.ParseException;
import ovh.devolaie.bytereader.model.descriptor.*;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DescriptorParserTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private DescNode parse(String json) throws Exception {
        return DescriptorParser.parseNode(MAPPER.readTree(json));
    }

    private List<DescNode> parseArray(String json) throws Exception {
        return DescriptorParser.parseArray(MAPPER.readTree(json));
    }

    // primitives

    @Test
    void primitiveU8() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"u8","name":"flags"}
        """);
        assertEquals(PrimitiveType.U8, desc.type());
        assertEquals("flags", desc.name());
    }

    @Test
    void primitiveVarint() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"varint","name":"sourceId"}
        """);
        assertEquals(PrimitiveType.VARINT, desc.type());
        assertEquals("sourceId", desc.name());
    }

    @Test
    void primitiveWithoutNameIsAllowed() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"u8"}
        """);
        assertNull(desc.name());
    }

    @ParameterizedTest
    @CsvSource({
            "u8,            U8",
            "u16,           U16_LE",
            "u16_le,        U16_LE",
            "u16_be,        U16_BE",
            "u32,           U32_LE",
            "u32_le,        U32_LE",
            "u32_be,        U32_BE",
            "u64,           U64_LE",
            "u64_le,        U64_LE",
            "u64_be,        U64_BE",
            "varint,        VARINT",
            "string_utf8,   STRING_UTF8",
            "string_utf16le,STRING_UTF16LE"
    })
    void primitiveTypeMapping(String jsonType, String expectedEnum) throws Exception {
        var desc = (PrimitiveDesc) parse(
                "{\"type\":\"" + jsonType + "\",\"name\":\"x\"}");
        assertEquals(PrimitiveType.valueOf(expectedEnum), desc.type());
    }

    @Test
    void typeNameIsCaseInsensitive() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"U8","name":"x"}
        """);
        assertEquals(PrimitiveType.U8, desc.type());
    }

    // skip operator

    @Test
    void skipWithLiteralLength() throws Exception {
        var desc = (SkipDesc) parse("""
            {"type":"skip","length":"8"}
        """);
        assertEquals("8", desc.lengthExpr());
    }

    @Test
    void skipWithExpressionLength() throws Exception {
        var desc = (SkipDesc) parse("""
            {"type":"skip","expr":"count * 2"}
        """);
        assertEquals("count * 2", desc.lengthExpr());
    }

    @Test
    void skipAcceptsEitherFieldName() throws Exception {
        var a = (SkipDesc) parse("""
            {"type":"skip","length":"4"}
        """);
        var b = (SkipDesc) parse("""
            {"type":"skip","expr":"4"}
        """);
        assertEquals(a.lengthExpr(), b.lengthExpr());
    }

    @Test
    void skipWithoutLengthFieldThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"skip"}
        """));
    }

    // switch operator

    @Test
    void switchNode() throws Exception {
        var desc = (SwitchDesc) parse("""
        {
          "type": "switch",
          "name": "sw",
          "expression": "sw & 0x0F",
          "cases": {
            "5": [{"type":"skip","length":"12"}],
            "6": [{"type":"skip","length":"10"}],
            "default": [{"type":"skip","length":"8"}]
          }
        }
        """);
        assertEquals("sw", desc.name());
        assertEquals("sw & 0x0F", desc.expression());
        assertEquals(2, desc.cases().size());
        assertNotNull(desc.defaultCase());
        assertEquals(1, desc.defaultCase().size());
        assertInstanceOf(SkipDesc.class, desc.defaultCase().get(0));
    }

    @Test
    void switchWithoutDefaultIsAllowed() throws Exception {
        var desc = (SwitchDesc) parse("""
        {
          "type": "switch",
          "name": "sw",
          "expression": "sw",
          "cases": { "1": [] }
        }
        """);
        assertNull(desc.defaultCase());
    }

    @Test
    void switchWithoutCasesThrows() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "switch",
          "name": "sw",
          "expression": "sw"
        }
        """));
    }

    @Test
    void switchWithoutNameThrows() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "switch",
          "expression": "sw",
          "cases": {}
        }
        """));
    }

    // anchor operator

    @Test
    void anchorNode() throws Exception {
        var desc = (AnchorDesc) parse("""
        {
          "type": "anchor",
          "bytes": [7, 3, 10],
          "then": [{"type":"string_utf8","name":"label"}]
        }
        """);
        assertArrayEquals(new byte[]{7, 3, 10}, desc.anchorBytes());
        assertEquals(1, desc.then().size());
        assertInstanceOf(PrimitiveDesc.class, desc.then().get(0));
        assertEquals(64, desc.maxScan());
    }

    @Test
    void anchorWithMultipleThenNodes() throws Exception {
        var desc = (AnchorDesc) parse("""
        {
          "type": "anchor",
          "bytes": [1, 2],
          "then": [
            {"type": "skip", "length": "4"},
            {"type": "varint", "name": "value"},
            {"type": "u8", "name": "flags"}
          ]
        }
        """);
        assertEquals(3, desc.then().size());
        assertInstanceOf(SkipDesc.class, desc.then().get(0));
        assertInstanceOf(PrimitiveDesc.class, desc.then().get(1));
        assertInstanceOf(PrimitiveDesc.class, desc.then().get(2));
    }

    @Test
    void anchorWithEmptyThenIsAllowed() throws Exception {
        var desc = (AnchorDesc) parse("""
        {
          "type": "anchor",
          "bytes": [1],
          "then": []
        }
        """);
        assertTrue(desc.then().isEmpty());
    }

    @Test
    void anchorThenMustBeArray() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "anchor",
          "bytes": [1, 2],
          "then": {"type":"u8"}
        }
        """));
    }

    @Test
    void anchorWithExplicitMaxScan() throws Exception {
        var desc = (AnchorDesc) parse("""
        {
          "type": "anchor",
          "bytes": [1],
          "then": [{"type":"u8","name":"x"}],
          "maxScan": 200
        }
        """);
        assertEquals(200, desc.maxScan());
    }

    @Test
    void anchorRejectsMissingThen() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "anchor",
          "bytes": [1, 2]
        }
        """));
    }

    @Test
    void anchorRejectsEmptyBytes() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "anchor",
          "bytes": [],
          "then": [{"type":"u8"}]
        }
        """));
    }

    @Test
    void anchorBytesOutOfRangeThrows() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "anchor",
          "bytes": [999],
          "then": [{"type":"u8"}]
        }
        """));
    }

    @Test
    void anchorBytesAreDefensivelyCopied() throws Exception {
        var desc = (AnchorDesc) parse("""
        {
          "type": "anchor",
          "bytes": [1, 2, 3],
          "then": [{"type":"u8"}]
        }
        """);
        byte[] got = desc.anchorBytes();
        got[0] = 99;
        assertArrayEquals(new byte[]{1, 2, 3}, desc.anchorBytes());
    }

    // repeat operator

    @Test
    void repeatNode() throws Exception {
        var desc = (RepeatDesc) parse("""
        {
          "type": "repeat",
          "count": "count / 2",
          "body": [{"type":"varint","name":"x"}]
        }
        """);
        assertEquals("count / 2", desc.countExpr());
        assertTrue(desc.collectFields().isEmpty());
        assertEquals(1, desc.body().size());
        assertInstanceOf(PrimitiveDesc.class, desc.body().get(0));
    }

    @Test
    void repeatWithSingleCollectField() throws Exception {
        var desc = (RepeatDesc) parse("""
        {
          "type": "repeat",
          "count": "n",
          "collect": "x",
          "body": [{"type":"varint","name":"x"}]
        }
        """);
        assertEquals(List.of("x"), desc.collectFields());
    }

    @Test
    void repeatWithMultipleCollectFields() throws Exception {
        var desc = (RepeatDesc) parse("""
        {
          "type": "repeat",
          "count": "n",
          "collect": ["x", "flags"],
          "body": [
            {"type":"varint","name":"x"},
            {"type":"u8","name":"flags"}
          ]
        }
        """);
        assertEquals(List.of("x", "flags"), desc.collectFields());
    }

    @Test
    void repeatWithEmptyCollectArray() throws Exception {
        var desc = (RepeatDesc) parse("""
        {
          "type": "repeat",
          "count": "n",
          "collect": [],
          "body": [{"type":"varint","name":"x"}]
        }
        """);
        assertTrue(desc.collectFields().isEmpty());
    }

    @Test
    void repeatWithMultipleBodyNodes() throws Exception {
        var desc = (RepeatDesc) parse("""
        {
          "type": "repeat",
          "count": "n",
          "body": [
            {"type": "skip", "length": "2"},
            {"type": "varint", "name": "value"},
            {"type": "u8", "name": "flags"}
          ]
        }
        """);
        assertEquals(3, desc.body().size());
        assertInstanceOf(SkipDesc.class, desc.body().get(0));
        assertInstanceOf(PrimitiveDesc.class, desc.body().get(1));
        assertInstanceOf(PrimitiveDesc.class, desc.body().get(2));
    }

    @Test
    void repeatWithEmptyBodyIsAllowed() throws Exception {
        var desc = (RepeatDesc) parse("""
        {
          "type": "repeat",
          "count": "n",
          "body": []
        }
        """);
        assertTrue(desc.body().isEmpty());
    }

    @Test
    void repeatWithoutBodyThrows() {
        assertThrows(ParseException.class, () -> parse("""
        { "type": "repeat", "count": "n" }
        """));
    }

    @Test
    void repeatBodyMustBeArray() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "repeat",
          "count": "n",
          "body": {"type":"u8","name":"x"}
        }
        """));
    }

    @Test
    void repeatCollectMustBeStringOrArray() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "repeat",
          "count": "n",
          "collect": 42,
          "body": [{"type":"varint","name":"x"}]
        }
        """));
    }

    @Test
    void repeatCollectArrayEntriesMustBeStrings() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "repeat",
          "count": "n",
          "collect": ["x", 42],
          "body": [{"type":"varint","name":"x"}]
        }
        """));
    }

    @Test
    void repeatCollectEmptyStringThrows() {
        assertThrows(ParseException.class, () -> parse("""
        {
          "type": "repeat",
          "count": "n",
          "collect": "",
          "body": [{"type":"varint","name":"x"}]
        }
        """));
    }

    // arrays

    @Test
    void parseArrayOfNodes() throws Exception {
        List<DescNode> nodes = parseArray("""
            [
              {"type":"varint","name":"length"},
              {"type":"u16","name":"tag"},
              {"type":"varint","name":"sourceId"}
            ]
        """);
        assertEquals(3, nodes.size());
        assertInstanceOf(PrimitiveDesc.class, nodes.get(0));
        assertEquals("length", ((PrimitiveDesc) nodes.get(0)).name());
    }

    @Test
    void arrayContainingNonObjectThrows() {
        assertThrows(ParseException.class, () -> parseArray("""
            [ 42 ]
        """));
    }

    @Test
    void topLevelArrayInsteadOfObjectThrows() {
        assertThrows(ParseException.class, () -> parseArray("""
            {"not":"an array"}
        """));
    }

    // errors

    @Test
    void unknownTypeThrows() {
        ParseException ex = assertThrows(ParseException.class, () -> parse("""
            {"type":"banana"}
        """));
        assertTrue(ex.getMessage().contains("banana"));
    }

    @Test
    void missingTypeThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"name":"x"}
        """));
    }

    @Test
    void nonStringTypeThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type": 42}
        """));
    }

    // complete descriptor

    @Test
    void fullSpecExample() throws Exception {
        List<DescNode> nodes = parseArray("""
        [
          {"type": "varint", "name": "length"},
          {"type": "u16",    "name": "tag"},
          {"type": "varint", "name": "sourceId"},
          {
            "type": "switch",
            "name": "switchVal",
            "expression": "switchVal & 0x0F",
            "cases": {
              "5": [{"type": "skip", "length": "12"}],
              "6": [{"type": "skip", "length": "10"}],
              "default": [{"type": "skip", "length": "8"}]
            }
          }
        ]
        """);
        assertEquals(4, nodes.size());

        var sw = (SwitchDesc) nodes.get(3);
        assertEquals("switchVal", sw.name());
        assertEquals(2, sw.cases().size());
        assertNotNull(sw.defaultCase());

        var case5 = sw.cases().get("5");
        assertEquals(1, case5.size());
        assertEquals("12", ((SkipDesc) case5.get(0)).lengthExpr());
    }
}
