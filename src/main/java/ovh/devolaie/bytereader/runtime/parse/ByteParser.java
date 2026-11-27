package ovh.devolaie.bytereader.runtime.parse;

import ovh.devolaie.bytereader.exception.ByteParseException;
import ovh.devolaie.bytereader.model.ast.compiled.CompiledExpr;
import ovh.devolaie.bytereader.model.compiled.*;
import ovh.devolaie.bytereader.model.descriptor.PrimitiveType;
import ovh.devolaie.bytereader.model.parse.ParseResult;
import ovh.devolaie.bytereader.utility.PrimitiveReader;
import ovh.devolaie.bytereader.utility.ExprEval;

import java.util.Arrays;
import java.util.Map;

public final class ByteParser {
    private ByteParser(){}

    public static ParseResult parse(CompiledLayout def, byte[] bytes){
        if(def == null) throw new IllegalArgumentException("def must not be null");
        if(bytes == null) throw new IllegalArgumentException("bytes must not be null");

        ParseContext ctx = new ParseContext(bytes, def);
        executeAll(ctx, def.program());
        return new ParseResult(ctx.slots, ctx.refSlots);
    }

    public static ParseResult parseOrNull(CompiledLayout def, byte[] bytes){
        try{
            return parse(def, bytes);
        } catch (ByteParseException e){
            // TODO: the failure reason is discarded. Logging was temporarily removed to keep the code free of logging dependency
        }

        return null;
    }

    private static void executeAll(ParseContext ctx, ExecutionNode[] program){
        for(ExecutionNode node : program){
            execute(ctx, node);
        }
    }

    private static void execute(ParseContext ctx, ExecutionNode node){
        switch (node){
            case ReadPrimitive(var type, int slot, int flags) -> executeRead(ctx, type, slot);
            case SkipNode(CompiledExpr count) -> executeSkip(ctx, count);
            case AnchorNode(byte[] anchor, ExecutionNode[] then, int maxScan, int statusSlot) -> executeAnchor(ctx, anchor, then, maxScan, statusSlot);
            case SwitchNode(var switchSlot, var disc, var cases, var def) -> executeSwitch(ctx, switchSlot, disc, cases, def);
            case RepeatNode(var count, var body, var collectSlots) -> executeRepeat(ctx, count, body, collectSlots);
            case PeekNode(ExecutionNode[] body) -> executePeek(ctx, body);
            case ReverseNode(ExecutionNode[] body) -> executeReverse(ctx, body);
            case WhenNode(CompiledExpr condition, ExecutionNode[] then) -> executeWhen(ctx, condition, then);
            case ReadBytesNode(CompiledExpr length, int slot) -> executeReadBytes(ctx, length, slot);
        }
    }

    // ReadPrimitive
    private static void executeRead(ParseContext ctx, PrimitiveType type, int slot){
        if(ctx.reverseMode){
            executeReadBackward(ctx, type, slot);
        } else{
            executeReadForward(ctx, type, slot);
        }
    }

