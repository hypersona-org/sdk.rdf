# AGENTS.md

Guidance for coding agents (Claude Code reads it through `CLAUDE.md`) and for people new to this repository.

## Working on Hypersona

This SDK is part of Hypersona, a personal data store: "Hypersona exists so a person, not an app or an agent, owns their typed data." The main consumer is the server in [thundr-be/hypersona-app](https://github.com/thundr-be/hypersona-app), which pins a released version of this SDK from GitHub Packages and uses the proxies, the JSON-LD converters, the generated contexts and schemas, and `ShapeValidator`.

| Repository | What it is |
| --- | --- |
| [hypersona-app](https://github.com/thundr-be/hypersona-app) | The server: one Quarkus process with LWS, MCP, ShapeHub and the OAuth authorization server, plus the website. Holds the product docs, owner decisions and roadmap under `docs/engineering/`. |
| sdk.rdf (this one) | Java RDF SDK, released with release-please. Moved from thundr-be/sdk.rdf to hypersona-org on 18 Dec 2026; PR numbers in older commit messages and the changelog point at the old address, which GitHub redirects. |
| [hypersona-design-system](https://github.com/thundr-be/hypersona-design-system) | Vue 3 components, `@thundr-be/hypersona-ui`. |
| [infra](https://github.com/thundr-be/infra) | OpenTofu: homelab runners, Tailscale, Cloudflare DNS, Scaleway staging and production, Build's Cloudflare resources. |
| [hypersona-org](https://github.com/hypersona-org) | Since 9 Dec 2026: the TypeScript SDK (`sdk`), developer.hypersona.org (`developer-docs`), Hypersona Build (`build`), the coding-agent plugin, the ShapeHub GitHub Action, the apps and, since 18 Dec 2026, this SDK. None of the others use this SDK directly. |

The full rules are the [working agreement](https://github.com/thundr-be/hypersona-app/blob/main/docs/engineering/reference/working-agreement.md). The ones that matter most here:

- One pull request per slice, on a fresh branch from current `main` (never a reused branch that carries old commits), with acceptance criteria and what ran in the body. Do not stack pull requests.
- A change the server needs (like F4, #133) lands here first. The hypersona-app pull request states the merge order and builds against the merged or released SDK.
- Merging needs green checks on the head, re-read right before the merge, and a squash merge with the SHA guard. Anything beyond a mechanical change needs an independent review PASS from a separate session on the exact head SHA. No self-approval, no auto-merge, no admin override. The Sonar gate (SonarQube Cloud organization `hypersona-org`, project `hypersona-org_sdk.rdf`) passes with no open issue on the pull request, and the squash title has a Conventional Commits prefix, or release-please skips it.
- Publishing a release (merging the release-please pull request) is publication: Laurens decides. A breaking change to a public API or a data format needs an independent review and a `!` commit.
- CI (`.github/workflows/ci.yaml`) runs the tests in one job and the SonarQube Cloud analysis in a second, which signs in secretless: `SonarSource/sonarqube-auth-action` trades the job's GitHub OIDC token for a short-lived token scoped to `hypersona-org_sdk.rdf`, so the repository needs no `SONAR_TOKEN` (Laurens, 18 Dec 2026). Pull requests from forks get no OIDC token and skip the analysis.
- CI and the release run on GitHub-hosted runners (`ubuntu-latest`): the repository is public, so it never uses the homelab runners, where a fork's pull request could run code (Laurens, 18 Dec 2026). Do not change runner labels or workflow permissions without Laurens.
- Never weaken, skip or delete a test to get green. Say what ran and what did not; do not report tests as passing when they did not run.
- The SDK is MPL-2.0 (`LICENSE`), copyright Thundr CommV, and every published POM says so. A file copied from another project keeps its own license header and ships that license (see `LinearNodeMapBuilder` and `META-INF/LICENSE-titanium-json-ld.txt`). Only add code under a license compatible with MPL-2.0 (Apache-2.0, MIT, BSD, EPL-2.0, MPL-2.0).
- Synthetic data only. Never read or print secrets or tokens.
- Linear for issues (team Thundr, `THU-` numbers), never GitHub issues.

## Project Overview

Hypersona RDF SDK — a Java 25 multi-module library for type-safe RDF data access using annotation-driven dynamic proxies, built on RDF4J with Titanium JSON-LD integration, plus a Quarkus REST integration layer.

## Modules

| Module | Path | Artifact | Description |
|--------|------|----------|-------------|
| `rdf` | `rdf/` | `org.hypersona.sdk:rdf` | Core library — proxy binding, builder API, JSON-LD conversion |
| `quarkus-rest` | `quarkus-rest/` | `org.hypersona.sdk:rdf-quarkus-rest` | Quarkus REST — `MessageBodyReader`/`Writer` for `@Rdf` proxies |
| `quarkus-rdf` | `quarkus-rdf/` | `org.hypersona.sdk:rdf-quarkus` | CDI producers wiring the converters and `RdfBodyHandler` from `rdf.*` config (`quarkus.rdf.*` before 4.5.0, still read) |
| `rdf-bom` | `rdf-bom/` | `org.hypersona.sdk:rdf-bom` | BOM aligning the published SDK artifacts |
| `rdf-generator-vocabulary` | `rdf-generator-vocabulary/` | `org.hypersona.sdk:rdf-generator-vocabulary` | `HsdVocabulary` constants for the `hsd:` ontology namespace |
| `rdf-generator` | `rdf-generator/` | `org.hypersona.sdk:rdf-generator` | Code generator — transforms RDF ontologies into `@Rdf` Java interfaces, JSON-LD contexts, and JSON Schemas |
| `rdf-generator-gradle` | `rdf-generator-gradle/` | `org.hypersona.sdk:rdf-generator` | Gradle plugin wrapping the code generator (`org.hypersona.sdk.rdf-generator`) |

The root `build.gradle.kts` is orchestration-only (sonar plugin). Each module has its own `build.gradle.kts`.

## Build & Test Commands

```bash
./gradlew build                          # Build all modules and run all checks
./gradlew :rdf:build                     # Build core module only
./gradlew :quarkus-rest:build            # Build Quarkus REST module only
./gradlew :rdf-generator:build           # Build code generator module only
./gradlew :rdf-generator-gradle:build    # Build Gradle plugin module only
./gradlew test                           # Run all tests across all modules
./gradlew :rdf:test                      # Run core module tests only
./gradlew :quarkus-rest:test             # Run Quarkus REST module tests only
./gradlew :rdf-generator:test            # Run code generator tests only
./gradlew :rdf-generator-gradle:functionalTest  # Run Gradle plugin functional tests
./gradlew :rdf:test --tests "ClassName"  # Run a single test class in core module
./gradlew :rdf:test :rdf:jacocoTestReport  # Run tests with JaCoCo coverage report
./gradlew publish                        # Publish to GitHub Packages, maven.pkg.github.com/hypersona-org/sdk.rdf (requires GITHUB_ACTOR and GITHUB_TOKEN)
```

CI runs on Java 25 (Temurin), and the compiler toolchain targets Java 25 too (`build.gradle.kts`), so consumers need Java 25.

### Dependency verification

`gradle/verification-metadata.xml` pins a SHA-256 checksum for every artifact the build resolves (libraries, plugins and their POMs). Gradle's built-in dependency verification checks each download against it, so a tampered or unlisted artifact fails the build with `Dependency verification failed`. Signatures are not verified (`verify-signatures` is false); only checksums.

When the build fails because a dependency is missing from the file, regenerate the entries and review the diff before you commit:

```bash
./gradlew --write-verification-metadata sha256 assemble test jacocoTestReport jacocoTestCoverageVerification functionalTest publishToMavenLocal
```

Only the checksums that changed should differ. Do not hand-edit a hash to make a failure go away, and never commit a regenerated file without looking at what changed.

Dependabot's Gradle updates are expected to refresh the file in the same pull request. When a Dependabot pull request fails with a verification error, run the command above on its branch and push the result.

## Architecture

### Core module (`rdf/`)

Source root: `rdf/src/main/java/org/hypersona/sdk/rdf/`

#### Proxy (`proxy/`)
Annotation-driven proxy binding using `java.lang.reflect.Proxy`. Interfaces annotated with `@Rdf` are bound to RDF models at runtime:
- **RdfProxy** — main entry point: `as(Class<T>)` for read-only proxies, `asMutable(Class<T>)` for mutable proxies (works on cloned model, original never modified), `asOptional()` for type-validated optional access, `fromProxy()` to extract RdfProxy from a proxy instance, `create(Class<T>, ...)` to build a fresh mutable proxy
- **RdfProxyInvocationHandler** — maps proxy method calls to RDF operations via `GETTERS`/`LIST_GETTERS` dispatch maps
- **MutableRdfProxy** — extends RdfProxy with `setLiteral()`, `setResource()`, `mergeModel()`
- **UnionResolver** — dispatches polymorphic reads/writes for sealed `@Rdf` unions (see "Sealed-interface unions" below)
- **Annotations**: `@Rdf`, `@Id`, `@Predicate(iri)`, `@Type(iri)`, `@RdfProxy`, `@JsonLdContext(uris)`, `@RdfEnum(baseIri)`, `@RdfValue(iri)`
- **Enum support**: enums annotated with `@RdfEnum` map constants to RDF IRIs by appending the constant name to a base namespace; individual constants can use `@RdfValue` to override. Resolved by `EnumRdfValueResolver` (bidirectional mapping with caching)
- **IRI/URI return types**: proxy getter methods annotated with `@Predicate` can return `IRI` (RDF4J) or `java.net.URI` directly, as well as `List<IRI>` and `List<URI>`
- **Any value**: a getter can return RDF4J `Value` (`Optional<Value>`, `List<Value>`) for a property that holds an IRI or a literal of any datatype; the setter takes a `Value` and writes it unchanged
- **InvocationHandlerUtils** — extracted utility for typed value extraction from RDF quads: `getString`, `getInt`, `getIri`, `getUri`, `getEnum`, and their list variants
- Setter methods on `@Rdf` interfaces use the same `@Predicate` annotation, `void` return, one parameter

##### Sealed-interface unions
A sealed interface annotated with `@Rdf` whose permits each carry a distinct `@Type` acts as a polymorphic union. At read time, `UnionResolver` inspects the subject's `rdf:type` triples and selects the unique matching permit; ambiguous matches are reduced via Java subtype specificity, and truly ambiguous or missing/unknown types fail fast (`tryResolve` returns empty for missing/unknown, still throws for malformed permits or unrelated ambiguity). On write, the setter guard (`validateUnionMember`) rejects any value that isn't an instance of the declared union type — a defence against type erasure on `List<UnionType>`.

Example (hand-authored):
```java
@Rdf sealed interface Item permits Document, Image {}
@Rdf @Type("urn:ex:Document") non-sealed interface Document extends Item { ... }
@Rdf @Type("urn:ex:Image")    non-sealed interface Image    extends Item { ... }
```

#### Builder (`builder/`)
Fluent API for constructing RDF graphs:
- **AbstractRdfBuilder** — template method pattern: subclass implements `build(RdfBuilder)`, returns `ModelWithId`
- **Rdf4jRdfBuilder** — fluent methods: `value()`, `iri()`, `type()`, `literal()`, `node()`

#### JSON-LD (`jsonld/`)
Bidirectional conversion between RDF4J models and JSON-LD:
- **JsonLdToRdfConverter** — JSON-LD string/TreeNode → RDF4J Model. It runs Titanium's expansion and `JsonLdToRdf` with `LinearNodeMapBuilder`, a patched copy of Titanium 1.7.0's `NodeMapBuilder` that collects values in lists with hash-set duplicate checks, so conversion is linear in the number of values (Titanium's own builder is quadratic). `W3cToRdfEquivalenceTest` (gated by `JSONLD_API_TESTS`) and `JsonLdToRdfEquivalenceTest` check the output equals `JsonLd.toRdf`
- **RdfToJsonLdConverter** — RDF4J Model → framed JSON-LD with context builder (contexts keep insertion order); optional `useNativeTypes` (constructor flag or `withNativeTypes(boolean)`, default `false`) emits `xsd:integer`/`xsd:double`/`xsd:boolean` as JSON natives; an `rdf:JSON` literal always frames as the JSON it holds (`@json`), native types or not
- **DocumentLoader variants** — `WhitelistDocumentLoader` (security), `CachingDocumentLoader`, `ResourceDocumentLoader` (classpath), `VerboseErrorDocumentLoader`

### Quarkus REST module (`quarkus-rest/`)

Source root: `quarkus-rest/src/main/java/org/hypersona/sdk/rdf/quarkus/`

JAX-RS integration for using `@Rdf` proxies as request/response body types:
- **RdfMessageBodyReader** — deserializes RDF content (Turtle, NQuads, RDF/XML, JSON-LD) into `@Rdf` proxy instances
- **RdfMessageBodyWriter** — serializes `@Rdf` proxies into RDF content; uses `@JsonLdContext` annotation for JSON-LD context, overridable via `JsonLdContextResolver` CDI bean; JSON-LD frame overridable via `JsonLdFrameResolver`
- **RdfBodyHandler** — core parsing/writing utility dispatching to RDF4J Rio or `JsonLdToRdfConverter`/`RdfToJsonLdConverter`; a `writeModel(..., nativeTypes)` overload forces native JSON types (used by the writer for `rdf.json-ld-native-types`)
- **RdfMediaTypes** — media type constants: `TEXT_TURTLE`, `APPLICATION_N_QUADS`, `APPLICATION_RDF_XML`, `APPLICATION_LD_JSON`; `KNOWN_TYPES` set for all four. `APPLICATION_LWS_JSON` (`application/lws+json`) is deliberately not in `KNOWN_TYPES`: it is JSON-LD only when listed as an alias. JSON-LD detection uses `type/subtype` only, so parameters (e.g. `profile`) are ignored
- **RdfQuarkusConfig** — `@ConfigMapping(prefix = "rdf")` (was `quarkus.rdf` before 4.5.0; `LegacyRdfConfigNames`, a SmallRye fallback interceptor, still reads the old names where a new one is not set): `jsonLdAliases()` (`Optional<List<String>>`, extra media types treated as JSON-LD, e.g. `application/lws+json`); `jsonLdNativeTypes()` (`json-ld-native-types`, default `false`: the writer emits `xsd:integer`/`xsd:double`/`xsd:boolean` as JSON natives); `jsonLdContexts()` (`json-ld-contexts."<url>"=<classpath resource>`, resolved by the `quarkus-rdf` producers)
- **JsonLdContextResolver** — CDI interface to override `@JsonLdContext` annotation at runtime
- **JsonLdFrameResolver** — optional CDI hook `Optional<JsonStructure> resolveFrame(Class<?> rdfType, ModelWithId model, RdfToJsonLdConverter.Context context)`; consulted for JSON-LD media types only. A returned frame replaces the generated one (`RdfToJsonLdConverter.convert(model, frame)`, native types still honoured); empty keeps the generated frame. Used to default absent properties, e.g. LWS `"items": {"@default": []}` (an empty array survives compaction only for `@set`/`@list` terms)

### Quarkus CDI module (`quarkus-rdf/`)

Source root: `quarkus-rdf/src/main/java/org/hypersona/sdk/rdf/quarkus/`

- **RdfProducers** — `@DefaultBean` producers for `JsonLdToRdfConverter`, `RdfToJsonLdConverter` and `RdfBodyHandler`. Both converters get a classpath-only document loader (`ResourceDocumentLoader` → `VerboseErrorDocumentLoader` → `CachingDocumentLoader`) built from `rdf.json-ld-contexts`; unmapped URLs fail, missing or malformed (non-JSON) resources fail at startup, and no network fetch ever happens (no mapping = no context loading). `RdfToJsonLdConverter` gets `rdf.json-ld-native-types`
- **ContainerListingWriteReadTest** — end-to-end regression for the LWS container listing use case (nested items, `@set`, native numbers, short type terms, alias media types, Turtle/N-Quads, read-back, empty container via `JsonLdFrameResolver`)

### Generator vocabulary module (`rdf-generator-vocabulary/`)

Source root: `rdf-generator-vocabulary/src/main/java/org/hypersona/sdk/rdf/generator/vocabulary/`

- **HsdVocabulary** — string constants for the `hsd:` (Hypersona SDK Domain) namespace: shape/property/enumeration class IRIs and predicate IRIs (`hsd:Shape`, `hsd:Property`, `hsd:name`, `hsd:pathIri`, etc.)

### Generator module (`rdf-generator/`)

Source root: `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/`

Code generation pipeline that reads RDF ontology files and produces Java interfaces, JSON-LD contexts, and JSON Schema documents:
- **RdfGenerator** — orchestration facade: parses ontology, runs `JavaInterfaceGenerator`, `JsonLdContextGenerator`, and `JsonSchemaGenerator`, returns all generated file paths. Configured via `RdfGeneratorOptions` (record + builder); the older positional constructors remain as `@Deprecated` shims
- **RdfGeneratorOptions** — record + builder bundling `packageName`, `generateJsonLdContexts`, `generateSetters`, `generateJsonSchema`
- **OntologyParser** — reads `.ttl`/`.nq`/`.jsonld` files via RDF4J Rio, uses `RdfProxy` to bind `hsd:Shape`, `hsd:Enumeration`, and `hsd:Package` resources into proxy objects, returns `ParsedOntology`. File-based parse paths thread `sourceFile` through to diagnostics. `parseAll` computes dangling-`contains` diagnostics by checking each package's `hsd:contains` IRIs against the merged shape/enumeration index
- **JavaInterfaceGenerator** — uses JavaPoet to emit `@Rdf`-annotated interfaces from `HsdShape` proxies; handles XSD type mapping, cardinality (`T`/`Optional<T>`/`List<T>`), shape inheritance, enum references, and `@JsonLdContext` annotations. The annotation lists the shape's own `hsd:jsonLdContext` IRIs plus those inherited through `hsd:extends`, parents first. A repeated IRI stays where it first appeared. For properties declaring `hsd:oneOf`, it emits a synthetic sealed union (named `<Shape><Property>Value`, e.g. `CollectionItemsValue`) via raw-source templating (JavaPoet 1.13 cannot emit `sealed`/`permits`/`non-sealed`) and patches each permit interface to `non-sealed` via regex post-processing
- **UnionPlan** — package-private helper computing the set of synthetic unions across an ontology and the membership of each shape
- **JsonLdContextGenerator** — generates **type-scoped** `.context.jsonld` files (JSON-LD 1.1): each shape's property mappings nest under its short alias (`{"Person": {"@id": "...", "@context": {"name": "...", ...}}}`) so they activate only when `@type: <ShapeName>` is set. Nested shapes, URI, and union properties use `@id`/`@type: @id` mappings; the context also defines the type-scoped terms of every shape reached through `hsd:nodeShape`/`hsd:oneOf` (transitively), so embedded nodes keep their properties; a nested shape without a `targetClass` gets its terms as a property-scoped `@context` on the property that reaches it. A root shape without a `targetClass` falls back to a flat property-mapping context. Synthetic unions are never emitted as their own context. Mappings include properties inherited through `hsd:extends`; literals are coerced when their `LiteralDatatype` row says so (`rdf:JSON` to `@json`) (every datatype except `xsd:string`, `rdf:langString`, `xsd:boolean`, `xsd:integer`, `xsd:int`, `xsd:long`, `xsd:double`, `xsd:float`, which Titanium frames natively; `xsd:` prefix added when used); multi-valued properties use `@container: @set`; enumeration properties use `@type: @vocab` with a property-scoped context mapping member short names to member IRIs. `contexts(ParsedOntology)` returns the documents in memory keyed by shape IRI; `generate(..., Path)` writes them
- **LiteralDatatype** — the datatype table (JSON form, schema bounds and pattern, coercion, accepted literal datatypes) that `JsonLdContextGenerator`, `XsdToJsonSchemaType` and `ShapeValidator` read. `LiteralDatatype.rejection` accepts a literal only if framing it with native types against the generated context yields JSON the generated schema accepts; the schema can be looser than the validator (it then fails safe). Documented in `docs/rdf-generator.md`
- **JsonSchemaGenerator** — orchestrator that delegates per-shape/enum/union document construction to writers; builds each typed `JsonSchema` as a `jakarta.json` tree (`JsonSchema.toJson()`) and writes it with `PrettyJson`. Emits one file per resource directly under `outputDir` (no plain/jsonld split — the JSON-LD-framed form is the canonical representation). `GenerationContext` record bundles the shape/enumeration indexes and the `UnionPlan`
- **ShapeSchemaWriter / EnumSchemaWriter / UnionSchemaWriter** — per-concern writers that build the typed `JsonSchema` for shapes, enumerations, and synthetic unions. Shape framing emits `@context` (unconstrained, with `default` from `hsd:jsonLdContext`, including contexts inherited through `hsd:extends`, parents first), `@id` (an IRI reference, `format: uri-reference`, so `""` names the document's resource), and `@type` locked via `const` to the shape's short alias. Schemas are open-world: `additionalProperties` is left at JSON Schema's default of `true`. `$id` is the schema's own filename so relative `$ref` resolution works. `JsonSchemaGenerator.schemas(ParsedOntology, Bundling)` returns schemas in memory keyed by shape/enumeration IRI: `FILE_REFS` (what `generate` writes) or `SELF_CONTAINED` (`SchemaBundler` inlines referenced schemas under `$defs`, no `$id`). Enum schemas accept member short names and member IRIs in both
- **JsonSchema** — typed in-memory JSON Schema model (Lombok `@Value @Builder`); `toJson()` builds a `jakarta.json` tree with a stable key order, omitting null and empty values. No Jackson bean serialization: Jackson 3.2 beans need jackson-annotations 2.22, and Quarkus 3.40 apps enforce 2.21. `PrettyJson` converts the tree to a Jackson tree and pretty-prints it for the Path outputs; the `jacksonAnnotationsFloorTest` task runs `JacksonAnnotationsFloorTest` on 2.21
- **ShaclGenerator** — maps each `hsd:Shape` to a `sh:NodeShape` (THU-896): `shapes(ParsedOntology)` gives one RDF4J `Model`, `shapesByShape` one per shape with the shapes it reaches, `generate` writes `<Name>.shacl.ttl` and `shapes.shacl.ttl`. Property shapes say what `ShapeValidator` checks (counts, `LiteralDatatype` datatypes/patterns/bounds, `sh:in`, `sh:node`, `sh:or` of `sh:class`+`sh:node` for `hsd:oneOf`, `sh:nodeKind`). A reference back to its own shape gets no `sh:node` (SHACL leaves recursion undefined); `hsd:class` is not mapped. `ShaclGeneratorTest` checks RDF4J's SHACL engine (`rdf4j-shacl`, test scope) agrees with `ShapeValidator`
- **XsdToJsonSchemaType** — XSD datatype IRI → `JsonSchema` fragment; unrecognised IRIs and `null` fall back to `{ "type": "string" }`

- **validation/ShapeValidator** — `ShapeValidator.of(ParsedOntology).validate(Model, Resource focus)` checks a node against the shapes targeting its `rdf:type` (inherited properties included) and nested `hsd:nodeShape`/`hsd:oneOf` values, reporting `MISSING`, `CARDINALITY`, `DATATYPE`, `UNPARSEABLE`, `NOT_IN_ENUMERATION`, `NOT_AN_IRI` and `INVALID_SUBPROXY` errors with the `hsd:Property`, focus node and value on each `ValidationError`. Shapes compile once into a sealed `ValueKind` per property

#### Ontology model (`ontology/`)
`@Rdf` proxy interfaces for reading `hsd:` ontology resources:
- **HsdNamed** — common base with name resolution: `hsd:name` → `rdfs:label` → IRI local-name fallback
- **HsdShape** — shape with properties, target class, inheritance (`hsd:extends`), JSON-LD contexts, and `icon()` (`hsd:icon`, the name of an icon; parse model only, the generators do not project it)
- **HsdPropertyDef** — property with path IRI, datatype, cardinality (`minCount`/`maxCount`), URI/enumeration/nested-shape/union flags (`isUnion()` reflects `hsd:oneOf`), `linkClasses()` (`hsd:class` on an `hsd:uri` property: what the link points to, written into the schema `description` and getter Javadoc, never checked on write; `LinkClassValidator` warns `LINK_CLASS_WITHOUT_URI` on a non-link) and `isAnyValue()` (`hsd:anyValue true`: any RDF value, generated as RDF4J `Value`, no coercion in the context, open schema, any term valid; wins over `hsd:datatype` and `hsd:uri`)
- **HsdEnumeration** — enumeration with members and base IRI
- **HsdMember** — enumeration member
- **HsdPackage** — extends `HsdNamed`; package with `slug()`, `version()`, `contains()` (list of contained resource IRIs), `dependsOn()` (list of dependency package IRIs), `owner()` and `icon()` (`hsd:icon`). Parse-model only — no Java interface, JSON-LD context, or JSON Schema is emitted for packages
- **OntologyDiagnostic** — 6-field record (`severity`, `code`, `message`, `subjectIri`, `targetIri`, `sourceFile`); `Severity` enum is `WARNING`/`ERROR`. The `DANGLING_CONTAINS` code is raised when a `hsd:contains` target IRI does not resolve to any known `hsd:Shape` or `hsd:Enumeration`
- **ParsedOntology** — immutable record containing lists of shapes, enumerations, packages, and diagnostics with IRI-indexed lookup via `shapesByIri()`, `enumerationsByIri()`, and `packagesByIri()`

### Gradle plugin module (`rdf-generator-gradle/`)

Source root: `rdf-generator-gradle/src/main/java/org/hypersona/sdk/rdf/generator/gradle/`

Gradle plugin (`org.hypersona.sdk.rdf-generator`) that exposes the code generator as a build task:
- **RdfGeneratorPlugin** — registers the `rdfGenerator` extension and `generateRdfInterfaces` task
- **RdfGeneratorExtension** — DSL for configuring ontology source dir, output dir, and package name
- **GenerateRdfInterfacesTask** — Gradle task that invokes `RdfGenerator` with configured inputs/outputs. It empties each output directory that is a strict subdirectory of the build directory (compared by real path, so a symlink cannot lead outside) first, so a removed shape leaves no stale interface, context or schema; `GeneratedOutputs` holds the guard and `GeneratedOutputsTest` pins it

## Key Design Principles

- **Immutability**: mutations always work on cloned models; the original is never modified
- **Lombok**: used throughout for `@Getter`, `@Builder`, `@Slf4j`, etc.
- **ModelWithId**: core abstraction pairing an RDF4J `Model` with its subject `Resource`
- **Test-driven development**: comprehensive unit tests with JUnit 5, Mockito, AssertJ; test helpers for model loading and JSON-LD handling

## Testing

JUnit 5 + Mockito + AssertJ. Test helpers in `rdf/src/test/java/`: `ModelTestHelpers`, `DocumentLoaderHelper`, `JsonLdHelper`, `ContextUris`.

The `rdf-generator` module has two complementary test layers for JSON Schema generation:
- **`JsonSchemaGoldenTest`** — pins the byte-exact wire format. Goldens live under `rdf-generator/src/test/resources/expected/jsonschema/<fixture>/<Name>.schema.json` and are regenerated by running `JsonSchemaGenerator` against each fixture and overwriting them
- **`JsonSchemaValidationTest`** — validates hand-authored JSON-LD instances under `expected/jsonld/<fixture>/` against the generated schemas via `com.github.erosb:json-sKema`. Filename convention `<Shape>[.<tag>].{valid|invalid}.jsonld` declares the expected outcome. Proves the schemas semantically accept what the shape allows and reject what it forbids (open-world `additionalProperties`, sealed-union `oneOf`, enum membership, inherited required fields, `@type` const lock)
