package ovh.devolaie.bytereader.model.tokens;

public enum TokenType {
    NUMBER,         // integer literal || decimal, hex, binary
    IDENTIFIER,     // variable name
    PLUS,           // +
    MINUS,          // -
    STAR,           // *
    SLASH,          // /
    PERCENT,        // %
    AMP,            // &
    PIPE,           // |
    CARET,          // ^
    TILDE,          // ~
    AMP_AMP,        // &&
    PIPE_PIPE,      // ||
    NEG,            // !
    LT,             // <
    GT,             // >
    LT_EQ,          // <=
    GT_EQ,          // >=
    LT_LT,          // <<
    GT_GT,          // >>
    EQ_EQ,          // ==
    NEG_EQ,         // !=
    LPAREN,         // (
    RPAREN,         // )
    EOF
}
