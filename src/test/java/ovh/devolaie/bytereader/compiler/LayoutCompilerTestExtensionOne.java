package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.CompileException;
import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;
import ovh.devolaie.bytereader.model.compiled.*;
import ovh.devolaie.bytereader.model.descriptor.DescNode;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class LayoutCompilerTestExtensionOne {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static CompiledLayout compile(String json) {
        JsonNode nodes = MAPPER.readTree(json);
        List<DescNode> descs = DescriptorParser.parseArray(nodes);
        return LayoutCompiler.compile("test", descs);
    }

    // u24 slot assignment

    @Test
    void u24GetsSlot() {
        var def = compile("""
            [{"type":"u24","name":"v"}]
        """);
        assertEquals(1, def.slotCount());
        assertEquals(0, def.resolveSlot("v"));
        var read = (ReadPrimitive) def.program()[0];
        assertEquals(ovh.devolaie.bytereader.model.descriptor.PrimitiveType.U24_LE, read.type());
    }

    // peek

    @Test void peekCompilesToPeekNode() {
        var def = compile("""
            [{"type":"peek", "body":[{"type":"u8","name":"b"}]}]
        """);
        var peek = (PeekNode) def.program()[0];
        assertEquals(1, peek.body().length);
        assertInstanceOf(ReadPrimitive.class, peek.body()[0]);
        assertEquals(0, def.resolveSlot("b"));
    }

    @Test void peekBodySlotsAreAccessibleOutside() {
        var def = compile("""
            [
              {"type":"peek", "body":[{"type":"u8","name":"marker"}]},
              {"type":"skip", "length":"marker"}
            ]
        """);
        assertEquals(0, def.resolveSlot("marker"));
    }

    @Test void peekBodySlotsShareWithOuter() {
        // Same name inside and outside refers to the same slot
        var def = compile("""
            [
              {"type":"peek", "body":[{"type":"u8","name":"x"}]},
              {"type":"u8", "name":"x"}
            ]
        """);
        assertEquals(1, def.slotCount());
    }

    // reverse

    @Test void reverseCompilesToReverseNode() {
        var def = compile("""
            [{"type":"reverse", "body":[{"type":"u16_le","name":"prev"}]}]
        """);
        var rev = (ReverseNode) def.program()[0];
        assertEquals(1, rev.body().length);
        assertEquals(0, def.resolveSlot("prev"));
    }

    @Test void reverseRejectsString() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("""
            [{"type":"reverse", "body":[{"type":"string_utf8","name":"s"}]}]
        """));
        assertTrue(ex.getMessage().contains("string"));
    }

    @Test void reverseRejectsUtf16String() {
        assertThrows(CompileException.class, () -> compile("""
            [{"type":"reverse", "body":[{"type":"string_utf16le","name":"s"}]}]
        """));
    }

    @Test void reverseRejectsAnchor() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("""
            [{"type":"reverse", "body":[
              {"type":"anchor", "bytes":[1,2], "then":[{"type":"u8","name":"a"}]}
            ]}]
        """));
        assertTrue(ex.getMessage().contains("anchor"));
    }

    @Test void reverseRejectsStringInsideWhen() {
        assertThrows(CompileException.class, () -> compile("""
            [{"type":"reverse", "body":[
              {"type":"when", "if":"1", "then":[{"type":"string_utf8","name":"s"}]}
            ]}]
        """));
    }

    @Test void reverseRejectsAnchorInsideSwitch() {
        assertThrows(CompileException.class, () -> compile("""
            [{"type":"reverse", "body":[
              {"type":"switch", "name":"sw", "expression":"sw",
               "cases":{"1":[{"type":"anchor","bytes":[1,2],"then":[{"type":"u8"}]}]},
               "default":[]}
            ]}]
        """));
    }

    @Test void reverseAllowsNestedPeek() {
        var def = compile("""
            [{"type":"reverse", "body":[
              {"type":"peek", "body":[{"type":"u8","name":"ahead"}]}
            ]}]
        """);
        var rev = (ReverseNode) def.program()[0];
        assertInstanceOf(PeekNode.class, rev.body()[0]);
    }

    @Test void reverseAllowsU24() {
        var def = compile("""
            [{"type":"reverse", "body":[{"type":"u24_le","name":"v"}]}]
        """);
        assertDoesNotThrow(() -> def.resolveSlot("v"));
    }

    // when

    @Test void whenCompilesToWhenNode() {
        var def = compile("""
            [
              {"type":"u8","name":"flags"},
              {"type":"when", "if":"flags & 1", "then":[{"type":"u8","name":"x"}]}
            ]
        """);
        var when = (WhenNode) def.program()[1];
        assertInstanceOf(CompiledExpr.class, when.condition());
        assertEquals(1, when.then().length);
        assertEquals(0, def.resolveSlot("flags"));
        assertEquals(1, def.resolveSlot("x"));
    }

    @Test void whenForwardReferenceThrows() {
        assertThrows(CompileException.class, () -> compile("""
            [
              {"type":"when", "if":"flags & 1", "then":[{"type":"u8","name":"x"}]},
              {"type":"u8", "name":"flags"}
            ]
        """));
    }

    @Test void whenSlotsAccessibleOutside() {
        var def = compile("""
            [
              {"type":"u8","name":"flags"},
              {"type":"when", "if":"flags", "then":[{"type":"u8","name":"inside"}]},
              {"type":"skip", "length":"inside"}
            ]
        """);
        assertEquals(2, def.slotCount());
        assertEquals(1, def.resolveSlot("inside"));
    }

    @Test void whenConditionConstantFolds() {
        // Literal condition — compiler folds to LiteralExpr
        var def = compile("""
            [{"type":"when", "if":"1 + 1", "then":[{"type":"u8","name":"x"}]}]
        """);
        var when = (WhenNode) def.program()[0];
        assertInstanceOf(ovh.devolaie.bytereader.model.ast.compiled.LiteralExpr.class, when.condition());
    }

    // bytes primitive compilation

    @Test void bytesGetsRefSlot() {
        var def = compile("""
            [{"type":"bytes", "length":"4", "name":"data"}]
        """);
        assertEquals(1, def.slotCount());
        assertEquals(0, def.resolveSlot("data"));

        var read = (ReadBytesNode) def.program()[0];
        assertInstanceOf(CompiledExpr.class, read.length());
        assertEquals(0, read.slot());
    }

    @Test void bytesWithoutNameGetsMinusOneSlot() {
        var def = compile("""
            [{"type":"bytes", "length":"4"}]
        """);
        assertEquals(0, def.slotCount());
        var read = (ReadBytesNode) def.program()[0];
        assertEquals(-1, read.slot());
    }

    @Test void bytesLengthCanReferencePriorSlot() {
        var def = compile("""
            [
              {"type":"u8", "name":"n"},
              {"type":"bytes", "length":"n", "name":"data"}
            ]
        """);
        assertEquals(2, def.slotCount());
        assertEquals(0, def.resolveSlot("n"));
        assertEquals(1, def.resolveSlot("data"));
    }

    @Test void bytesLengthForwardReferenceThrows() {
        assertThrows(CompileException.class, () -> compile("""
            [
              {"type":"bytes", "length":"n", "name":"data"},
              {"type":"u8", "name":"n"}
            ]
        """));
    }

    @Test void bytesInsideReverseIsAllowed() {
        var def = compile("""
            [{"type":"reverse", "body":[
              {"type":"bytes", "length":"2", "name":"tail"}
            ]}]
        """);
        assertDoesNotThrow(() -> def.resolveSlot("tail"));
    }

    @Test void bytesInsidePeekIsAllowed() {
        var def = compile("""
            [{"type":"peek", "body":[
              {"type":"bytes", "length":"2", "name":"p"}
            ]}]
        """);
        assertDoesNotThrow(() -> def.resolveSlot("p"));
    }

    // anchor with status compilation

    @Test void anchorWithoutStatusCompilesWithMinusOneStatusSlot() {
        var def = compile("""
            [{"type":"anchor", "bytes":[1,2],
              "then":[{"type":"u8","name":"x"}]}]
        """);
        var anchor = (AnchorNode) def.program()[0];
        assertEquals(-1, anchor.statusSlot());
        assertEquals(1, def.slotCount()); // only `x`
    }

    @Test void anchorWithStatusCompilesWithStatusSlot() {
        var def = compile("""
            [{"type":"anchor", "name":"found", "bytes":[1,2],
              "then":[{"type":"u8","name":"x"}]}]
        """);
        var anchor = (AnchorNode) def.program()[0];
        assertEquals(0, anchor.statusSlot());
        assertEquals(0, def.resolveSlot("found"));
        assertEquals(1, def.resolveSlot("x"));
        assertEquals(2, def.slotCount());
    }

    @Test void anchorStatusSlotSharedWithOuter() {
        var def = compile("""
            [
              {"type":"u8", "name":"status"},
              {"type":"anchor", "name":"status", "bytes":[1,2],
               "then":[{"type":"u8","name":"x"}]}
            ]
        """);
        assertEquals(2, def.slotCount());
        assertEquals(0, def.resolveSlot("status"));
        var anchor = (AnchorNode) def.program()[1];
        assertEquals(0, anchor.statusSlot());
    }

    @Test void anchorStatusSlotAccessibleFromWhen() {
        var def = compile("""
            [
              {"type":"anchor", "name":"found", "bytes":[1,2],
               "then":[{"type":"u8","name":"x"}]},
              {"type":"when", "if":"found == 1",
               "then":[{"type":"u8","name":"y"}]}
            ]
        """);
        assertEquals(3, def.slotCount());
        assertDoesNotThrow(() -> def.resolveSlot("found"));
        assertDoesNotThrow(() -> def.resolveSlot("y"));
    }
}
