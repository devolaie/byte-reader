package ovh.devolaie.bytereader.model.ast.compiled;

public sealed interface CompiledExpr
    permits LiteralExpr, SlotRef, BinaryExpr, UnaryExpr {
}
