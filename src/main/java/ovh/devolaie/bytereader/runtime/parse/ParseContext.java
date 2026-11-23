package ovh.devolaie.bytereader.runtime.parse;

import ovh.devolaie.bytereader.model.compiled.CompiledLayout;

public class ParseContext {
    final byte[] data;
    final long[] slots;
    final Object[] refSlots;
    int pos;
    boolean reverseMode;

    ParseContext(byte[] data, CompiledLayout def){
        this.data = data;
        this.slots = new long[def.slotCount()];
        this.refSlots = new Object[def.slotCount()];
        this.pos = 0;
        this.reverseMode = false;
    }
}
