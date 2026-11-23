package ovh.devolaie.bytereader.model.compiled;

import ovh.devolaie.bytereader.exception.CompileException;

import java.util.Map;

public record CompilerContextView(Map<String, Integer> nameToSlot, int slotCount) {
    public CompilerContextView{
        if(nameToSlot == null)
            throw new IllegalArgumentException("nameToSlot must not be null");
        if(slotCount < 0)
            throw new IllegalArgumentException("slotCount must be >= 0");
        nameToSlot = Map.copyOf(nameToSlot);
    }

    public int resolveSlot(String name){
        Integer slot = nameToSlot.get(name);

        if(slot == null)
            throw new CompileException("Field '" + name + "' not found. Known fields: " + nameToSlot.keySet());

        return slot;
    }

    public Map<String, Integer> nameToSlot(){
        return nameToSlot;
    }

    public int slotCount(){
        return slotCount;
    }
}
