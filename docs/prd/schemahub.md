# Hypersona SchemaHub — Product Requirements Document

**Status:** Draft
**Date:** 2026-03-22
**Author:** Hypersona SDK Team

---

## 1. Problem Statement

Today, developers using the Hypersona RDF SDK define HSD shapes (ontologies) locally within each project. There is no mechanism to share, discover, or reuse shapes across teams or organizations. This leads to:

- **Duplication** — common domain concepts (Person, Address, Organization, Event) are redefined in every project.
- **Inconsistency** — independently authored shapes for the same concept diverge in property names, datatypes, and cardinality, breaking interoperability.
- **No versioning** — shape evolution is untracked; consumers have no way to pin a stable version or detect breaking changes.
- **High onboarding cost** — new developers must author shapes from scratch instead of browsing proven, community-vetted definitions.

## 2. Vision

**SchemaHub is a registry and developer platform for publishing, discovering, and consuming HSD shapes.** It is to HSD ontologies what npm is to JavaScript packages or Docker Hub is to container images — the canonical place where shapes live, evolve, and are shared.

## 3. Target Users

| Persona | Description | Primary Goals |
|---------|-------------|---------------|
| **Shape Author** | Domain modeler or backend engineer who designs ontologies | Publish shapes, manage versions, track adoption |
| **Shape Consumer** | Developer building services with the RDF SDK | Find shapes, add them as dependencies, generate code |
| **Org Admin** | Engineering lead or platform team member | Govern namespaces, enforce standards, manage access |

## 4. Core Concepts

### 4.1 Schema Package

A **schema package** is the unit of publication. It contains:

| Field | Description | Example |
|-------|-------------|---------|
| `namespace` | Scoped owner (org or user) | `@hypersona` |
| `name` | Package name | `core-domain` |
| `version` | Semver version | `1.2.0` |
| `ontologyFiles` | One or more `.ttl` / `.nq` / `.jsonld` files | `person.ttl`, `address.ttl` |
| `metadata` | Description, license, tags, homepage | — |

**Coordinate format:** `@hypersona/core-domain@1.2.0`

A single package can contain multiple shapes and enumerations. Shapes within a package can reference each other freely. Cross-package references are supported via dependency declarations.

### 4.2 Shape & Enumeration

The existing HSD vocabulary (`hsd:Shape`, `hsd:Property`, `hsd:Enumeration`) is the schema language — SchemaHub does not invent a new format. What the generator reads today is exactly what gets published.

### 4.3 Namespace

Namespaces (`@orgname`) scope packages and control publish permissions. They map to organizations or individual developer accounts.

## 5. Functional Requirements

### 5.1 Publishing

| ID | Requirement | Priority |
|----|-------------|----------|
| PUB-1 | Authors can publish a schema package from the CLI (`hsd publish`) | P0 |
| PUB-2 | Each publish creates an immutable version; published versions cannot be overwritten | P0 |
| PUB-3 | The registry validates ontology files on upload: parseable RDF, valid HSD vocabulary usage, resolvable cross-references | P0 |
| PUB-4 | Authors can deprecate (but not delete) a published version | P1 |
| PUB-5 | Authors can publish pre-release versions (`1.0.0-beta.1`) for testing | P1 |
| PUB-6 | A `schemahub.json` manifest file in the project root declares package metadata, dependencies, and publish configuration | P0 |

### 5.2 Discovery

| ID | Requirement | Priority |
|----|-------------|----------|
| DIS-1 | A web UI allows browsing and searching packages by name, tag, description, and shape content | P0 |
| DIS-2 | Each package page shows: rendered shape documentation (properties, types, cardinality), version history, dependency graph, and usage stats | P0 |
| DIS-3 | CLI search: `hsd search "person"` returns matching packages | P1 |
| DIS-4 | The web UI renders a visual graph of shape relationships (inheritance, nested shapes, enum references) | P2 |

### 5.3 Consumption

| ID | Requirement | Priority |
|----|-------------|----------|
| CON-1 | Consumers declare dependencies in `schemahub.json` with version ranges | P0 |
| CON-2 | `hsd install` resolves the dependency tree, downloads packages, and places ontology files in the configured source directory | P0 |
| CON-3 | The existing Gradle plugin (`rdf-generator`) picks up downloaded ontology files and generates Java interfaces as usual — no plugin changes required for basic usage | P0 |
| CON-4 | Gradle plugin integration: a `schemahub` block in the `rdfGenerator` extension auto-resolves dependencies at build time without a separate `hsd install` step | P1 |
| CON-5 | Lock file (`schemahub-lock.json`) pins exact resolved versions for reproducible builds | P0 |
| CON-6 | Cross-package shape references resolve correctly during code generation (e.g., a shape in package A references a shape in package B) | P0 |

### 5.4 Versioning & Compatibility

