package ovh.devolaie.bytereader.model.ast.raw;

public sealed interface ExprNode
    permits RawLiteral, UnresolvedRef, RawBinary, RawUnary {
}
