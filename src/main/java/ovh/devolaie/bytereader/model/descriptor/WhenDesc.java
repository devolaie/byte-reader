package ovh.devolaie.bytereader.model.descriptor;

import java.util.List;

public record WhenDesc(String conditionExpr, List<DescNode> then) implements DescNode {
    public WhenDesc{
        if(conditionExpr == null || conditionExpr.isEmpty())
            throw new IllegalArgumentException("conditionExpr must not be null or empty");
        if(then == null)
            throw new IllegalArgumentException("then must not be null");
        then = List.copyOf(then);
    }
}
