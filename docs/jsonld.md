# JSON-LD Support

The SDK provides classes for converting between RDF and JSON-LD, built on top of [Titanium JSON-LD](https://github.com/filip26/titanium-json-ld) 2.

They read and write a document as SDK 4 did on Titanium 1.7: the same statements in the same order, and the same text. [Moving from SDK 4](#moving-from-sdk-4) lists what changed in the API, and the few documents that read differently.

## Converting JSON-LD to RDF

Use [`JsonLdToRdfConverter`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/JsonLdToRdfConverter.java) to parse JSON-LD into an RDF4J model:

```java
JsonLdToRdfConverter converter = new JsonLdToRdfConverter(documentLoader);

// From a JSON string
Model model = converter.toRdf4jModel(jsonLdString);

// From a Jackson TreeNode
Model model = converter.toRdf4jModel(jacksonTreeNode);

// From a JSON string, with each statement shown to a callback before it is kept
Model model = converter.toRdf4jModel(jsonLdString, statement -> budget.count(statement));
```

The callback gets each statement once the document is expanded. Equal values of one property are merged before that; a
statement written in two ways can come twice. Use it to hold a document to a limit of your own: an exception it throws
ends the conversion and reaches the caller unchanged.

## Converting RDF to JSON-LD

Use [`RdfToJsonLdConverter`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/RdfToJsonLdConverter.java) to serialize RDF back to JSON-LD:

```java
RdfToJsonLdConverter converter = new RdfToJsonLdConverter(documentLoader);

// Build a context
Context context = converter.contextBuilder()
    .addContext("https://www.w3.org/2018/credentials/v1")
    .build();

// Convert a ModelWithId
JsonStructure jsonLd = converter.convert(modelWithId, context);

// Convert with a custom frame
JsonStructure jsonLd = converter.convert(model, frame);
```

### Native JSON types

By default typed literals stay JSON-LD value objects, e.g. `"size": {"@value": "47", "@type": "xsd:integer"}`
(after compaction). Pass `useNativeTypes = true` to emit `xsd:integer`, `xsd:double` and `xsd:boolean` literals as
JSON numbers and booleans (the JSON-LD 1.1 `useNativeTypes` flag of the RDF-to-JSON-LD algorithm):

```java
var converter = new RdfToJsonLdConverter(documentLoader, true);
// or derive one from an existing converter
var nativeConverter = converter.withNativeTypes(true);
// -> "size": 47, "public": true, "ratio": 4.5
```

`xsd:int`, `xsd:long` and `xsd:float` become JSON numbers too. No other datatype does. Converting back gives `xsd:integer`
and `xsd:double`, so mint counts as `xsd:integer` literals (for an `@Rdf` setter:
`@Predicate(value = "...", datatype = "http://www.w3.org/2001/XMLSchema#integer")`). A literal that JSON or a Java `long`
or `double` cannot hold stays a value object: an integer beyond 64 bits, a label that is no number, `INF`, `NaN`, and the
booleans `1` and `0`. Converting back with
`JsonLdToRdfConverter` turns JSON integers into `xsd:integer` and JSON doubles into `xsd:double`, so the round trip
is lossless for those datatypes. Keep the term free of `@type` coercion in the context so the compacted value stays
a bare number.

### JSON literals

An `rdf:JSON` literal (JSON-LD 1.1 JSON literals) frames as the JSON it holds, with or without native types, so a
term typed `"@type": "@json"` compacts it to a bare JSON value, such as `"publicKeyJwk": {"kty": "OKP", ...}`.
Without such a term it stays `{"@value": {...}, "@type": "@json"}`. Converting back with `JsonLdToRdfConverter`
gives the `rdf:JSON` literal again, in canonical JSON. For an `@Rdf` setter:
`@Predicate(value = "...", datatype = "http://www.w3.org/1999/02/22-rdf-syntax-ns#JSON")` on a `String` holding the
JSON text (the generator emits this for `hsd:datatype rdf:JSON`).

Context URIs passed to `contextBuilder()` keep their insertion order (later contexts override earlier terms, and
`@protected` terms are checked in that order). Framing still loads that array. The document `@context` is a string
when one URI was added and an array when several were.

To compact with a generated term map and still publish profile IRIs, pass those IRIs separately. One IRI is written
as a string. Two or more are written as an array, in the given order. The term map stays out of the document.

```java
Context context = JsonStructureContext.of(termMap, List.of(
    "https://www.w3.org/ns/cid/v1",
    "https://www.w3.org/ns/lws/v1"));
JsonStructure jsonLd = converter.convert(modelWithId, context);
// {"@context": ["https://www.w3.org/ns/cid/v1", "https://www.w3.org/ns/lws/v1"], ...}
```

A reader that expands the result has to load those IRIs. Register them on the document loader.

## Document Loaders

Implementations of Titanium's `com.apicatalog.jsonld.loader.DocumentLoader` for controlling how JSON-LD contexts are resolved. In a loader of your own, [`JsonLdDocuments`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/JsonLdDocuments.java) reads a stream or a `jakarta.json` structure as the `Document` Titanium asks for:

```java
DocumentLoader loader = (url, options) -> JsonLdDocuments.read(contexts.open(url));
```

### CachingDocumentLoader

[`CachingDocumentLoader`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/CachingDocumentLoader.java) wraps another document loader and caches previously loaded documents in memory:

```java
var loader = new CachingDocumentLoader(innerLoader);
```

### ResourceDocumentLoader

[`ResourceDocumentLoader`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/ResourceDocumentLoader.java) maps context URIs to classpath resources, useful for bundling known contexts with your application:

```java
var loader = ResourceDocumentLoader.fromClasspath("contexts", Map.of(
    URI.create("https://www.w3.org/2018/credentials/v1"), "credentials-v1.jsonld"
));
```

Unmapped URIs fail with a `LoaderException`, and the conversion with `LOADING_DOCUMENT_FAILED`; nothing is fetched over the network. In a Quarkus application
with `rdf-quarkus`, configure the same mapping with `rdf.json-ld-contexts` instead (see
[Quarkus REST Integration](quarkus-rest.md#bundled-json-ld-contexts)).

### WhitelistDocumentLoader

[`WhitelistDocumentLoader`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/WhitelistDocumentLoader.java) restricts the set of allowed URIs by pattern. Throws `DisallowedContextException` for URIs that don't match:

```java
var loader = new WhitelistDocumentLoader(innerLoader, List.of(
    Pattern.compile("https://www\\.w3\\.org/.*"),
    Pattern.compile("https://w3id\\.org/.*")
));
```

### VerboseErrorDocumentLoader

[`VerboseErrorDocumentLoader`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/VerboseErrorDocumentLoader.java) wraps another loader and provides detailed error messages when loading fails.

## Framing

### FrameBuilder

The [`FrameBuilder`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/FrameBuilder.java) lets you construct JSON-LD frames programmatically instead of loading them from static JSON files.

## Moving from SDK 4

SDK 5 moves to Titanium JSON-LD 2. A document that is stored reads and writes as it did, apart from the differences below; code that calls Titanium's types has to change.

| SDK 4 | SDK 5 |
| --- | --- |
| `converter.convert(RdfDataset, id, context)`, `converter.expanded(RdfDataset)` | The same methods take an RDF4J `Model` |
| `RdfUtils.fromModel(model)`, `RdfUtils.toModel(dataset)` | Gone. Pass the `Model` itself |
| `toRdf4jModel(json, Consumer<RdfQuad>)` | `Consumer<Statement>`, the RDF4J statement |
| A `DocumentLoader` that throws `JsonLdError` and answers a `JsonDocument` | It throws `LoaderException` and answers a `Document`; make one with `JsonLdDocuments` |
| `JsonDocument.of(...)` for Titanium's own `JsonLd` methods | `JsonLdDocuments.of(...)` or `read(...)`, and `JsonLdDocuments.toJson(...)` for the answer |
| `@context` after the properties in what `JsonLd.compact` and `JsonLd.frame` answer | Titanium 2 writes it first. `JsonLdDocuments.withContextLast(...)` keeps the text of a stored document as it was; `RdfToJsonLdConverter` does it already |
| `ExpandedDocument`, `ExpandedDocumentFramer` | Gone. Titanium 2 has `com.apicatalog.jsonld.processor.Framer` |
| `NumberFormatException` from a converter with native types | The literal stays a typed value object |
| `JsonLdError` as the cause of the SDK's `JsonLdException` | Titanium's `com.apicatalog.jsonld.JsonLdException`, with the same error codes |

One kind of well-formed document reads differently: one with an `@index`, `@id` or `@type` map together with a context that ends with its node, which is the `@context` of a type or one with `"@propagate": false`. When the node is in the map, or has the map, Titanium 2.0.1 also uses those terms in the nodes further inside:

```json
{
  "@context": {
    "rooms": { "@id": "https://e/rooms", "@container": "@index" },
    "House": {
      "@id": "https://e/House",
      "@context": { "street": "https://e/street", "address": "https://e/address" }
    }
  },
  "rooms": { "one": { "@type": "House", "address": { "street": "Main" } } }
}
```

The address has no type of its own, so `street` has no meaning there and SDK 4 left it out. SDK 5 reads `https://e/street "Main"`. In the same places the type's `@type` coercion also reaches a value written as `{"@list": "x"}` or `{"@set": "x"}`. The contexts this SDK generates have no such map (`JsonLdToRdfEquivalenceTest.keepsTheTermsOfATypeOneLevelTooDeepInAMap`).

Titanium 2.0.1 also reads a few malformed documents in another way than 1.7. `JsonLdToRdfEquivalenceTest` holds each of them:

| Document | SDK 4 | SDK 5 |
| --- | --- | --- |
| A single `@type` that stands for no type: it looks like a keyword (`"@type": "@foo"`), or its term is `null` in the context | Read, without the type | Refused; as the value of a property, left out |
| A set without a value: `{"@set": null}`, `{"@set": {"@value": null}}` | Nothing | An empty node |
| A name whose term is `null` in the context, as an `@id` or as a key in an `@id` map | Nothing | Refused |
| `{"@list": null}` or `{"@graph": {}}` in a node whose `@id` looks like a keyword | Nothing | Refused |
| Types of one node in more than one place, such as its `@type` and a `@nest` | In the order written | The same types, in any order, so unnamed nodes can also get each other's labels |

An array around the type or the value (`"@type": ["@foo"]`, `{"@set": [null]}`) reads as before. Some documents that made 1.7 throw a `NullPointerException` or an `IllegalStateException` are now read, or refused with a `JsonLdException`.

Titanium 2.0.1 can also lose a value where it compacts or frames. Check what you write when the context is not your own:

- A language map in a context that has another name for `@value`: each text becomes `null`. 1.7 ended in an error.
- An index map with an item that also is a list: an `UnsupportedOperationException` or a `ClassCastException`, which `RdfToJsonLdConverter` turns into a `JsonLdException`. 1.7 left the other items out.
- An `@json` value that is an array of one item loses its array, as it did in 1.7.

Since 5.0.1 a number in an `@json` value keeps all its digits. SDK 4 and 5.0.0 kept one digit of a negative number and of a very large one, and one or none of a very small one, so `-33.8688` was read as `-3e01` and `1.5E-9` as `0`. The literal follows RFC 8785 but for two numbers: one with more digits than 64 bits hold keeps them all (`9007199254740993` stays what it is), and one from 0.0000001 up to 0.000001 is written out, where the RFC has `1e-7`. A positive number that was read right before has the same text (`JsonTextTest`); a negative one of one digit was right too, but `-4e00` is now `-4`.

The text can differ in two places while it means the same: the keys inside an `@json` value can come in another order, and a framed node with a `@graph` has its `@id` first, sometimes where SDK 4 wrote none.
