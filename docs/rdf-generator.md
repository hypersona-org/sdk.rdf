# RDF Generator

Code generation pipeline that reads domain ontology files (Turtle, NQuads, JSON-LD) and produces `@Rdf`-annotated Java interfaces, JSON-LD context documents, and JSON Schema (Draft 2020-12) documents. Business analysts define domain objects in a custom RDF vocabulary (`hsd:`), and the generator turns them into type-safe Java interfaces compatible with the `RdfProxy` runtime, plus the linked-data wire-format artefacts for HTTP / MCP consumers.

## Modules

| Module | Artifact | Description |
|--------|----------|-------------|
| `rdf-generator` | `org.hypersona.sdk:rdf-generator` | Core library — ontology parsing, Java interface / JSON-LD context / JSON Schema generation |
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
    jsonSchemaDir = layout.buildDirectory.dir("generated/resources/jsonschema")
    generateJsonLdContext = true
    generateJsonSchema = true        // opt in to emit JSON Schema documents
    generateSetters = false          // opt in to emit setter methods alongside getters
    defaultPackage = "com.example.domain"
}
```

Place ontology files (`.ttl`, `.nq`, `.jsonld`) in `src/main/ontology/`. Run:

```bash
./gradlew generateRdfInterfaces
```

Generated Java sources, JSON-LD contexts, and JSON Schemas appear in the build directory and are automatically wired into the main source set.

The task empties each output directory that lies inside the build directory before it writes, so a shape you remove from the ontology leaves no stale interface, context or schema behind. Only a strict subdirectory of the build directory is emptied, compared by real location so a symbolic link cannot lead outside it; the build directory itself and any directory outside it are never emptied. Give the task output directories of its own: anything else written there is removed.

### Programmatic Usage

The canonical form takes an `RdfGeneratorOptions` record (use the builder for ergonomics):

```java
var options = RdfGeneratorOptions.builder("com.example.domain")
        .generateJsonLdContexts(true)
        .generateJsonSchema(true)
        .generateSetters(false)
        .build();
var generator = new RdfGenerator(options);

ParsedOntology ontology = generator.generate(
    Path.of("src/main/ontology"),
    Path.of("build/generated/sources/rdf"),
    Path.of("build/generated/resources/rdf"),
    Path.of("build/generated/resources/jsonschema")  // pass null to skip JSON Schema
);
```

The previous positional constructors (`RdfGenerator(String, boolean, ...)`) remain available as `@Deprecated` shims that delegate to `RdfGeneratorOptions`.

## The `hsd:` Vocabulary

Namespace: `https://hypersona.org/sdk/domain#`

The vocabulary is language-agnostic — ontology files contain no references to Java, packages, or any target language.

### Classes

| Class | Purpose |
|-------|---------|
| `hsd:Shape` | A domain object — generates one `@Rdf` Java interface |
| `hsd:Property` | A property on a shape — generates one `@Predicate`-annotated method |
| `hsd:Enumeration` | A closed set of named values (e.g., status codes) — generates one `@RdfEnum` Java enum |
| `hsd:Package` | A distributable bundle grouping shapes and enumerations — parsed for metadata only, not projected into generated code |

### Shape Properties

