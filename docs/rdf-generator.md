# RDF Generator

Code generation pipeline that reads domain ontology files (Turtle, NQuads, JSON-LD) and produces `@Rdf`-annotated Java interfaces and JSON-LD context documents. Business analysts define domain objects in a custom RDF vocabulary (`hsd:`), and the generator turns them into type-safe Java interfaces compatible with the `RdfProxy` runtime.

## Modules

| Module | Artifact | Description |
|--------|----------|-------------|
| `rdf-generator` | `org.hypersona.sdk:rdf-generator` | Core library — ontology parsing, Java interface generation, JSON-LD context generation |
| `rdf-generator-gradle` | `org.hypersona.sdk:rdf-generator-gradle` | Gradle plugin — `generateRdfInterfaces` task wrapping the core library |
| `rdf-generator-vocabulary` | `org.hypersona.sdk:rdf-generator-vocabulary` | `hsd:` vocabulary constants (`HsdVocabulary.java`) |

## Quickstart

### Gradle Plugin

Apply the plugin and configure:

```kotlin
plugins {
    id("org.hypersona.sdk.rdf-generator")
}

rdfGenerator {
    sourceDir = file("src/main/ontology")
    outputDir = layout.buildDirectory.dir("generated/sources/rdf")
    contextDir = layout.buildDirectory.dir("generated/resources/rdf")
    generateJsonLdContext = true
    generateSetters = false          // opt in to emit setter methods alongside getters
    defaultPackage = "com.example.domain"
}
```

Place ontology files (`.ttl`, `.nq`, `.jsonld`) in `src/main/ontology/`. Run:

```bash
./gradlew generateRdfInterfaces
```

Generated Java sources and JSON-LD context files appear in the build directory and are automatically wired into the main source set.

### Programmatic Usage

```java
// Three-arg form (2.2.0+): package, generateJsonLdContexts, generateSetters
var generator = new RdfGenerator("com.example.domain", true, false);
ParsedOntology ontology = generator.generate(
    Path.of("src/main/ontology"),
    Path.of("build/generated/sources/rdf"),
    Path.of("build/generated/resources/rdf")
);

// Legacy two-arg form still works (@Deprecated since 2.2.0, delegates with generateSetters=false)
var generator = new RdfGenerator("com.example.domain", true);
```

## The `hsd:` Vocabulary

Namespace: `https://hypersona.org/sdk/domain#`

The vocabulary is language-agnostic — ontology files contain no references to Java, packages, or any target language.

### Classes

| Class | Purpose |
|-------|---------|
| `hsd:Shape` | A domain object — generates one `@Rdf` Java interface |
| `hsd:Property` | A property on a shape — generates one `@Predicate`-annotated method |
| `hsd:Enumeration` | A closed set of named values (e.g., status codes) — generates one `@RdfEnum` Java enum |

### Shape Properties

| Property | Description |
|----------|-------------|
| `hsd:targetClass` | The `rdf:type` IRI this shape represents |
| `hsd:property` | Links shape to its property definitions |
| `hsd:jsonLdContext` | JSON-LD context URI(s) — repeatable |
| `hsd:extends` | Shape inheritance (parent shape IRI) |
| `hsd:name` | Explicit type name override |
| `rdfs:label` | Fallback name for the generated type |

### Property Properties

