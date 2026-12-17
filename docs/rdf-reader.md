# RdfProxy

The [`RdfProxy`](../rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxy.java) is the primary class for reading data from an `org.eclipse.rdf4j.model.Model`. It provides high-level access to RDF graphs through queries, sub-model extraction, and annotation-based proxy binding.

## Core API

| Method | Description |
|--------|-------------|
| `getId()` | Returns the IRI identifier of the current resource |
| `getType()` | Returns the RDF type(s) of the resource |
| `hasStatements()` | Checks whether the underlying model contains any data |
| `getQuad(Query)` | Returns a single `Quad` matching the query |
| `getQuads(Query)` | Returns all `Quad`s matching the query |
| `as(Class<T>)` | Binds the proxy to an annotated proxy interface (read-only) |
| `asMutable(Class<T>)` | Binds the proxy to a mutable proxy backed by a cloned model |
| `asOptional(Class<T>)` | Returns an `Optional` proxy, empty if type validation fails |
| `subModelReaderById(String)` | Extracts a sub-model by subject IRI |
| `subModelReaderByPredicate(String)` | Extracts a sub-model by predicate |
| `transform(ModelTransformation)` | Returns a new `RdfProxy` with a transformed model (non-mutating) |
| `fromProxy(Object)` | Static method: extracts the backing `RdfProxy` from a proxy instance |

## Quad

[`Quad`](../rdf/src/main/java/org/hypersona/sdk/rdf/proxy/Quad.java) represents a single RDF statement with convenience methods for reading its content:

- `getSubject()` / `getString()` / `getDateTime()` / `getInt()` / `getBoolean()`
- `getLanguage()` / `getObject()`

## Query

The [`Query`](../rdf/src/main/java/org/hypersona/sdk/rdf/proxy/Query.java) class provides factory methods for constructing queries:

```java
Query.predicate("https://schema.org/name")
Query.predicateAndObjectIri("http://www.w3.org/1999/02/22-rdf-syntax-ns#type", "https://schema.org/Person")
Query.subjectAndPredicate("https://example.org/alice", "https://schema.org/name")
```

## Proxy Binding

The most powerful feature of `RdfProxy` is the ability to bind RDF data to typed Java interfaces using annotations. Call `proxy.as(MyInterface.class)` to create a proxy that maps interface methods to RDF predicates.

### Annotations

| Annotation | Target | Description |
|------------|--------|-------------|
| [`@Rdf`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/Rdf.java) | Interface | Marks an interface as an RDF proxy |
| [`@Id`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/Id.java) | Method | Returns the identifier of the active node (return type: `URI`, `IRI`, `Resource`, or `String`) |
| [`@Predicate`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/Predicate.java) | Method | Specifies the predicate IRI to query the model |
| [`@Type`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/Type.java) | Interface | Validates that the RDF contains a specific type |
| [`@RdfProxy`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/RdfProxy.java) | Method | Returns the underlying `RdfProxy` of the active node |
| [`@JsonLdContext`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/JsonLdContext.java) | Interface | Specifies JSON-LD context URI(s) for serialization (used by the Quarkus REST module) |
| [`@RdfEnum`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/RdfEnum.java) | Enum type | Declares a base IRI namespace; each constant maps to `baseIri + constantName` |
| [`@RdfValue`](../rdf/src/main/java/org/hypersona/sdk/rdf/annotation/RdfValue.java) | Enum constant | Overrides the IRI for a single enum constant |

### Supported Return Types

Methods annotated with `@Predicate` can return:

