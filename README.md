# Hypersona RDF SDK

A Java library for reading and writing RDF data, built on [RDF4J](https://www.rdf4j.org/) with [Titanium JSON-LD](https://github.com/filip26/titanium-json-ld) integration.

The SDK provides type-safe, annotation-driven proxy binding for RDF models, a fluent builder API for constructing RDF graphs, bidirectional JSON-LD conversion, and a Quarkus REST integration layer for using RDF proxies as HTTP request/response bodies.

## Modules

| Module | Artifact | Description |
|--------|----------|-------------|
| [`rdf`](rdf/) | `org.hypersona.sdk:rdf` | Core library — proxy binding, builder API, JSON-LD conversion |
| [`quarkus-rest`](quarkus-rest/) | `org.hypersona.sdk:rdf-quarkus-rest` | Quarkus REST integration — `MessageBodyReader`/`Writer` for `@Rdf` proxies |
| [`rdf-generator`](rdf-generator/) | `org.hypersona.sdk:rdf-generator` | Code generation — ontology parsing of `hsd:Shape`, `hsd:Enumeration`, and `hsd:Package` resources; Java interface + JSON-LD context + JSON Schema + SHACL generation |
| [`rdf-generator-gradle`](rdf-generator-gradle/) | `org.hypersona.sdk:rdf-generator-gradle` | Gradle plugin — `generateRdfInterfaces` task |
| [`rdf-generator-vocabulary`](rdf-generator-vocabulary/) | `org.hypersona.sdk:rdf-generator-vocabulary` | `hsd:` vocabulary constants |

## Quickstart

### Requirements

- Java 25+

### Installation

Add the dependency to your `build.gradle.kts`:

```kotlin
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/hypersona-org/sdk.rdf")
        credentials {
            username = System.getenv("GITHUB_ACTOR")
            password = System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    // Core RDF library
    implementation("org.hypersona.sdk:rdf:4.7.1")

    // Quarkus REST integration (optional)
    implementation("org.hypersona.sdk:rdf-quarkus-rest:4.7.1")
}
```

Or with Maven in your `pom.xml`:

```xml
<dependency>
    <groupId>org.hypersona.sdk</groupId>
    <artifactId>rdf</artifactId>
    <version>4.1.0</version>
</dependency>

<!-- Optional: Quarkus REST integration -->
<dependency>
    <groupId>org.hypersona.sdk</groupId>
    <artifactId>rdf-quarkus-rest</artifactId>
    <version>4.1.0</version>
</dependency>
```

### Reading RDF with Proxy Binding

Define an interface annotated with `@Rdf`, and map methods to RDF predicates:

```java
@Rdf
public interface Person {

    @Id
    URI getId();

    @Predicate("https://schema.org/name")
    String getName();

    @Predicate("https://schema.org/email")
    Optional<String> getEmail();
}
```

Bind an `RdfProxy` to the proxy:

```java
var rdfProxy = new RdfProxy(model, idResource);
var person = rdfProxy.as(Person.class);

person.getName();            // "Alice"
person.getEmail();           // Optional["alice@example.org"]
```

#### Mutating RDF through Proxies

Add setter methods to your interface (same `@Predicate`, `void` return, one parameter) and use `asMutable()`:

```java
@Rdf
public interface Person extends RdfProxyAware {
    @Id URI getId();
    @Predicate("https://schema.org/name") String getName();
    @Predicate("https://schema.org/name") void setName(String name);
}

var mutable = rdfProxy.asMutable(Person.class);
mutable.setName("Bob");
Model updated = mutable.getProxy().getModel();
```

The original model is never modified — `asMutable()` works on a clone.

### Building RDF Models

Use `AbstractRdfBuilder` to construct RDF programmatically:

```java
public class PersonBuilder extends AbstractRdfBuilder {

    private final String name;

    public PersonBuilder(String id, String name) {
        super(id);
        this.name = name;
    }

    @Override
    protected ModelWithId build(RdfBuilder builder) {
        return builder
            .type("https://schema.org/Person")
            .value("https://schema.org/name", name)
            .build();
    }
}

var modelWithId = new PersonBuilder("https://example.org/alice", "Alice").build();
```

### Converting JSON-LD to RDF

```java
JsonLdToRdfConverter converter = new JsonLdToRdfConverter(documentLoader);
Model model = converter.toRdf4jModel(jsonLdString);
```

### Converting RDF to JSON-LD

```java
RdfToJsonLdConverter converter = new RdfToJsonLdConverter(documentLoader);
Context context = converter.contextBuilder()
    .addContext("https://schema.org/")
    .build();
JsonStructure jsonLd = converter.convert(modelWithId, context);
```

### Using RDF Proxies in Quarkus REST Endpoints

The `quarkus-rest` module lets you use `@Rdf` proxy interfaces directly as JAX-RS request and response body types with content negotiation across Turtle, NQuads, RDF/XML, and JSON-LD:

```java
@Rdf
@JsonLdContext("https://schema.org/")
public interface Person extends RdfProxyAware {
    @Id URI getId();
    @Predicate("https://schema.org/name") String getName();
}

@Path("/persons")
public class PersonResource {

    @GET
    @Path("/{id}")
    @Produces({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_LD_JSON,
               RdfMediaTypes.APPLICATION_N_QUADS, RdfMediaTypes.APPLICATION_RDF_XML})
    public Person get(@PathParam("id") String id) {
        // Return an @Rdf proxy — serialized automatically based on Accept header
        return reader.as(Person.class);
    }

    @POST
    @Consumes({RdfMediaTypes.TEXT_TURTLE, RdfMediaTypes.APPLICATION_LD_JSON,
               RdfMediaTypes.APPLICATION_N_QUADS, RdfMediaTypes.APPLICATION_RDF_XML})
    public Response create(Person person) {
        // Person is deserialized from the request body automatically
        String name = person.getName();
        // ...
    }
}
```

## Documentation

Detailed documentation for each module:

- **[RdfProxy](docs/rdf-reader.md)** - Reading RDF data, proxy binding, annotations, queries, and transformations
- **[RdfBuilder](docs/rdf-builder.md)** - Building RDF models with the fluent builder API
- **[JSON-LD](docs/jsonld.md)** - JSON-LD conversion, document loaders, and framing
- **[Quarkus REST](docs/quarkus-rest.md)** - Using RDF proxies as Quarkus REST request/response bodies
- **[RDF Generator](docs/rdf-generator.md)** - Code generation from domain ontologies — vocabulary, Gradle plugin, and architecture
- **[Utilities](docs/utilities.md)** - Helper classes, RDF contexts, and exceptions
- **[Performance Testing](docs/performance-testing.md)** - Profiling JSON-LD operations and running performance benchmarks

## Contributing

### Building

```bash
./gradlew build              # Build all modules and run all checks
./gradlew :rdf:build         # Build only the core RDF module
./gradlew :quarkus-rest:build  # Build only the Quarkus REST module
```

### Running Tests

```bash
./gradlew test               # Run all tests across all modules
./gradlew :rdf:test          # Run core module tests only
./gradlew :quarkus-rest:test # Run Quarkus REST module tests only
```

### Code Quality

The project uses JaCoCo for code coverage and SonarQube for static analysis:

```bash
# Run tests and generate coverage report
./gradlew :rdf:test :rdf:jacocoTestReport

# Coverage report is written to rdf/build/reports/jacoco/test/jacocoTestReport.xml
```

### Project Structure

```
sdk.rdf/
├── build.gradle.kts              # Root: orchestration (sonar)
├── settings.gradle.kts
├── rdf/                          # Core RDF SDK module
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/org/hypersona/sdk/rdf/
│       │   ├── proxy/            # RdfProxy, MutableRdfProxy, Quad, Query, UnionResolver
│       │   ├── annotation/       # @Rdf, @Id, @Predicate, @Type, @RdfProxy, @JsonLdContext, @RdfEnum, @RdfValue
│       │   ├── builder/          # RdfBuilder, AbstractRdfBuilder, Literal
│       │   ├── jsonld/           # JSON-LD converters, document loaders, framing
│       │   ├── context/          # RDF context URI constants
│       │   ├── validation/       # ValidationResult and validation collectors
│       │   ├── utils/            # RdfUtils, ReaderUtils
│       │   └── exceptions/       # InvalidRdfProxyException, JsonLdException, etc.
│       └── test/java/            # Unit and integration tests
├── quarkus-rest/                 # Quarkus REST integration module
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/org/hypersona/sdk/rdf/quarkus/
│       │   ├── RdfMessageBodyReader.java   # Deserializes RDF → @Rdf proxy
│       │   ├── RdfMessageBodyWriter.java   # Serializes @Rdf proxy → RDF
│       │   ├── RdfBodyHandler.java         # Format-agnostic RDF parsing/writing
│       │   ├── RdfMediaTypes.java          # Media type constants
│       │   ├── JsonLdContextResolver.java  # CDI override for JSON-LD context
│       │   └── RdfBodyException.java       # Runtime exception for RDF errors
│       └── test/java/            # Unit tests
├── rdf-generator/                # Code generation core
│   └── src/main/java/.../generator/
│       ├── RdfGenerator.java               # Facade: parse → generate
│       ├── RdfGeneratorOptions.java        # Record + builder for generator config
│       ├── OntologyParser.java             # RDF files → ParsedOntology
│       ├── JavaInterfaceGenerator.java     # ParsedOntology → @Rdf Java interfaces (incl. sealed unions)
│       ├── JavaEnumGenerator.java          # ParsedOntology → @RdfEnum Java enums
│       ├── JsonLdContextGenerator.java     # ParsedOntology → type-scoped JSON-LD contexts
│       ├── JsonSchemaGenerator.java        # ParsedOntology → JSON Schema (Draft 2020-12) — orchestrator
│       ├── ShaclGenerator.java             # ParsedOntology → SHACL node shapes
│       ├── ShapeSchemaWriter.java          # Per-shape JSON Schema document
│       ├── EnumSchemaWriter.java           # Per-enumeration JSON Schema document
│       ├── UnionSchemaWriter.java          # Per-synthetic-union JSON Schema document
│       ├── JsonSchema.java                 # Typed in-memory JSON Schema model (Lombok @Value @Builder)
│       ├── XsdToJsonSchemaType.java        # XSD datatype → JSON Schema type fragment
│       ├── UnionPlan.java                  # Synthetic sealed-union computation for hsd:oneOf
│       └── ontology/                       # HsdShape, HsdPropertyDef, HsdEnumeration, HsdMember, HsdPackage, OntologyDiagnostic, ParsedOntology
├── rdf-generator-gradle/         # Gradle plugin
│   └── src/main/java/.../gradle/
│       ├── RdfGeneratorPlugin.java         # Plugin registration
│       ├── RdfGeneratorExtension.java      # DSL configuration
│       └── GenerateRdfInterfacesTask.java  # @CacheableTask
└── rdf-generator-vocabulary/     # hsd: vocabulary constants
    └── src/main/java/.../vocabulary/
        └── HsdVocabulary.java
```

### Conventions

- Java 25 language features are used throughout, such as unnamed variables (`_`)
- The project uses [Lombok](https://projectlombok.org/) for reducing boilerplate
- Artifacts are published to GitHub Packages

## License

The Hypersona RDF SDK is licensed under the [Mozilla Public License 2.0](LICENSE) (MPL-2.0), copyright Thundr CommV. MPL-2.0 is a file-level copyleft: you can use the SDK in an application under any license, open or closed, but changes you distribute to the SDK's own files stay under MPL-2.0 and must be shared in source form.

`LinearNodeMapBuilder.java`, `StatementEmitter.java` and `ExpandedDocumentBuilder.java` in `rdf/src/main/java/org/hypersona/sdk/rdf/jsonld/` are modified copies of classes from [Titanium JSON-LD](https://github.com/filip26/titanium-json-ld) and stay under the Apache License 2.0; its license ships as `META-INF/LICENSE-titanium-json-ld.txt` in the `rdf` jar.