    private static void executeReadForward(ParseContext ctx, PrimitiveType type, int slot){
        switch (type){
            case U8 -> {
                long v = PrimitiveReader.u8(ctx.data, ctx.pos);
                ctx.pos += 1;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U16_LE -> {
                long v = PrimitiveReader.u16le(ctx.data, ctx.pos);
                ctx.pos += 2;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U16_BE -> {
                long v = PrimitiveReader.u16be(ctx.data, ctx.pos);
                ctx.pos += 2;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U24_LE -> {
                long v = PrimitiveReader.u24le(ctx.data, ctx.pos);
                ctx.pos += 3;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U24_BE -> {
                long v = PrimitiveReader.u24be(ctx.data, ctx.pos);
                ctx.pos += 3;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U32_LE -> {
                long v = PrimitiveReader.u32le(ctx.data, ctx.pos);
                ctx.pos += 4;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U32_BE -> {
                long v = PrimitiveReader.u32be(ctx.data, ctx.pos);
                ctx.pos += 4;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U64_LE -> {
                long v = PrimitiveReader.u64le(ctx.data, ctx.pos);
                ctx.pos += 8;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U64_BE -> {
                long v = PrimitiveReader.u64be(ctx.data, ctx.pos);
                ctx.pos += 8;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case VARINT -> {
                var r = PrimitiveReader.varint(ctx.data, ctx.pos);
                ctx.pos += r.bytesConsumed();
                if(slot >= 0) ctx.slots[slot] = r.value();
            }
            case STRING_UTF8 -> {
                var r = PrimitiveReader.stringUtf8(ctx.data, ctx.pos);
                ctx.pos += r.bytesConsumed();
                if(slot >= 0) ctx.refSlots[slot] = r.value();
            }
            case STRING_UTF16LE -> {
                var r = PrimitiveReader.stringUtf16le(ctx.data, ctx.pos);
                ctx.pos += r.bytesConsumed();
                if(slot >= 0) ctx.refSlots[slot] = r.value();
            }
        }
    }

    private static void executeReadBackward(ParseContext ctx, PrimitiveType type, int slot){
        switch (type){
            case U8 -> {
                long v = PrimitiveReader.u8(ctx.data, ctx.pos - 1);
                ctx.pos -= 1;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U16_LE -> {
                long v = PrimitiveReader.u16le(ctx.data, ctx.pos - 2);
                ctx.pos -= 2;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U16_BE -> {
                long v = PrimitiveReader.u16be(ctx.data, ctx.pos - 2);
                ctx.pos -= 2;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U24_LE -> {
                long v = PrimitiveReader.u24le(ctx.data, ctx.pos - 3);
                ctx.pos -= 3;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U24_BE -> {
                long v = PrimitiveReader.u24be(ctx.data, ctx.pos - 3);
                ctx.pos -= 3;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U32_LE -> {
                long v = PrimitiveReader.u32le(ctx.data, ctx.pos - 4);
                ctx.pos -= 4;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U32_BE -> {
                long v = PrimitiveReader.u32be(ctx.data, ctx.pos - 4);
                ctx.pos -= 4;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U64_LE -> {
                long v = PrimitiveReader.u64le(ctx.data, ctx.pos - 8);
                ctx.pos -= 8;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case U64_BE -> {
                long v = PrimitiveReader.u64be(ctx.data, ctx.pos - 8);
                ctx.pos -= 8;
                if(slot >= 0) ctx.slots[slot] = v;
            }
            case VARINT -> {
                var r = PrimitiveReader.varintBack(ctx.data, ctx.pos);
                ctx.pos -= r.bytesConsumed();
                if(slot >= 0) ctx.slots[slot] = r.value();
            }
            case STRING_UTF8, STRING_UTF16LE ->
                    throw new ByteParseException("string read in reverse mode is not allowed");
        }
    }

    // SkipNode
    private static void executeSkip(ParseContext ctx, CompiledExpr count){
        long n = ExprEval.eval(count, ctx.slots);
        if(n < 0)
            throw new ByteParseException("skip count is negative: " + n);

        long newPos = ctx.reverseMode ? (long) ctx.pos - n : (long) ctx.pos + n;

        if(newPos < 0 || newPos > ctx.data.length)
            throw new ByteParseException("skip of " + n + " out of bounds at pos " + ctx.pos);

        ctx.pos = (int) newPos;
    }

    // AnchorNode
    private static void executeAnchor(ParseContext ctx, byte[] anchor, ExecutionNode[] then, int maxScan, int statusSlot){
        int scanStart = ctx.pos;

        // Out-of-bounds check: not even enough room for the pattern.
        if (scanStart + anchor.length > ctx.data.length) {
            if (statusSlot >= 0) {
                ctx.slots[statusSlot] = 0;
                return;
            }
            throw new ByteParseException(
                    "anchor " + hex(anchor) + ": not enough bytes at pos " + scanStart
                            + " (need at least " + anchor.length + ")");
        }

        int scanEnd = Math.min(scanStart + maxScan, ctx.data.length);
        int searchFrom = scanStart;

        while (searchFrom + anchor.length <= scanEnd) {
            int foundAt = indexOf(ctx.data, searchFrom, scanEnd, anchor);
            if (foundAt < 0) break;

            int savedPos = ctx.pos;
            ctx.pos = foundAt + anchor.length;
            try {
                executeAll(ctx, then);
                ctx.pos = savedPos;
                if (statusSlot >= 0) ctx.slots[statusSlot] = 1;
                return;
            } catch (ByteParseException e) {
                ctx.pos = savedPos;
                searchFrom = foundAt + 1;
            }
        }

        if (statusSlot >= 0) {
            ctx.slots[statusSlot] = -1;
            return;
        }
        throw new ByteParseException(
                "anchor " + hex(anchor) + " not found with a successful parse within "
                        + maxScan + " bytes from pos " + scanStart);
    }

    // SwitchNode
    private static void executeSwitch(ParseContext ctx, int switchSlot, CompiledExpr discriminant, Map<Long, ExecutionNode[]> cases, ExecutionNode[] defaultCase){
        long value = ExprEval.eval(discriminant, ctx.slots);

        ctx.slots[switchSlot] = value;

        ExecutionNode[] branch = cases.get(value);
        if(branch == null)
            branch = defaultCase;

        if(branch != null)
            executeAll(ctx, branch);
    }

    // RepeatNode
    private static final long MAX_REPEAT_COUNT = 1_000;

    private static void executeRepeat(ParseContext ctx, CompiledExpr countExpr, ExecutionNode[] body, int[] collectSlots){
        long count = ExprEval.eval(countExpr, ctx.slots);
        if(count < 0)
            throw new ByteParseException("repeat count is negative: " + count);

        if(count > MAX_REPEAT_COUNT)
            throw new ByteParseException("repeat count " + count + " exceeds maximum " + MAX_REPEAT_COUNT);

        // no collection
        if(collectSlots.length == 0){
            for(long i = 0; i < count; i++){
                executeAll(ctx, body);
            }
            return;
        }

        // collection - one accumulator per collect slot
        int n = collectSlots.length;
        long[][] buffers = new long[n][];
        int[] lengths = new int[n];
        for(int i = 0; i < n; i++){
            buffers[i] = new long[Math.max(8, (int) count)];
            lengths[i] = 0;
        }

        for(long i = 0; i < count; i++){
            executeAll(ctx, body);
            for(int j = 0; j < n; j++){
                if(lengths[j] == buffers[j].length)
                    buffers[j] = Arrays.copyOf(buffers[j], buffers[j].length * 2);

                buffers[j][lengths[j]++] = ctx.slots[collectSlots[j]];
            }
        }

        for(int i = 0; i < n; i++){
            ctx.refSlots[collectSlots[i]] = Arrays.copyOf(buffers[i], lengths[i]);
        }
    }

    private static void executePeek(ParseContext ctx, ExecutionNode[] body){
        int savedPos = ctx.pos;
        boolean savedReverse = ctx.reverseMode;
        ctx.reverseMode = false;   // peek always reads forward
        try {
            executeAll(ctx, body);
        } finally {
            ctx.pos = savedPos;
            ctx.reverseMode = savedReverse;
        }
    }

    private static void executeReverse(ParseContext ctx, ExecutionNode[] body){
        boolean savedReverse = ctx.reverseMode;
        ctx.reverseMode = true;
        try {
            executeAll(ctx, body);
        } finally {
            ctx.reverseMode = savedReverse;
        }
    }

    private static void executeWhen(ParseContext ctx, CompiledExpr condition, ExecutionNode[] then){
        long value = ExprEval.eval(condition, ctx.slots);
        if (value != 0) {
            executeAll(ctx, then);
        }
    }

    private static void executeReadBytes(ParseContext ctx, CompiledExpr lengthExpr, int slot){
        long n = ExprEval.eval(lengthExpr, ctx.slots);
        if (n < 0)
            throw new ByteParseException("bytes length is negative: " + n);
        if (n > Integer.MAX_VALUE)
            throw new ByteParseException("bytes length too large: " + n);

        int count = (int) n;

        byte[] bytes = new byte[count];

        if (ctx.reverseMode) {
            int start = ctx.pos - count;
            if (start < 0)
                throw new ByteParseException(
                        "bytes read of " + count + " past start at pos " + ctx.pos);
            System.arraycopy(ctx.data, start, bytes, 0, count);
            ctx.pos -= count;
        } else {
            if (ctx.pos + count > ctx.data.length)
                throw new ByteParseException(
                        "bytes read of " + count + " past end at pos " + ctx.pos);
            System.arraycopy(ctx.data, ctx.pos, bytes, 0, count);
            ctx.pos += count;
        }

        if (slot >= 0)
            ctx.refSlots[slot] = bytes;
    }

    // helpers

    // look for substring
    private static int indexOf(byte[] data, int from, int to, byte[] needle){
        int last = to - needle.length;
        outer:
        for(int i = from; i <= last; i++){
            for(int j = 0; j < needle.length; j++){
                if(data[i + j] != needle[j]) continue outer;
            }
            return i;
        }
        return -1;
    }

    private static String hex(byte[] bytes){
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for(byte b : bytes){
            sb.append(String.format("%02X", b & 0xFF));
        }
        return sb.toString();
    }
}