| ID | Requirement | Priority |
|----|-------------|----------|
| VER-1 | Versions follow Semantic Versioning 2.0: MAJOR for breaking changes, MINOR for additive, PATCH for fixes | P0 |
| VER-2 | The registry performs automated compatibility checks on publish: adding required properties or removing properties is flagged as a breaking change | P1 |
| VER-3 | Consumers can use version ranges: `^1.0.0` (compatible), `~1.2.0` (patch-only), exact `1.2.0` | P0 |

### 5.5 Access Control

| ID | Requirement | Priority |
|----|-------------|----------|
| ACL-1 | Packages are public by default (readable by anyone) | P0 |
| ACL-2 | Namespaces support private packages visible only to namespace members (paid tier) | P1 |
| ACL-3 | Namespace admins can grant/revoke publish permissions to team members | P0 |
| ACL-4 | Authentication via API tokens (CLI) and OAuth (web UI) | P0 |

## 6. User Workflows

### 6.1 Publishing a Shape Package

```
# 1. Initialize a new package
$ hsd init @acme/hr-domain
Created schemahub.json

# 2. Author shapes in Turtle (existing workflow)
$ cat src/main/ontology/employee.ttl
@prefix hsd: <https://hypersona.org/sdk/domain#> .
@prefix ex:  <https://acme.org/hr#> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .

ex:EmployeeShape
    a hsd:Shape ;
    hsd:name "Employee" ;
    hsd:targetClass ex:Employee ;
    hsd:property ex:EmployeeShape_name, ex:EmployeeShape_department .

ex:EmployeeShape_name
    a hsd:Property ;
    hsd:name "name" ;
    hsd:path ex:name ;
    hsd:datatype xsd:string ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

ex:EmployeeShape_department
    a hsd:Property ;
    hsd:name "department" ;
    hsd:path ex:department ;
    hsd:nodeShape ex:DepartmentShape ;
    hsd:minCount 1 ;
    hsd:maxCount 1 .

# 3. Validate locally
$ hsd validate
✓ 2 shapes, 1 enumeration — no errors

# 4. Publish
$ hsd publish
Publishing @acme/hr-domain@1.0.0 ...
✓ Published successfully
```

### 6.2 Consuming a Shape Package

```
# 1. Add dependency
$ hsd add @acme/hr-domain@^1.0.0

# schemahub.json is updated:
{
  "name": "@myteam/payroll-service",
  "version": "0.1.0",
  "dependencies": {
    "@acme/hr-domain": "^1.0.0"
  }
}

# 2. Install (downloads to src/main/ontology/.schemahub/)
$ hsd install
Resolving dependencies...
  @acme/hr-domain@1.2.0 (latest compatible)
✓ Installed 1 package

# 3. Build — Gradle plugin picks up all ontology files
$ ./gradlew build
> Task :generateRdfInterfaces
  Generated: Employee.java, Department.java (from @acme/hr-domain)
  Generated: PayrollRecord.java (local)
```

### 6.3 Gradle-Native Consumption (P1)

```kotlin
// build.gradle.kts
plugins {
    id("org.hypersona.sdk.rdf-generator")
}

rdfGenerator {
    defaultPackage = "com.myteam.payroll"

    schemahub {
        dependency("@acme/hr-domain:^1.0.0")
        dependency("@hypersona/common-types:^2.0.0")
    }
}
```

## 7. Manifest Format (`schemahub.json`)

```json
{
  "name": "@acme/hr-domain",
  "version": "1.0.0",
  "description": "HR domain shapes for employee, department, and role modeling",
  "license": "Apache-2.0",
  "authors": ["platform-team@acme.org"],
  "repository": "https://github.com/acme/hr-ontology",
  "tags": ["hr", "employee", "organization"],
  "ontology": {
    "sourceDir": "src/main/ontology",
    "format": "turtle"
  },
  "dependencies": {
    "@hypersona/common-types": "^2.0.0"
  },
  "publish": {
    "registry": "https://schemahub.hypersona.org"
  }
}
```

## 8. Architecture Overview

```
┌─────────────────────────────────────────────────────────────┐
│                     SchemaHub Platform                       │
│                                                             │
│  ┌──────────┐   ┌──────────────┐   ┌─────────────────────┐ │
│  │  Web UI   │   │  REST API    │   │  Package Storage    │ │
│  │ (browse,  │──▶│  (publish,   │──▶│  (ontology files,   │ │
│  │  search)  │   │   resolve,   │   │   metadata, index)  │ │
│  └──────────┘   │   search)    │   └─────────────────────┘ │
│                  └──────┬───────┘                            │
│                         │                                    │
│                  ┌──────▼───────┐                            │
│                  │  Validation  │                            │
│                  │  Engine      │                            │
│                  │  (parse,     │                            │
│                  │   compat     │                            │
│                  │   check)     │                            │
│                  └──────────────┘                            │
└─────────────────────────────────────────────────────────────┘
         ▲                               ▲
         │                               │
    ┌────┴─────┐                  ┌──────┴──────┐
    │  hsd CLI  │                  │ Gradle      │
    │ (publish, │                  │ Plugin      │
    │  install, │                  │ (resolve at │
    │  search)  │                  │  build time)│
    └──────────┘                  └─────────────┘
```

