package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.CompileException;
import ovh.devolaie.bytereader.model.ast.compiled.LiteralExpr;
import ovh.devolaie.bytereader.model.compiled.*;
import ovh.devolaie.bytereader.model.descriptor.DescNode;
import ovh.devolaie.bytereader.model.descriptor.PrimitiveType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class LayoutCompilerTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static CompiledLayout compile(String name, String json) {
        try {
            JsonNode nodes = MAPPER.readTree(json);
            List<DescNode> descs = DescriptorParser.parseArray(nodes);
            return LayoutCompiler.compile(name, descs);
        } catch (RuntimeException e) {
            throw e;
        }
    }

    // slot assignment

    @Test
    void slotsAssignedInDocumentOrder() {
        var def = compile("test", """
            [
              {"type":"varint","name":"source"},
              {"type":"varint","name":"dest"},
              {"type":"u32","name":"amount"}
            ]
        """);
        assertEquals(3, def.slotCount());
        assertEquals(0, def.resolveSlot("source"));
        assertEquals(1, def.resolveSlot("dest"));
        assertEquals(2, def.resolveSlot("amount"));
    }

    @Test void unnamedFieldsTakeNoSlot() {
        var def = compile("test", """
            [
              {"type":"varint","name":"source"},
              {"type":"skip","length":"4"},
              {"type":"varint","name":"amount"}
            ]
        """);
        assertEquals(2, def.slotCount());
        assertEquals(0, def.resolveSlot("source"));
        assertEquals(1, def.resolveSlot("amount"));
    }

    @Test void unnamedPrimitiveTakesNoSlot() {
        var def = compile("test", """
            [
              {"type":"u8"},
              {"type":"varint","name":"x"}
            ]
        """);
        assertEquals(1, def.slotCount());
        assertEquals(0, def.resolveSlot("x"));
    }

    @Test void switchBranchesShareSlots() {
        var def = compile("test", """
            [
              {"type":"varint","name":"header"},
              {"type":"switch","name":"kind","expression":"header & 0x0F",
               "cases":{
                 "5":[{"type":"u8","name":"flags"}],
                 "6":[{"type":"u8","name":"flags"}]
               }}
            ]
        """);
        // header=0, kind=1, flags=2
        assertEquals(3, def.slotCount());
        assertEquals(0, def.resolveSlot("header"));
        assertEquals(1, def.resolveSlot("kind"));
        assertEquals(2, def.resolveSlot("flags"));
    }

    @Test void switchFieldItselfClaimsSlot() {
        var def = compile("test", """
            [
              {"type":"u8","name":"header"},
              {"type":"switch","name":"kind","expression":"header & 0x0F",
               "cases":{"1":[]}}
            ]
        """);

        assertEquals(2, def.slotCount());
        assertEquals(1, def.resolveSlot("kind"));
    }

    // expr compilation / slot resolver

    @Test void skipExpressionResolvesToSlotRef() {
        var def = compile("test", """
            [
              {"type":"varint","name":"count"},
              {"type":"skip","length":"count * 2"}
            ]
        """);
        // expect no exception
        assertEquals(0, def.resolveSlot("count"));
    }

    @Test
    void forwardReferenceThrows() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"repeat","count":"count","body":[{"type":"varint","name":"x"}]},
              {"type":"varint","name":"count"}
            ]
        """));
        assertTrue(ex.getMessage().contains("count"));
        assertTrue(ex.getMessage().contains("before definition"));
    }

    @Test void unknownFieldInExpressionThrows() {
        assertThrows(CompileException.class, () -> compile("test", """
            [{"type":"skip","length":"noSuchField * 2"}]
        """));
    }

    // literal expression folding

    @Test void constantFoldingOnSkip() {
        var def = compile("test", """
            [{"type":"skip","length":"8 + 4"}]
        """);
        SkipNode skip = (SkipNode) def.program()[0];
        assertInstanceOf(LiteralExpr.class, skip.count());
        assertEquals(12L, ((LiteralExpr) skip.count()).value());
    }

    @Test void constantFoldingNested() {
        // (2 + 3) * 4 -> 20
        var def = compile("test", """
            [{"type":"skip","length":"(2 + 3) * 4"}]
        """);
        SkipNode skip = (SkipNode) def.program()[0];
        assertEquals(20L, ((LiteralExpr) skip.count()).value());
    }

    @Test void partialFoldingKeepsSlotRef() {
        var def = compile("test", """
            [
              {"type":"varint","name":"a"},
              {"type":"skip","length":"(a + 2) * 3"}
            ]
        """);
        SkipNode skip = (SkipNode) def.program()[1];
        assertFalse(skip.count() instanceof LiteralExpr);
    }

    // operators compilation

    @Test void primitiveCompilesToReadPrimitive() {
        var def = compile("test", """
            [{"type":"varint","name":"source"}]
        """);
        var read = (ReadPrimitive) def.program()[0];
        assertEquals(PrimitiveType.VARINT, read.type());
        assertEquals(0, read.slot());
    }

    @Test void unnamedPrimitiveGetsMinusOneSlot() {
        var def = compile("test", """
            [{"type":"u8"}]
        """);
        var read = (ReadPrimitive) def.program()[0];
        assertEquals(-1, read.slot());
    }

    @Test void switchCompilesToSwitchNode() {
        var def = compile("test", """
            [
              {"type":"varint","name":"header"},
              {"type":"switch","name":"kind","expression":"header & 0x0F",
               "cases":{
                 "5":[{"type":"skip","length":"2"}],
                 "6":[{"type":"skip","length":"3"}],
                 "default":[{"type":"skip","length":"1"}]}
               }
            ]
        """);
        SwitchNode sw = (SwitchNode) def.program()[1];
        assertEquals(def.resolveSlot("kind"), sw.switchSlot());
        assertEquals(2, sw.cases().size());
        assertEquals(1, sw.defaultCase().length);
        assertTrue(sw.cases().containsKey(5L));
        assertTrue(sw.cases().containsKey(6L));
    }

    @Test void switchNonIntegerCaseKeyThrows() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"header"},
              {"type":"switch","name":"kind","expression":"header",
               "cases":{"abc":[]}}
            ]
        """));

        assertTrue(ex.getMessage().contains("must be an integer"));
    }

    @Test void switchNameReusingEarlierFieldThrows(){
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"sw"},
              {"type":"switch","name":"sw","expression":"sw & 0x0F",
               "cases":{"1":[]}}
            ]
        """));
        assertTrue(ex.getMessage().contains("duplicate field"));
    }

    @Test void switchExpressionCannotReferenceOwnName(){
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"switch","name":"kind","expression":"kind & 0x0F",
               "cases":{"1":[]}}
            ]
        """));
        assertTrue(ex.getMessage().contains("used before definition"));
    }

    @Test
    void anchorCompilesThenSequence() {
        var def = compile("test", """
            [{
              "type":"anchor",
              "bytes":[1,2,3],
              "then":[
                {"type":"skip","length":"4"},
                {"type":"varint","name":"value"},
                {"type":"u8","name":"flags"}
              ]
            }]
        """);
        var anchor = (AnchorNode) def.program()[0];
        assertArrayEquals(new byte[]{1,2,3}, anchor.anchor());
        assertEquals(3, anchor.then().length);
        assertInstanceOf(SkipNode.class, anchor.then()[0]);
        assertInstanceOf(ReadPrimitive.class, anchor.then()[1]);
        assertInstanceOf(ReadPrimitive.class, anchor.then()[2]);

        // anchor slots
        assertEquals(0, def.resolveSlot("value"));
        assertEquals(1, def.resolveSlot("flags"));
        assertEquals(2, def.slotCount());
    }

    @Test
    void repeatWithoutCollectHasEmptyCollectSlots() {
        var def = compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","body":[{"type":"u8","name":"x"}]}
            ]
        """);
        var repeat = (RepeatNode) def.program()[1];
        assertEquals(0, repeat.collectSlots().length);
    }

    @Test
    void repeatWithSingleCollectResolvesSlot() {
        var def = compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":"x",
               "body":[{"type":"varint","name":"x"}]}
            ]
        """);
        var repeat = (RepeatNode) def.program()[1];
        assertArrayEquals(new int[]{ def.resolveSlot("x") }, repeat.collectSlots());
    }

    @Test
    void repeatWithMultipleCollectResolvesSlots() {
        var def = compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":["x","flags"],
               "body":[
                 {"type":"varint","name":"x"},
                 {"type":"u8","name":"flags"}
               ]}
            ]
        """);
        var repeat = (RepeatNode) def.program()[1];
        assertArrayEquals(
                new int[]{ def.resolveSlot("x"), def.resolveSlot("flags") },
                repeat.collectSlots());
    }

    @Test
    void repeatCompilesBodySequence() {
        var def = compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","body":[
                {"type":"skip","length":"2"},
                {"type":"varint","name":"value"},
                {"type":"u8","name":"flags"}
              ]}
            ]
        """);
        var repeat = (RepeatNode) def.program()[1];
        assertEquals(3, repeat.body().length);
        assertInstanceOf(SkipNode.class, repeat.body()[0]);
        assertInstanceOf(ReadPrimitive.class, repeat.body()[1]);
        assertInstanceOf(ReadPrimitive.class, repeat.body()[2]);
    }

    // repeat collector validation

    @Test
    void collectFieldNotDeclaredByBodyThrows() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"varint","name":"sourceId"},
              {"type":"repeat","count":"n","collect":"sourceId",
               "body":[{"type":"varint","name":"x"}]}
            ]
        """));
        assertTrue(ex.getMessage().contains("sourceId"));
        assertTrue(ex.getMessage().contains("not declared in the body"));
    }

    @Test
    void collectDuplicateFieldsThrows() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":["x","x"],
               "body":[{"type":"varint","name":"x"}]}
            ]
        """));
        assertTrue(ex.getMessage().contains("duplicate"));
    }

    @Test
    void collectFieldInSwitchBranchInsideBodyIsValid() {
        // "x" is declared inside a switch branch within the repeat body.
        // It should still count as declared-by-body.
        var def = compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","collect":"x","body":[
                {"type":"u8","name":"header"},
                {"type":"switch","name":"kind","expression":"header",
                 "cases":{
                   "1":[{"type":"varint","name":"x"}],
                   "2":[{"type":"varint","name":"x"}]
                 }}
              ]}
            ]
        """);
        var repeat = (RepeatNode) def.program()[1];
        assertEquals(1, repeat.collectSlots().length);
        assertEquals(def.resolveSlot("x"), repeat.collectSlots()[0]);
    }

    // forbidden nested repeat

    @Test
    void nestedRepeatDirectlyForbidden() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","body":[
                {"type":"varint","name":"outer"},
                {"type":"repeat","count":"m","body":[{"type":"varint","name":"inner"}]}
              ]}
            ]
        """));
        assertTrue(ex.getMessage().contains("nested repeat"));
    }

    @Test
    void nestedRepeatThroughSwitchForbidden() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","body":[
                {"type":"u8","name":"header"},
                {"type":"switch","name":"kind","expression":"header",
                 "cases":{
                   "1":[{"type":"repeat","count":"m","body":[{"type":"varint","name":"inner"}]}]
                 }}
              ]}
            ]
        """));
        assertTrue(ex.getMessage().contains("nested repeat"));
    }

    @Test
    void nestedRepeatThroughAnchorForbidden() {
        CompileException ex = assertThrows(CompileException.class, () -> compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"repeat","count":"n","body":[
                {"type":"anchor","bytes":[1,2],
                 "then":[{"type":"repeat","count":"m","body":[{"type":"varint","name":"inner"}]}]}
              ]}
            ]
        """));
        assertTrue(ex.getMessage().contains("nested repeat"));
    }

    @Test
    void repeatInsideAnchorOutsideAnyRepeatIsAllowed() {
        var def = compile("test", """
            [
              {"type":"varint","name":"n"},
              {"type":"anchor","bytes":[1,2],
               "then":[{"type":"repeat","count":"n",
                        "body":[{"type":"varint","name":"x"}]}]}
            ]
        """);
        var anchor = (AnchorNode) def.program()[1];
        var repeat = (RepeatNode) anchor.then()[0];
        assertEquals(1, repeat.body().length);
    }

    // sample record layout

    @Test void fullSpecExampleCompiles() {
        var def = compile("sample", """
            [
              {"type": "varint", "name": "length"},
              {"type": "u16",    "name": "tag"},
              {"type": "varint", "name": "sourceId"},
              {
                "type": "switch",
                "name": "kind",
                "expression": "sourceId & 0x0F",
                "cases": {
                  "5": [{"type": "skip", "length": "12"}],
                  "6": [{"type": "skip", "length": "10"}],
                  "default": [{"type": "skip", "length": "8"}]
                }
              }
            ]
        """);
        // length, tag, sourceId, kind
        assertEquals(4, def.slotCount());
        assertEquals(0, def.resolveSlot("length"));
        assertEquals(1, def.resolveSlot("tag"));
        assertEquals(2, def.resolveSlot("sourceId"));
        assertEquals(3, def.resolveSlot("kind"));
    }
}
