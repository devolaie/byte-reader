package ovh.devolaie.bytereader.utility;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.compiler.ExprParser;
import ovh.devolaie.bytereader.compiler.Tokenizer;
import ovh.devolaie.bytereader.model.ast.BinOp;
import ovh.devolaie.bytereader.model.ast.UnaryOp;
import ovh.devolaie.bytereader.model.ast.compiled.*;
import ovh.devolaie.bytereader.model.ast.raw.*;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ExprEvalTest {

    // hand build trees -- sanity check

    @Test
    void literal() {
        assertEquals(42, ExprEval.eval(new LiteralExpr(42), new long[0]));
    }

    @Test
    void slotRef() {
        long[] slots = { 7, 8, 9 };
        assertEquals(8, ExprEval.eval(new SlotRef(1), slots));
    }

    @Test
    void handBuiltAndOfSlotAndLiteral() {
        // slots[0] & 0x0F
        CompiledExpr expr = new BinaryExpr(
                BinOp.AND,
                new SlotRef(0),
                new LiteralExpr(0x0F));
        long[] slots = { 0x1F };
        assertEquals(0x0F, ExprEval.eval(expr, slots));
    }

    @Test
    void handBuiltNegation() {
        CompiledExpr expr = new UnaryExpr(UnaryOp.NEG, new LiteralExpr(5));
        assertEquals(-5, ExprEval.eval(expr, new long[0]));
    }

    @Test
    void handBuiltBitwiseNot(){
        CompiledExpr expr = new UnaryExpr(UnaryOp.BITWISE_NOT, new LiteralExpr(0));
        assertEquals(-1, ExprEval.eval(expr, new long[0]));
    }

    // helpers

    // name to slot mapping
    private static final Map<String, Integer> NAME_TO_SLOT = Map.of(
            "a", 0, "b", 1, "c", 2,
            "x", 0, "sw", 0, "flags", 0
    );

    private static long eval(String expression, long... slotValues) {
        ExprNode raw = ExprParser.parse(Tokenizer.tokenize(expression));
        CompiledExpr compiled = resolve(raw);
        return ExprEval.eval(compiled, slotValues);
    }

    // helper expression tree resolver
    private static CompiledExpr resolve(ExprNode node) {
        return switch (node) {
            case RawLiteral(long v) -> new LiteralExpr(v);
            case UnresolvedRef(String name) -> new SlotRef(NAME_TO_SLOT.get(name));
            case RawBinary(var op, var l, var r) ->
                    new BinaryExpr(op, resolve(l), resolve(r));
            case RawUnary(var op, var e) ->
                    new UnaryExpr(op, resolve(e));
        };
    }

    // literals and slots

    @Test void literalViaParser()    { assertEquals(42, eval("42")); }
    @Test void slotRefViaParser()    { assertEquals(7,  eval("x", 7)); }

    // basic arithmetic

    @Test void addition()       { assertEquals(5,  eval("a + b", 2, 3)); }
    @Test void subtraction()    { assertEquals(1,  eval("a - b", 3, 2)); }
    @Test void multiplication() { assertEquals(6,  eval("a * b", 2, 3)); }
    @Test void division()       { assertEquals(3,  eval("a / b", 9, 3)); }
    @Test void modulo()         { assertEquals(1,  eval("a % b", 7, 3)); }

    @Test void divisionByZeroYieldsZero() {
        assertEquals(0, eval("a / b", 5, 0));
    }

    @Test void moduloByZeroYieldsZero() {
        assertEquals(0, eval("a % b", 5, 0));
    }

    @Test void negativeDivision() {
        assertEquals(-3, eval("a / b", -7, 2));
    }

    @Test void multiplicationOverflowWraps() {
        long big = Long.MAX_VALUE;
        assertEquals(Long.MIN_VALUE + (big - 1), eval("a * b", big, 2));
    }

    // bitwise operations

    @Test void bitwiseAnd() { assertEquals(0x0F, eval("x & 0x0F", 0x1F)); }
    @Test void bitwiseOr()  { assertEquals(0x1F, eval("a | b", 0x0F, 0x10)); }
    @Test void bitwiseXor() { assertEquals(0x06, eval("a ^ b", 0x05, 0x03)); }

    // shifts

    @Test void shiftLeft()  { assertEquals(8, eval("x << 3", 1)); }
    @Test void shiftRight() { assertEquals(2, eval("x >> 1", 4)); }

    @Test void shiftRightPreservesSign() {
        assertEquals(-4, eval("x >> 1", -8));
    }

    @Test void shiftAmountMaskedBy63() {
        assertEquals(1, eval("x << 64", 1));
    }

    // comparisons

    @Test void equalTrue()    { assertEquals(1, eval("a == b", 5, 5)); }
    @Test void equalFalse()   { assertEquals(0, eval("a == b", 5, 6)); }
    @Test void notEqual()     { assertEquals(1, eval("a != b", 5, 6)); }
    @Test void lessThan()     { assertEquals(1, eval("a < b", 3, 5)); }
    @Test void lessThanFalse(){ assertEquals(0, eval("a < b", 5, 3)); }
    @Test void greaterThan()  { assertEquals(1, eval("a > b", 5, 3)); }
    @Test void lessOrEqual()  { assertEquals(1, eval("a <= b", 5, 5)); }
    @Test void greaterOrEqual(){ assertEquals(1, eval("a >= b", 5, 5)); }

    // logical operators

    @Test void logicalAndTrue()      { assertEquals(1, eval("a && b", 1, 1)); }
    @Test void logicalAndShort()     { assertEquals(0, eval("a && b", 0, 1)); }
    @Test void logicalAndBothZero()  { assertEquals(0, eval("a && b", 0, 0)); }

    @Test void logicalOrTrue()       { assertEquals(1, eval("a || b", 0, 1)); }
    @Test void logicalOrBothZero()   { assertEquals(0, eval("a || b", 0, 0)); }

    @Test void logicalTreatsNonZeroAsTrue() {
        assertEquals(1, eval("a && b", 42, -7));
    }

    // unary operators

    @Test void unaryNeg()        { assertEquals(-5, eval("-x", 5)); }
    @Test void unaryNotZero()    { assertEquals(1,  eval("!x", 0)); }
    @Test void unaryNotNonzero() { assertEquals(0,  eval("!x", 5)); }

    @Test void unaryBitwiseNot() { assertEquals(~0x0FL, eval("~x", 0x0F)); }
    @Test void unaryDoubleBitwiseNot() { assertEquals(0x1234, eval("~~x", 0x1234)); }
    @Test void bitwiseNotClearsMask() { assertEquals(0xA0, eval("x & ~0x0F", 0xAB)); }
    @Test void bitwiseNotByteWidth() { assertEquals(0xF0, eval("~x & 0xFF", 0x0F)); }

    @Test void unaryDoubleNeg() {
        assertEquals(5, eval("- -x", 5));
    }

    @Test void unaryNotOfNegation() {
        // !(-5) == 0
        assertEquals(0, eval("!-x", 5));
    }

    // precedence checks

    @Test void precedenceMulBeforeAdd() {
        assertEquals(14, eval("a + b * c", 2, 3, 4));
    }

    @Test void precedenceParensOverride() {
        assertEquals(20, eval("(a + b) * c", 2, 3, 4));
    }

    @Test void precedenceBitwiseAndBeforeOr() {
        assertEquals(0x0F, eval("a | b & c", 0x03, 0x0C, 0x0F));
    }

    @Test void precedenceShiftBeforeBitwiseAnd() {
        // 1 << 2 & 0x0F -> (1 << 2) & 0x0F  = 4
        assertEquals(4, eval("a << b & c", 1, 2, 0x0F));
    }

    @Test void precedenceComparisonBeforeEquality() {
        // (a < b) == 1 -> with a=2, b=3 → 1 == 1 → 1
        assertEquals(1, eval("a < b == 1", 2, 3));
    }

    // slot values

    @Test void slotRefReadsLongMinValue() {
        assertEquals(Long.MIN_VALUE, eval("x", Long.MIN_VALUE));
    }

    @Test void slotRefReadsLongMaxValue() {
        assertEquals(Long.MAX_VALUE, eval("x", Long.MAX_VALUE));
    }

    @Test void outOfBoundsSlotIndexThrows() {
        CompiledExpr expr = new SlotRef(5);
        assertThrows(ArrayIndexOutOfBoundsException.class,
                () -> ExprEval.eval(expr, new long[3]));
    }
}
