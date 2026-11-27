package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.TokenizeException;
import ovh.devolaie.bytereader.model.tokens.Token;
import ovh.devolaie.bytereader.model.tokens.TokenType;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

public class TokenizerTest {

    @Test
    void whitespaceSkip(){
        assertEquals(Tokenizer.tokenize("a+b"), Tokenizer.tokenize("a + b"));
    }

    @Test
    void multipleSpacesBetweenTokens(){
        assertEquals(Tokenizer.tokenize("a+b"), Tokenizer.tokenize("a    +    b"));
    }

    @Test
    void leadingAndTrailingWhitespace(){
        assertEquals(Tokenizer.tokenize("a+b"), Tokenizer.tokenize("    a + b    "));
    }

    @Test
    void mixedWhitespaceCharacters(){
        assertEquals(Tokenizer.tokenize("a+b"), Tokenizer.tokenize("a\t+\n b"));
    }

    @Test
    void whitespaceOnlyInput(){
        assertEquals(List.of(new Token(TokenType.EOF, "")), Tokenizer.tokenize("    "));
    }

    @Test
    void singleIdentifier(){
        var tokens = Tokenizer.tokenize("amount");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "amount"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void decimalLiteral(){
        var tokens = Tokenizer.tokenize("42");

        assertEquals(List.of(
                new Token(TokenType.NUMBER, "42", 42L),
                new Token(TokenType.EOF, "")
        ), tokens);

        assertEquals(42L, tokens.get(0).numValue());
    }

    @Test
    void hexLiteral(){
        var tokens = Tokenizer.tokenize("0x2A");

        assertEquals(List.of(
                new Token(TokenType.NUMBER, "0x2A", 42L),
                new Token(TokenType.EOF, "")
        ), tokens);

        assertEquals(42L, tokens.get(0).numValue());
    }

    @Test
    void throwEmptyHexLiteral(){
        assertThrows(TokenizeException.class,
                () -> Tokenizer.tokenize("0x")
        );
    }

    @Test
    void binaryLiteral(){
        var tokens = Tokenizer.tokenize("0b101010");

        assertEquals(List.of(
                new Token(TokenType.NUMBER, "0b101010", 42L),
                new Token(TokenType.EOF, "")
        ), tokens);

        assertEquals(42L, tokens.get(0).numValue());
    }

    @Test
    void throwEmptyBinaryLiteral(){
        assertThrows(TokenizeException.class,
                () -> Tokenizer.tokenize("0b")
        );
    }

    @Test
    void plus(){
        var tokens = Tokenizer.tokenize("a + b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.PLUS, "+"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void minus(){
        var tokens = Tokenizer.tokenize("a - b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.MINUS, "-"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void star(){
        var tokens = Tokenizer.tokenize("a * b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.STAR, "*"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void slash(){
        var tokens = Tokenizer.tokenize("a / b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.SLASH, "/"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void percent(){
        var tokens = Tokenizer.tokenize("a % b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.PERCENT, "%"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void caret(){
        var tokens = Tokenizer.tokenize("a ^ b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.CARET, "^"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }
    @Test
    void parenthesis(){
        var tokens = Tokenizer.tokenize("(a + b)");

        assertEquals(List.of(
                new Token(TokenType.LPAREN, "("),
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.PLUS, "+"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.RPAREN, ")"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void doubleAmpersand(){
        var tokens = Tokenizer.tokenize("a && b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.AMP_AMP, "&&"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void ampersand(){
        var tokens = Tokenizer.tokenize("a & b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.AMP, "&"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void doublePipe(){
        var tokens = Tokenizer.tokenize("a || b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.PIPE_PIPE, "||"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void pipe(){
        var tokens = Tokenizer.tokenize("a | b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.PIPE, "|"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void notEqual(){
        var tokens = Tokenizer.tokenize("a != b");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.NEG_EQ, "!="),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void negative(){
        var tokens = Tokenizer.tokenize("!a");

        assertEquals(List.of(
                new Token(TokenType.NEG, "!"),
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void tilde(){
        var tokens = Tokenizer.tokenize("~a");

        assertEquals(List.of(
                new Token(TokenType.TILDE, "~"),
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void shiftLeft(){
        var tokens = Tokenizer.tokenize("a << 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.LT_LT, "<<"),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void lesserEqual(){
        var tokens = Tokenizer.tokenize("a <= 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.LT_EQ, "<="),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void lesser(){
        var tokens = Tokenizer.tokenize("a < 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.LT, "<"),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void shiftRight(){
        var tokens = Tokenizer.tokenize("a >> 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.GT_GT, ">>"),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void greaterEqual(){
        var tokens = Tokenizer.tokenize("a >= 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.GT_EQ, ">="),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void greater(){
        var tokens = Tokenizer.tokenize("a > 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.GT, ">"),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void equal(){
        var tokens = Tokenizer.tokenize("a == 3");

        assertEquals(List.of(
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.EQ_EQ, "=="),
                new Token(TokenType.NUMBER, "3", 3),
                new Token(TokenType.EOF, "")
        ), tokens);
    }

    @Test
    void throwAssign(){
        assertThrows(TokenizeException.class,
                () -> Tokenizer.tokenize("a = b")
        );
    }

    @Test
    void throwUnexpectedCharacter(){
        assertThrows(TokenizeException.class,
                () -> Tokenizer.tokenize("a @ b")
        );
    }

    @Test
    void complexExpression(){
        var tokens = Tokenizer.tokenize("((a + b) / 2) % id");

        assertEquals(List.of(
                new Token(TokenType.LPAREN, "("),
                new Token(TokenType.LPAREN, "("),
                new Token(TokenType.IDENTIFIER, "a"),
                new Token(TokenType.PLUS, "+"),
                new Token(TokenType.IDENTIFIER, "b"),
                new Token(TokenType.RPAREN, ")"),
                new Token(TokenType.SLASH, "/"),
                new Token(TokenType.NUMBER, "2", 2L),
                new Token(TokenType.RPAREN, ")"),
                new Token(TokenType.PERCENT, "%"),
                new Token(TokenType.IDENTIFIER, "id"),
                new Token(TokenType.EOF, "")
        ), tokens);
    }
}
