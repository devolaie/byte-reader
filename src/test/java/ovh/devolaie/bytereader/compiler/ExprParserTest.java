package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.ParseException;
import ovh.devolaie.bytereader.model.ast.*;
import ovh.devolaie.bytereader.model.ast.raw.*;

import static org.junit.jupiter.api.Assertions.*;

public class ExprParserTest {

    private static ExprNode parse(String input) {
        return ExprParser.parse(input);
    }

    // tree leaves

    @Test
    void singleLiteral() {
        assertEquals(new RawLiteral(42), parse("42"));
    }

    @Test
    void hexLiteral() {
        assertEquals(new RawLiteral(0x0F), parse("0x0F"));
    }

    @Test
    void singleIdentifier() {
        assertEquals(new UnresolvedRef("count"), parse("count"));
    }

    // left-associative binary operators

    @Test
    void additionIsLeftAssociative() {
        // a + b + c -> (a + b) + c
        ExprNode tree = parse("a + b + c");
        assertInstanceOf(RawBinary.class, tree);
        RawBinary outer = (RawBinary) tree;
        assertEquals(BinOp.ADD, outer.op());
        assertInstanceOf(RawBinary.class, outer.left());
        assertInstanceOf(UnresolvedRef.class, outer.right());
        assertEquals(new UnresolvedRef("c"), outer.right());

        RawBinary inner = (RawBinary) outer.left();
        assertEquals(BinOp.ADD, inner.op());
        assertEquals(new UnresolvedRef("a"), inner.left());
        assertEquals(new UnresolvedRef("b"), inner.right());
    }

    @Test
    void subtractionIsLeftAssociative() {
        // a - b - c -> (a - b) - c
        RawBinary tree = (RawBinary) parse("a - b - c");
        assertEquals(BinOp.SUB, tree.op());
        assertEquals(BinOp.SUB, ((RawBinary) tree.left()).op());
        assertEquals(new UnresolvedRef("c"), tree.right());
    }

    // precendece - between levels

    @Test
    void multiplyBindsTighterThanAdd() {
        // a + b * c -> a + (b * c)
        RawBinary tree = (RawBinary) parse("a + b * c");
        assertEquals(BinOp.ADD, tree.op());
        assertEquals(new UnresolvedRef("a"), tree.left());
        assertEquals(BinOp.MUL, ((RawBinary) tree.right()).op());
    }

    @Test
    void multiplyAndDivideSamePrecedence() {
        // a / b * c -> (a / b) * c   (left-assoc within same level)
        RawBinary tree = (RawBinary) parse("a / b * c");
        assertEquals(BinOp.MUL, tree.op());
        assertEquals(BinOp.DIV, ((RawBinary) tree.left()).op());
    }

    @Test
    void additiveBindsTighterThanShift() {
        // a << b + c -> a << (b + c)
        RawBinary tree = (RawBinary) parse("a << b + c");
        assertEquals(BinOp.SHL, tree.op());
        assertEquals(BinOp.ADD, ((RawBinary) tree.right()).op());
    }

    @Test
    void shiftBindsTighterThanBitwiseAnd() {
        // a & b << c -> a & (b << c)
        RawBinary tree = (RawBinary) parse("a & b << c");
        assertEquals(BinOp.AND, tree.op());
        assertEquals(BinOp.SHL, ((RawBinary) tree.right()).op());
    }

    @Test
    void bitwiseAndBindsTighterThanOr() {
        // a | b & c -> a | (b & c)
        RawBinary tree = (RawBinary) parse("a | b & c");
        assertEquals(BinOp.OR, tree.op());
        assertEquals(new UnresolvedRef("a"), tree.left());
        assertEquals(BinOp.AND, ((RawBinary) tree.right()).op());
    }

    @Test
    void bitwiseBindsTighterThanComparison() {
        // a < b & c -> a < (b & c)
        RawBinary tree = (RawBinary) parse("a < b & c");
        assertEquals(BinOp.LT, tree.op());
        assertEquals(BinOp.AND, ((RawBinary) tree.right()).op());
    }

    @Test
    void comparisonBindsTighterThanEquality() {
        // a == b < c -> a == (b < c)
        RawBinary tree = (RawBinary) parse("a == b < c");
        assertEquals(BinOp.EQ, tree.op());
        assertEquals(BinOp.LT, ((RawBinary) tree.right()).op());
    }

    @Test
    void equalityBindsTighterThanLogicalAnd() {
        // a && b == c -> a && (b == c)
        RawBinary tree = (RawBinary) parse("a && b == c");
        assertEquals(BinOp.LOGICAL_AND, tree.op());
        assertEquals(BinOp.EQ, ((RawBinary) tree.right()).op());
    }

    @Test
    void logicalAndBindsTighterThanLogicalOr() {
        // a || b && c -> a || (b && c)
        RawBinary tree = (RawBinary) parse("a || b && c");
        assertEquals(BinOp.LOGICAL_OR, tree.op());
        assertEquals(BinOp.LOGICAL_AND, ((RawBinary) tree.right()).op());
    }

    // parentheses

    @Test
    void parenthesesOverridePrecedence() {
        // (a + b) * c -> MUL at root
        RawBinary tree = (RawBinary) parse("(a + b) * c");
        assertEquals(BinOp.MUL, tree.op());
        assertEquals(BinOp.ADD, ((RawBinary) tree.left()).op());
        assertEquals(new UnresolvedRef("c"), tree.right());
    }

