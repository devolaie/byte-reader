package ovh.devolaie.bytereader.compiler;

import ovh.devolaie.bytereader.exception.ParseException;
import ovh.devolaie.bytereader.model.ast.*;
import ovh.devolaie.bytereader.model.ast.raw.*;
import ovh.devolaie.bytereader.model.tokens.Token;
import ovh.devolaie.bytereader.model.tokens.TokenType;

import java.util.List;

public final class ExprParser {
    private ExprParser(){}

    private static final class ParseState{
        private final List<Token> tokens;
        private int pos = 0;

        ParseState(List<Token> tokens){
            this.tokens = tokens;
        }

        Token peek(){
            return tokens.get(pos);
        }

        boolean check(TokenType type){
            return peek().type() == type;
        }

        Token consume(){
            return tokens.get(pos++);
        }

        Token expect(TokenType type){
            if(!check(type)){
                throw new ParseException("expected " + type + " but found " + peek().type() + " '" + peek().text() + "' at position " + pos);
            }
            return consume();
        }
    }

    // parse from token list
    public static ExprNode parse(List<Token> tokens){
        if (tokens == null) throw new IllegalArgumentException("tokens must not be null");
        if(tokens.isEmpty()) throw new IllegalArgumentException("token list must not be empty");
        ParseState state = new ParseState(tokens);
        ExprNode result = parseOr(state);
        state.expect(TokenType.EOF);
        return result;
    }

    // parse from string expression
    public static ExprNode parse(String input){
        return parse(Tokenizer.tokenize(input));
    }

    private static ExprNode parseOr(ParseState s){
        ExprNode left = parseAnd(s);
        while(s.check(TokenType.PIPE_PIPE)){
            s.consume();
            left = new RawBinary(BinOp.LOGICAL_OR, left, parseAnd(s));
        }
        return left;
    }

    private static ExprNode parseAnd(ParseState s){
        ExprNode left = parseEquality(s);
        while(s.check(TokenType.AMP_AMP)){
            s.consume();
            left = new RawBinary(BinOp.LOGICAL_AND, left, parseEquality(s));
        }
        return left;
    }

    private static ExprNode parseEquality(ParseState s){
        ExprNode left = parseComparison(s);
        while (s.check(TokenType.EQ_EQ) || s.check(TokenType.NEG_EQ)){
            BinOp op = s.consume().type() == TokenType.EQ_EQ ? BinOp.EQ : BinOp.NEQ;
            left = new RawBinary(op, left, parseComparison(s));
        }
        return left;
    }

    private static ExprNode parseComparison(ParseState s){
        ExprNode left = parseBitwiseOr(s);
        while (s.check(TokenType.LT) || s.check(TokenType.GT) || s.check(TokenType.LT_EQ) || s.check(TokenType.GT_EQ)){
            BinOp op = switch (s.consume().type()){
                case TokenType.LT -> BinOp.LT;
                case TokenType.GT -> BinOp.GT;
                case TokenType.LT_EQ -> BinOp.LTE;
                case TokenType.GT_EQ -> BinOp.GTE;
                default -> throw new AssertionError();
            };
            left = new RawBinary(op, left, parseBitwiseOr(s));
        }
        return left;
    }

    private static ExprNode parseBitwiseOr(ParseState s){
        ExprNode left = parseBitwiseXor(s);
        while(s.check(TokenType.PIPE)){
            s.consume();
            left = new RawBinary(BinOp.OR, left, parseBitwiseXor(s));
        }
        return left;
    }

    private static ExprNode parseBitwiseXor(ParseState s){
        ExprNode left = parseBitwiseAnd(s);
        while(s.check(TokenType.CARET)){
            s.consume();
            left = new RawBinary(BinOp.XOR, left, parseBitwiseAnd(s));
        }
        return left;
    }

    private static ExprNode parseBitwiseAnd(ParseState s){
        ExprNode left = parseShift(s);
        while(s.check(TokenType.AMP)){
            s.consume();
            left = new RawBinary(BinOp.AND, left, parseShift(s));
        }
        return left;
    }

    // non-left-associative bitwise parser
//    private static ExprNode parseBitwise(ParseState s){
//        ExprNode left = parseShift(s);
//        while (s.check(TokenType.AMP) || s.check(TokenType.PIPE) || s.check(TokenType.CARET)) {
//
//            BinOp op = switch(s.consume().type()){
//                case TokenType.AMP -> BinOp.AND;
//                case TokenType.PIPE -> BinOp.OR;
//                case TokenType.CARET -> BinOp.XOR;
//                default -> throw new AssertionError();
//            };
//            left = new RawBinary(op, left, parseShift(s));
//        }
//        return left;
//    }

    private static ExprNode parseShift(ParseState s){
        ExprNode left = parseAdditive(s);
        while (s.check(TokenType.LT_LT) || s.check(TokenType.GT_GT)){
            BinOp op = s.consume().type() == TokenType.LT_LT ? BinOp.SHL : BinOp.SHR;
            left = new RawBinary(op, left, parseAdditive(s));
        }
        return left;
    }

    private static ExprNode parseAdditive(ParseState s){
        ExprNode left = parseMultiplicative(s);
        while(s.check(TokenType.PLUS) || s.check(TokenType.MINUS)){
            BinOp op = s.consume().type() == TokenType.PLUS ? BinOp.ADD : BinOp.SUB;
            left = new RawBinary(op, left, parseMultiplicative(s));
        }
        return left;
    }

    private static ExprNode parseMultiplicative(ParseState s){
        ExprNode left = parseUnary(s);
        while(s.check(TokenType.STAR) || s.check(TokenType.SLASH) || s.check(TokenType.PERCENT)){
            BinOp op = switch (s.consume().type()){
                case TokenType.STAR -> BinOp.MUL;
                case TokenType.SLASH -> BinOp.DIV;
                case TokenType.PERCENT -> BinOp.MOD;
                default -> throw new AssertionError();
            };
            left=  new RawBinary(op, left, parseUnary(s));
        }
        return left;
    }

    private static ExprNode parseUnary(ParseState s){
        if(s.check(TokenType.NEG)){
            s.consume();
            return new RawUnary(UnaryOp.LOGICAL_NOT, parseUnary(s));
        }

        if(s.check(TokenType.MINUS)){
            s.consume();
            return new RawUnary(UnaryOp.NEG, parseUnary(s));
        }

        if(s.check(TokenType.TILDE)){
            s.consume();
            return new RawUnary(UnaryOp.BITWISE_NOT, parseUnary(s));
        }

        return parsePrimary(s);
    }

    private static ExprNode parsePrimary(ParseState s){
        if(s.check(TokenType.NUMBER)){
            Token t = s.consume();
            return new RawLiteral(t.numValue());
        }

        if(s.check(TokenType.IDENTIFIER)){
            Token t = s.consume();
            return new UnresolvedRef(t.text());
        }

        if(s.check(TokenType.LPAREN)){
            s.consume();
            ExprNode inner = parseOr(s);
            s.expect(TokenType.RPAREN);
            return inner;
        }
        throw new ParseException("unexpected token " + s.peek().type() + " '" + s.peek().text() + "' at position" + s.pos);
    }
}
