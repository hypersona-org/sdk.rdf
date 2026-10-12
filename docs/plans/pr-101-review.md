# Address Review: PR #101 — feat: add hsd:Package vocabulary and parse-model support (THU-213)

**Branch**: `feature/thu-213`
**Feedback sources**: 7 inline comments (all from PR author `laurensdeb`) · 6 SonarQube issues · 2 bot summaries (Sonar gate passed, Codecov 89.5% patch)

All 7 inline comments are 🟡 **author comments**. Four were ambiguous and were clarified with the user — every one was resolved toward action (no rejections):

| Comment | Clarified decision |
|---------|-------------------|
| OntologyParser.java:82 — "separate validator … multiple validators sequentially?" | **Implement validator SPI now** |
| OntologyParserTest.java:497 — "shouldn't diagnostics also include errors for missing packages?" | **Add `DANGLING_DEPENDS_ON` warning** |
| OntologyParserTest.java:544 — "what if overlapping IDs exist across packages?" | **Add duplicate-membership diagnostic** |
| RdfGeneratorTest.java:133 — "this is quite a ridiculous test" | **Delete the test** |

### 🔴 Blocking items

None. No reviewer marked "Request Changes"; the Sonar quality gate passed. All feedback is author-driven refinement.

### ❌ Rejected with rationale

None — every clarified item was resolved toward implementation.

### Implementation Tasks

| # | Task | Files (new) | Files (modified) | Depends on | Parallel with |
|---|------|-------------|------------------|------------|---------------|
| 1 | Validator SPI refactor of `OntologyParser` | `OntologyValidator.java`, `DanglingContainsValidator.java`, `ValidationContext.java` (all package-private) | `OntologyParser.java` | — | 3, 4, 5, 6 |
| 2 | New diagnostics as validators (`DANGLING_DEPENDS_ON`, `DUPLICATE_MEMBERSHIP`) + parser tests | `DanglingDependsOnValidator.java`, `DuplicateMembershipValidator.java`, `package-overlap.ttl` | `OntologyParser.java`, `OntologyParserTest.java` | 1 | — |
| 3 | `HsdPackageTest` — proper imports, positive contains/dependsOn test, S5838 | — | `HsdPackageTest.java` | — | 1, 4, 5, 6 |
| 4 | Delete fuzzy test + add `package` golden fixture for AC5 | `expected/jsonschema/package/Widget.schema.json`, `…/Sprocket.schema.json` | `RdfGeneratorTest.java`, `JsonSchemaGoldenTest.java` | — | 1, 3, 5, 6 |
| 5 | Sonar test cleanups (S5838, S5853) | — | `OntologyDiagnosticTest.java`, `ParsedOntologyTest.java` | — | 1, 3, 4, 6 |
| 6 | Gradle dependency grouping (S6629) | — | `rdf-generator-vocabulary/build.gradle.kts` | — | 1, 3, 4, 5 |

### Execution Strategy

**Phase 1** (parallel): Tasks 1 + 3 + 4 + 5 + 6 — disjoint file sets.
**Phase 2** (sequential): Task 2 — re-touches `OntologyParser.java` and depends on the SPI from Task 1.

> File-conflict note: Tasks 1 and 2 both edit `OntologyParser.java`, so they must run sequentially. Task 2 is the only task that edits `OntologyParserTest.java`, so the Sonar fixes that live in that file (S1128 unused import @ line 18, S5838 @ line 570) are folded into Task 2 rather than Task 5 to avoid a second editor on the same file.

---

### Task Details

#### Task 1: Validator SPI refactor of `OntologyParser`
**Feedback addressed**: OntologyParser.java:64 ("Why not re-use the existing parse methods here?") + OntologyParser.java:82 ("diagnostics … separate validator … multiple validators sequentially").
**Files**:
- new `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/ontology/OntologyValidator.java`
- new `rdf-generator/.../ontology/DanglingContainsValidator.java`
- new `rdf-generator/.../ontology/ValidationContext.java`
- modify `rdf-generator/src/main/java/org/hypersona/sdk/rdf/generator/OntologyParser.java`

