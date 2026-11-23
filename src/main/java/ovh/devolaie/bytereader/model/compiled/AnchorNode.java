package ovh.devolaie.bytereader.model.compiled;

public record AnchorNode(byte[] anchor, ExecutionNode[] then, int maxScan, int statusSlot) implements ExecutionNode {
    public AnchorNode(byte[] anchor, ExecutionNode[] then, int maxScan) {
        this(anchor, then, maxScan, -1);
    }

    public AnchorNode{
        if(anchor == null || anchor.length == 0)
            throw new IllegalArgumentException("anchor must not be null or empty");
        if(then == null)
            throw new IllegalArgumentException("then must not be null");
        if(maxScan <= 0)
            throw new IllegalArgumentException("maxScan must be > 0, was: " + maxScan);
        if(statusSlot < -1)
            throw new IllegalArgumentException("statusSlot must be >= -1, was: " + statusSlot);

        anchor = anchor.clone();
        then = then.clone();
    }

    // mutability guard
    @Override
    public byte[] anchor(){
        return anchor.clone();
    }

    @Override
    public ExecutionNode[] then(){
        return then.clone();
    }
}
