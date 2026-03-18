# RdfBuilder

The [`RdfBuilder`](../rdf/src/main/java/org/hypersona/sdk/rdf/builder/RdfBuilder.java) and [`AbstractRdfBuilder`](../rdf/src/main/java/org/hypersona/sdk/rdf/builder/AbstractRdfBuilder.java) classes provide a fluent API for constructing [`ModelWithId`](../rdf/src/main/java/org/hypersona/sdk/rdf/ModelWithId.java) instances programmatically.

## RdfBuilder API

| Method | Description |
|--------|-------------|
| `type(String... type)` | Sets one or more RDF types for the current subject |
| `value(String predicate, Object value)` | Adds a literal value for the given predicate |
| `iri(String predicate, String value)` | Adds an IRI reference for the given predicate |
| `literal(String predicate, Literal literal)` | Adds a typed or language-tagged literal |
| `node(String id, String predicate)` | Creates a new sub-node (IRI node if `id` is provided, blank node otherwise) |
| `build()` | Produces the final `ModelWithId` |

## Literal

The [`Literal`](../rdf/src/main/java/org/hypersona/sdk/rdf/builder/Literal.java) record represents typed RDF literal values:

```java
Literal.lang("Bonjour", "fr")           // language-tagged literal
Literal.datatype("42", XSD.INTEGER)      // datatype literal
```

## AbstractRdfBuilder

Extend `AbstractRdfBuilder` to create domain-specific builders. Override the `build(RdfBuilder)` method to define the RDF structure:

```java
public class VerifiableCredentialBuilder extends AbstractRdfBuilder {

    public VerifiableCredentialBuilder(String credentialId) {
        super(credentialId);
    }

    @Override
    protected ModelWithId build(RdfBuilder builder) {
        builder.type("https://www.w3.org/2018/credentials#VerifiableCredential")
               .iri("https://www.w3.org/2018/credentials#issuer",
                    "https://solid.api.tni-vlaanderen.be/v1/webid#magda");

        var status = builder.node(
            "https://solid.api.tni-vlaanderen.be/mock/v1/issuers/002949/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd#72",
            "https://www.w3.org/2018/credentials#credentialStatus"
        );

        status.type("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status")
              .iri("https://w3id.org/vc-revocation-list-2020#revocationListCredential",
                   "https://solid.api.tni-vlaanderen.be/mock/v1/issuers/002949/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd")
              .value("https://w3id.org/vc-revocation-list-2020#revocationListIndex", 72);

        return builder.build();
    }
}
```

Use it:

```java
var modelWithId = new VerifiableCredentialBuilder("urn:uuid:2236a639-28c9-4514-b7d4-b88836833203")
    .build();
```