**Visibility (resolves analyze C4)**: `OntologyValidator`, the validator implementations, and `ValidationContext` are **package-private** — this is an internal extensibility mechanism, not a published SPI (CLAUDE.md: keep the published API surface minimal, cf. package-private `UnionPlan`). They live in `…generator.ontology` but carry no `public` modifier. Do not export them.

**API compat (resolves analyze C6)**: **Retain the existing public no-arg `OntologyParser()` constructor** — it wires the default validator chain. Add validator injection (if any) as a separate package-private overload/setter, never by changing the no-arg signature. No breaking change to the published API; no `BREAKING CHANGE:` footer needed.

**What to do**:
1. Introduce `OntologyValidator` — `List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx)`. The context carries what diagnostics need but `ParsedOntology` doesn't model: a `Function<HsdPackage, Optional<String>>` (or `Map<String,String>`) resolving each package IRI to its source file, so file-based and stream-based parses still thread `sourceFile` correctly.
2. Move the existing dangling-`contains` logic out of `buildDiagnosticsFromIndex` into `DanglingContainsValidator` (it already computes the merged known-IRI index from `ontology.shapesByIri()` + `ontology.enumerationsByIri()`). **Preserve the blank-node guard** — skip any package with `getId() == null` (the behaviour from commit `694cf15`).
3. Collapse the duplicated extraction in `parseAll` (lines 62-64) and `extractOntology` (lines 88-90) into a single per-model extraction helper so both paths "re-use the existing parse methods" — addresses the :64 comment. `parseAll` builds the merged `ParsedOntology` (without diagnostics), then runs the validator chain over it; `extractOntology` does the same for a single model.
4. `OntologyParser` holds an ordered `List<OntologyValidator>` (default = the three validators from Tasks 1+2), executed sequentially, their outputs concatenated into `ParsedOntology.diagnostics()`.

**Tests**: Existing `OntologyParserTest.Diagnostics` cases (`danglingContains…`, `containsResolvingToShapeOrEnumeration…`, `parseAllResolvesContainsAcrossFiles`) must stay green unchanged — they pin the dangling-contains behaviour the validator now owns. No behaviour change in this task; it is a pure structural refactor.

#### Task 2: New diagnostics as validators
**Feedback addressed**: OntologyParserTest.java:497 (missing `dependsOn` targets) + OntologyParserTest.java:544 (overlapping IDs across packages). Also folds in Sonar **S1128** (OntologyParserTest:18 unused `assertThatCode` import) and **S5838** (OntologyParserTest:570 → `assertThat(d.sourceFile()).contains(fileA.toString())`).
**Files**:
- new `rdf-generator/.../ontology/DanglingDependsOnValidator.java`
- new `rdf-generator/.../ontology/DuplicateMembershipValidator.java`
- new fixture `rdf-generator/src/test/resources/package-overlap.ttl` (two packages sharing one member)
- modify `OntologyParser.java` (register the two new validators in the default chain)
- modify `OntologyParserTest.java`

> **`package-ontology.ttl` is read-only for this PR (resolves analyze B2).** Do **not** add a second package to it — three surviving assertions pin it to exactly one package (`packages().hasSize(1)` @ OntologyParserTest:454/516, `packagesByIri index.hasSize(1)` @ :486, `packages().get(0)` @ :463). The overlap case gets its own `package-overlap.ttl`.

