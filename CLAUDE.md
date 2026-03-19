# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Hypersona RDF SDK — a Java 21 multi-module library for type-safe RDF data access using annotation-driven dynamic proxies, built on RDF4J with Titanium JSON-LD integration, plus a Quarkus REST integration layer.

## Modules

| Module | Path | Artifact | Description |
|--------|------|----------|-------------|
| `rdf` | `rdf/` | `org.hypersona.sdk:rdf` | Core library — proxy binding, builder API, JSON-LD conversion |
| `quarkus-rest` | `quarkus-rest/` | `org.hypersona.sdk:rdf-quarkus-rest` | Quarkus REST — `MessageBodyReader`/`Writer` for `@Rdf` proxies |

The root `build.gradle.kts` is orchestration-only (sonar plugin). Each module has its own `build.gradle.kts`.

## Build & Test Commands

```bash
./gradlew build                          # Build all modules and run all checks
./gradlew :rdf:build                     # Build core module only
./gradlew :quarkus-rest:build            # Build Quarkus REST module only
./gradlew test                           # Run all tests across all modules
./gradlew :rdf:test                      # Run core module tests only
./gradlew :quarkus-rest:test             # Run Quarkus REST module tests only
./gradlew :rdf:test --tests "ClassName"  # Run a single test class in core module
./gradlew :rdf:test :rdf:jacocoTestReport  # Run tests with JaCoCo coverage report
./gradlew publish                        # Publish to GitHub Packages (requires GITHUB_ACTOR and GITHUB_TOKEN)
```

CI runs on Java 25 (Temurin), but the compiler toolchain targets Java 21.

## Architecture

### Core module (`rdf/`)

Source root: `rdf/src/main/java/org/hypersona/sdk/rdf/`

#### Reader (`reader/`)
Annotation-driven proxy binding using `java.lang.reflect.Proxy`. Interfaces annotated with `@Rdf` are bound to RDF models at runtime:
- **RdfReader** — main entry point: `as(Class<T>)` for read-only proxies, `asMutable(Class<T>)` for mutable proxies (works on cloned model, original never modified), `asOptional()` for type-validated optional access, `fromProxy()` to extract RdfReader from a proxy instance
- **RdfReaderInvocationHandler** — maps proxy method calls to RDF operations via `GETTERS`/`LIST_GETTERS` dispatch maps
- **MutableRdfReader** — extends RdfReader with `setLiteral()`, `setResource()`, `mergeModel()`
- **Annotations**: `@Rdf`, `@Id`, `@Predicate(iri)`, `@Type(iri)`, `@Reader`, `@JsonLdContext(uris)`, `@RdfEnum(baseIri)`, `@RdfValue(iri)`
- **Enum support**: enums annotated with `@RdfEnum` map constants to RDF IRIs by appending the constant name to a base namespace; individual constants can use `@RdfValue` to override. Resolved by `EnumRdfValueResolver` (bidirectional mapping with caching)
- **IRI/URI return types**: proxy getter methods annotated with `@Predicate` can return `IRI` (RDF4J) or `java.net.URI` directly, as well as `List<IRI>` and `List<URI>`
- **InvocationHandlerUtils** — extracted utility for typed value extraction from RDF quads: `getString`, `getInt`, `getIri`, `getUri`, `getEnum`, and their list variants
- Setter methods on `@Rdf` interfaces use the same `@Predicate` annotation, `void` return, one parameter

#### Builder (`builder/`)
Fluent API for constructing RDF graphs:
- **AbstractRdfBuilder** — template method pattern: subclass implements `build(RdfBuilder)`, returns `ModelWithId`
- **Rdf4jRdfBuilder** — fluent methods: `value()`, `iri()`, `type()`, `literal()`, `node()`

#### JSON-LD (`jsonld/`)
Bidirectional conversion between RDF4J models and JSON-LD:
- **JsonLdConverter** — JSON-LD string/TreeNode → RDF4J Model
- **RdfToJsonLdConverter** — RDF4J Model → framed JSON-LD with context builder
- **DocumentLoader variants** — `WhitelistDocumentLoader` (security), `CachingDocumentLoader`, `ResourceDocumentLoader` (classpath), `VerboseErrorDocumentLoader`

### Quarkus REST module (`quarkus-rest/`)

Source root: `quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/`

JAX-RS integration for using `@Rdf` proxies as request/response body types:
- **RdfMessageBodyReader** — deserializes RDF content (Turtle, NQuads, RDF/XML, JSON-LD) into `@Rdf` proxy instances
- **RdfMessageBodyWriter** — serializes `@Rdf` proxies into RDF content; uses `@JsonLdContext` annotation for JSON-LD context, overridable via `JsonLdContextResolver` CDI bean
- **RdfBodyHandler** — core parsing/writing utility dispatching to RDF4J Rio or `JsonLdConverter`/`RdfToJsonLdConverter`; also resolves root subjects from parsed models using `@Type` annotation
- **RdfMediaTypes** — media type constants: `TEXT_TURTLE`, `APPLICATION_N_QUADS`, `APPLICATION_RDF_XML`, `APPLICATION_LD_JSON`
- **JsonLdContextResolver** — CDI interface to override `@JsonLdContext` annotation at runtime

## Key Design Principles

- **Immutability**: mutations always work on cloned models; the original is never modified
- **Lombok**: used throughout for `@Getter`, `@Builder`, `@Slf4j`, etc.
- **ModelWithId**: core abstraction pairing an RDF4J `Model` with its subject `Resource`
- **Test-driven development**: comprehensive unit tests with JUnit 5, Mockito, AssertJ; test helpers for model loading and JSON-LD handling

## Testing

JUnit 5 + Mockito + AssertJ. Test helpers in `rdf/src/test/java/`: `ModelTestHelpers`, `DocumentLoaderHelper`, `JsonLdHelper`, `ContextUris`.
