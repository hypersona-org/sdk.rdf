# JSON-LD Support

The SDK provides classes for converting between RDF and JSON-LD, built on top of [Titanium JSON-LD](https://github.com/filip26/titanium-json-ld).

## Converting JSON-LD to RDF

Use [`JsonLdToRdfConverter`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/JsonLdToRdfConverter.java) to parse JSON-LD into an RDF4J model:

```java
JsonLdToRdfConverter converter = new JsonLdToRdfConverter(documentLoader);

// From a JSON string
Model model = converter.toRdf4jModel(jsonLdString);

// From a Jackson TreeNode
Model model = converter.toRdf4jModel(jacksonTreeNode);

// From a JSON string, with each statement shown to a callback before it is kept
Model model = converter.toRdf4jModel(jsonLdString, quad -> budget.count(quad));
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

Only those three datatypes are converted, as the JSON-LD algorithm specifies. `xsd:int`, `xsd:long` and friends
stay value objects, so mint counts as `xsd:integer` literals (for an `@Rdf` setter:
`@Predicate(value = "...", datatype = "http://www.w3.org/2001/XMLSchema#integer")`). Converting back with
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

Custom `DocumentLoader` implementations for controlling how JSON-LD contexts are resolved:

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

Unmapped URIs fail with `LOADING_DOCUMENT_FAILED`; nothing is fetched over the network. In a Quarkus application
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

### ExpandedDocumentFramer

The [`ExpandedDocumentFramer`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/ExpandedDocumentFramer.java) is a performance optimization for framing large documents. It accepts pre-expanded JSON-LD (wrapped in an [`ExpandedDocument`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/ExpandedDocument.java)) and skips the expansion step:

```java
var framer = new ExpandedDocumentFramer();
JsonStructure result = framer.frame(expandedDocument);
```

### FrameBuilder

The [`FrameBuilder`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/FrameBuilder.java) lets you construct JSON-LD frames programmatically instead of loading them from static JSON files.