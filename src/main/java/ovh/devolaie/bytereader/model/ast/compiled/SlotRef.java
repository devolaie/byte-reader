package ovh.devolaie.bytereader.model.ast.compiled;

public record SlotRef(int slotIndex) implements CompiledExpr {
    public SlotRef{
        if (slotIndex < 0) {{
            throw new IllegalArgumentException("slotIndex must be >= 0, was " + slotIndex);
        }}
    }
}
