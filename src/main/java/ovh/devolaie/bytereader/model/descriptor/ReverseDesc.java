package ovh.devolaie.bytereader.model.descriptor;

import java.util.List;

public record ReverseDesc(List<DescNode> body) implements DescNode {
    public ReverseDesc{
        if(body == null)
            throw new IllegalArgumentException("body must not be null");
        body = List.copyOf(body);
    }
}
