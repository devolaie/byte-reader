package ovh.devolaie.bytereader.utility;

import ovh.devolaie.bytereader.model.ast.BinOp;
import ovh.devolaie.bytereader.model.ast.UnaryOp;
import ovh.devolaie.bytereader.model.ast.compiled.*;

public final class ExprEval {
    public ExprEval(){}

    public static long eval(CompiledExpr expr, long[] slots){
        return switch(expr){
            case LiteralExpr(long v) -> v;
            case SlotRef(int i) -> slots[i];
            case UnaryExpr(var op, var e) -> applyUnary(op, eval(e, slots));
            case BinaryExpr(var op, var l, var r) -> applyBinary(op, eval(l, slots), eval(r, slots));
        };
    }

    public static long applyUnary(UnaryOp op, long v){
        return switch(op){
            case UnaryOp.NEG -> -v;
            case UnaryOp.LOGICAL_NOT -> v == 0 ? 1 : 0;
            case UnaryOp.BITWISE_NOT -> ~v;
        };
    }

    public static long applyBinary(BinOp op, long l, long r){
        return switch (op){
            case BinOp.ADD -> l + r;
            case BinOp.SUB -> l - r;
            case BinOp.MUL -> l * r;
            case BinOp.DIV -> r != 0 ? l / r : 0;
            case BinOp.MOD -> r != 0 ? l % r : 0;
            case BinOp.AND -> l & r;
            case BinOp.OR -> l | r;
            case BinOp.XOR -> l ^ r;
            case BinOp.SHL -> l << r;
            case BinOp.SHR -> l >> r;
            case BinOp.EQ -> l == r ? 1 : 0;
            case BinOp.NEQ -> l != r ? 1 : 0;
            case BinOp.LT -> l < r ? 1 : 0;
            case BinOp.GT -> l > r ? 1 : 0;
            case BinOp.LTE -> l <= r ? 1 : 0;
            case BinOp.GTE -> l >= r ? 1 : 0;
            case BinOp.LOGICAL_AND -> (l != 0 && r != 0) ? 1 : 0;
            case BinOp.LOGICAL_OR -> (l != 0 || r != 0) ? 1 : 0;
        };
    }
}
