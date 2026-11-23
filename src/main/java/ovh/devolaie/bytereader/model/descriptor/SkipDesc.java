package ovh.devolaie.bytereader.model.descriptor;

public record SkipDesc(String lengthExpr) implements DescNode {
    public SkipDesc{
        if(lengthExpr == null || lengthExpr.isEmpty()){
            throw new IllegalArgumentException("lengthExpr must not be null or empty");
        }
    }
}
