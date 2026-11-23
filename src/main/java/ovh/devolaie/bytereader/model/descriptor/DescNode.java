package ovh.devolaie.bytereader.model.descriptor;

public sealed interface DescNode
    permits PrimitiveDesc, SkipDesc, AnchorDesc, SwitchDesc, RepeatDesc,
    PeekDesc, ReverseDesc, WhenDesc, BytesDesc{
}
