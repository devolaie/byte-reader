package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;

import java.util.Map;

public record SwitchNode(
        int switchSlot,
        CompiledExpr discriminant,
        Map<Long, ExecutionNode[]> cases,
        ExecutionNode[] defaultCase
) implements ExecutionNode {
    public SwitchNode{
        if(discriminant == null)
            throw new IllegalArgumentException("discriminant must not be null");
        if(cases == null)
            throw new IllegalArgumentException("cases must not be null");
        if(defaultCase == null)
            throw new IllegalArgumentException("defaultCase must not be null");

        cases = Map.copyOf(cases);
        defaultCase = defaultCase.clone();
    }

    @Override
    public ExecutionNode[] defaultCase(){
        return defaultCase.clone();
    }
}
