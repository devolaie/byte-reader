package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.ParseException;
import ovh.devolaie.bytereader.model.descriptor.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DescriptorParserTestExtensionOne {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static DescNode parse(String json) throws Exception {
        JsonNode node = MAPPER.readTree(json);
        return DescriptorParser.parseNode(node);
    }

    private static List<DescNode> parseArray(String json) throws Exception {
        return DescriptorParser.parseArray(MAPPER.readTree(json));
    }

    // primitives:: u24

    @Test
    void u24DefaultsToLittleEndian() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"u24","name":"x"}
        """);
        assertEquals(PrimitiveType.U24_LE, desc.type());
        assertEquals("x", desc.name());
    }

    @Test void u24LeExplicit() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"u24_le","name":"x"}
        """);
        assertEquals(PrimitiveType.U24_LE, desc.type());
    }

    @Test void u24BeExplicit() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"u24_be","name":"x"}
        """);
        assertEquals(PrimitiveType.U24_BE, desc.type());
    }

    @Test void u24WithoutName() throws Exception {
        var desc = (PrimitiveDesc) parse("""
            {"type":"u24"}
        """);
        assertNull(desc.name());
    }

    // peek

    @Test void peekWithSingleBody() throws Exception {
        var desc = (PeekDesc) parse("""
            {"type":"peek", "body":[{"type":"u8","name":"b"}]}
        """);
        assertEquals(1, desc.body().size());
        assertInstanceOf(PrimitiveDesc.class, desc.body().get(0));
    }

    @Test void peekWithMultipleBodyNodes() throws Exception {
        var desc = (PeekDesc) parse("""
            {"type":"peek", "body":[
              {"type":"u8","name":"a"},
              {"type":"skip","length":"2"},
              {"type":"u16","name":"c"}
            ]}
        """);
        assertEquals(3, desc.body().size());
    }

    @Test void peekWithEmptyBodyAllowed() throws Exception {
        var desc = (PeekDesc) parse("""
            {"type":"peek", "body":[]}
        """);
        assertTrue(desc.body().isEmpty());
    }

    @Test void peekWithoutBodyThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"peek"}
        """));
    }

    @Test void peekBodyMustBeArray() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"peek", "body":{"type":"u8"}}
        """));
    }

    @Test void peekBodyDefensivelyCopied() throws Exception {
        var desc = (PeekDesc) parse("""
            {"type":"peek", "body":[{"type":"u8","name":"x"}]}
        """);
        assertThrows(UnsupportedOperationException.class,
                () -> desc.body().add(new PrimitiveDesc(PrimitiveType.U8, "y")));
    }

    // reverse

    @Test void reverseWithSingleBody() throws Exception {
        var desc = (ReverseDesc) parse("""
            {"type":"reverse", "body":[{"type":"u16_le","name":"prev"}]}
        """);
        assertEquals(1, desc.body().size());
    }

    @Test void reverseWithMultipleBodyNodes() throws Exception {
        var desc = (ReverseDesc) parse("""
            {"type":"reverse", "body":[
              {"type":"u8","name":"a"},
              {"type":"skip","length":"1"},
              {"type":"u32","name":"c"}
            ]}
        """);
        assertEquals(3, desc.body().size());
    }

    @Test void reverseWithoutBodyThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"reverse"}
        """));
    }

    @Test void reverseBodyMustBeArray() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"reverse", "body":{"type":"u8"}}
        """));
    }

    @Test void reverseBodyDefensivelyCopied() throws Exception {
        var desc = (ReverseDesc) parse("""
            {"type":"reverse", "body":[{"type":"u8","name":"x"}]}
        """);
        assertThrows(UnsupportedOperationException.class,
                () -> desc.body().add(new PrimitiveDesc(PrimitiveType.U8, "y")));
    }

    // when

    @Test void whenWithConditionAndThen() throws Exception {
        var desc = (WhenDesc) parse("""
            {"type":"when", "if":"flags & 1", "then":[{"type":"u8","name":"x"}]}
        """);
        assertEquals("flags & 1", desc.conditionExpr());
        assertEquals(1, desc.then().size());
    }

    @Test void whenWithEmptyThen() throws Exception {
        var desc = (WhenDesc) parse("""
            {"type":"when", "if":"x == 0", "then":[]}
        """);
        assertTrue(desc.then().isEmpty());
    }

    @Test void whenWithoutIfThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"when", "then":[]}
        """));
    }

    @Test void whenWithoutThenThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"when", "if":"x == 0"}
        """));
    }

    @Test void whenWithEmptyIfThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"when", "if":"", "then":[]}
        """));
    }

    @Test void whenThenMustBeArray() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"when", "if":"x", "then":{"type":"u8"}}
        """));
    }

    // nesting

    @Test void peekCanContainReverse() throws Exception {
        var desc = (PeekDesc) parse("""
            {"type":"peek", "body":[
              {"type":"reverse", "body":[{"type":"u8","name":"prev"}]}
            ]}
        """);
        assertInstanceOf(ReverseDesc.class, desc.body().get(0));
    }

    @Test void reverseCanContainPeek() throws Exception {
        var desc = (ReverseDesc) parse("""
            {"type":"reverse", "body":[
              {"type":"peek", "body":[{"type":"u8","name":"ahead"}]}
            ]}
        """);
        assertInstanceOf(PeekDesc.class, desc.body().get(0));
    }

    @Test void whenCanContainPeek() throws Exception {
        var desc = (WhenDesc) parse("""
            {"type":"when", "if":"x == 0", "then":[
              {"type":"peek", "body":[{"type":"u8","name":"next"}]}
            ]}
        """);
        assertInstanceOf(PeekDesc.class, desc.then().get(0));
    }

    @Test void reverseCanContainWhen() throws Exception {
        var desc = (ReverseDesc) parse("""
            {"type":"reverse", "body":[
              {"type":"when", "if":"x == 0", "then":[{"type":"u8","name":"a"}]}
            ]}
        """);
        assertInstanceOf(WhenDesc.class, desc.body().get(0));
    }

    // primitive:: bytes

    @Test void bytesWithNameAndLength() throws Exception {
        var desc = (BytesDesc) parse("""
            {"type":"bytes", "length":"4", "name":"data"}
        """);
        assertEquals("4", desc.lengthExpr());
        assertEquals("data", desc.name());
    }

    @Test void bytesWithoutName() throws Exception {
        var desc = (BytesDesc) parse("""
            {"type":"bytes", "length":"4"}
        """);
        assertEquals("4", desc.lengthExpr());
        assertNull(desc.name());
    }

    @Test void bytesLengthIsAnyExpression() throws Exception {
        var desc = (BytesDesc) parse("""
            {"type":"bytes", "length":"n * 2 + 1", "name":"p"}
        """);
        assertEquals("n * 2 + 1", desc.lengthExpr());
    }

    @Test void bytesWithoutLengthThrows() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"bytes", "name":"x"}
        """));
    }

    @Test void bytesWithoutNameIsAllowed() throws Exception {
        var desc = (BytesDesc) parse("""
            {"type":"bytes", "length":"1"}
        """);
        assertNull(desc.name());
    }

    // anchor status slot

    @Test void anchorWithoutStatusHasNullStatus() throws Exception {
        var desc = (AnchorDesc) parse("""
            {"type":"anchor", "bytes":[1,2],
             "then":[{"type":"u8","name":"x"}]}
        """);
        assertNull(desc.status());
    }

    @Test void anchorWithStatusName() throws Exception {
        var desc = (AnchorDesc) parse("""
            {"type":"anchor", "name":"marker", "bytes":[1,2],
             "then":[{"type":"u8","name":"x"}]}
        """);
        assertEquals("marker", desc.status());
        assertEquals(1, desc.then().size());
    }

    @Test void anchorStatusNameMustBeString() {
        assertThrows(ParseException.class, () -> parse("""
            {"type":"anchor", "name":42, "bytes":[1,2],
             "then":[{"type":"u8","name":"x"}]}
        """));
    }


    // bytes nesting

    @Test void bytesCanAppearInPeek() throws Exception {
        var desc = (PeekDesc) parse("""
            {"type":"peek", "body":[{"type":"bytes","length":"2","name":"p"}]}
        """);
        assertInstanceOf(BytesDesc.class, desc.body().get(0));
    }

    @Test void bytesCanAppearInReverse() throws Exception {
        var desc = (ReverseDesc) parse("""
            {"type":"reverse", "body":[{"type":"bytes","length":"2","name":"p"}]}
        """);
        assertInstanceOf(BytesDesc.class, desc.body().get(0));
    }

    @Test void bytesCanAppearInWhen() throws Exception {
        var desc = (WhenDesc) parse("""
            {"type":"when", "if":"x == 0",
             "then":[{"type":"bytes","length":"2","name":"p"}]}
        """);
        assertInstanceOf(BytesDesc.class, desc.then().get(0));
    }
}
