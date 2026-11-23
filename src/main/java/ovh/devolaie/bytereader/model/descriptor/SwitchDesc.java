package ovh.devolaie.bytereader.model.descriptor;

import java.util.List;
import java.util.Map;

public record SwitchDesc(String name, String expression, Map<String, List<DescNode>> cases, List<DescNode> defaultCase) implements DescNode {
    public SwitchDesc{
        if(name == null || name.isEmpty()) throw new IllegalArgumentException("name must not be null or empty");
        if(expression == null || expression.isEmpty()) throw new IllegalArgumentException("expression must not be null or empty");
        if(cases == null) throw new IllegalArgumentException("cases must not be null");

        // mutability guard
        cases = Map.copyOf(cases);
        defaultCase = defaultCase == null ? null : List.copyOf(defaultCase);
    }
}