**What to do**:
1. **`DanglingDependsOnValidator`** → new code `DANGLING_DEPENDS_ON`, `Severity.WARNING`. For each package, every `hsd:dependsOn` IRI that resolves to no known **`hsd:Package`** IRI (built from `ontology.packagesByIri()`) emits a diagnostic. Message mirrors the contains one, e.g. `"hsd:dependsOn target '<iri>' is not a known hsd:Package"`. `subjectIri` = package, `targetIri` = the unresolved dependency. **Skip blank-node packages** (`getId() == null`).
2. **`DuplicateMembershipValidator`** → new code `DUPLICATE_MEMBERSHIP`, `Severity.WARNING`. Build a multimap of contained-IRI → owning package IRIs across all packages (skipping blank-node packages). **Emission rule (resolves analyze B3): one diagnostic per (shared member × owning package) — i.e. a member contained by N packages yields N diagnostics**, no package privileged as "home". Each diagnostic: `subjectIri` = that owning package IRI, `targetIri` = the shared member IRI, message naming the member and that it is contained by multiple packages.
3. Register both in the default validator chain after `DanglingContainsValidator`.
4. **Test changes in `OntologyParserTest`**:
   - Rewrite `dependsOnToAbsentPackageProducesNoDiagnostic` → `dependsOnToAbsentPackageProducesDiagnostic`: `package-ontology.ttl` declares `hsd:dependsOn <urn:absent:pkg>`, so assert a `DANGLING_DEPENDS_ON` diagnostic with `targetIri` = `urn:absent:pkg` now appears (and that `package-ontology.ttl` yields exactly one diagnostic total — the dependsOn one — since its contains targets all resolve).
   - Add `overlappingMembershipAcrossPackagesIsDiagnosed` driven by `package-overlap.ttl` (packages `#a` and `#b` both `hsd:contains <#Widget>`): assert **exactly two** `DUPLICATE_MEMBERSHIP` diagnostics, both with `targetIri` ending `#Widget`, with `subjectIri` covering both `#a` and `#b`.
   - Audit count-sensitive assertions: `danglingContainsYieldsCollectedDiagnosticButParseSucceeds` uses `package-dangling-ontology.ttl` (no `dependsOn`, no overlap) so its `hasSize(1)` stays valid — confirm. `parseAllResolvesContainsAcrossFiles` (`hasSize(1)`) likewise has no dependsOn/overlap — confirm.
   - Remove unused `assertThatCode` import (S1128); change line 570 to `.contains(...)` on the Optional (S5838).

**Tests**: New validator behaviour is the test surface above; all pre-existing Diagnostics cases must remain green.

#### Task 3: `HsdPackageTest` improvements
**Feedback addressed**: HsdPackageTest.java:52 ("Use proper imports") + HsdPackageTest.java:89 ("We don't have any positive test for this") + Sonar **S5838** (HsdPackageTest:98).
**Files**: `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/HsdPackageTest.java`
**What to do**:
- Add `import java.util.Optional;` and replace every fully-qualified `java.util.Optional.of(...)` (lines 52, 61, 70 and the `parsePackageReadsAllFields` style usages) with the imported `Optional`.
- Add a **positive** binding test for `contains()` **and** `dependsOn()`: a Turtle literal declaring `hsd:contains <urn:a>, <urn:b>` and `hsd:dependsOn <urn:dep>`; assert `pkg.contains()` contains both member IRIs and `pkg.dependsOn()` contains the dependency IRI (the current file only asserts the *empty* cases).
- Line 98: replace `assertThat(pkg.getId().toString()).isEqualTo(SUBJECT_IRI)` with `assertThat(pkg.getId()).hasToString(SUBJECT_IRI)` (S5838).

**Tests**: This task *is* test code; `:rdf-generator:test` must stay green.

#### Task 4: Delete fuzzy test + add `package` golden fixture for AC5
**Feedback addressed**: RdfGeneratorTest.java:133 ("This is quite a ridiculous test.").
**Resolves analyze B1**: my `/address-review` framing was wrong — the golden suite **never feeds a `hsd:Package` input** (none of the `sample`/`union`/`extended`/`coverage`/`unresolvable-enum` fixtures declare one), so simply deleting the test drops AC5 negative coverage to **zero**, not "reduced". Fix = delete the fuzzy test **and** add a `package` golden fixture so the byte-exact suite exercises a package input and its exact-file-set assertion enforces "no package artefact".
**Files**:
- modify `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/RdfGeneratorTest.java`
- modify `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/JsonSchemaGoldenTest.java`
- new goldens `rdf-generator/src/test/resources/expected/jsonschema/package/Widget.schema.json` and `…/package/Sprocket.schema.json`

