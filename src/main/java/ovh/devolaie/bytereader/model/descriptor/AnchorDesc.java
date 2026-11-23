package ovh.devolaie.bytereader.model.descriptor;

import java.util.List;

public record AnchorDesc(byte[] anchorBytes, List<DescNode> then, int maxScan, String status) implements DescNode {
    public AnchorDesc(byte[] anchorBytes, List<DescNode> then, int maxScan){
        this(anchorBytes, then, maxScan, null);
    }

    public AnchorDesc{
        if(anchorBytes == null || anchorBytes.length == 0){
            throw new IllegalArgumentException("anchorBytes must not be null or empty");
        }
        if(then == null)
            throw new IllegalArgumentException("then must not be null");
        if(maxScan <= 0)
            throw new IllegalArgumentException("maxScan must be > 0, was " + maxScan);
        anchorBytes = anchorBytes.clone();
        then = List.copyOf(then);
    }

    // mutability guard
    @Override
    public byte[] anchorBytes(){
        return anchorBytes.clone();
    }
}
