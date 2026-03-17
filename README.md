# Hypersona RDF SDK

A Java library for reading and writing RDF data, built on [RDF4J](https://www.rdf4j.org/) with [Titanium JSON-LD](https://github.com/filip26/titanium-json-ld) integration.

The SDK provides type-safe, annotation-driven proxy binding for RDF models, a fluent builder API for constructing RDF graphs, and bidirectional JSON-LD conversion.

## Quickstart

### Requirements

- Java 21+

### Installation

Add the dependency to your `build.gradle.kts`:

```kotlin
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/thundr-be/sdk.rdf")
        credentials {
            username = System.getenv("GITHUB_ACTOR")
            password = System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    implementation("org.hypersona.sdk:rdf:1.1.0")
}
```

Or with Maven in your `pom.xml`:

```xml
<dependency>
    <groupId>org.hypersona.sdk</groupId>
    <artifactId>rdf</artifactId>
    <version>1.1.0</version>
</dependency>
```

### Reading RDF with Proxy Binding

Define an interface annotated with `@Rdf`, and map methods to RDF predicates:

```java
@Rdf
public interface Person {

    @Id
    String getId();

    @Predicate("https://schema.org/name")
    String getName();

    @Predicate("https://schema.org/email")
    Optional<String> getEmail();
}
```

Bind an `RdfReader` to the proxy:

```java
var reader = new RdfReader(model, idResource);
var person = reader.as(Person.class);

person.getName();            // "Alice"
person.getEmail();           // Optional["alice@example.org"]
```

#### Mutating RDF through Proxies

Add setter methods to your interface (same `@Predicate`, `void` return, one parameter) and use `asMutable()`:

```java
@Rdf
public interface Person extends RdfReaderAware {
    @Id String getId();
    @Predicate("https://schema.org/name") String getName();
    @Predicate("https://schema.org/name") void setName(String name);
    @Reader RdfReader getReader();
}

var mutable = reader.asMutable(Person.class);
mutable.setName("Bob");
Model updated = mutable.getReader().getModel();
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
JsonLdConverter converter = new JsonLdConverter(documentLoader);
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

## Documentation

Detailed documentation for each module:

- **[RdfReader](docs/rdf-reader.md)** - Reading RDF data, proxy binding, annotations, queries, and transformations
- **[RdfBuilder](docs/rdf-builder.md)** - Building RDF models with the fluent builder API
- **[JSON-LD](docs/jsonld.md)** - JSON-LD conversion, document loaders, and framing
- **[Utilities](docs/utilities.md)** - Helper classes, RDF contexts, and exceptions

## Contributing

### Building

```bash
./gradlew build
```

### Running Tests

```bash
./gradlew test
```

### Code Quality

The project uses JaCoCo for code coverage and SonarQube for static analysis:

```bash
# Run tests and generate coverage report
./gradlew test jacocoTestReport

# Coverage report is written to build/reports/jacoco/test/jacocoTestReport.xml
```

### Project Structure

```
src/
├── main/java/org/hypersona/sdk/rdf/
│   ├── reader/              # RdfReader, Quad, Query, proxy annotations
│   │   └── annotations/     # @Rdf, @Id, @Predicate, @Type, @Reader
│   ├── builder/             # RdfBuilder, AbstractRdfBuilder, Literal
│   ├── jsonld/              # JSON-LD converters, document loaders, framing
│   ├── context/             # RDF context URI constants
│   ├── utils/               # RdfUtils, ReaderUtils
│   └── exceptions/          # InvalidRdfProxyException, JsonLdException, etc.
└── test/java/               # Unit and integration tests
```

### Conventions

- Java 21 language features are used throughout
- The project uses [Lombok](https://projectlombok.org/) for reducing boilerplate
- Artifacts are published to GitHub Packages