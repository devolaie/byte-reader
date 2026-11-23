package ovh.devolaie.bytereader.model.descriptor;

import java.util.List;

public record PeekDesc(List<DescNode> body) implements DescNode {
    public PeekDesc{
        if(body == null)
            throw new IllegalArgumentException("body must not be null");
        body = List.copyOf(body);
    }
}
