package ovh.devolaie.bytereader.model.tokens;

public record Token(TokenType type, String text, long numValue) {
    // non-numeric constructor
    public Token(TokenType type, String text){
        this(type, text, 0L);
    }
}
