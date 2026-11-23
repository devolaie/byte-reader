package ovh.devolaie.bytereader.compiler;

import ovh.devolaie.bytereader.exception.CompileException;
import ovh.devolaie.bytereader.model.ast.BinOp;
import ovh.devolaie.bytereader.model.ast.compiled.*;
import ovh.devolaie.bytereader.model.ast.raw.*;
import ovh.devolaie.bytereader.model.compiled.*;
import ovh.devolaie.bytereader.model.descriptor.*;
import ovh.devolaie.bytereader.utility.ExprEval;

import java.util.*;

public final class LayoutCompiler {
    private LayoutCompiler(){}

    public static CompiledLayout compile(String name, List<DescNode> nodes){
        if(name == null)
            throw new IllegalArgumentException("name must not be null");
        if(nodes == null)
            throw new IllegalArgumentException("nodes must not be null");

        CompilerContext ctx = new CompilerContext();
        ExecutionNode[] program = compileAll(nodes, ctx);

        return new CompiledLayout(
                name,
                program,
                ctx.slotCount(),
                ctx.slotNames(),
                ctx.nameToSlot()
        );
    }

    public static CompiledExpr compileExpr(String text, CompilerContextView ctx){
        if(text == null)
            throw new IllegalArgumentException("text must not be null");
        if(ctx == null)
            throw new IllegalArgumentException("ctx must not be null");

        ExprNode raw = ExprParser.parse(Tokenizer.tokenize(text));

        return resolveRefs(raw, ctx::resolveSlot);
    }

    private static ExecutionNode[] compileAll(List<DescNode> nodes, CompilerContext ctx){
        ExecutionNode[] out = new ExecutionNode[nodes.size()];

        for(int i = 0; i < nodes.size(); i++){
            out[i] = compile(nodes.get(i), ctx);
        }

        return out;
    }

    private static ExecutionNode compile(DescNode node, CompilerContext ctx){
        return switch(node){
            case PrimitiveDesc(var type, String name) -> {
                int slot = (name != null) ? ctx.assignOrReuse(name) : -1;
                yield new ReadPrimitive(type, slot, 0);
            }
            case SkipDesc(String lengthExpr) -> new SkipNode(compileExprString(lengthExpr, ctx));
            case AnchorDesc(byte[] anchorBytes, List<DescNode> then, int maxScan, String status) -> {
                int statusSlot = (status != null) ? ctx.assignOrReuse(status) : -1;
                ExecutionNode[] compiledThen = compileAll(then, ctx);
                yield new AnchorNode(anchorBytes, compiledThen, maxScan, statusSlot);
            }
            case SwitchDesc(String name, String expr, var cases, var def) -> {
                int switchSlot = ctx.assignOrReuse(name);
                CompiledExpr discriminant = compileExprString(expr, ctx);

                Map<Long, ExecutionNode[]> compiledCases = new LinkedHashMap<>();
                for(Map.Entry<String, List<DescNode>> entry : cases.entrySet()){
                    long key = parseCaseKey(entry.getKey());
                    compiledCases.put(key, compileAll(entry.getValue(), ctx));
                }

                ExecutionNode[] compiledDefault = (def != null) ? compileAll(def, ctx) : new ExecutionNode[0];

                yield new SwitchNode(switchSlot, discriminant, compiledCases, compiledDefault);
            }
            case RepeatDesc(String countExpr, List<String> collectFields, List<DescNode> body) -> {
                if (ctx.insideRepeat())
                    throw new CompileException(
                            "currently nested repeat is not supported: a repeat body cannot contain another repeat, whether directly " +
                                    "or through another parsing node. " +
                                    "This exists to avoid nested arrays in parsing contexts."
                    );

                CompiledExpr count = compileExprString(countExpr, ctx);

                // fields snapshot
                Set<String> fieldsBefore = new HashSet<>(ctx.nameToSlot().keySet());

                ctx.enterRepeat();
                ExecutionNode[] compiledBody;

                try {
                    compiledBody = compileAll(body, ctx);
                } finally {
                    ctx.exitRepeat();
                }

                Set<String> fieldsAfter = ctx.nameToSlot().keySet();
                Set<String> declaredByBody = new HashSet<>(fieldsAfter);
                declaredByBody.removeAll(fieldsBefore);

                if (new HashSet<>(collectFields).size() != collectFields.size())
                    throw new CompileException("repeat'collect' contains duplicate fields: " + collectFields);

                for (String field : collectFields) {
                    if (!declaredByBody.contains(field))
                        throw new CompileException("repeat 'collect' field '" + field + "' is not declared in the body. " +
                                "Fields declared by this body: " + declaredByBody);
                }

                int[] collectSlots = new int[collectFields.size()];
                for (int i = 0; i < collectFields.size(); i++) {
                    collectSlots[i] = ctx.resolveSlot(collectFields.get(i));
                }

                yield new RepeatNode(count, compiledBody, collectSlots);
            }
            case PeekDesc(List<DescNode> body) -> new PeekNode(compileAll(body, ctx));
            case ReverseDesc(List<DescNode> body) -> {
                rejectBackwardIncompatible(body);

                boolean savedReverse = ctx.insideReverse();
                ctx.enterReverse();
                ExecutionNode[] compiledBody;
                try{
                    compiledBody = compileAll(body, ctx);
                } finally {
                    if(!savedReverse) ctx.exitReverse();
                }
                yield new ReverseNode(compiledBody);
            }
            case WhenDesc(String condition, List<DescNode> then) -> {
                CompiledExpr expr = compileExprString(condition, ctx);
                ExecutionNode[] thenNodes = compileAll(then, ctx);
                yield new WhenNode(expr, thenNodes);
            }
            case BytesDesc(String lengthExpr, String name) -> {
                int slot = (name != null) ? ctx.assignOrReuse(name) : -1;
                CompiledExpr length = compileExprString(lengthExpr, ctx);
                yield new ReadBytesNode(length, slot);
            }
        };
    }

