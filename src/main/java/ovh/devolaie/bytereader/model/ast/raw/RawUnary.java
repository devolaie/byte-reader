package ovh.devolaie.bytereader.model.ast.raw;

import ovh.devolaie.bytereader.model.ast.UnaryOp;

public record RawUnary(UnaryOp op, ExprNode operand) implements ExprNode {
    public RawUnary{
        if(op == null) throw new IllegalArgumentException("op must not be null");
        if(operand == null) throw new IllegalArgumentException("operand must not be null");
    }
}
