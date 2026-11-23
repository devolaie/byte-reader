package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.model.descriptor.PrimitiveType;

public record ReadPrimitive(PrimitiveType type, int slot, int flags) implements ExecutionNode {
    public ReadPrimitive{
        if(type == null) throw new IllegalArgumentException("type must not be null");
        if(slot < -1) throw new IllegalArgumentException("slot must be >= -1, was: " + slot);
    }
}
