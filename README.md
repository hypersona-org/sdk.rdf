# RDF Library

This library facilitates reading and writing rdf data, mainly by providing classes that wrap [RDF4J](https://www.rdf4j.org/)'s `org.eclipse.rdf4j.model.Model`.
It also provides some facilities for helping to convert from/to Json-LD, using [Titanium Json-LD](https://github.com/filip26/titanium-json-ld).

## RdfReader

A class that helps to read data from `org.eclipse.rdf4j.model.Model`.

### Quad

[Quad](src/main/java/org/hypersona/sdk/rdf/reader/Quad.java) is an interface that contains a single statement with methods to help reading the content.

### Proxy

A proxy can be extracted from an [RdfReader](src/main/java/org/hypersona/sdk/rdf/reader/RdfReader.java). The expected parameter is the class of an interface that can be annotated with a couple of annotations:
- [@Rdf](src/main/java/org/hypersona/sdk/rdf/reader/annotations/Rdf.java): this lets the handler know a class should be processed as a proxy.
- [@Id](src/main/java/org/hypersona/sdk/rdf/reader/annotations/Id.java): annotate a method with this so that it returns the id of the active node.
- [@Predicate](src/main/java/org/hypersona/sdk/rdf/reader/annotations/Predicate.java): annotate a method with the predicate iri that should be used to query a model.
- [@Type](src/main/java/org/hypersona/sdk/rdf/reader/annotations/Type.java): an extra validation that can be done to ensure the rdf contains a certain type.
- [@Reader](src/main/java/org/hypersona/sdk/rdf/reader/annotations/Reader.java): annotate a method with this so that it returns the `RdfReader` of the active node.

Supported getters:
- `String`
- `OffsetDateTime`
- `Integer`
- `int`
- `Quad`
- `RdfReader`: when the value of a predicate is the id of a subnode, a `RdfReader` will be returned (if not subnode, the `RdfReader` will be empty). You may extend the proxy with the [RdfReaderAware](src/main/java/org/hypersona/sdk/rdf/reader/RdfReaderAware.java) interface to add a `getReader` method and treat a proxy that has this method in an abstract manner.
- `List<Quad>`
- `List<String>`
- `List<RdfReader>`: same as `RdfReader` but as a list
- Interface anotated with `@Rdf`: : Interface denoting a proxy of a subnode
- List of interfaces anotated with `@Rdf`: same as interfaces but as a list
- Optional that does not contain a list type

#### Testing proxy equivalence

Note that a proxy class is capable of handling the `equals` method in a way that compares whether their RDF content is equivalent. This can be very useful for purposes of unit testing, for example.

#### Proxy validation

Though not necessary (yet recommended), you may add a `void validate()` method to a proxy.
When this method is called, the proxy will check itself for any null values and type errors.
If a proxy is invalid, an `InvalidRdfProxyException` will be thrown.
If a getter returns a proxy of a subnode, and that proxy also has a validate method, then that proxy will also be validated in a cascading manner.

#### Example

For the following json:

```json
{
    "@context": [
        "https://www.w3.org/2018/credentials/v1",
        "https://w3id.org/security/suites/ed25519-2020/v1",
        "https://w3id.org/vc-revocation-list-2020/v1"
    ],
    "@id": "urn:uuid:2236a639-28c9-4514-b7d4-b88836833203",
    "issuer": "https://solid.api.tni-vlaanderen.be/v1/webid#magda",
    "type": "VerifiableCredential",
    "credentialStatus": {
        "@id": "https://solid.api.tni-vlaanderen.be/mock/v1/issuers/002949/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd#72",
        "type": "RevocationList2020Status",
        "revocationListCredential": "https://solid.api.tni-vlaanderen.be/mock/v1/issuers/002949/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd",
        "revocationListIndex": 72
    }
}
```

The following interface could be used:

```java
@Rdf
public interface VerifiableCredential {

    void validate();
    
	@Id
	String getId();

	@Predicate("https://www.w3.org/2018/credentials#issuer")
	String getIssuer();
   
	@Predicate("https://www.w3.org/2018/credentials#credentialStatus")
	CredentialStatus getCredentialStatus();
	
}

@Rdf @Type("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status")
public interface CredentialStatus {

    void validate();
    
	@Id
	String getId();

	@Predicate("https://w3id.org/vc-revocation-list-2020#revocationListCredential")
	String getRevocationListCredential();
	
	@Predicate("https://w3id.org/vc-revocation-list-2020#revocationListIndex")
	int getRevocationListIndex();

}

var reader = new RdfReader(...);
var verifiableCredential = reader.as(VerifiableCredential.class);
verifiableCredential.validate();
...
```

### Transformations

When it's necessary to build a model differentially with respect to an existing model rather than from scratch, one may use the `transform` method on RdfReaders in order to produce a modified version of it.
The `transform` method takes a `ModelTransformation` and returns a new `RdfReader`. The `ModelTransformation` is a functional interface that takes a Model and Id resource, which may perform destructive operations on the Model to change it, and returns a `ModelWithId`. This then becomes the underlying model for the resulting `RdfReader`.
In applying the transformation, the underlying model of the original `RdfReader` is not mutated.

### Lower-level RdfReader utilities

A utility class [ReaderUtils](src/main/java/org/hypersona/sdk/rdf/utils/ReaderUtils.java) is provided to help with some lower-level reading and manipulation tasks on `RdfReaders`.

## RdfBuilder & AbstractRdfBuilder

[RdfBuilder](src/main/java/org/hypersona/sdk/rdf/builder/RdfBuilder.java) and [AbstractRdfBuilder](src/main/java/org/hypersona/sdk/rdf/builder/AbstractRdfBuilder.java)
are utility classes to build [ModelWithId](src/main/java/org/hypersona/sdk/rdf/ModelWithId.java)s.

### Example

```java
public class VerifiableCredentialBuilder extends AbstractRdfBuilder {
    
    public VerifiableCredentialBuilder(String credentialId) {
        super(credentialId);
    }

    @Override
    protected ModelWithId build(RdfBuilder builder) {
        builder.type("https://www.w3.org/2018/credentials#VerifiableCredential")
               .iri("https://www.w3.org/2018/credentials#issuer", "https://solid.api.tni-vlaanderen.be/v1/webid#magda");
               
        // when builder.node is executed a new RdfBuilder is returned
        // that will add predicates for the subject of the new node
        // -> this can be a blank node when no id is given to the node, or
        //    an iri resource when an id is present
        var status = builder.node("https://solid.api.tni-vlaanderen.be/mock/v1/issuers/002949/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd#72", " https://www.w3.org/2018/credentials#credentialStatus");
 
        status.type("https://w3id.org/vc-revocation-list-2020#RevocationList2020Status")
              .iri("https://w3id.org/vc-revocation-list-2020#revocationListCredential", "https://solid.api.tni-vlaanderen.be/mock/v1/issuers/002949/revocations/872f2aef-c5af-48a4-96b9-9fcc7346f2bd")
              .value("https://w3id.org/vc-revocation-list-2020#revocationListIndex", 72);
        
        return builder.build();
    }

}
```

## RDF utilities

### Contexts

The library provides generic RDF context URIs out of the box in the [Rdf](src/main/java/org/hypersona/sdk/rdf/context/Rdf.java) class.
See the javadoc of that class for more information.

Queries may be performed on an `RdfReader` using the [Query](src/main/java/org/hypersona/sdk/rdf/reader/Query.java) class.

### RdfUtils

[RdfUtils](src/main/java/org/hypersona/sdk/rdf/utils/RdfUtils.java) provides some functions to read and manipulate Rdf4j models.
See their javadocs for more information on the utility methods.

## Titanium Json-LD extensions

The library provides some additional classes to use in conjunction with [Titanium Json-LD](https://github.com/filip26/titanium-json-ld).

### DocumentLoaders

A set of useful custom `com.apicatalog.jsonld.loader.DocumentLoader`s.

- [CachingDocumentLoader](src/main/java/org/hypersona/sdk/rdf/jsonld/CachingDocumentLoader.java): a higher-order document loader that keeps already-loaded documents in cache.
- [ResourceDocumentLoader](src/main/java/org/hypersona/sdk/rdf/jsonld/ResourceDocumentLoader.java): maps document URIs to classpath resources.
- [VerboseErrorDocumentLoader](src/main/java/org/hypersona/sdk/rdf/jsonld/VerboseErrorDocumentLoader.java): a higher-order document loader that throws a verbose error if something goes wrong.
- [WhitelistDocumentLoader](src/main/java/org/hypersona/sdk/rdf/jsonld/WhitelistDocumentLoader.java): a higher-order document loader that restricts the allowed set of URIs by a list of given URI Patterns.

### Framing

#### ExpandedDocumentFramer

Because the expansion step of the framer can be slow for large documents, a custom framer, the custom [ExpandedDocumentFramer](src/main/java/org/hypersona/sdk/rdf/jsonld/ExpandedDocumentFramer.java)
is provided, which takes a presumably already-expanded Json-LD document and frame, and uses those to expand the document, skipping over the expansion step as a performance optimization.
Pass the **expanded** document and frame in, wrapped (together with the original source document) into an [ExpandedDocument](src/main/java/org/hypersona/sdk/rdf/jsonld/ExpandedDocument.java).

#### FrameBuilder

The [FrameBuilder](src/main/java/org/hypersona/sdk/rdf/jsonld/FrameBuilder.java) allows you to build a Json-LD frame from scratch with Java code, rather than loading it in from some static Json resource.

### Conversion of Json-LD from/to RDF

#### JsonLdConverter

The [JsonLdConverter](src/main/java/org/hypersona/sdk/rdf/jsonld/JsonLdConverter.java) lets you convert a Json structure (which is presumably Json-LD) to an Rdf4j model.

#### RdfToJsonLdConverter

The [RdfToJsonLdConverter](src/main/java/org/hypersona/sdk/rdf/jsonld/RdfToJsonLdConverter.java) lets you convert an Rdf4j model or dataset to a Json structure (representing a Json-LD document).