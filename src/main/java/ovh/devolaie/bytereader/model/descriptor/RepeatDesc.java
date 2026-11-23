package ovh.devolaie.bytereader.model.descriptor;

import java.util.List;

public record RepeatDesc(
        String countExpr,
        List<String> collectFields,
        List<DescNode> body
) implements DescNode {
    public RepeatDesc{
        if(countExpr == null || countExpr.isEmpty())
            throw new IllegalArgumentException("countExpr must not be null or empty");
        if(collectFields == null)
            throw new IllegalArgumentException("collectFields must not be null");
        if(body == null)
            throw new IllegalArgumentException("body must not be null");

        collectFields = List.copyOf(collectFields);
        body = List.copyOf(body);
    }
}
