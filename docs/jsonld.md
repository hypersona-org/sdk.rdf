# JSON-LD Support

The SDK provides classes for converting between RDF and JSON-LD, built on top of [Titanium JSON-LD](https://github.com/filip26/titanium-json-ld).

## Converting JSON-LD to RDF

Use [`JsonLdConverter`](../rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/JsonLdConverter.java) to parse JSON-LD into an RDF4J model:

```java
JsonLdConverter converter = new JsonLdConverter(documentLoader);

// From a JSON string
Model model = converter.toRdf4jModel(jsonLdString);

// From a Jackson TreeNode
Model model = converter.toRdf4jModel(jacksonTreeNode);
```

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
var loader = new ResourceDocumentLoader(Map.of(
    "https://www.w3.org/2018/credentials/v1", "contexts/credentials-v1.jsonld"
));
```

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