| Property | Description |
|----------|-------------|
| `hsd:path` | The predicate IRI |
| `hsd:datatype` | XSD datatype IRI (literal property) |
| `hsd:nodeShape` | Reference to another `hsd:Shape` (nested object) |
| `hsd:enumeration` | Reference to an `hsd:Enumeration` |
| `hsd:uri` | Marks the property as an external URI reference |
| `hsd:oneOf` | List of shape IRIs forming a polymorphic range — generates a sealed interface (see [Polymorphic Properties](#polymorphic-properties-hsdoneof)) |
| `hsd:minCount` | Minimum cardinality (0 = optional, 1+ = required) |
| `hsd:maxCount` | Maximum cardinality (1 = single, -1 = unbounded) |
| `hsd:name` | Explicit accessor name override |
| `rdfs:label` | Fallback name for the generated accessor |

### Enumeration Properties

| Property | Description |
|----------|-------------|
| `hsd:member` | Member value IRI — repeatable |
| `hsd:name` / `rdfs:label` | Name for the enumeration and its members |

The generator derives a base IRI from the common namespace prefix of all member IRIs and emits `@RdfEnum(baseIri)` on the generated enum class. Member IRIs that match `baseIri + CONSTANT_NAME` require no further annotation; those that don't receive `@RdfValue("<member IRI>")` on the constant.

## Type Mapping

### XSD Datatype to Java

| XSD Datatype | Java Type |
|-------------|-----------|
| `xsd:string` | `String` |
| `xsd:integer` | `Integer` |
| `xsd:int` | `int` |
| `xsd:dateTime` | `OffsetDateTime` |
| `xsd:boolean` | `Boolean` |

### Non-Literal Property Types

| Property flag | Java Type |
|---------------|-----------|
| `hsd:uri true` | `java.net.URI` |
| `hsd:enumeration <Enum>` | Generated enum type (e.g. `Status`) — annotated with `@RdfEnum` |
| `hsd:nodeShape <Shape>` | Generated interface type (e.g. `Address`) |
| `hsd:oneOf (<ShapeA> <ShapeB> ...)` | Generated synthetic sealed interface (e.g. `CollectionItemsValue`) permitting each referenced shape |

### Cardinality to Return Type

| minCount | maxCount | Generated Return Type |
|----------|----------|-----------------------|
| 0 | 1 | `Optional<T>` |
| 1+ | 1 | `T` (required) |
| any | >1 or -1 | `List<T>` |

### Setter Generation

When `generateSetters = true` (Gradle) or when constructing `RdfGenerator` with the third argument `true`, the generator emits a `void setXxx(...)` method alongside each getter, sharing the same `@Predicate` IRI:

- Single-valued required properties → `void setXxx(T value)`
- Single-valued optional properties → `void setXxx(T value)` (boxed if base type is primitive, accepting `null` to represent "unset")
- Multi-valued properties → `void setXxx(List<T> values)`
- `hsd:uri` properties → `void setXxx(URI value)` (dispatches to `setResource` at runtime)
- `hsd:enumeration` properties → `void setXxx(EnumType value)` (dispatches to `setResource` at runtime via `EnumRdfValueResolver`)
- Inherited properties are **not** re-emitted as setters on child shapes

The generated setters target the mutable proxy runtime (`RdfProxy.asMutable(...)`). They throw on read-only proxies.

## Polymorphic Properties (`hsd:oneOf`)

A property can declare a polymorphic range by listing multiple shape IRIs under `hsd:oneOf`. The generator emits a synthetic Java `sealed interface` whose `permits` clause lists each referenced shape, and types the property as that union.

### Naming

The synthetic union is named `<Shape><Property>Value` — for `ex:CollectionShape_items` on `ex:CollectionShape`, the generated interface is `CollectionItemsValue`.

### Ontology

```turtle
ex:CollectionShape_items
    a hsd:Property ;
    rdfs:label "items" ;
    hsd:path ex:items ;
    hsd:oneOf ( ex:ContainerShape ex:DataResourceShape ) ;
    hsd:maxCount -1 .
```

### Generated Output

```java
// CollectionItemsValue.java — synthetic sealed union
@Rdf
public sealed interface CollectionItemsValue permits Container, DataResource {
}

// Container.java — each permitted shape becomes non-sealed and implements the union
@Rdf @Type("https://example.org/ontology#Container")
public non-sealed interface Container extends CollectionItemsValue { ... }

// Collection.java — property is typed as the union
@Predicate("https://example.org/ontology#items")
List<CollectionItemsValue> items();
```

The synthetic union has no predicates of its own, so it does **not** get its own `.context.jsonld`. In the enclosing shape's context, the union property is mapped with `@type: @id` (same as nested shapes / URI / enum properties).

### Runtime Dispatch

At runtime, the `UnionResolver` in the core `rdf/` module inspects each value's `rdf:type` triples and selects the matching permit. See [CLAUDE.md → Sealed-interface unions](../CLAUDE.md#sealed-interface-unions) for the dispatch algorithm.

## Example

### Ontology (`src/main/ontology/domain.ttl`)

```turtle
@prefix hsd:  <https://hypersona.org/sdk/domain#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .
@prefix ex:   <https://example.org/ontology#> .

ex:PersonShape
    a hsd:Shape ;
    rdfs:label "Person" ;
    hsd:targetClass ex:Person ;
    hsd:jsonLdContext <https://example.org/contexts/person.jsonld> ;
    hsd:property ex:PersonShape_name, ex:PersonShape_age, ex:PersonShape_email .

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
```

### Generated Output (`Person.java`)

```java
package com.example.domain;

import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.annotation.*;
import org.hypersona.sdk.rdf.validation.ValidationResult;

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

  default void validate() {
  }

  default ValidationResult validationResult() {
    return ValidationResult.valid();
  }
}
```

Both `validate()` and `validationResult()` are intercepted at runtime by the proxy handler — the default bodies are never executed. See [validation.md](./validation.md) for the full validation model.

### Generated JSON-LD Context (`Person.context.jsonld`)

```json
{
  "@context": {
    "name": "https://example.org/ontology#name",
    "age": "https://example.org/ontology#age",
    "emails": "https://example.org/ontology#email"
  }
}
```

## Architecture

```
rdf-generator/                    Core generation logic (no Gradle dependency)
├── OntologyParser                Reads RDF files → ParsedOntology
├── JavaInterfaceGenerator        ParsedOntology → @Rdf Java interfaces (via JavaPoet + raw-source templating for sealed unions)
├── JavaEnumGenerator             ParsedOntology → @RdfEnum Java enum classes (via JavaPoet)
├── JsonLdContextGenerator        ParsedOntology → JSON-LD context documents
├── UnionPlan                     Computes synthetic sealed unions for hsd:oneOf properties
├── RdfGenerator                  Facade orchestrating the full pipeline
└── ontology/
    ├── ParsedOntology            Holds shapes + enumerations with IRI-indexed lookup
    ├── HsdShape                  Shape proxy (name, type IRI, properties, contexts)
    ├── HsdPropertyDef            Property proxy (path, datatype, cardinality, isUnion/hsd:oneOf members)
    ├── HsdEnumeration            Enumeration proxy (name, members)
    └── HsdMember                 Enumeration member proxy (name, IRI)

rdf-generator-gradle/             Gradle plugin
├── RdfGeneratorPlugin            Registers extension + task
├── RdfGeneratorExtension         DSL configuration interface
└── GenerateRdfInterfacesTask     @CacheableTask calling RdfGenerator

rdf-generator-vocabulary/         Vocabulary constants
└── HsdVocabulary                 String constants for all hsd: IRIs
```

## Design Decisions

1. **Custom vocabulary over SHACL** — simpler for business analysts; the full vocabulary fits on a single page.
2. **JavaPoet for code generation** — type-safe source generation, clean formatted output.
3. **Core logic separate from Gradle** — reusable for future CLI tools or other build systems.
4. **Generated interfaces are fully compatible** with the existing `RdfProxy` runtime — no runtime changes needed.
5. **JSON-LD contexts generated alongside interfaces** — the ontology is the single source of truth for both the Java API and JSON-LD serialization.
