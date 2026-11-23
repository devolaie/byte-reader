package ovh.devolaie.bytereader.compiler;

import org.junit.jupiter.api.Test;
import ovh.devolaie.bytereader.exception.CompileException;

import static org.junit.jupiter.api.Assertions.*;

public class CompilerContextTest {
    @Test void assignOrReuseAssignsSequentially() {
        CompilerContext ctx = new CompilerContext();
        assertEquals(0, ctx.assignOrReuse("a"));
        assertEquals(1, ctx.assignOrReuse("b"));
        assertEquals(2, ctx.assignOrReuse("c"));
        assertEquals(3, ctx.slotCount());
    }

    @Test void assignOrReuseReturnsSameSlotForSameName() {
        CompilerContext ctx = new CompilerContext();
        int first = ctx.assignOrReuse("flags");
        int second = ctx.assignOrReuse("flags");
        assertEquals(first, second);
        assertEquals(1, ctx.slotCount());
    }

    @Test void assignStrictThrowsOnDuplicate() {
        CompilerContext ctx = new CompilerContext();
        ctx.assignStrict("x");
        assertThrows(CompileException.class, () -> ctx.assignStrict("x"));
    }

    @Test void resolveSlotReturnsAssignedSlot() {
        CompilerContext ctx = new CompilerContext();
        int s = ctx.assignOrReuse("a");
        assertEquals(s, ctx.resolveSlot("a"));
    }

    @Test void resolveSlotThrowsForUnknownName() {
        CompilerContext ctx = new CompilerContext();
        ctx.assignOrReuse("a");
        assertThrows(CompileException.class, () -> ctx.resolveSlot("b"));
    }

    @Test void slotNamesArrayIsDense() {
        CompilerContext ctx = new CompilerContext();
        ctx.assignOrReuse("a");
        ctx.assignOrReuse("b");
        assertArrayEquals(new String[]{"a", "b"}, ctx.slotNames());
    }
}
