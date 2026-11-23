package ovh.devolaie.bytereader.model.compiled;

public record ReverseNode(ExecutionNode[] body) implements ExecutionNode {
    public ReverseNode{
        if(body == null)
            throw new IllegalArgumentException("body must not be null");
        body = body.clone();
    }

    @Override
    public ExecutionNode[] body(){
        return body.clone();
    }
}
