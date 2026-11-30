# byte-reader

> **Work in progress.**
> 
> This code was extracted from a personal project and is being turned into a standalone library.
> The API and internals are unstable and expected to change as cleanup progresses.
> See the [TODO](#todo) list below for planned work.

A small Java library for parsing binary data from a declarative description.
You describe the layout in JSON using:
- fixed-width integers
- varints
- strings
- raw bytes

as well as control flow such as:
- `switch`
- `repeat`
- `when`
- `peek`
- `reverse`
- pattern `anchor`

The library compiles the description into a compact program. Running that program over a `byte[]`
fills an array of named slots with the decoded values.

Lengths, counts and conditions are written in a small integer expression language
(`n * 2`, `flags & 0x0f`, `x == 3 && len > 0`)
that can refer to fields read earlier.

## Usage
```json
{
  "sample": [
    {"type": "varint", "name": "length"},
    {"type": "u16",    "name": "tag"},
    {"type": "bytes",  "name": "data", "length": "length - 2"}
  ]
}
```

```java
Map<String, List<DescNode>> descs = DescriptorParser.parseFile(path);
CompiledLayout layout = LayoutCompiler.compile("sample", descs.get("sample"));
ParseResult result = ByteParser.parse(layout, bytes);

long length = result.slots()[layout.resolveSlot("length")];
```

## Building
Requires Java 26 and Maven.
```shell
mvn test
```

## TODO
**Known bugs**
- [ ] `parseOrNull` discards the failure reason
- [x] Tokenizer skips only a single whitespace between tokens
- [x] `switch` reserves a slot for its `name` field, but never writes the discriminant value into it
- [x] `TokenType.TILDE` is declared but `~` is never tokenized and the bitwise-NOT operator is missing
- [x] `U64_BE` is not implemented

**Cleanup**
- [ ] Change `ExprEval` access modifiers
- [ ] Regroup test cases by feature
- [ ] Make repeat count limit configurable
- [ ] Make anchor `maxScan` a required descriptor field (currently defaults to 64)
- [ ] Clear exception hierarchy to be more intuitive

**API**
- [ ] Public API layer over the internals

**Documentation**
- [ ] Code documentation
- [ ] Descriptor format reference - node types and their fields
- [ ] Expression grammar and operator precedence table
