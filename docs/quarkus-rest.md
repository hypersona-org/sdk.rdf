# Quarkus REST Integration

The [`quarkus-rest`](../quarkus-rest/) module provides JAX-RS `MessageBodyReader` and `MessageBodyWriter` implementations that allow `@Rdf` proxy interfaces to be used directly as Quarkus REST request and response body types, with content negotiation across multiple RDF serialization formats.

## Supported Media Types

| Media Type | Format | Constant |
|---|---|---|
| `application/ld+json` | JSON-LD | [`RdfMediaTypes.APPLICATION_LD_JSON`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMediaTypes.java) |
| `text/turtle` | Turtle | [`RdfMediaTypes.TEXT_TURTLE`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMediaTypes.java) |
| `application/n-quads` | NQuads | [`RdfMediaTypes.APPLICATION_N_QUADS`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMediaTypes.java) |
| `application/rdf+xml` | RDF/XML | [`RdfMediaTypes.APPLICATION_RDF_XML`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMediaTypes.java) |

Additional media types can be treated as JSON-LD via configuration — see [JSON-LD Media Type Aliases](#json-ld-media-type-aliases) below.

## Usage

### Define an `@Rdf` Proxy Interface

```java
@Rdf
@JsonLdContext("https://schema.org/")
public interface Person extends RdfProxyAware {

    @Id
    URI getId();

    @Predicate("https://schema.org/name")
    String getName();

    @Predicate("https://schema.org/email")
    Optional<String> getEmail();

    @RdfProxy
    RdfProxy getProxy();
}
```

The `@JsonLdContext` annotation specifies which JSON-LD context URI(s) to use when serializing to `application/ld+json`. Multiple contexts are supported:

```java
@Rdf
@JsonLdContext({"https://www.w3.org/2018/credentials/v1", "https://schema.org/"})
public interface VerifiableCredential extends RdfProxyAware { ... }
```

### Use in a Quarkus REST Endpoint

```java
@Path("/persons")
public class PersonResource {

    @GET
    @Path("/{id}")
    @Produces({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_LD_JSON,
               RdfMediaTypes.APPLICATION_N_QUADS, RdfMediaTypes.APPLICATION_RDF_XML})
    public Person get(@PathParam("id") String id) {
        // Build or fetch the model, then return a proxy
        var proxy = new RdfProxy(model, idResource);
        return proxy.as(Person.class);
    }

    @POST
    @Consumes({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_LD_JSON,
               RdfMediaTypes.APPLICATION_N_QUADS, RdfMediaTypes.APPLICATION_RDF_XML})
    public Response create(Person person) {
        // Person proxy is deserialized automatically from the request body
        String name = person.getName();
        // ...
    }
}
```

The client controls the format via HTTP content negotiation headers:
- **Request**: `Content-Type: text/turtle` sends Turtle in the body
- **Response**: `Accept: application/ld+json` requests JSON-LD output

## How It Works

### Deserialization (Reading)

[`RdfMessageBodyReader`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMessageBodyReader.java) handles incoming requests:

1. Checks if the target type is an `@Rdf`-annotated interface
2. Parses the request body into an RDF4J `Model` using the appropriate parser (RDF4J Rio for Turtle/NQuads/RDF-XML, `JsonLdConverter` for JSON-LD)
3. Resolves the root subject — if the `@Rdf` interface has a `@Type` annotation, it finds the subject with that `rdf:type`; otherwise falls back to the first IRI subject
4. Creates a read-only proxy via `new RdfProxy(model, subject).as(targetClass)`

### Serialization (Writing)

[`RdfMessageBodyWriter`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMessageBodyWriter.java) handles outgoing responses:

1. Checks if the response object is a proxy with an `@Rdf`-annotated interface
2. Extracts the backing `RdfProxy` via `RdfProxyAware.getProxy()` or `RdfProxy.fromProxy()`
3. Serializes the model using the appropriate writer (RDF4J Rio or `RdfToJsonLdConverter`)
4. For JSON-LD, resolves context URIs from the `@JsonLdContext` annotation (or the CDI override), and frames with a
   `JsonLdFrameResolver` frame when one is provided

### Root Subject Resolution

When deserializing, the reader must determine which subject in the parsed model is the "root" entity to bind the proxy to. The resolution strategy in [`RdfProxy.resolveRootSubject()`](../rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxy.java) is:

1. If the target `@Rdf` interface has a `@Type("urn:some:Type")` annotation, find the subject that has `rdf:type urn:some:Type`
2. Otherwise, use the first IRI subject in the model
3. If no IRI subjects exist, use the first blank node subject
4. If no subjects exist at all, an `IllegalArgumentException` is thrown

### JSON-LD Framing

When serializing to JSON-LD, the output is automatically framed using `RdfToJsonLdConverter`. The converter creates a JSON-LD frame based on the root subject and the context URIs (from `@JsonLdContext` or the CDI resolver), producing a compact, human-readable JSON-LD document rather than raw expanded form.

## Configuration names

Every setting of the Quarkus integration starts with `rdf.`. Before 4.5.0 the names started with `quarkus.rdf.`, which Quarkus keeps for its own extensions: it logged each one as an unrecognized key at every start, although this library read it. The old names are still read where the new name is not set, and still give those warnings, so rename them. The old names go in the next major version.

## JSON-LD Media Type Aliases

Some APIs use vendor media types (e.g. `application/lws+json`, `application/json`) that carry JSON-LD content but do not advertise `application/ld+json`. Configure aliases in `application.properties` so the reader and writer treat them as JSON-LD:

```properties
rdf.json-ld-aliases=application/lws+json,application/json
```

When a client sends `Content-Type: application/lws+json` the body is parsed as JSON-LD. When a client sends `Accept: application/lws+json` the response is serialised as JSON-LD and the `Content-Type` header on the wire reflects the negotiated type — the endpoint does not need a `byte[]` workaround.

To make an endpoint default to a vendor type without the client specifying `Accept`, declare it explicitly on the resource method:

```java
@GET
@Path("/{id}")
@Produces("application/lws+json")
public Person get(@PathParam("id") String id) { ... }
```

`RdfMediaTypes.APPLICATION_LWS_JSON` (`application/lws+json`) names the W3C Linked Web Storage type. Like any vendor
type it is JSON-LD only once it is listed in `rdf.json-ld-aliases`.

The writer decides "JSON-LD or not" from `type/subtype` alone, so parameters do not matter:
`application/ld+json; profile="https://www.w3.org/ns/lws/v1"` is written as JSON-LD. The `Content-Type` on the wire is
whatever JAX-RS negotiated (the matching `@Produces` entry, or the type set on the `Response`); the writer never
changes it. To answer a profiled request with a specific type, set it explicitly, e.g.
`Response.ok(listing, RdfMediaTypes.APPLICATION_LWS_JSON_TYPE)`.

## Native JSON Types

JSON-LD output keeps typed literals as value objects by default (`{"@value": "47", "@type": "xsd:integer"}`). Enable
native JSON types to write `xsd:integer`, `xsd:double` and `xsd:boolean` literals as JSON numbers and booleans:

```properties
rdf.json-ld-native-types=true
```

Only those three datatypes are converted (as JSON-LD specifies), so mint counts as `xsd:integer` literals. On an
`@Rdf` setter, use the datatype override (a Java `Integer` otherwise becomes `xsd:int`, and a `long` a plain string):

```java
@Predicate(value = "https://www.w3.org/ns/lws#size", datatype = "http://www.w3.org/2001/XMLSchema#integer")
void setSize(long size);
```

The term must not carry an `@type` coercion in the JSON-LD context, or compaction keeps the value object.

## JSON-LD Context Configuration

### Via Annotation (Default)

Place `@JsonLdContext` on the `@Rdf` interface:

```java
@Rdf
@JsonLdContext("https://www.w3.org/2018/credentials/v1")
public interface VerifiableCredential extends RdfProxyAware { ... }
```

### Via CDI Override

Implement [`JsonLdContextResolver`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/JsonLdContextResolver.java) as a CDI bean to override the annotation at runtime:

```java
@ApplicationScoped
public class CustomContextResolver implements JsonLdContextResolver {

    @Override
    public String[] resolveContext(Class<?> rdfType) {
        if (rdfType == VerifiableCredential.class) {
            return new String[]{"https://custom-context.example.org/v2"};
        }
        return null; // Fall back to @JsonLdContext annotation
    }
}
```

Returning `null` from the resolver falls back to the annotation. This allows selective overrides per type.

## Custom JSON-LD Frames

By default the writer frames JSON-LD with a generated frame: the root `@id` plus the resolved context. Implement
[`JsonLdFrameResolver`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/JsonLdFrameResolver.java) as a
CDI bean to supply your own frame for a type, e.g. to default a property that has no triples:

```java
public interface JsonLdFrameResolver {
    Optional<JsonStructure> resolveFrame(Class<?> rdfType, ModelWithId model, RdfToJsonLdConverter.Context context);
}
```

- It is optional and consulted for JSON-LD media types only (`application/ld+json` and the configured aliases).
- `rdfType` is the entity's `@Rdf` interface, `model` its model and root subject, and `context` the resolved context
  (`@JsonLdContext` or `JsonLdContextResolver`; an empty array when none). Put `context.asJson()` in the frame's
  `@context` to compact with it. Put `context.documentContext()` there when the document should carry the
  profile IRIs. One declared IRI is a string. Several are an array.
- When it returns a frame, the model is framed with `RdfToJsonLdConverter.convert(model, frame)`. Native types still
  follow `rdf.json-ld-native-types`. Returning `Optional.empty()` keeps the generated frame.
- Frame `@default` values are compacted like any value: an empty array survives only for a term with
  `"@container": "@set"` (or `@list`).

## Bundled JSON-LD Contexts

The converters produced by `rdf-quarkus` never fetch contexts over the network. Map each context URL your `@Rdf`
types (or incoming documents) use to a JSON-LD document on the classpath; the reader and the writer both resolve
through this mapping:

```properties
rdf.json-ld-contexts."https\://www.w3.org/ns/lws/v1"=contexts/lws-v1.jsonld
rdf.json-ld-contexts."https\://www.w3.org/ns/cid/v1"=contexts/cid-v1.jsonld
```

In `application.properties` the `:` inside a quoted key must be escaped (`https\://`); otherwise the
properties format ends the key at the colon and the mapping points at a resource that does not exist.

- Keys are quoted because URLs contain dots; values are classpath resource paths (a leading `/` is ignored), e.g.
  `src/main/resources/contexts/lws-v1.jsonld`.
- A configured resource that is not on the classpath, or is not valid JSON, fails at startup (`IllegalStateException`
  naming the key).
- Any URL that is not mapped fails to load (`JsonLdException` while reading or writing). With no mapping at all, no
  context can be loaded, which is the behaviour before this option existed.
- Loaded documents are cached in memory.

To use a different loader, produce your own `JsonLdToRdfConverter`, `RdfToJsonLdConverter` or `RdfBodyHandler`
bean: the `rdf-quarkus` producers are `@DefaultBean`s and step aside.

## Example: LWS Container Listing

A [Linked Web Storage](https://www.w3.org/TR/lws10-core/) container listing (§8.1) served in `application/lws+json`,
`application/ld+json`, `application/json`, Turtle and N-Quads:

```properties
rdf.json-ld-aliases=application/lws+json,application/json
rdf.json-ld-native-types=true
rdf.json-ld-contexts."https\://www.w3.org/ns/lws/v1"=contexts/lws-v1.jsonld
```

```java
@Rdf
@Type(LWS + "Container")
@JsonLdContext("https://www.w3.org/ns/lws/v1")
public interface ContainerListing extends RdfProxyAware {
    @Id String getId();
    @Predicate(value = LWS + "totalItems", datatype = XSD_INTEGER) void setTotalItems(long totalItems);
    @Predicate(LWS + "items") void setItems(List<ContainerItem> items);
}

@Rdf
public interface ContainerItem {
    @Id String getId();
    @Predicate(RDF_TYPE) void setTypes(List<URI> types);
    @Predicate(LWS + "format") void setFormat(String format);
    @Predicate(value = LWS + "size", datatype = XSD_INTEGER) void setSize(long size);
    @Predicate(value = LWS + "modified", datatype = XSD_DATE_TIME) void setModified(Instant modified);
}

var listing = RdfProxy.create(ContainerListing.class, containerUrl); // adds rdf:type lws:Container
listing.setTotalItems(children.size());
listing.setItems(children.stream().map(child -> {
    var item = RdfProxy.create(ContainerItem.class, child.url());
    item.setTypes(child.types());          // e.g. [lws:DataResource, http://example.org/customType]
    item.setFormat(child.mediaType());
    item.setSize(child.size());
    item.setModified(child.modified());
    return item;
}).toList());
return listing;                            // from a method with @Produces({"application/lws+json", ...})
```

With a context that defines `id`/`type` as `@id`/`@type`, the class terms, `items` with `"@container": "@set"`,
`totalItems`/`size` without coercion and `modified` as `xsd:dateTime`, the writer produces:

```json
{"@context": "https://www.w3.org/ns/lws/v1", "id": "https://h/s/1/root/c/", "type": "Container", "totalItems": 2,
 "items": [{"id": "https://h/s/1/root/c/a", "type": "DataResource", "format": "text/plain", "size": 47,
            "modified": "2025-11-24T12:00:00Z"},
           {"id": "https://h/s/1/root/c/b/", "type": ["DataResource", "http://example.org/customType"],
            "format": "application/json", "size": 12, "modified": "2025-11-24T12:00:00Z"}]}
```

A single item stays an array (`@set`). An **empty** container has no `lws:items` triple, so the generated frame
omits `items`. Add a frame resolver that defaults it to `[]`:

```java
@ApplicationScoped
public class ContainerListingFrame implements JsonLdFrameResolver {
    @Override
    public Optional<JsonStructure> resolveFrame(Class<?> rdfType, ModelWithId model, RdfToJsonLdConverter.Context context) {
        if (rdfType != ContainerListing.class) {
            return Optional.empty();
        }
        return Optional.of(Json.createObjectBuilder()
                .add("@context", context.documentContext())       // "https://www.w3.org/ns/lws/v1"
                .add("id", model.getIdResource().stringValue())
                .add("type", "Container")
                .add("items", Json.createObjectBuilder().add("@default", Json.createArrayBuilder()))
                .build());
    }
}
```

That frame is:

```json
{"@context": "https://www.w3.org/ns/lws/v1", "id": "https://h/s/1/root/c/", "type": "Container",
 "items": {"@default": []}}
```

An empty container then gives `{"@context": "https://www.w3.org/ns/lws/v1", "id": "...", "type": "Container", "totalItems": 0, "items": []}`,
and non-empty listings are identical to the generated-frame output above. See
[`ContainerListingWriteReadTest`](../quarkus-rdf/src/test/java/org/hypersona/sdk/rdf/quarkus/ContainerListingWriteReadTest.java).

## Components

| Class | Description |
|---|---|
| [`RdfMessageBodyReader`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMessageBodyReader.java) | JAX-RS `MessageBodyReader` — deserializes RDF content into `@Rdf` proxies |
| [`RdfMessageBodyWriter`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMessageBodyWriter.java) | JAX-RS `MessageBodyWriter` — serializes `@Rdf` proxies into RDF content |
| [`RdfBodyHandler`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfBodyHandler.java) | Core utility for format-agnostic RDF parsing and writing |
| [`RdfMediaTypes`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfMediaTypes.java) | Media type constants, `MediaType` instances, and format conversion for all supported RDF formats |
| [`RdfQuarkusConfig`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfQuarkusConfig.java) | `@ConfigMapping(prefix = "quarkus.rdf")` — exposes `rdf.json-ld-aliases`, `rdf.json-ld-native-types` and `rdf.json-ld-contexts` |
| [`JsonLdContextResolver`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/JsonLdContextResolver.java) | CDI interface for overriding `@JsonLdContext` annotation at runtime |
| [`JsonLdFrameResolver`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/JsonLdFrameResolver.java) | Optional CDI hook supplying a custom JSON-LD frame per `@Rdf` type |
| [`RdfBodyException`](../quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/RdfBodyException.java) | Runtime exception thrown when RDF parsing or writing fails |