**What to do**:
1. Remove the whole `packagesAreNotProjectedToAnyArtefact` method (lines ~132-184) from `RdfGeneratorTest`; drop any imports left unused after the removal (`Files.walk` etc.).
2. Add a fixture row to `JsonSchemaGoldenTest.fixtures()`: `Arguments.of("package-ontology.ttl", "package")`. The test already parses the source via single-file `parse()`, runs `JsonSchemaGenerator`, and asserts `actualFiles.containsExactlyInAnyOrderElementsOf(expectedFiles)` against `expected/jsonschema/package/`.
3. Generate the goldens by running `JsonSchemaGenerator` against `package-ontology.ttl` and committing the output — expected to be **exactly** `Widget.schema.json` (the `#Widget` shape) and `Sprocket.schema.json` (the `#Sprocket` enumeration), and **no** `Package`/`widgets` file. The exact-set assertion is what now guards AC5: if the generator ever projected a package, an extra file would appear and the golden fails. (The golden test ignores diagnostics, so `package-ontology.ttl`'s `dependsOn <urn:absent:pkg>` is irrelevant here.)

**Tests**: `:rdf-generator:test` compiles and stays green; the new `package` golden parametrisation passes with the two expected schema files. A `JsonSchemaValidationTest` instance for the package fixture is optional — the golden exact-set assertion already provides the AC5 guarantee.

#### Task 5: Sonar test cleanups (S5838, S5853)
**Feedback addressed**: Sonar **S5838** (OntologyDiagnosticTest:43) + **S5853** (ParsedOntologyTest:78).
**Files**: `OntologyDiagnosticTest.java`, `ParsedOntologyTest.java`
**What to do**:
- `OntologyDiagnosticTest:43` — replace the `isPresent()`/equality form with `assertThat(diag.sourceFile()).isEmpty()` (dedicated Optional assertion).
- `ParsedOntologyTest:78` — chain the two consecutive `assertThat(...)` calls that target the same value into a single fluent chain (e.g. `assertThat(index).hasSize(...).containsKey(...)`).

**Tests**: Pure test-quality edits; behaviour unchanged.

#### Task 6: Gradle dependency grouping (S6629)
**Feedback addressed**: Sonar **S6629** (rdf-generator-vocabulary/build.gradle.kts:6).
**Files**: `rdf-generator-vocabulary/build.gradle.kts`
**What to do**: Reorder the `dependencies { }` block so configurations are clustered by destination — group the two `testImplementation` lines together, then `testRuntimeOnly` last:
```kotlin
dependencies {
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.assertj.core)

    testRuntimeOnly(libs.junit.platform.launcher)
}
```

**Tests**: `:rdf-generator-vocabulary:test` still resolves and runs.

---

### Post-implementation note for `/implement`

There are **no** Rejected entries to post back to the PR. After pushing, optionally reply on each of the 7 threads confirming how it was addressed (the four clarified ones changed scope from the original code, so a short "implemented as `DANGLING_DEPENDS_ON` / `DUPLICATE_MEMBERSHIP` / validator SPI / deleted" reply closes the loop).

### Risks / Resolved decisions (from `/analyze`)

- **B1 — AC5 coverage**: golden suite had no package input. Resolved by adding a `package` golden fixture (Task 4) whose exact-file-set assertion enforces "no package artefact"; the fuzzy substring test is deleted.
- **B2 — fixture trap**: overlap case uses a new `package-overlap.ttl`; `package-ontology.ttl` is read-only (pinned to one package by 3 assertions).
- **B3 — duplicate-membership count**: **N diagnostics, one per owning package** (no privileged home); 2-package overlap ⇒ 2 `DUPLICATE_MEMBERSHIP` diagnostics.
- **C4 — visibility**: validator SPI is **package-private** (internal, not published API).
- **C5 — blank-node guard**: both new validators skip `getId() == null` packages.
- **C6 — API compat**: existing no-arg `OntologyParser()` constructor retained; no breaking change.

## Retro

- **Plan flaw**: the plan placed the validator SPI in `…generator.ontology`, but package-private access from `OntologyParser` (which lives in `…generator`) forced them into `…generator` — the agent corrected it; plan should have noted the package-visibility constraint up front.
- **Missing guardrail**: nothing surfaced that the JSON-Schema golden fixtures never exercised a `hsd:Package` input, so the original "delete the test, goldens cover it" framing would have silently dropped AC5 coverage to zero — `/analyze` caught it; the new `package` golden fixture (exact-file-set assertion) is now the standing guard.
- **Workflow update**: `/address-review` should not offer a clarification option whose rationale asserts an unverified coverage claim ("rely on golden tests") — verify the claim before presenting it as a choice, since the user decides on that premise.
