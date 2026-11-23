package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;

public record WhenNode(CompiledExpr condition, ExecutionNode[] then) implements ExecutionNode {
    public WhenNode{
        if(condition == null)
            throw new IllegalArgumentException("condition must not be null");
        if(then == null)
            throw new IllegalArgumentException("then must not be null");
        then = then.clone();
    }

    @Override
    public ExecutionNode[] then(){
        return then.clone();
    }
}
