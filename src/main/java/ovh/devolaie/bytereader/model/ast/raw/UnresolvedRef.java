package ovh.devolaie.bytereader.model.ast.raw;

public record UnresolvedRef(String name) implements ExprNode {
    public UnresolvedRef{
        if(name == null || name.isEmpty()){
            throw new IllegalArgumentException("name must not be null or empty");
        }
    }
}