    private static CompiledExpr compileExprString(String text, CompilerContext ctx){
        ExprNode raw = ExprParser.parse(Tokenizer.tokenize(text));
        return resolveRefs(raw, ctx::resolveSlot);
    }

    private static CompiledExpr resolveRefs(ExprNode node, SlotResolver resolver){
        return switch(node){
            case RawLiteral(long v) -> new LiteralExpr(v);
            case UnresolvedRef(String name) -> new SlotRef(resolver.resolve(name));
            case RawBinary(var op, var l, var r) -> {
                CompiledExpr left = resolveRefs(l, resolver);
                CompiledExpr right = resolveRefs(r, resolver);
                yield foldIfPossible(op, left, right);
            }
            case RawUnary(var op, var e) -> new UnaryExpr(op, resolveRefs(e, resolver));
        };
    }

    private static CompiledExpr foldIfPossible(BinOp op, CompiledExpr left, CompiledExpr right){
        if(left instanceof LiteralExpr(long lv) && right instanceof LiteralExpr(long rv))
            return new LiteralExpr(ExprEval.applyBinary(op, lv, rv));

        return new BinaryExpr(op, left, right);
    }

    @FunctionalInterface
    private interface SlotResolver{
        int resolve(String name);
    }

    private static long parseCaseKey(String key){
        try{
            return Long.parseLong(key);
        } catch (NumberFormatException e){
            throw new CompileException("switch case key must be an integer, was: '" + key + "'", e);
        }
    }

    private static void rejectBackwardIncompatible(List<DescNode> nodes){
        for (DescNode node : nodes) {
            switch (node) {
                case PrimitiveDesc(var type, var name) -> {
                    if (type == PrimitiveType.STRING_UTF8 || type == PrimitiveType.STRING_UTF16LE)
                        throw new CompileException("string primitives are not allowed inside a reverse body");
                }
                case AnchorDesc(var a, var b, var c, var d) ->
                        throw new CompileException("anchors are not allowed inside a reverse body");
                case PeekDesc(var body) -> rejectBackwardIncompatible(body);
                case ReverseDesc(var body) -> rejectBackwardIncompatible(body);
                case WhenDesc(var cond, var then) -> rejectBackwardIncompatible(then);
                case SwitchDesc(var a, var b, var cases, var def) -> {
                    for (var branch : cases.values()) rejectBackwardIncompatible(branch);
                    if (def != null) rejectBackwardIncompatible(def);
                }
                case RepeatDesc(var a, var b, var body) -> rejectBackwardIncompatible(body);
                case SkipDesc ignored -> {}
                case BytesDesc ignored -> {}
            }
        }
    }
}
