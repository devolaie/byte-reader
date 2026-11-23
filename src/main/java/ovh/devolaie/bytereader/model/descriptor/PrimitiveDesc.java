package ovh.devolaie.bytereader.model.descriptor;

public record PrimitiveDesc(PrimitiveType type, String name) implements DescNode {
    public PrimitiveDesc{
        if(type == null) throw new IllegalArgumentException("type must not be null");
    }
}
