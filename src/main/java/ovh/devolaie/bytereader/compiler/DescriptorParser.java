package ovh.devolaie.bytereader.compiler;

import ovh.devolaie.bytereader.exception.ParseException;
import ovh.devolaie.bytereader.model.descriptor.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DescriptorParser {
    private DescriptorParser(){}

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS, JsonReadFeature.ALLOW_HEXADECIMAL_NUMBERS)
            .build();

    public static Map<String, List<DescNode>> parseFile(Path path){
        JsonNode root;

        try{
            root = MAPPER.readTree(path.toFile());
        } catch (JacksonException e){
            throw new ParseException("failed to read descriptor file: " + path, e);
        }

        if(root == null || !root.isObject()){
            throw new ParseException("descriptor file root must be a JSON object: " + path);
        }

        Map<String, List<DescNode>> result = new LinkedHashMap<>();
        for(Map.Entry<String, JsonNode> entry : root.properties()){
            result.put(entry.getKey(), parseArray(entry.getValue()));
        }

        return result;
    }

    public static Map<String, List<DescNode>> parseFile(InputStream input){
        if(input == null)
            throw new IllegalArgumentException("input stream must not be null");

        JsonNode root;
        try{
            root = MAPPER.readTree(input);
        } catch (JacksonException e){
            throw new ParseException("failed to read descriptor stream", e);
        }

        if(root == null || !root.isObject()){
            throw new ParseException("descriptor file root must be a JSON object: " + "<stream>");
        }

        Map<String, List<DescNode>> result = new LinkedHashMap<>();
        for(Map.Entry<String, JsonNode> entry : root.properties()){
            result.put(entry.getKey(), parseArray(entry.getValue()));
        }

        return result;
    }

    public static List<DescNode> parseArray(JsonNode arrayNode){
        if(arrayNode == null || !arrayNode.isArray()){
            throw new ParseException("expected JSON array, was: " + arrayNode);
        }

        List<DescNode> nodes = new ArrayList<>(arrayNode.size());

        for(JsonNode node : arrayNode){
            nodes.add(parseNode(node));
        }

        return nodes;
    }

    static DescNode parseNode(JsonNode node){
        if(node == null || !node.isObject()){
            throw new ParseException("descriptor node must be a JSON object, was: " + node);
        }

        try{
            JsonNode typeNode = node.get("type");

            if(typeNode == null || !typeNode.isString()){
                throw new ParseException("descriptor node missing 'type' string: " + node);
            }

            String type = typeNode.asString().toLowerCase();

            return switch(type){
                case "u8"               -> primitive(PrimitiveType.U8, node);
                case "u16"              -> primitive(PrimitiveType.U16_LE, node);
                case "u16_le"           -> primitive(PrimitiveType.U16_LE, node);
                case "u16_be"           -> primitive(PrimitiveType.U16_BE, node);
                case "u24"              -> primitive(PrimitiveType.U24_LE, node);
                case "u24_le"           -> primitive(PrimitiveType.U24_LE, node);
                case "u24_be"           -> primitive(PrimitiveType.U24_BE, node);
                case "u32"              -> primitive(PrimitiveType.U32_LE, node);
                case "u32_le"           -> primitive(PrimitiveType.U32_LE, node);
                case "u32_be"           -> primitive(PrimitiveType.U32_BE, node);
                case "u64"              -> primitive(PrimitiveType.U64_LE, node);
                case "u64_le"           -> primitive(PrimitiveType.U64_LE, node);
                case "u64_be"           -> primitive(PrimitiveType.U64_BE, node);
                case "varint"           -> primitive(PrimitiveType.VARINT, node);
                case "string_utf8"      -> primitive(PrimitiveType.STRING_UTF8, node);
                case "string_utf16le"   -> primitive(PrimitiveType.STRING_UTF16LE, node);
                case "skip"             -> parseSkip(node);
                case "anchor"           -> parseAnchor(node);
                case "switch"           -> parseSwitch(node);
                case "repeat"           -> parseRepeat(node);
                case "peek"             -> parsePeek(node);
                case "reverse"          -> parseReverse(node);
                case "when"             -> parseWhen(node);
                case "bytes"            -> parseBytes(node);
                default                 -> throw new ParseException("unknown descriptor type: '" + type + "'");
            };
        } catch(IllegalArgumentException e){
            throw new ParseException("invalid descriptor node: " + node + " - " + e.getMessage(), e);
        }
    }

    private static PrimitiveDesc primitive(PrimitiveType type, JsonNode node){
        return new PrimitiveDesc(type, nameOf(node));
    }

    private static SkipDesc parseSkip(JsonNode node){
        JsonNode length = node.get("length");
        JsonNode expr = node.get("expr");
        JsonNode chosen = length != null ? length : expr;

        if(chosen == null || !chosen.isString())
            throw new ParseException("skip node requires 'length' or 'expr' string: " + node);

        String text = chosen.asString();
        if(text.isEmpty())
            throw new ParseException("skip 'length' / 'expr' must not be empty: " + node);

        return new SkipDesc(text);
    }

    private static AnchorDesc parseAnchor(JsonNode node){
        JsonNode bytesNode = node.get("bytes");

        if(bytesNode == null || !bytesNode.isArray())
            throw new ParseException("anchor node requires 'bytes' array: " + node);

        if(bytesNode.isEmpty())
            throw new ParseException("anchor 'bytes' must not be empty: " + node);

        byte[] anchorBytes = parseByteArray(bytesNode);

        JsonNode thenNode = node.get("then");

        if(thenNode == null)
            throw new ParseException("anchor node requires 'then' child: " + node);

        if(!thenNode.isArray())
            throw new ParseException("anchor 'then' must be an array of nodes: " + node);

        List<DescNode> then = parseArray(thenNode);

        int maxScan = node.has("maxScan") ? node.get("maxScan").asInt() : 64;
        if(maxScan <= 0)
            throw new ParseException("anchor 'maxScan' must be > 0, was: " + maxScan + ": " + node);

        // reuse name - before wasn't named
        String status = anchorStatusName(node);

        return new AnchorDesc(anchorBytes, then, maxScan, status);
    }

    private static SwitchDesc parseSwitch(JsonNode node){
        String name = requireText(node, "name");
        String expr = requireText(node, "expression");

        JsonNode casesNode = node.get("cases");

        if(casesNode == null || !casesNode.isObject())
                throw new ParseException("switch node requires 'cases' object: " + node);

        Map<String, List<DescNode>> cases = new LinkedHashMap<>();
        List<DescNode> defaultCase = null;

        for(Map.Entry<String, JsonNode> entry : casesNode.properties()){
            if("default".equals(entry.getKey())){
                defaultCase = parseArray(entry.getValue());
            } else {
                cases.put(entry.getKey(), parseArray(entry.getValue()));
            }
        }

        return new SwitchDesc(name, expr, cases, defaultCase);
    }

    private static RepeatDesc parseRepeat(JsonNode node){
        String countExpr = requireText(node, "count");

        JsonNode bodyNode = node.get("body");

        if(bodyNode == null)
            throw new ParseException("repeat node requires 'body': " + node);

        if(!bodyNode.isArray())
            throw new ParseException("repeat 'body' must be an array of nodes: " + node);

        List<DescNode> body = parseArray(bodyNode);

        List<String> collectFields = parseCollectFields(node);

        return new RepeatDesc(countExpr, collectFields, body);
    }

    private static PeekDesc parsePeek(JsonNode node){
        JsonNode bodyNode = node.get("body");

        if(bodyNode == null)
            throw new ParseException("peek node requires 'body': " + node);

        if(!bodyNode.isArray())
            throw new ParseException("peek 'body' must be an array of nodes: " + node);

        return new PeekDesc(parseArray(bodyNode));
    }

    private static ReverseDesc parseReverse(JsonNode node){
        JsonNode bodyNode = node.get("body");

        if(bodyNode == null)
            throw new ParseException("reverse node requires 'body': " + node);

        if(!bodyNode.isArray())
            throw new ParseException("reverse 'body' must be an array of nodes: " + node);

        return new ReverseDesc(parseArray(bodyNode));
    }

    private static WhenDesc parseWhen(JsonNode node){
        String condition = requireText(node, "if");
        JsonNode thenNode = node.get("then");

        if(thenNode == null)
            throw new ParseException("when node requires 'then': " + node);

        if(!thenNode.isArray())
            throw new ParseException("when 'then' must be an array of nodes: " + node);

        return new WhenDesc(condition, parseArray(thenNode));
    }

    private static BytesDesc parseBytes(JsonNode node){
        String lengthExpr = requireText(node, "length");
        return new BytesDesc(lengthExpr, nameOf(node));
    }

    private static List<String> parseCollectFields(JsonNode node){
        JsonNode collectNode = node.get("collect");

        if(collectNode == null || collectNode.isNull())
            return List.of();

        if(collectNode.isString()){
            String name = collectNode.asString();

            if(name.isEmpty())
                throw new ParseException("repeat 'collect' must not be an empty string: " + node);

            return List.of(name);
        }

        if(collectNode.isArray()){
            List<String> out = new ArrayList<>(collectNode.size());

            for(JsonNode element : collectNode){
                if(!element.isString())
                    throw new ParseException("repeat 'collect' entries must be strings: " + node);

                String name = element.asString();
                if(name.isEmpty())
                    throw new ParseException("repeat 'collect' entries must not be empty: " + node);

                out.add(name);
            }
            return List.copyOf(out);
        }

        throw new ParseException("repeat 'collect' must be a string or array of strings: " + node);
    }

    private static String nameOf(JsonNode node){
        JsonNode n = node.get("name");
        return (n != null && n.isString()) ? n.asString() : null;
    }

    private static String requireText(JsonNode node, String field){
        JsonNode n = node.get(field);
        if(n == null || !n.isString())
            throw new ParseException("node requires string field '" + field + "': " + node);

        String text = n.asString();
        if(text.isEmpty())
            throw new ParseException("node field '" + field + "' must not be empty: " + node);

        return text;
    }

    private static byte[] parseByteArray(JsonNode arrayNode){
        byte[] bytes = new byte[arrayNode.size()];

        for(int i = 0; i < bytes.length; i++){
            JsonNode element = arrayNode.get(i);

            if(!element.isInt())
                throw new ParseException("anchor 'bytes' must be integers, was: " + element);

            int v = element.asInt();

            if(v < -128 || v > 255)
                throw new ParseException("anchor byte out of range (-128..255): " + v);

            bytes[i] = (byte) v;
        }

        return bytes;
    }

    private static String anchorStatusName(JsonNode node){
        JsonNode n = node.get("name");
        if (n == null || n.isNull())
            return null;
        if (!n.isString())
            throw new ParseException("anchor 'name' must be a string, was: " + n);
        String s = n.asString();
        return s.isEmpty() ? null : s;   // empty string means no status slot
    }
}
