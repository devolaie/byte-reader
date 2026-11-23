package ovh.devolaie.bytereader.model.compiled;

public record PeekNode(ExecutionNode[] body) implements ExecutionNode {
    public PeekNode{
        if(body == null)
            throw new IllegalArgumentException("body must not be null");
        body = body.clone();
    }

    @Override
    public ExecutionNode[] body(){
        return body.clone();
    }
}
