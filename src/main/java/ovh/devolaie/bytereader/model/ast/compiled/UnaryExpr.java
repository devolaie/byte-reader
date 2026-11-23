package ovh.devolaie.bytereader.model.ast.compiled;

import ovh.devolaie.bytereader.model.ast.UnaryOp;

public record UnaryExpr(UnaryOp op, CompiledExpr operand) implements CompiledExpr {
    public UnaryExpr{
        if(op == null) throw new IllegalArgumentException("op must not be null");
        if(operand == null) throw new IllegalArgumentException("operand must not be null");
    }
}
