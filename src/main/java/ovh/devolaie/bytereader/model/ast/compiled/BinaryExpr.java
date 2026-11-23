package ovh.devolaie.bytereader.model.ast.compiled;

import ovh.devolaie.bytereader.model.ast.BinOp;

public record BinaryExpr(BinOp op, CompiledExpr left, CompiledExpr right) implements CompiledExpr {
    public BinaryExpr{
        if(op == null) throw new IllegalArgumentException("op must not be null");
        if(left == null) throw new IllegalArgumentException("left must not be null");
        if(right == null) throw new IllegalArgumentException("right must not be null");
    }
}
