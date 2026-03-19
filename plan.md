# RDF POJO Generator — Implementation Plan

## Vision

Inspired by Netflix's UDA ("Model Once, Represent Everywhere"), business analysts define domain objects in a custom RDF vocabulary (serialized as Turtle, JSON-LD, or NQuads). A Gradle plugin reads these ontology files at build time and generates `@Rdf`-annotated Java interfaces that are fully compatible with the existing proxy-based runtime (`RdfReader.as()`). JSON-LD context documents are also generated from the ontology definitions.

---

## 1. Custom RDF Vocabulary: `hypersona:domain`

A minimal, self-contained vocabulary for defining domain shapes. Namespace: `https://hypersona.org/sdk/domain#` (prefix `hsd:`).

### Core Classes

| Class | Purpose |
|-------|---------|
| `hsd:Shape` | A domain object → generates one `@Rdf` Java interface |
| `hsd:Property` | A property on a shape → generates one `@Predicate`-annotated method |

### Shape Properties

| Property | Domain → Range | Description | Maps to |
|----------|---------------|-------------|---------|
| `hsd:targetClass` | Shape → IRI | The `rdf:type` IRI this shape represents | `@Type("iri")` |
| `hsd:property` | Shape → Property | Links shape to its properties | Interface methods |
| `hsd:javaPackage` | Shape → xsd:string | Target Java package | `package` declaration |
| `hsd:javaName` | Shape → xsd:string | Override interface name (default: derived from `rdfs:label`) | Interface name |
| `hsd:jsonLdContext` | Shape → xsd:anyURI | JSON-LD context URI(s) (repeatable) | `@JsonLdContext` |
| `hsd:extends` | Shape → Shape | Interface inheritance | `extends` clause |

### Property Properties

| Property | Domain → Range | Description | Maps to |
|----------|---------------|-------------|---------|
| `hsd:path` | Property → IRI | The predicate IRI | `@Predicate("iri")` |
| `hsd:datatype` | Property → xsd datatype IRI | Literal type | Java return type |
| `hsd:nodeShape` | Property → Shape | Reference to another shape | Nested `@Rdf` proxy return type |
| `hsd:minCount` | Property → xsd:integer | 0 = optional, 1+ = required | `Optional<T>` vs `T` |
| `hsd:maxCount` | Property → xsd:integer | 1 = single, unbound = multi-valued | `T` vs `List<T>` |
| `hsd:javaName` | Property → xsd:string | Override method name (default: derived from `rdfs:label`) | Method name |
| `rdfs:label` | Property → xsd:string | Human-readable name, used as default method name | Method name fallback |

### XSD Datatype → Java Type Mapping

| XSD Datatype | Java Type |
|-------------|-----------|
| `xsd:string` | `String` |
| `xsd:integer` / `xsd:int` | `Integer` / `int` |
| `xsd:dateTime` | `OffsetDateTime` |

### Cardinality Rules

| minCount | maxCount | Generated type |
|----------|----------|----------------|
| 0 or absent | 1 or absent | `Optional<T>` |
| 1+ | 1 or absent | `T` (required) |
| any | >1 or absent | `List<T>` |

### Example Ontology (Turtle)

```turtle
@prefix hsd:  <https://hypersona.org/sdk/domain#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
@prefix ex:   <https://example.org/ontology#> .

ex:PersonShape
    a hsd:Shape ;
    rdfs:label "Person" ;
    hsd:targetClass ex:Person ;
    hsd:javaPackage "com.example.domain" ;
    hsd:jsonLdContext <https://example.org/contexts/person.jsonld> ;
    hsd:property ex:PersonShape_name, ex:PersonShape_age, ex:PersonShape_email, ex:PersonShape_address .

ex:PersonShape_name
    a hsd:Property ;
    rdfs:label "name" ;
    hsd:path ex:name ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

ex:PersonShape_age
    a hsd:Property ;
    rdfs:label "age" ;
    hsd:path ex:age ;
    hsd:datatype xsd:integer ;
    hsd:minCount 0 ;
    hsd:maxCount 1 .

ex:PersonShape_email
    a hsd:Property ;
    rdfs:label "emails" ;
    hsd:path ex:email ;
    hsd:datatype xsd:string ;
    hsd:maxCount -1 .

ex:PersonShape_address
    a hsd:Property ;
    rdfs:label "address" ;
    hsd:path ex:address ;
    hsd:nodeShape ex:AddressShape ;
    hsd:minCount 0 .

ex:AddressShape
    a hsd:Shape ;
    rdfs:label "Address" ;
    hsd:targetClass ex:Address ;
    hsd:javaPackage "com.example.domain" ;
    hsd:property ex:AddressShape_street, ex:AddressShape_city .

ex:AddressShape_street
    a hsd:Property ;
    rdfs:label "street" ;
    hsd:path ex:street ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 .

ex:AddressShape_city
    a hsd:Property ;
    rdfs:label "city" ;
    hsd:path ex:city ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 .
```

### Generated Output: `com/example/domain/Person.java`

```java
package com.example.domain;

import org.hypersona.sdk.rdf.reader.annotations.*;
import java.util.List;
import java.util.Optional;

@Rdf
@Type("https://example.org/ontology#Person")
@JsonLdContext("https://example.org/contexts/person.jsonld")
public interface Person {

    @Id
    String getId();

    @Predicate("https://example.org/ontology#name")
    String name();

    @Predicate("https://example.org/ontology#age")
    Optional<Integer> age();

    @Predicate("https://example.org/ontology#email")
    List<String> emails();

    @Predicate("https://example.org/ontology#address")
    Optional<Address> address();

    void validate();
}
```

