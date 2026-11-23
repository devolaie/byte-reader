package ovh.devolaie.bytereader.model.compiled;

public sealed interface ExecutionNode
    permits ReadPrimitive, SkipNode, AnchorNode, SwitchNode, RepeatNode,
    PeekNode, ReverseNode, WhenNode, ReadBytesNode{
}