| Return Type | Description |
|-------------|-------------|
| `String` | Literal string value |
| `Integer` / `int` | Integer value |
| `Boolean` | Boolean value |
| `OffsetDateTime` | Date-time value |
| `IRI` | RDF4J IRI resource value |
| `URI` | `java.net.URI` resource value |
| `Quad` | Raw RDF statement |
| `List<IRI>` | Multiple IRI values |
| `List<URI>` | Multiple `java.net.URI` values |
| `Value` | Any RDF value as RDF4J `Value`: an IRI or a literal of any datatype, returned as it is in the model |
| `List<Value>` | Multiple values of any kind |
| `List<Quad>` | Multiple raw statements |
| `List<String>` | Multiple string values |
| `RdfProxy` | Sub-node proxy (empty if no sub-node exists) |
| `List<RdfProxy>` | Multiple sub-node proxies |
| `@Rdf` interface | Proxy of a sub-node |
| `List<@Rdf interface>` | List of sub-node proxies |
| `@Rdf sealed interface` | Polymorphic proxy dispatched to one of the `permits` members (see [Sealed-Interface Unions](#sealed-interface-unions)) |
| `List<@Rdf sealed interface>` | Multiple polymorphic values, each dispatched independently |
| `@RdfEnum` enum | Enum constant resolved from an RDF IRI |
| `List<@RdfEnum enum>` | Multiple enum constants resolved from RDF IRIs |
| `Optional<T>` | Optional wrapper (non-list types only) |

You may also extend the [`RdfProxyAware`](../rdf/src/main/java/org/hypersona/sdk/rdf/proxy/RdfProxyAware.java) interface to add a `getProxy()` method and treat a proxy abstractly.

### Enum Support

Java enums can be bound to RDF IRIs using `@RdfEnum` and `@RdfValue`. A getter returning such an enum type will resolve the IRI stored in the model to the matching constant.

```java
@RdfEnum("https://schema.org/")
public enum ContactType {
    EmailContact,           // → https://schema.org/EmailContact
    TelephoneContact,       // → https://schema.org/TelephoneContact

    @RdfValue("https://example.org/custom/PostalContact")
    PostalContact           // explicit override
}
```

The mapping is bidirectional and cached per enum type. If two constants resolve to the same IRI, an `IllegalArgumentException` is thrown when the mapping is first built, naming both conflicting constants.

### Example

Given this JSON-LD document:

```json
{
    "@context": [
        "https://www.w3.org/2018/credentials/v1",
        "https://w3id.org/security/suites/ed25519-2020/v1",
        "https://w3id.org/vc-revocation-list-2020/v1"
    ],
    "@id": "urn:uuid:2236a639-28c9-4514-b7d4-b88836833203",
    "issuer": "https://example.org/issuers/1234",
    "type": "VerifiableCredential",
    "credentialStatus": {
        "@id": "https://example.org/issuers/1234/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd#72",
        "type": "RevocationList2020Status",
        "revocationListCredential": "https://example.org/issuers/1234/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd",
        "revocationListIndex": 72
    }
}
```

Define proxy interfaces:

```java
@Rdf
public interface VerifiableCredential {

    void validate();

    @Id
    URI getId();

    @Predicate("https://www.w3.org/2018/credentials#issuer")
    String getIssuer();

    @Predicate("https://www.w3.org/2018/credentials#credentialStatus")
    CredentialStatus getCredentialStatus();
}

@Rdf @Type("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status")
public interface CredentialStatus {

    void validate();

    @Id
    URI getId();

    @Predicate("https://w3id.org/vc-revocation-list-2020#revocationListCredential")
    String getRevocationListCredential();

    @Predicate("https://w3id.org/vc-revocation-list-2020#revocationListIndex")
    int getRevocationListIndex();
}
```

Use the proxy:

```java
var rdfProxy = new RdfProxy(model, idResource);
var credential = rdfProxy.as(VerifiableCredential.class);
credential.validate();

String issuer = credential.getIssuer();
int index = credential.getCredentialStatus().getRevocationListIndex();
```

### Mutable Proxies

By default, proxies created with `as()` are read-only. To mutate the underlying RDF model through a proxy, use `asMutable()`. This creates a proxy backed by a **cloned model** — the original `RdfProxy`'s model is never modified.

Setter methods are detected automatically: any `@Predicate`-annotated method with a `void` return type and exactly one parameter is treated as a setter.

```java
@Rdf
public interface Person extends RdfProxyAware {
    @Id URI getId();

    @Predicate("https://schema.org/name")
    String getName();

    @Predicate("https://schema.org/name")
    void setName(String name);

    @Predicate("https://schema.org/email")
    Optional<String> getEmail();

    @Predicate("https://schema.org/email")
    void setEmail(String email);
}
```

```java
// Read-only (unchanged behavior)
var person = rdfProxy.as(Person.class);
person.getName();  // works as before
person.setName("Alice");  // throws UnsupportedOperationException

// Mutable
var mutable = rdfProxy.asMutable(Person.class);
mutable.setName("Alice");
mutable.setEmail("alice@example.com");
mutable.getName();  // "Alice"

// The original model is untouched
rdfProxy.as(Person.class).getName();  // still the original value

// Retrieve the updated model
Model updated = mutable.getProxy().getModel();
```

#### Setter behavior

| Operation | Effect |
|-----------|--------|
| Set a scalar value (`String`, `Integer`, `Boolean`, `OffsetDateTime`) | Removes existing value for that predicate, adds the new one |
| Set an `IRI` or `URI` | Stores the value as an RDF resource (not a literal) |
| Set a `@RdfEnum`-annotated enum constant | Resolves the constant to its IRI and stores it as a resource |
| Set `null` | Removes all statements for that subject + predicate |
| Set a `List<T>` | Full replacement — removes all existing values, adds each element |
| Set a nested `@Rdf` proxy | Links the subject to the nested proxy's subject IRI and merges its model statements |

#### DynamicResolver support

`asMutable()` also accepts a `DynamicResolver` for IRI remapping, matching the `as()` API:

```java
var mutable = rdfProxy.asMutable(Person.class, myResolver);
```

### Sealed-Interface Unions

A Java `sealed interface` annotated with `@Rdf` acts as a polymorphic union. Each `permits` member must itself be `@Rdf`-annotated and carry a distinct `@Type`:

```java
@Rdf
sealed interface Item permits Document, Image {}

@Rdf @Type("urn:ex:Document")
non-sealed interface Document extends Item {
    @Id URI getId();
    @Predicate("urn:ex:title") String getTitle();
}

@Rdf @Type("urn:ex:Image")
non-sealed interface Image extends Item {
    @Id URI getId();
    @Predicate("urn:ex:caption") String getCaption();
}
```

A property typed as the sealed interface (`List<Item>`, `Item`, `Optional<Item>`) dispatches at read time based on each value's `rdf:type` triples:

```java
@Predicate("urn:ex:items") List<Item> getItems();
```

- **Single unambiguous match** → the proxy returns an instance of the matching permit.
- **Multiple matches reduced by Java subtype specificity** → the most specific permit wins.
- **Missing or unknown `rdf:type`** → fail-fast (an `Optional<Item>` getter returns empty; a `List<Item>` getter skips the offending value via the same `tryResolve` path).
- **Truly ambiguous match across unrelated permits** → throws.

On writes, setters for union-typed properties reject any value that isn't an instance of the declared union type — a runtime guard against type erasure on `List<UnionType>` via raw-list casts.

The RDF generator emits synthetic sealed unions automatically for properties declaring `hsd:oneOf` — see [rdf-generator.md → Polymorphic Properties](./rdf-generator.md#polymorphic-properties-hsdoneof).

### Proxy Equivalence

Proxy objects support `equals()` by comparing the underlying RDF content. This is useful for unit testing:

```java
var expected = expectedProxy.as(VerifiableCredential.class);
var actual = actualProxy.as(VerifiableCredential.class);
assertEquals(expected, actual);
```

### Proxy Validation

Declare `void validate()` (throws `InvalidRdfProxyException` with an aggregated [`ValidationResult`](../rdf/src/main/java/org/hypersona/sdk/rdf/validation/ValidationResult.java)) or `ValidationResult validationResult()` (never throws) on your proxy interface. Both entry points run the same collector, report `MISSING` / `UNPARSEABLE` / `INVALID_SUBPROXY` errors per binding, and recurse automatically into nested `@Rdf` proxies and `List<@Rdf>` elements.

See [validation.md](./validation.md) for the full API, error model, and examples.

## Transformations

Use `transform()` to create a modified version of an `RdfProxy` without mutating the original:

```java
RdfProxy transformed = rdfProxy.transform((model, id) -> {
    // modify the model (destructive operations are safe here — it's a copy)
    model.remove(null, predicate, null);
    model.add(id, predicate, newValue);
    return new ModelWithId(model, id);
});
```

The `ModelTransformation` functional interface receives the model and ID resource, and returns a `ModelWithId`.

## Lower-level Utilities

The [`ReaderUtils`](../rdf/src/main/java/org/hypersona/sdk/rdf/utils/ReaderUtils.java) class provides helper methods for lower-level reading and manipulation tasks on `RdfProxy` instances.