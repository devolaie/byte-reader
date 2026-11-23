package ovh.devolaie.bytereader.model.compiled;

import java.util.Map;

public record CompiledLayout(
        String name,
        ExecutionNode[] program,
        int slotCount,
        String[] slotNames,
        Map<String, Integer> nameToSlot
) {
    public CompiledLayout{
        if(name == null)
            throw new IllegalArgumentException("name must not be null");
        if(program == null)
            throw new IllegalArgumentException("program must not be null");
        if(slotNames == null)
            throw new IllegalArgumentException("slotNames must not be null");
        if (nameToSlot == null)
            throw new IllegalArgumentException("nameToSlot must not be null");
        if (slotNames.length != slotCount)
            throw new IllegalArgumentException("slotNames.length(" + slotNames.length + ") must equal slotCount (" + slotCount + ")");

        program = program.clone();
        slotNames = slotNames.clone();
        nameToSlot = Map.copyOf(nameToSlot);
    }

    @Override
    public ExecutionNode[] program(){
        return program.clone();
    }

    @Override
    public String[] slotNames(){
        return slotNames.clone();
    }

    public int resolveSlot(String name){
        Integer slot = nameToSlot.get(name);
        if(slot == null)
            throw new IllegalArgumentException("No field named '" + name + "' in layout '" + this.name + "'. " + "Known fields: " + nameToSlot.keySet());
        return slot;
    }

    public CompilerContextView slotContext(){
        return new CompilerContextView(nameToSlot, slotCount);
    }
}
