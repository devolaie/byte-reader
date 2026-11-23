package ovh.devolaie.bytereader.model.descriptor;

public record BytesDesc(String lengthExpr, String name) implements DescNode{
    public BytesDesc{
        if(lengthExpr == null || lengthExpr.isEmpty())
            throw new IllegalArgumentException("lengthExpr must not be null or empty");
    }
}
