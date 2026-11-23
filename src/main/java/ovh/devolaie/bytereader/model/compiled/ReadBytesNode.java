package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;

public record ReadBytesNode(CompiledExpr length, int slot) implements ExecutionNode {
    public ReadBytesNode{
        if(length == null)
            throw new IllegalArgumentException("length must not be null");
        if(slot < -1)
            throw new IllegalArgumentException("slot must be >= -1, got " + slot);
    }
}
