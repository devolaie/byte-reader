package ovh.devolaie.bytereader.model.ast.raw;

import ovh.devolaie.bytereader.model.ast.BinOp;

public record RawBinary(BinOp op, ExprNode left, ExprNode right) implements ExprNode {
    public RawBinary{
        if(op == null) throw new IllegalArgumentException("op must not be null");
        if(left == null) throw new IllegalArgumentException("left must not be null");
        if(right == null) throw new IllegalArgumentException("right must not be null");
    }
}