---

## 2. Module Structure

Three new modules:

```
rdf-generator/              → Core generation logic (no Gradle dependency)
rdf-generator-gradle/       → Gradle plugin wrapping the core
rdf-generator-vocabulary/   → The hsd: vocabulary as an RDF resource + Java constants
```

### `rdf-generator-vocabulary/`
- `HsdVocabulary.java` — Java constants for all `hsd:` IRIs
- `vocabulary.ttl` — the vocabulary itself as a Turtle resource

### `rdf-generator/` (core library)
- **`OntologyParser`** — reads Turtle/JSON-LD/NQuads files, extracts `hsd:Shape` and `hsd:Property` instances into a `DomainModel`
- **`DomainModel`** — intermediate representation: `ShapeDefinition` (name, type IRI, package, properties, JSON-LD contexts), `PropertyDefinition` (path, datatype/nodeShape, cardinality, name)
- **`JavaInterfaceGenerator`** — converts `DomainModel` → Java source files using JavaPoet
- **`JsonLdContextGenerator`** — converts `DomainModel` → JSON-LD context documents
- **`RdfGenerator`** — facade: parse → generate interfaces + contexts

### `rdf-generator-gradle/`
- **`RdfGeneratorPlugin`** — registers the `generateRdfInterfaces` task
- **`RdfGeneratorExtension`** — DSL: `sourceDir`, `outputDir`, `generateJsonLdContext`, `defaultPackage`
- **`GenerateRdfInterfacesTask`** — calls `RdfGenerator`

### Gradle Plugin DSL

```kotlin
rdfGenerator {
    sourceDir = file("src/main/ontology")
    outputDir = layout.buildDirectory.dir("generated/sources/rdf")
    generateJsonLdContext = true
    defaultPackage = "com.example.domain"
}
```

---

## 3. Implementation Steps

### Step 1: Vocabulary module (`rdf-generator-vocabulary/`)
- Define `vocabulary.ttl` with the `hsd:` namespace
- Create `HsdVocabulary.java` with String constants
- Wire into `settings.gradle.kts`

### Step 2: Core generator module (`rdf-generator/`)
- `DomainModel` data classes (`ShapeDefinition`, `PropertyDefinition`)
- `OntologyParser`: read RDF files with RDF4J Rio, query for `hsd:Shape` instances, extract properties
- `JavaInterfaceGenerator`: produce `@Rdf`-annotated interfaces using JavaPoet
  - Each `hsd:Shape` → one interface
  - Each `hsd:Property` → one method with `@Predicate`
  - Cardinality → `Optional<T>`, `T`, or `List<T>`
  - `hsd:nodeShape` → nested `@Rdf` interface return type
  - `hsd:targetClass` → `@Type`
  - `hsd:jsonLdContext` → `@JsonLdContext`
  - Always generate `@Id String getId()` and `void validate()`
- `JsonLdContextGenerator`: produce JSON-LD context JSON files from shape definitions
  - Map each property's `rdfs:label` → its `hsd:path` IRI
  - Include `@type` mapping from `hsd:targetClass`
- `RdfGenerator` facade
- Comprehensive unit tests

### Step 3: Gradle plugin module (`rdf-generator-gradle/`)
- `RdfGeneratorPlugin` implementing `Plugin<Project>`
- `RdfGeneratorExtension` for configuration
- `GenerateRdfInterfacesTask` extending `DefaultTask`
- Wire generated sources into `sourceSets.main.java`
- Integration test with a sample ontology

### Step 4: End-to-end test
- Create a sample ontology in Turtle
- Generate interfaces via the Gradle plugin
- Use `RdfReader.as()` to bind generated interfaces to RDF models
- Verify JSON-LD context output

---

## 4. Dependencies

### `rdf-generator-vocabulary/`
- `org.eclipse.rdf4j:rdf4j-model` (for IRI constants)

### `rdf-generator/`
- `rdf-generator-vocabulary` (project dependency)
- `org.eclipse.rdf4j:rdf4j-rio-turtle` (Turtle parsing)
- `org.eclipse.rdf4j:rdf4j-rio-nquads` (NQuads parsing)
- `org.eclipse.rdf4j:rdf4j-rio-jsonld` (JSON-LD parsing) — or reuse titanium
- `com.squareup:javapoet:1.13.0` (Java source generation)
- `org.hypersona.sdk:rdf` (for annotation classes, compile-only)

### `rdf-generator-gradle/`
- `rdf-generator` (project dependency)
- Gradle Plugin API

---

## 5. Key Design Decisions

1. **Custom vocabulary over SHACL subset** — simpler for business analysts, no need to understand SHACL's full semantics. The vocabulary is small enough to document on a single page.

2. **JavaPoet for code generation** — type-safe source generation, avoids string template issues, produces clean formatted output.

3. **Core logic separate from Gradle** — the `rdf-generator` module has no Gradle dependency, making it reusable for future CLI tools or other build systems (Maven, Bazel) and other language targets.

4. **Generated interfaces are fully compatible** with the existing proxy runtime — no changes needed to `RdfReader`, `RdfReaderInvocationHandler`, or any existing code.

5. **JSON-LD contexts generated alongside interfaces** — the ontology is the single source of truth for both the Java API and the JSON-LD serialization shape.
