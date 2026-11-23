package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;

public record SkipNode(CompiledExpr count) implements ExecutionNode {
    public SkipNode{
        if(count == null) throw new IllegalArgumentException("count must not be null");
    }
}
