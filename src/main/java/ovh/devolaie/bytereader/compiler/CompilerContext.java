package ovh.devolaie.bytereader.compiler;

import ovh.devolaie.bytereader.exception.CompileException;

import java.util.LinkedHashMap;
import java.util.Map;

final class CompilerContext {
    private final Map<String, Integer> nameToSlot = new LinkedHashMap<>();
    private int nextSlot = 0;
    private int repeatDepth = 0;
    private int reverseDepth = 0;

    int assignOrReuse(String name){
        Integer existing = nameToSlot.get(name);

        if(existing != null)
            return existing;

        int slot = nextSlot++;
        nameToSlot.put(name, slot);
        return slot;
    }

    int assignStrict(String name){
        if(nameToSlot.containsKey(name))
            throw new CompileException("duplicate field: '" + name + "'");

        int slot = nextSlot++;
        nameToSlot.put(name, slot);
        return slot;
    }

    int resolveSlot(String name){
        Integer slot = nameToSlot.get(name);

        if(slot == null)
            throw new CompileException("Field '" + name + "' used before definition. Known fields so far: " + nameToSlot.keySet());

        return slot;
    }

    int slotCount(){
        return nextSlot;
    }

    String[] slotNames(){
        String[] names = new String[nextSlot];
        nameToSlot.forEach((n, i) -> names[i] = n);
        return names;
    }

    Map<String, Integer> nameToSlot(){
        return nameToSlot;
    }

    boolean insideRepeat(){
        return repeatDepth > 0;
    }

    void enterRepeat(){
        repeatDepth++;
    }

    void exitRepeat(){
        repeatDepth--;
    }

    boolean insideReverse(){return reverseDepth > 0;}

    void enterReverse(){reverseDepth++;}

    void exitReverse(){reverseDepth--;}
}
