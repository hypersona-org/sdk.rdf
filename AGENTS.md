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
- Work items are on Hypersona's own private board (`HYP-` numbers; work from before 31 December 2026 also carries a `THU-` number), never in GitHub issues.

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

Read the code and the guides under `docs/` for how each module works: `rdf-reader.md` (proxies, `@Rdf` annotations, sealed unions), `rdf-builder.md`, `jsonld.md` (converters, document loaders), `quarkus-rest.md` (body reader and writer, media types, `rdf.*` config, `JsonLdFrameResolver`), `rdf-generator.md` (generator, contexts, JSON Schema, SHACL, `LiteralDatatype`, diagnostics), `validation.md` (`ShapeValidator`) and `shape-container.md`. Keep those pages up to date with the change.

What the code does not make obvious:

- `LinearNodeMapBuilder` is a patched copy of Titanium 1.7.0's `NodeMapBuilder` (linear instead of quadratic), moved to the types of Titanium 2. It keeps Titanium's licence header; `JsonLdToRdfEquivalenceTest` proves it makes the same node map as Titanium's own.
- Documents people stored were read and written with Titanium 1.7.0, and the SDK must keep reading and writing them the same. `StatementEmitter` stands in for Titanium 2's `JsonLdToQuads`, which cuts integers to 64 bits, and `ExpandedDocumentBuilder` stands in for its `QuadsToJsonLd`, which leaves the order of a node's keys to `Map.copyOf`, and so to the JVM start. `JsonLdToRdfEquivalenceTest`, `RdfToJsonLdEquivalenceTest` and `W3cToRdfEquivalenceTest` (gated by `JSONLD_API_TESTS`) compare with Titanium 1.7.0 itself, which the `titanium17` source set of `rdf` loads in its own class loader. Never raise that version. When a Titanium update makes them fail, the update changes data. The few malformed documents that already read in another way are listed in `docs/jsonld.md` (Moving from SDK 4) and pinned in `JsonLdToRdfEquivalenceTest`.
- `quarkus-rdf`'s `RdfProducers` load JSON-LD contexts from the classpath only (`rdf.json-ld-contexts`). An unmapped URL fails; a network fetch never happens. Keep it that way.
- `RdfQuarkusConfig` reads `rdf.*`; `LegacyRdfConfigNames` still reads the `quarkus.rdf.*` names from before 4.5.0 where a new one is not set.
- `JsonSchema` is built as a `jakarta.json` tree, not with Jackson beans: Jackson 3.2 beans need jackson-annotations 2.22 and Quarkus 3.40 apps enforce 2.21. The `jacksonAnnotationsFloorTest` task pins that floor.
- JavaPoet 1.13 cannot write `sealed`, `permits` or `non-sealed`, so `JavaInterfaceGenerator` writes synthetic unions from a raw-source template and patches permits with a regex.
- `GenerateRdfInterfacesTask` empties only output directories strictly inside the build directory, compared by real path so a symlink cannot lead outside (`GeneratedOutputs`, pinned by `GeneratedOutputsTest`).
- `UnionResolver`'s write guard (`validateUnionMember`) rejects values outside the declared union, a defence against type erasure on `List<UnionType>`.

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
