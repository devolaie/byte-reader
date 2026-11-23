package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;

public record RepeatNode(
        CompiledExpr count,
        ExecutionNode[] body,
        int[] collectSlots
) implements ExecutionNode {
    public RepeatNode{
        if(count == null)
            throw new IllegalArgumentException("count must not be null");
        if(body == null)
            throw new IllegalArgumentException("body must not be null");
        if(collectSlots == null)
            throw new IllegalArgumentException("collectSlots must not be null (use empty array for no collection)");

        for(int slot : collectSlots){
            if(slot < 0)
                throw new IllegalArgumentException("collectSlots entries must be >= 0, was: " + slot);
        }

        body = body.clone();
        collectSlots = collectSlots.clone();
    }

    @Override
    public ExecutionNode[] body(){
        return body.clone();
    }

    @Override
    public int[] collectSlots(){
        return collectSlots.clone();
    }
}