### 8.1 Components

| Component | Responsibility | Technology Candidates |
|-----------|---------------|----------------------|
| **Registry API** | Package CRUD, version resolution, search, auth | Quarkus (aligns with existing stack), PostgreSQL |
| **Package Storage** | Immutable ontology file storage | S3-compatible object store |
| **Validation Engine** | Parse ontology, validate HSD vocabulary, check compatibility | Reuses existing `OntologyParser` + new compatibility checker |
| **Web UI** | Browse, search, view documentation | SPA (React or similar) |
| **hsd CLI** | Developer-facing tool for publish/install/search | Java (GraalVM native image) or standalone binary |
| **Gradle Integration** | Resolve SchemaHub dependencies at build time | Extension to existing `rdf-generator-gradle` plugin |

### 8.2 API Surface (Key Endpoints)

```
POST   /api/v1/packages                          Publish a new package version
GET    /api/v1/packages/{namespace}/{name}        Get package metadata
GET    /api/v1/packages/{namespace}/{name}/{ver}   Get specific version
GET    /api/v1/packages/{namespace}/{name}/{ver}/ontology  Download ontology files
GET    /api/v1/search?q={query}&tags={tags}       Search packages
POST   /api/v1/packages/{namespace}/{name}/{ver}/deprecate  Deprecate version
GET    /api/v1/resolve                            Resolve dependency tree
```

## 9. Compatibility with Existing SDK

SchemaHub is designed as a layer on top of the existing SDK — not a replacement. Key integration points:

| Existing Component | SchemaHub Interaction |
|---|---|
| `OntologyParser` | Reused server-side for validation; no changes needed |
| `JavaInterfaceGenerator` | Generates code from both local and downloaded shapes; cross-package references resolved via merged `ParsedOntology` |
| `JsonLdContextGenerator` | Generates contexts for all shapes (local + dependencies) |
| `rdf-generator-gradle` plugin | Extended with optional `schemahub {}` block; existing `sourceDir` workflow unchanged |
| `HsdVocabulary` | No changes — SchemaHub uses the same vocabulary |
| `@Rdf` / `RdfReader` runtime | No changes — generated interfaces are identical regardless of source |

## 10. Phased Rollout

### Phase 1 — Foundation (MVP)

- Registry API: publish, download, search
- `schemahub.json` manifest and lock file
- `hsd` CLI: `init`, `validate`, `publish`, `install`, `add`, `search`
- Package validation (parse + HSD vocabulary check)
- Basic web UI: browse, search, package detail page
- Public packages only
- Authentication via API tokens

### Phase 2 — Developer Experience

- Gradle plugin `schemahub {}` integration
- Automated compatibility checking on publish
- Shape documentation rendering (property tables, type diagrams)
- Pre-release version support
- Deprecation workflow
- Namespace team management

### Phase 3 — Enterprise & Scale

- Private packages and namespace-scoped visibility
- OAuth / SSO integration
- Usage analytics and adoption metrics
- Visual shape relationship explorer
- Webhook notifications on new versions
- Mirror/proxy support for air-gapped environments

## 11. Success Metrics

| Metric | Target (6 months post-launch) |
|--------|-------------------------------|
| Published packages | 50+ |
| Monthly active consumers (unique installs) | 200+ |
| Shapes reused cross-project (vs. locally defined) | 30% of shapes in new projects come from SchemaHub |
| Publish-to-consume latency | < 30 seconds |
| API availability | 99.9% |

## 12. Open Questions

1. **Naming authority** — Should namespace registration be open (first-come) or require verification (prove org ownership)?
2. **Shape fragments** — Should consumers be able to depend on individual shapes within a package, or only whole packages?
3. **Transformation on download** — Should `hsd install` support downloading shapes in a different RDF format than published (e.g., published as Turtle, downloaded as JSON-LD)?
4. **Hosted generation** — Should SchemaHub offer server-side code generation (download generated `.java` files directly) as an alternative to local generation?
5. **Federation** — Should organizations be able to run private SchemaHub instances that federate with the public registry?
6. **SHACL alignment** — Should the HSD vocabulary evolve toward or provide mappings to W3C SHACL for broader ecosystem interoperability?

## 13. Out of Scope (v1)

- Runtime shape validation (validating RDF data against shapes at runtime)
- Shape migration tooling (automated transforms for breaking changes)
- IDE plugins (IntelliJ / VS Code shape authoring support)
- GraphQL or REST API generation from shapes (beyond existing `@Rdf` proxy generation)
- Multi-language code generation (TypeScript, Python, etc.)
