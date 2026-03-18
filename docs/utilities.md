# Utilities

## RdfUtils

[`RdfUtils`](../rdf/src/main/java/org/hypersona/sdk/rdf/utils/RdfUtils.java) provides static utility methods for working with RDF4J models:

| Method | Description |
|--------|-------------|
| `toModel(RdfDataset)` | Converts a Titanium JSON-LD `RdfDataset` to an RDF4J `Model` |
| `fromModel(Model)` | Converts an RDF4J `Model` to a Titanium JSON-LD `RdfDataset` |
| `clone(Model)` | Deep-copies a model |
| `addStatement(Model, subject, predicate, object)` | Adds statements with support for `String`, `OffsetDateTime`, and URI objects |

## RDF Contexts

The [`Rdf`](../rdf/src/main/java/org/hypersona/sdk/rdf/context/Rdf.java) class provides standard RDF context URIs as constants:

```java
Rdf.TYPE  // "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
```

## Exceptions

| Exception | Description |
|-----------|-------------|
| `InvalidRdfProxyException` | Thrown by proxy `validate()` when null values or type mismatches are detected |
| `JsonLdException` | Wraps errors during JSON-LD processing |
| `DisallowedContextException` | Thrown by `WhitelistDocumentLoader` for blocked URIs |