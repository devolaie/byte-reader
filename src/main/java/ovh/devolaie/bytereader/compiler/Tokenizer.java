package ovh.devolaie.bytereader.compiler;

import ovh.devolaie.bytereader.exception.TokenizeException;
import ovh.devolaie.bytereader.model.tokens.Token;
import ovh.devolaie.bytereader.model.tokens.TokenType;

import java.util.ArrayList;
import java.util.List;

public final class Tokenizer{
    private Tokenizer(){}

    public static List<Token> tokenize(String input){
        return new State(input).tokenize();
    }

    private static class State{
        private final String input;
        private int pos = 0;

        State(String input){
            this.input = input == null ? "" : input;
        }

        List<Token> tokenize(){
            List<Token> tokens = new ArrayList<>();
            Token token;

            do{
                token = readNext();
                tokens.add(token);
            } while(token.type() != TokenType.EOF);

            return tokens;
        }

        private Token readNext(){
            skipWhitespace();

            if(pos >= input.length()){
                return new Token(TokenType.EOF, "");
            }

            char c = input.charAt(pos);

            if(Character.isDigit(c)){
                return readNumber();
            }

            if(Character.isLetter(c) || c == '_'){
                return readIdentifier();
            }

            pos++;

            return switch(c){
                case '+' -> new Token(TokenType.PLUS, "+");
                case '-' -> new Token(TokenType.MINUS, "-");
                case '*' -> new Token(TokenType.STAR, "*");
                case '/' -> new Token(TokenType.SLASH, "/");
                case '%' -> new Token(TokenType.PERCENT, "%");
                case '^' -> new Token(TokenType.CARET, "^");
                case '~' -> new Token(TokenType.TILDE, "~");
                case '(' -> new Token(TokenType.LPAREN, "(");
                case ')' -> new Token(TokenType.RPAREN, ")");
                case '&' -> peek('&') ? new Token(TokenType.AMP_AMP, "&&") : new Token(TokenType.AMP, "&");
                case '|' -> peek('|') ? new Token(TokenType.PIPE_PIPE, "||") : new Token(TokenType.PIPE, "|");
                case '!' -> peek('=') ? new Token(TokenType.NEG_EQ, "!=") : new Token(TokenType.NEG, "!");
                case '<' -> peek('<') ? new Token(TokenType.LT_LT, "<<") :
                            peek('=') ? new Token(TokenType.LT_EQ, "<=") :
                            new Token(TokenType.LT, "<");
                case '>' -> peek('>') ? new Token(TokenType.GT_GT, ">>") :
                            peek('=') ? new Token(TokenType.GT_EQ, ">=") :
                            new Token(TokenType.GT, ">");
                case '=' -> {
                                if(peek('=')) yield new Token(TokenType.EQ_EQ, "==");
                                throw new TokenizeException("unexpected '=' at pos " + (pos - 1));
                            }
                default -> throw new TokenizeException("unknown char '" + c + "' at pos " + (pos - 1));
            };
        }

        private boolean peek(char expected){
            if(pos < input.length() && input.charAt(pos) == expected){
                pos++;
                return true;
            }
            return false;
        }

        private void skipWhitespace(){
            while(pos < input.length() && Character.isWhitespace(input.charAt(pos))){
                pos++;
            }
        }

        private Token readIdentifier(){
            int start = pos;
            while(pos < input.length() && (Character.isLetterOrDigit(input.charAt(pos)) || input.charAt(pos) == '_')){
                pos++;
            }
            return new Token(TokenType.IDENTIFIER, input.substring(start, pos));
        }

        private Token readNumber(){
            int start = pos;
            long value;

            // read hex or binary
            if(input.charAt(pos) == '0' && pos + 1 < input.length()){
                char next = input.charAt(pos + 1);

                // read hex
                if(next == 'x' || next == 'X'){
                    pos += 2;
                    int hextStart = pos;

                    while(pos < input.length() && isHexDigit(input.charAt(pos))){
                        pos++;
                    }

                    if(hextStart == pos){
                        throw new TokenizeException("empty hex literal at pos " + start);
                    }

                    value = Long.parseLong(input.substring(hextStart, pos), 16);

                // read binary
                } else if(next == 'b' || next == 'B'){
                    pos += 2;
                    int binStart = pos;

                    while(pos < input.length() && (input.charAt(pos) == '0' || input.charAt(pos) == '1')){
                        pos++;
                    }

                    if(binStart == pos){
                        throw new TokenizeException("empty binary literal at pos " + start);
                    }

                    value = Long.parseLong(input.substring(binStart, pos), 2);

                // read decimal
                } else{
                    while (pos < input.length() && Character.isDigit(input.charAt(pos))){
                        pos++;
                    }

                    value = Long.parseLong(input.substring(start, pos));
                }

            // read decimal
            } else{
                while (pos < input.length() && Character.isDigit(input.charAt(pos))){
                    pos++;
                }

                value = Long.parseLong(input.substring(start, pos));
            }

            return new Token(TokenType.NUMBER, input.substring(start, pos), value);
        }

        private boolean isHexDigit(char c){
            return  (c >= '0' && c <= '9') ||
                    (c >= 'a' && c <= 'f') ||
                    (c >= 'A' && c <= 'F');
        }
    }
}