    @Test
    void redundantParenthesesAreTransparent() {
        // ((42)) parses to RawLiteral(42) only
        assertEquals(new RawLiteral(42), parse("((42))"));
    }

    @Test
    void nestedParentheses() {
        assertDoesNotThrow(() -> parse("((a + b) * (c - d))"));
    }

    @Test
    void deeplyNestedParens() {
        // ((a + b) * (c - d)) / (e + f)
        RawBinary tree = (RawBinary) parse("((a + b) * (c - d)) / (e + f)");
        assertEquals(BinOp.DIV, tree.op());
        assertEquals(BinOp.MUL, ((RawBinary) tree.left()).op());
        assertEquals(BinOp.ADD, ((RawBinary) tree.right()).op());
    }

    // unary operators

    @Test
    void unaryNegation() {
        RawUnary tree = (RawUnary) parse("-x");
        assertEquals(UnaryOp.NEG, tree.op());
        assertEquals(new UnresolvedRef("x"), tree.operand());
    }

    @Test
    void unaryNot() {
        RawUnary tree = (RawUnary) parse("!x");
        assertEquals(UnaryOp.LOGICAL_NOT, tree.op());
        assertEquals(new UnresolvedRef("x"), tree.operand());
    }

    @Test
    void unaryStacking() {
        // --x -> NEG(NEG(x))
        RawUnary outer = (RawUnary) parse("--x");
        assertEquals(UnaryOp.NEG, outer.op());
        RawUnary inner = (RawUnary) outer.operand();
        assertEquals(UnaryOp.NEG, inner.op());
        assertEquals(new UnresolvedRef("x"), inner.operand());
    }

    @Test
    void unaryMixedStacking() {
        // !-x -> NOT(NEG(x))
        RawUnary outer = (RawUnary) parse("!-x");
        assertEquals(UnaryOp.LOGICAL_NOT, outer.op());
        RawUnary inner = (RawUnary) outer.operand();
        assertEquals(UnaryOp.NEG, inner.op());
    }

    @Test
    void unaryBindsTighterThanBinary() {
        // -a + b -> (NEG a) + b
        RawBinary tree = (RawBinary) parse("-a + b");
        assertEquals(BinOp.ADD, tree.op());
        assertEquals(UnaryOp.NEG, ((RawUnary) tree.left()).op());
        assertEquals(new UnresolvedRef("b"), tree.right());
    }

    @Test
    void unaryAppliesAfterMultiplication() {
        // a * -b -> a * (NEG b)
        RawBinary tree = (RawBinary) parse("a * -b");
        assertEquals(BinOp.MUL, tree.op());
        assertEquals(UnaryOp.NEG, ((RawUnary) tree.right()).op());
    }

    @Test
    void unaryBitwiseNot(){
        RawUnary tree = (RawUnary) parse("~x");
        assertEquals(UnaryOp.BITWISE_NOT, tree.op());
        assertEquals(new UnresolvedRef("x"), tree.operand());
    }

    @Test
    void bitwiseNotBindsTighterThanAnd(){
        RawBinary tree = (RawBinary) parse("~a & b");
        assertEquals(BinOp.AND, tree.op());
        assertEquals(UnaryOp.BITWISE_NOT, ((RawUnary) tree.left()).op());
        assertEquals(new UnresolvedRef("b"), tree.right());
    }

    // test expressions

    @Test
    void shiftExpression() {
        // switch & 0x0F
        RawBinary tree = (RawBinary) parse("switch & 0x0F");
        assertEquals(BinOp.AND, tree.op());
        assertEquals(new UnresolvedRef("switch"), tree.left());
        assertEquals(new RawLiteral(15), tree.right());
    }

    @Test
    void comparisonExpression() {
        // flags & 1 != 0
        // != looser than &
        RawBinary tree = (RawBinary) parse("flags & 1 != 0");
        assertEquals(BinOp.NEQ, tree.op());
        assertEquals(BinOp.AND, ((RawBinary) tree.left()).op());
        assertEquals(new RawLiteral(0), tree.right());
    }

    // errors

    @Test
    void emptyInputThrows() {
        assertThrows(ParseException.class, () -> parse(""));
    }

    @Test
    void missingClosingParenThrows() {
        assertThrows(ParseException.class, () -> parse("(a + b"));
    }

    @Test
    void extraClosingParenThrows() {
        assertThrows(ParseException.class, () -> parse("(a + b))"));
    }

    @Test
    void trailingOperatorThrows() {
        assertThrows(ParseException.class, () -> parse("a +"));
    }

    @Test
    void leadingBinaryOperatorThrows() {
        assertThrows(ParseException.class, () -> parse("+ a"));
    }

    @Test
    void onlyOperatorThrows() {
        assertThrows(ParseException.class, () -> parse("*"));
    }

    @Test
    void unconsumedTrailingTokenThrows() {
        assertThrows(ParseException.class, () -> parse("a b"));
    }

    @Test
    void errorMessageIncludesPosition() {
        ParseException ex = assertThrows(ParseException.class, () -> parse("a + +"));
        assertTrue(ex.getMessage().contains("position"),
                "expected position in: " + ex.getMessage());
    }
}
