# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Hypersona RDF SDK — a Java 21 library for type-safe RDF data access using annotation-driven dynamic proxies, built on RDF4J with Titanium JSON-LD integration.

## Build & Test Commands

```bash
./gradlew build                # Build and run all checks
./gradlew assemble             # Compile and package (skip tests)
./gradlew test                 # Run all tests
./gradlew test jacocoTestReport  # Run tests with JaCoCo coverage report (build/reports/jacoco/test/jacocoTestReport.xml)
./gradlew test --tests "ClassName"         # Run a single test class
./gradlew test --tests "ClassName.method"  # Run a single test method
./gradlew publish              # Publish to GitHub Packages (requires GITHUB_ACTOR and GITHUB_TOKEN)
```

CI runs on Java 25 (Temurin), but the compiler toolchain targets Java 21.

## Architecture

The SDK has three main modules under `src/main/java/org/hypersona/sdk/rdf/`:

### Reader (`reader/`)
Annotation-driven proxy binding using `java.lang.reflect.Proxy`. Interfaces annotated with `@Rdf` are bound to RDF models at runtime:
- **RdfReader** — main entry point: `as(Class<T>)` for read-only proxies, `asMutable(Class<T>)` for mutable proxies (works on cloned model, original never modified), `asOptional()` for type-validated optional access
- **RdfReaderInvocationHandler** — maps proxy method calls to RDF operations via `GETTERS`/`LIST_GETTERS` dispatch maps
- **MutableRdfReader** — extends RdfReader with `setLiteral()`, `setResource()`, `mergeModel()`
- **Annotations**: `@Rdf`, `@Id`, `@Predicate(iri)`, `@Type(iri)`, `@Reader`
- Setter methods on `@Rdf` interfaces use the same `@Predicate` annotation, `void` return, one parameter

### Builder (`builder/`)
Fluent API for constructing RDF graphs:
- **AbstractRdfBuilder** — template method pattern: subclass implements `build(RdfBuilder)`, returns `ModelWithId`
- **Rdf4jRdfBuilder** — fluent methods: `value()`, `iri()`, `type()`, `literal()`, `node()`

### JSON-LD (`jsonld/`)
Bidirectional conversion between RDF4J models and JSON-LD:
- **JsonLdConverter** — JSON-LD string/TreeNode → RDF4J Model
- **RdfToJsonLdConverter** — RDF4J Model → framed JSON-LD with context builder
- **DocumentLoader variants** — `WhitelistDocumentLoader` (security), `CachingDocumentLoader`, `ResourceDocumentLoader` (classpath), `VerboseErrorDocumentLoader`

## Key Design Principles

- **Immutability**: mutations always work on cloned models; the original is never modified
- **Lombok**: used throughout for `@Getter`, `@Builder`, `@Slf4j`, etc.
- **ModelWithId**: core abstraction pairing an RDF4J `Model` with its subject `Resource`
- **Test-driven development**: comprehensive unit tests with JUnit 5, Mockito, AssertJ; test helpers for model loading and JSON-LD handling
## Testing

JUnit 5 + Mockito + AssertJ. Test helpers in `src/test/java/`: `ModelTestHelpers`, `DocumentLoaderHelper`, `JsonLdHelper`, `ContextUris`.