| Property | Description |
|----------|-------------|
| `hsd:targetClass` | The `rdf:type` IRI this shape represents |
| `hsd:property` | Links shape to its property definitions |
| `hsd:jsonLdContext` | JSON-LD context URIs. Repeatable on one shape. A shape that `hsd:extends` another also takes the parent's contexts, parent first, then its own. A repeated IRI stays where it first appeared |
| `hsd:extends` | Shape inheritance (parent shape IRI) |
| `hsd:name` | Explicit type name override |
| `hsd:icon` | Name of an icon for the shape, at most one, as a plain string (see [Icons](#icons)) |
| `rdfs:label` | Fallback name for the generated type |

### Property Properties

| Property | Description |
|----------|-------------|
| `hsd:path` | The predicate IRI |
| `hsd:datatype` | XSD datatype IRI (literal property) |
| `hsd:nodeShape` | Reference to another `hsd:Shape` (nested object) |
| `hsd:enumeration` | Reference to an `hsd:Enumeration` |
| `hsd:uri` | Marks the property as an external URI reference |
| `hsd:class` | On an `hsd:uri` property: a class the linked resource has, like `sh:class`. Repeat it for several classes (see [What a link points to](#what-a-link-points-to-hsdclass)) |
| `hsd:anyValue` | Marks the property as holding any RDF value, an IRI or a literal of any datatype (see [Any-value properties](#any-value-properties-hsdanyvalue)) |
| `hsd:oneOf` | List of shape IRIs forming a polymorphic range — generates a sealed interface (see [Polymorphic Properties](#polymorphic-properties-hsdoneof)) |
| `hsd:minCount` | Minimum cardinality (0 = optional, 1+ = required) |
| `hsd:maxCount` | Maximum cardinality (1 = single, -1 = unbounded) |
| `hsd:minLength` | The fewest characters a literal has (see [Minimum length](#minimum-length-hsdminlength)) |
| `hsd:searchable` | How the property is searched, `"value"` or `"text"` (see [Searchable properties](#searchable-properties-hsdsearchable)) |
| `hsd:name` | Explicit accessor name override |
| `rdfs:label` | Fallback name for the generated accessor |

### Enumeration Properties

| Property | Description |
|----------|-------------|
| `hsd:member` | Member value IRI — repeatable |
| `hsd:name` / `rdfs:label` | Name for the enumeration and its members |

The generator derives a base IRI from the common namespace prefix of all member IRIs and emits `@RdfEnum(baseIri)` on the generated enum class. Member IRIs that match `baseIri + CONSTANT_NAME` require no further annotation; those that don't receive `@RdfValue("<member IRI>")` on the constant.

### Package Properties

| Property | Type | Description |
|----------|------|-------------|
| `hsd:slug` | `Optional<String>` | Short machine-readable identifier for the package |
| `hsd:packageVersion` | `Optional<String>` | Version string (e.g. `"1.0.0"`) |
| `hsd:contains` | `List<String>` | IRIs of the `hsd:Shape` or `hsd:Enumeration` resources bundled in this package |
| `hsd:dependsOn` | `List<String>` | IRIs of other `hsd:Package` resources this package depends on |
| `hsd:packageOwner` | `Optional<String>` | Lexical form of the package owner identifier (`xsd:anyURI` literal) |
| `hsd:icon` | `Optional<String>` | Name of an icon for the package (see [Icons](#icons)) |

Example:

```turtle
@prefix hsd: <https://hypersona.org/sdk/domain#> .

<#widgets> a hsd:Package ;
    hsd:slug "widgets" ;
    hsd:packageVersion "1.0.0" ;
    hsd:contains <#Widget>, <#Sprocket> .
```

> **Packages are not projected.** No Java interface, JSON-LD context, or JSON Schema document is emitted for `hsd:Package` resources. They exist in the parse model only (`ParsedOntology.packages()`).

### Icons

`hsd:icon` names an icon for a shape or a package: one plain string literal such as `"tasks"`. `HsdShape.icon()` and `HsdPackage.icon()` read it. The vocabulary does not fix the names; the application that shows icons keeps the list it accepts and decides what to show when a shape gives none (Hypersona's ShapeHub falls back to the package's icon). The property has no `rdfs:domain`, because RDFS reads two domains as "both" and the icon is given on either kind of node.

```turtle
<#tasks> a hsd:Package ; hsd:slug "tasks" ; hsd:packageVersion "1.0.0" ; hsd:icon "tasks" ;
    hsd:contains <#Task>, <#Tag> .
<#Tag> a hsd:Shape ; hsd:targetClass <https://example.org/Tag> ; hsd:icon "tags" .
```

> **Icons are not projected.** The generators emit the same Java interface, JSON-LD context and JSON Schema whether or not a shape gives an icon.

> **Dangling-contains diagnostics.** If a `hsd:contains` IRI does not resolve to any known `hsd:Shape` or `hsd:Enumeration` in the merged ontology index, the parser records an `OntologyDiagnostic` with code `DANGLING_CONTAINS` and severity `WARNING` in `ParsedOntology.diagnostics()`.

## Type Mapping

### XSD Datatype to Java

| XSD Datatype | Java Type |
|-------------|-----------|
| `xsd:string` | `String` |
| `xsd:integer` | `Integer` |
| `xsd:int` | `int` |
| `xsd:dateTime` | `OffsetDateTime` |
| `xsd:boolean` | `Boolean` |
| `rdf:JSON` | `String` holding the JSON text; the `@Predicate` names `rdf:JSON`, so the setter writes an `rdf:JSON` literal |

### XSD datatype to JSON

`LiteralDatatype` holds one row per literal datatype, and the JSON-LD context, the JSON Schema and `ShapeValidator` all read it. The guarantee is one rule: `ShapeValidator` accepts a literal only if framing it with native types against the generated context yields JSON that the generated schema accepts, in both bundlings. So data a write accepted can always be read back. The rule does not run the other way. Where the schema is looser than the validator, a client can send JSON the schema accepts and the validator rejects, which fails safe.

The rows follow Titanium 1.7. With native types on, framing turns only `xsd:boolean`, `xsd:integer`, `xsd:int`, `xsd:long`, `xsd:double` and `xsd:float` literals into JSON natives, and a term coerced to one of those types no longer compacts them. Every other datatype is coerced and travels as its lexical form in a JSON string. Titanium reads `true` and `false` as booleans ignoring case, but XSD already rejects other casings such as `TRUE`, so only the two lowercase labels reach it. It reads integers with `Long.parseLong` and doubles with `Double.parseDouble`, and throws on a label those cannot read or on a double that is not finite. With native types on it also leaves an `rdf:JSON` literal a typed string; `RdfToJsonLdConverter` converts that literal with native types off, so a term typed `@json` frames it as the JSON it holds.

A property of `rdf:JSON` holds one JSON value (JSON-LD 1.1 JSON literals), such as a JWK. Under a term typed `@json` a JSON array is one value, not a list, so declare such a property with `hsd:maxCount 1`.

| Datatype | JSON when written | JSON when framed | Context coerces | JSON Schema | Literals the validator accepts |
|----------|-------------------|------------------|-----------------|-------------|--------------------------------|
| `xsd:string` | string | string | no | `string` | `xsd:string` |
| `rdf:langString` | `{"@value", "@language"}` | `{"@value", "@language"}` | no | object with required `@value` and `@language` strings | `rdf:langString` |
| `xsd:boolean` | `true` or `false` | `true` or `false` | no | `boolean` | `xsd:boolean` labelled `true` or `false` |
| `xsd:integer`, `xsd:long` | integer | integer | no | `integer` in the `xsd:long` range | `xsd:integer`, `xsd:long`, `xsd:int` in the `xsd:long` range, with no whitespace |
| `xsd:int` | integer | integer | no | `integer` in the `xsd:int` range | `xsd:integer`, `xsd:long`, `xsd:int` in the `xsd:int` range, with no whitespace |
| `xsd:double`, `xsd:float` | number | number | no | `number` | finite `xsd:double` and `xsd:float`, and `xsd:integer`, `xsd:long`, `xsd:int` in the `xsd:long` range with no whitespace |
| `xsd:decimal` | string | string | yes | `string` with a decimal `pattern` | `xsd:decimal` matching the pattern |
| `xsd:nonNegativeInteger`, `xsd:positiveInteger`, `xsd:nonPositiveInteger`, `xsd:negativeInteger`, `xsd:unsignedLong`, `xsd:unsignedInt`, `xsd:unsignedShort`, `xsd:unsignedByte`, `xsd:short`, `xsd:byte` | integer or string | string | yes | `oneOf` an `integer` in the type's range and a `string` with a sign `pattern` | the declared type, matching the sign pattern |
| `xsd:dateTime` | string | string | yes | `string` with `format: date-time` and an RFC 3339 `pattern` that excludes the `-00:00` offset | `xsd:dateTime` matching the pattern |
| `rdf:JSON` | any JSON value | the same JSON value | yes, to `@json` | `{}` (any JSON) | `rdf:JSON` whose label is one JSON value |
| any other datatype | string | string | yes | `string` | the declared type |

The validator also checks that the label is a valid value of both the declared datatype and the literal's own datatype, so `"9000000000"^^xsd:long` fails a property declared `xsd:int` and `"5.0"^^xsd:integer` fails a property declared `xsd:double`. A literal that is valid XSD but cannot frame fails with `UNPARSEABLE` and a message that names the reason. The validator is stricter than XSD in these cases:

- `xsd:boolean` accepts only `true` and `false`. Titanium frames `"1"` and `"0"` as typed value objects, which the `boolean` schema rejects. Rewriting them on read would change the stored data, so the validator rejects them on write instead.
- `xsd:dateTime` needs a time zone, a four-digit year, an hour below 24 and at most nine fraction digits. The framed string must pass `format: date-time`, which follows RFC 3339. Dropping the format would hide the timestamp format from clients, so the validator rejects the other XSD forms instead.
- `xsd:dateTime` cannot use the `-00:00` offset. RFC 3339 allows it as an unknown offset and XSD accepts it, but the `date-time` format of networknt (1.5.8 and 2.0.7) rejects it, so a stored value would frame to a string that those engines refuse. The pattern leaves it out, which makes the schema and `ShapeValidator` reject it together. `+00:00` and `Z` stay valid.
- `xsd:integer` must fit the `xsd:long` range, and native integer types must have no surrounding whitespace, because Titanium reads them with `Long.parseLong`.
- `xsd:double` and `xsd:float` must be finite, so `INF`, `-INF`, `NaN` and `1e400` fail.
- Coerced datatypes with a pattern must match it, so `"-0"^^xsd:nonNegativeInteger` and labels with surrounding whitespace fail.

The schema is looser than the validator in these cases. The schema accepts the JSON and the validator rejects the literal it parses to:

- `xsd:date`, `xsd:time`, `xsd:duration`, `xsd:gYear`, `xsd:gYearMonth`, `xsd:gMonth`, `xsd:gDay`, `xsd:gMonthDay`, `xsd:language`, `xsd:anyURI` and the other datatypes without a pattern have a plain `string` schema, so any string passes the schema.
- The `string` branch of an integer subtype checks only the sign, so an out-of-range digit string such as `"32768"` for `xsd:short` passes the schema.
- The `integer` branch of `xsd:nonNegativeInteger` and `xsd:positiveInteger` has no maximum. JSON-LD writes a very large JSON integer in exponent form, which is not a valid integer label.
- For `xsd:double` and `xsd:float`, JSON-LD parses a number without a fraction below 10^21 to `xsd:integer`. A value beyond the `xsd:long` range in that span, such as `100000000000000000000`, cannot frame. The `number` schema cannot exclude it without also excluding valid doubles, so the validator is the guard. The validator also rejects a JSON number that parses to a double beyond the double range, such as `1e400`.
- The `xsd:dateTime` pattern checks only the shape of the string, and a schema that asserts `format: date-time` still rejects a calendar date such as `2026-02-30`. The pattern and the format accept these values, and the validator rejects them:
  - an offset beyond `±14:00`, such as `+15:00` or `+14:01`;
  - year `0000`, which RDF4J rejects as an XSD 1.0 year;
  - the leap second `23:59:60Z`, which the format accepts on a real leap-second date such as `2016-12-31T23:59:60Z`.
- For `xsd:float`, the `number` schema accepts a JSON number beyond the float range, such as `1e308`, and the validator rejects the literal it parses to. The check is RDF4J's, which does not reject every value beyond the range, so `1e39` passes both.
- A JSON number whose exponent no double can hold, such as `1e999999999999` on an `xsd:double` property, passes the `number` schema, but the JSON-LD parser throws on it before the validator runs.

### Non-Literal Property Types

| Property flag | Java Type |
|---------------|-----------|
| `hsd:uri true` | `java.net.URI` |
| `hsd:enumeration <Enum>` | Generated enum type (e.g. `Status`) — annotated with `@RdfEnum` |
| `hsd:nodeShape <Shape>` | Generated interface type (e.g. `Address`) |
| `hsd:oneOf <ShapeA>, <ShapeB>` | Generated synthetic sealed interface (e.g. `CollectionItemsValue`) permitting each referenced shape. Name the shapes with commas: an RDF list, `( … )`, is not read |
| `hsd:anyValue true` | `org.eclipse.rdf4j.model.Value` |

### Any-value properties (`hsd:anyValue`)

Some vocabularies let one property hold a string in one document, an IRI in the next and a typed literal in a third. The ODRL `rightOperand` is one: `"todo"`, `{"@id": "https://example.org/shapes#Todo"}` and `{"@value": "2027-01-01T00:00:00Z", "@type": "xsd:dateTime"}` are all valid. Mark such a property `hsd:anyValue true`:

```turtle
ex:ConstraintShape_rightOperand a hsd:Property ;
    rdfs:label "rightOperand" ;
    hsd:path odrl:rightOperand ;
    hsd:anyValue true ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .
```

- The Java binding is typed RDF4J `Value` (`Optional<Value>`, `List<Value>` by cardinality). The getter returns the term as it is in the model. The setter writes the term unchanged: build it with `Values.literal(...)` or `Values.iri(...)`.
- The context maps the term without `@type`, so a string frames as a string, an IRI as `{"@id": ...}` and any other literal as a value object that names its datatype.
- The schema is `{}` (any JSON), or an array of it for a multi-valued property. With an `hsd:minLength` of 3 it is `{"minLength": 3}`, which bounds a plain string only: a value object such as `{"@value": "ab", "@type": ...}` passes the schema, and `ShapeValidator` refuses it.
- `ShapeValidator` accepts every term and still checks `hsd:minCount`, `hsd:maxCount` and `hsd:minLength`.

The marker wins over `hsd:datatype` and `hsd:uri` on the same property. Do not combine it with `hsd:enumeration`, `hsd:nodeShape` or `hsd:oneOf`. Use it only where the vocabulary really leaves the value open: the code that reads the value has to check its kind itself.

### What a link points to (`hsd:class`)

An `hsd:uri` property says that a value is a link, not what kind of resource it links to. Add `hsd:class` to say that. It works like `sh:class` in SHACL, and you can repeat it when the link may point to one of several classes:

```turtle
ex:Page-author a hsd:Property ;
    hsd:path schema:author ;
    hsd:uri true ;
    hsd:class schema:Person ;
    hsd:maxCount 1 .
```

- The parse model reads the classes as `HsdPropertyDef.linkClasses()`.
- The JSON Schema gives the property a `description`, `"A link to a resource of class https://schema.org/Person."`, with several classes in IRI order joined by `or`. On a multi-valued property the description sits on the array.
- The generated Java getter gets the same sentence as its Javadoc.
- The JSON-LD context does not change: the property still maps with `"@type": "@id"`.
- `ShapeValidator` does not check it. The linked resource usually lives in another document that a write does not load, so the class is a statement for readers and tools, not a write rule.

`hsd:class` on a property that is not `hsd:uri` (or that is `hsd:anyValue`) means nothing. The parser records an `OntologyDiagnostic` with code `LINK_CLASS_WITHOUT_URI` and severity `WARNING`.

### Minimum length (`hsd:minLength`)

`hsd:minLength` is the fewest characters a literal of the property has: one non-negative integer. A property without a value is not too short; `hsd:minCount` asks for a value.

```turtle
ex:Task-title a hsd:Property ;
    hsd:path schema:name ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 ;
    hsd:minLength 1 .
```

- A character is a Unicode code point, as in JSON Schema, so an emoji such as 😀 counts as one.
- `ShapeValidator` reports a shorter literal as `MIN_LENGTH`. It counts the lexical form of a literal of any datatype, and leaves IRIs and blank nodes alone.
- The JSON Schema gets `minLength` on the string that carries the text: on `items` for a multi-valued property, and on `@value` for `rdf:langString`. A datatype that JSON carries as a boolean, a number or any JSON value gets none.
- The SHACL gets `sh:minLength`. A property that takes literals and nodes (`hsd:anyValue`, or no value kind at all) gets `sh:or ( [ sh:nodeKind sh:BlankNodeOrIRI ] [ sh:minLength n ] )`, because SHACL measures an IRI too and refuses every blank node.
- A shape that `hsd:extends` another keeps the parent's minimum, also when it defines the property again under the same name and path. The higher of both counts. Where it defines the property again under the same name and another path, nothing of the parent's property is checked, its minimum included.
- `HsdPropertyDef.minLength()` returns what the property itself says. The Java binding and the JSON-LD context do not change.

Any other value, or more than one, sets no minimum. The parser records an `OntologyDiagnostic` with code `MIN_LENGTH_INVALID` and severity `ERROR`.

### Searchable properties (`hsd:searchable`)

`hsd:searchable` says how a property is searched. Only a marked property is meant for a search index, so long or private values stay out of it:

| Mark | Found by | Allowed on |
|------|----------|------------|
| `"value"` | The whole value, or a range of a date or a number | A literal, a link (`hsd:uri`) or an enumeration |
| `"text"` | The words in it | `xsd:string` and `rdf:langString` |

`HsdPropertyDef.searchable()` returns the mark as a `SearchUse`. The mark changes no schema, context, SHACL or Java binding, and `ShapeValidator` ignores it.

A property has at most one mark. A nested shape, a union, `hsd:anyValue` and `rdf:JSON` cannot be marked. A mark that cannot work is not read: `searchable()` is empty and `searchableProblem()` says why. `SearchMarks.problems(ontology)` lists all of them (`SEARCHABLE_INVALID`), and the properties that mark one path of a shape for two uses (`SEARCHABLE_TWO_USES`). The parser does not add these to `ParsedOntology.diagnostics()`: a registry refuses such a package when it is published, and still loads a version it stored before.

An index keeps a property under its `hsd:path`. A shape inherits the marks of the shapes it extends: where it marks an inherited path again, the nearer mark counts, and where it defines the path again without a mark, the inherited mark stays. How many properties of a shape may be marked is up to the index.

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
- `hsd:anyValue` properties → `void setXxx(Value value)` (an IRI is written as a link, any other term unchanged)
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
    hsd:oneOf ex:ContainerShape, ex:DataResourceShape ;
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

The synthetic union has no predicates of its own, so it does **not** get its own `.context.jsonld`. In the enclosing shape's context, the union property is mapped with `@type: @id` (same as nested-shape and URI properties), and the context also defines the type-scoped terms of every member shape, so an embedded member keeps its properties.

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

import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.hypersona.sdk.rdf.annotation.*;
import org.hypersona.sdk.rdf.validation.ValidationResult;

@Rdf
@Type("https://example.org/ontology#Person")
@JsonLdContext("https://example.org/contexts/person.jsonld")
public interface Person {

  @Id
  URI getId();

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

Contexts are JSON-LD 1.1 **type-scoped** — each shape's property mappings are nested under its short alias, so they only activate when a document declares `"@type": "<ShapeName>"`. The same short alias is used by the JSON Schema's `@type` const, letting the schema and context line up:

```json
{
  "@context": {
    "Person": {
      "@id": "https://example.org/ontology#Person",
      "@context": {
        "name": "https://example.org/ontology#name",
        "age": "https://example.org/ontology#age",
        "emails": { "@id": "https://example.org/ontology#email", "@container": "@set" }
      }
    }
  }
}
```

The mappings follow these rules:

- A literal property is coerced to its `hsd:datatype` when its [datatype row](#xsd-datatype-to-json) says so, so `"due": "2026-11-05T10:00:00Z"` becomes an `xsd:dateTime` literal. Datatypes that framing with native types turns into JSON natives (`xsd:boolean`, `xsd:integer`, `xsd:int`, `xsd:long`, `xsd:double`, `xsd:float`) are not coerced, nor are `xsd:string` and `rdf:langString`, so a framed document keeps `"age": 42` under its short key. Other integer types, such as `xsd:nonNegativeInteger`, are coerced and frame as strings (`"score": "7"`). The context defines the `xsd` prefix only when a coercion uses it.
- A multi-valued property (no `hsd:maxCount`, or one above 1) maps with `"@container": "@set"`, so a framed document keeps an array even for one value, as its schema requires.
- A shape's mappings include every property it inherits through `hsd:extends`, so a document typed `UrgentTodo` needs only the `UrgentTodo` context. A property the child redefines replaces the parent's mapping.
- An enumeration property maps each member's short name to the member IRI through a property-scoped context, so `"status": "OPEN"` becomes the member IRI. A full member IRI still works:

  ```json
  "status": {
    "@id": "https://schema.org/actionStatus",
    "@type": "@vocab",
    "@context": { "OPEN": "https://example.org/todo#status_open", "DONE": "https://example.org/todo#status_done" }
  }
  ```

- Nested-shape, `hsd:uri`, and `hsd:oneOf` properties map with `"@type": "@id"`.
- `hsd:anyValue` properties map without `@type`.
- The context also defines the type-scoped terms of every shape reached through `hsd:nodeShape` or `hsd:oneOf`, transitively. A Todo with an embedded `{"@type": "Checklist", "title": "Groceries"}` then keeps the checklist's properties with only the Todo context. A referenced shape without `hsd:targetClass` cannot be selected by `@type`, so its terms become a property-scoped `@context` on the `hsd:nodeShape` property that reaches it, and an untyped embedded node (an ODRL constraint, say) keeps its properties too. An untyped shape that nests itself gets its terms at the first level only. Typed shapes it nests are defined as above. The terms repeat on every property that reaches the shape, so an ontology with more than 1,000,000 terms is refused with an `IllegalArgumentException`. The terms of each shape count once, inherited ones and the members of an enumeration included, and again for every property that reaches an untyped shape.

A shape without `hsd:targetClass` falls back to a flat property-mapping context (no type scope).

### Generated JSON Schema (`Person.schema.json`)

When `generateJsonSchema = true`, one `<Name>.schema.json` document is emitted per shape, enumeration, and synthetic union. Schemas use the JSON-LD framing keywords (`@context`, `@id`, `@type`) and the **abbreviated short alias** for `@type` — pair with the generated context for full RDF round-trip:

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "$id": "Person.schema.json",
  "title": "Person",
  "type": "object",
  "properties": {
    "@context": {
      "default": "https://example.org/contexts/person.jsonld"
    },
    "@id": { "type": "string", "format": "uri-reference" },
    "@type": { "const": "Person" },
    "name": { "type": "string" },
    "age":  { "type": "integer" },
    "emails": { "type": "array", "items": { "type": "string" } }
  },
  "required": [ "@type", "name" ]
}
```

#### Linked-data conventions

- **`@id` is an IRI reference** — `format: "uri-reference"`, not `"uri"`. JSON-LD resolves a relative `@id` against the document's base (RFC 3986), so `"@id": ""` names the document's own resource. `uri-reference` rather than `iri-reference` because common validators (ajv-formats) only know the former.
- **Open-world by default** — `additionalProperties` is left at JSON Schema's default of `true`. Linked-data is open-world: documents may carry predicates beyond what the shape captures.
- **`@context` unconstrained** — JSON-LD permits `@context` as a string IRI, an inline object, an array, or `null`. The schema leaves the value-shape open and only carries a `default` derived from the shape's `hsd:jsonLdContext` declarations, including contexts inherited through `hsd:extends` (parent first). One IRI is a string. Several are an array.
- **`$id` is the schema's own filename** — relative URI matching the file (`Person.schema.json`), not the entity's `targetClass` IRI. This lets `$ref` resolution work and avoids confusion with the entity's `@id`.
- **Nested-shape and union references accept either an IRI string or an embedded object** — modelled as a `oneOf` between `{ type: "string", format: "uri" }` and a `$ref` to the embedded type's schema, matching JSON-LD's compact form where an entity can appear by IRI or inline.
- **Enum schemas** are strings constrained to the members' short names, which the generated context maps to the member IRIs, and to the member IRIs themselves. An enumeration without members gets `"not": {}`, so its schema accepts no value, as `ShapeValidator` does. It is not `"enum": []`, because JSON Schema validators such as ajv refuse to compile an empty `enum`.
- **Synthetic unions** (from `hsd:oneOf`) get their own `<Shape><Property>Value.schema.json` document — a `oneOf` over each member shape's schema. Same naming convention as the synthetic Java sealed interface.
- **Inherited properties** (`hsd:extends`) flatten into the child schema, mirroring the Java interface's superinterface chain.
- **Unresolved references fall back to `{ type: "string", format: "uri" }`** — consistent across nested-shape, enumeration, and union reference failures (the missing referent could only have been an IRI).

## SHACL shapes

`ShaclGenerator` maps every `hsd:Shape` to SHACL, so any RDF tool can check data against a Hypersona shape. It is not part of the Gradle plugin; call it in code:

```java
ParsedOntology ontology = new OntologyParser().parseAll(files);
ShaclGenerator shacl = new ShaclGenerator();

Model all = shacl.shapes(ontology);                     // every shape in one graph
Map<IRI, Model> byShape = shacl.shapesByShape(ontology); // each shape with the shapes it reaches
shacl.generate(ontology, outputDir);                    // <Name>.shacl.ttl per shape, plus shapes.shacl.ttl;
                                                        // every name is checked first: a name that is no plain file
                                                        // name, or two shapes whose file names differ only in case, is refused
String turtle = ShaclGenerator.turtle(all);
```

Each shape becomes a `sh:NodeShape` with the shape's own IRI, `rdfs:label` and `sh:targetClass`. Every property, inherited ones included, becomes a `sh:property` with `sh:path` and `sh:name`, and with what `ShapeValidator` checks:

| `hsd:` | SHACL |
|--------|-------|
| `hsd:minCount` 1 or more, `hsd:maxCount` 1 or more | `sh:minCount`, `sh:maxCount` |
| `hsd:datatype` | `sh:datatype`, or `sh:or` of the [accepted datatypes](#xsd-datatype-to-json) (an `xsd:integer` property also takes `xsd:int` and `xsd:long`), with the row's `sh:pattern` and its bounds as `sh:minInclusive` and `sh:maxInclusive`. `xsd:double` and `xsd:float` get the bounds `±Double.MAX_VALUE`, which reject `INF`, `-INF` and `NaN` as `ShapeValidator` does |
| `hsd:enumeration` | `sh:in` with the members |
| `hsd:nodeShape` | `sh:nodeKind sh:BlankNodeOrIRI` and `sh:node` |
| `hsd:oneOf` | `sh:nodeKind sh:BlankNodeOrIRI` and `sh:or` of `[ sh:class <targetClass> ; sh:node <shape> ]` per shape that has a target class |
| `hsd:uri` | `sh:nodeKind sh:IRI` |
| `hsd:anyValue` | only the counts and the minimum length |
| `hsd:minLength` | `sh:minLength`, only on a property that takes literals (see [Minimum length](#minimum-length-hsdminlength)) |

`ShaclGeneratorTest` runs RDF4J's SHACL engine and `ShapeValidator` on the same data and expects the same verdict. Where SHACL cannot say what `ShapeValidator` checks, the two differ:

- A reference that leads back to its own shape (a block with child blocks) gets no `sh:node`, because SHACL leaves recursive shapes undefined and RDF4J's engine fails on them. Its node kind and class stay. `ShapeValidator` checks such a nested node, and a SHACL engine only does when the node has the shape's target class.
- `hsd:class` is not written as `sh:class`. The linked resource usually lives in another document, and nothing checks it on write.
- RDF4J's engine counts a character outside the basic plane, such as an emoji, as two for `sh:minLength`. `ShapeValidator` counts one.
- An `rdf:JSON` literal gets `sh:datatype rdf:JSON` only. That it holds one JSON value has no SHACL form.
- A node whose type no shape targets is `MISSING` for `ShapeValidator`. SHACL does not look at it.
- For `hsd:oneOf`, `ShapeValidator` checks a node against every permitted shape whose class it has, and `sh:or` asks for one.
- A property that no value can satisfy (an enumeration without members, a union of shapes without a target class) gets `sh:maxCount 0`.

## Runtime artefacts

An application that loads `hsd:` packages at runtime gets the same artefacts in memory, with no files:

```java
ParsedOntology ontology = new OntologyParser().parse(in, RDFFormat.TURTLE, baseIri);

Map<IRI, JsonObject> contexts = new JsonLdContextGenerator().contexts(ontology);
Map<IRI, JsonObject> schemas = new JsonSchemaGenerator().schemas(ontology, Bundling.SELF_CONTAINED);

JsonObject todoSchema = schemas.get(Values.iri("https://example.org/todo#TodoShape"));
```

- `contexts` returns one `{"@context": ...}` document per shape, keyed by the shape IRI. It is the content that `generate(ontology, dir)` writes to `<Shape>.context.jsonld`.
- `schemas` returns one schema per shape and per enumeration, keyed by the shape or enumeration IRI. Synthetic unions have no IRI, so they have no entry of their own.
- `Bundling.FILE_REFS` returns the schemas that `generate(ontology, dir)` writes, with `"$ref": "<Name>.schema.json"`.
- `Bundling.SELF_CONTAINED` copies every schema that a schema references, directly or indirectly, under its own `$defs` and rewrites each `$ref` to `#/$defs/<Name>`. One schema then stands alone, for example as the `inputSchema` of an MCP tool. It has no `$id`, because a relative `$id` has no base to resolve against.

Both generators build JSON as `jakarta.json` trees. They run with the jackson-annotations 2.21 that Quarkus 3.40 applications enforce. The `jacksonAnnotationsFloorTest` task checks this on every build.

## Runtime shape validation

`ShapeValidator` checks a node against its `hsd:` shapes at runtime, with no generated Java interface:

```java
ShapeValidator validator = ShapeValidator.of(ontology);
ValidationResult result = validator.validate(model, Values.iri("urn:todo:1"));
```

The validator checks the focus node against every shape whose `hsd:targetClass` is one of the node's `rdf:type`s, including the properties that shape inherits through `hsd:extends`. It reports every problem at once, through the same [`ValidationResult`](validation.md) as proxy validation:

| `ErrorKind` | Reported when |
|-------------|---------------|
| `MISSING` | A property with `hsd:minCount` 1 or more has no value, or no shape targets the focus node's `rdf:type`. |
| `CARDINALITY` | A property has fewer values than `hsd:minCount` (but at least one), or more than `hsd:maxCount`. A `hsd:maxCount` of 0 or less means no limit. |
| `DATATYPE` | A value of an `hsd:datatype` property is not a literal that its [datatype row](#xsd-datatype-to-json) accepts. For example, an `xsd:int` literal satisfies `xsd:integer`, and an `xsd:integer` literal satisfies `xsd:double`. |
| `UNPARSEABLE` | A literal has an accepted datatype but its label is not valid for the declared datatype, such as `"tomorrow"^^xsd:dateTime`, or `"9000000000"^^xsd:integer` for an `xsd:int` property. |
| `NOT_IN_ENUMERATION` | A value of an `hsd:enumeration` property is an IRI that is not a member. |
| `NOT_AN_IRI` | A value of an `hsd:uri`, `hsd:enumeration`, `hsd:nodeShape`, or `hsd:oneOf` property is a literal, or an `hsd:uri` value is a blank node. |
| `MIN_LENGTH` | A literal has fewer characters than `hsd:minLength`, that of a shape it extends included. |
| `INVALID_SUBPROXY` | A value of an `hsd:oneOf` property has the `hsd:targetClass` of none of the permitted shapes. |

Each error carries the `hsd:Property` (`property`), the node checked (`focus`), and the offending value (`value`, null for a missing value). Its `path` is the property name. Errors in a nested node have the path `<property>.<nested property>` and that node as `focus`.

Follow these rules when you load data for validation:

- The validator checks a value of an `hsd:nodeShape` or `hsd:oneOf` property with the triples that `data` holds for it. If the referenced node lives in another document, load that document into `data` first. Otherwise the validator reports the node's required properties as missing.
- JSON-LD drops a string that is not a valid IRI under `"@type": "@id"` before any RDF exists. So `NOT_AN_IRI` only reaches data that arrives as a literal, for example in Turtle.

## Architecture

```
rdf-generator/                    Core generation logic (no Gradle dependency)
├── OntologyParser                Reads RDF files → ParsedOntology
├── JavaInterfaceGenerator        ParsedOntology → @Rdf Java interfaces (via JavaPoet + raw-source templating for sealed unions)
├── JavaEnumGenerator             ParsedOntology → @RdfEnum Java enum classes (via JavaPoet)
├── JsonLdContextGenerator        ParsedOntology → type-scoped JSON-LD contexts
├── JsonSchemaGenerator           ParsedOntology → JSON Schema documents (orchestrator)
│   ├── ShapeSchemaWriter         Per-shape schema (framing + property dispatch + inheritance walk)
│   ├── EnumSchemaWriter          Per-enumeration schema (URI-string with member-IRI enum)
│   ├── UnionSchemaWriter         Per-synthetic-union schema (oneOf over member refs)
│   └── SchemaBundler             Inlines referenced schemas under $defs for Bundling.SELF_CONTAINED
├── ShaclGenerator                ParsedOntology → SHACL node shapes (RDF4J Model, Turtle files)
├── JsonSchema                    Typed in-memory model (Lombok @Value @Builder) with a jakarta.json tree form
├── PrettyJson                    Writes generated JSON files with Jackson's pretty printer
├── validation/
│   ├── ShapeValidator            Checks RDF nodes against hsd: shapes at runtime → ValidationResult
│   └── SearchMarks               Finds the hsd:searchable marks that cannot work
├── LiteralDatatype               Datatype table read by the context, the schema and the validator
├── XsdToJsonSchemaType           XSD datatype IRI → JSON Schema type fragment from its LiteralDatatype row
├── UnionPlan                     Computes synthetic sealed unions for hsd:oneOf properties
├── RdfGenerator                  Facade orchestrating the full pipeline
├── RdfGeneratorOptions           Record + builder for generator configuration
└── ontology/
    ├── ParsedOntology            Holds shapes, enumerations, packages, and diagnostics with IRI-indexed lookup
    ├── HsdShape                  Shape proxy (name, type IRI, properties, contexts, icon)
    ├── HsdPropertyDef            Property proxy (path, datatype, cardinality, minimum length, search use, isUnion/hsd:oneOf members)
    ├── MinLengths                The hsd:minLength of a shape's properties, inherited ones included
    ├── SearchUse                 How a property is searched (VALUE, TEXT)
    ├── HsdEnumeration            Enumeration proxy (name, members)
    ├── HsdMember                 Enumeration member proxy (name, IRI)
    ├── HsdPackage                Package proxy (slug, version, contains, dependsOn, owner, icon) — parse model only
    └── OntologyDiagnostic        Diagnostic record (severity WARNING/ERROR, code, message, subjectIri, targetIri, sourceFile)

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
6. **JSON Schemas favour linked-data semantics over closed-world strictness** — open `additionalProperties`, unconstrained `@context`, abbreviated `@type` const matching the type-scoped context. Schemas describe the *shape* of valid documents without forbidding linked-data extensibility.
