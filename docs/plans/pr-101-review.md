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
| 1 | Validator SPI refactor of `OntologyParser` | `OntologyValidator.java`, `DanglingContainsValidator.java`, `ValidationContext.java` | `OntologyParser.java` | — | 3, 4, 5, 6 |
| 2 | New diagnostics as validators (`DANGLING_DEPENDS_ON`, `DUPLICATE_MEMBERSHIP`) + parser tests | `DanglingDependsOnValidator.java`, `DuplicateMembershipValidator.java` | `OntologyParser.java`, `OntologyParserTest.java`, `package-ontology.ttl`(maybe) | 1 | — |
| 3 | `HsdPackageTest` — proper imports, positive contains/dependsOn test, S5838 | — | `HsdPackageTest.java` | — | 1, 4, 5, 6 |
| 4 | Delete `packagesAreNotProjectedToAnyArtefact` test | — | `RdfGeneratorTest.java` | — | 1, 3, 5, 6 |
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

**What to do**:
1. Introduce `OntologyValidator` — `List<OntologyDiagnostic> validate(ParsedOntology ontology, ValidationContext ctx)`. The context carries what diagnostics need but `ParsedOntology` doesn't model: a `Function<HsdPackage, Optional<String>>` (or `Map<String,String>`) resolving each package IRI to its source file, so file-based and stream-based parses still thread `sourceFile` correctly.
2. Move the existing dangling-`contains` logic out of `buildDiagnosticsFromIndex` into `DanglingContainsValidator` (it already computes the merged known-IRI index from `ontology.shapesByIri()` + `ontology.enumerationsByIri()`).
3. Collapse the duplicated extraction in `parseAll` (lines 62-64) and `extractOntology` (lines 88-90) into a single per-model extraction helper so both paths "re-use the existing parse methods" — addresses the :64 comment. `parseAll` builds the merged `ParsedOntology` (without diagnostics), then runs the validator chain over it; `extractOntology` does the same for a single model.
4. `OntologyParser` holds an ordered `List<OntologyValidator>` (default = the three validators from Tasks 1+2), executed sequentially, their outputs concatenated into `ParsedOntology.diagnostics()`.

**Tests**: Existing `OntologyParserTest.Diagnostics` cases (`danglingContains…`, `containsResolvingToShapeOrEnumeration…`, `parseAllResolvesContainsAcrossFiles`) must stay green unchanged — they pin the dangling-contains behaviour the validator now owns. No behaviour change in this task; it is a pure structural refactor.

#### Task 2: New diagnostics as validators
**Feedback addressed**: OntologyParserTest.java:497 (missing `dependsOn` targets) + OntologyParserTest.java:544 (overlapping IDs across packages). Also folds in Sonar **S1128** (OntologyParserTest:18 unused `assertThatCode` import) and **S5838** (OntologyParserTest:570 → `assertThat(d.sourceFile()).contains(fileA.toString())`).
**Files**:
- new `rdf-generator/.../ontology/DanglingDependsOnValidator.java`
- new `rdf-generator/.../ontology/DuplicateMembershipValidator.java`
- modify `OntologyParser.java` (register the two new validators in the default chain)
- modify `OntologyParserTest.java`
- possibly adjust `package-ontology.ttl` / add a fixture for the overlapping-membership case

**What to do**:
1. **`DanglingDependsOnValidator`** → new code `DANGLING_DEPENDS_ON`, `Severity.WARNING`. For each package, every `hsd:dependsOn` IRI that resolves to no known **`hsd:Package`** IRI (built from `ontology.packagesByIri()`) emits a diagnostic. Message mirrors the contains one, e.g. `"hsd:dependsOn target '<iri>' is not a known hsd:Package"`. `subjectIri` = package, `targetIri` = the unresolved dependency.
2. **`DuplicateMembershipValidator`** → new code `DUPLICATE_MEMBERSHIP`, `Severity.WARNING`. Build a multimap of contained-IRI → owning package IRIs across all packages; for any contained IRI owned by ≥2 packages, emit one diagnostic per extra owner (or one per duplicate pair — pick one and document it). `targetIri` = the shared member IRI.
3. Register both in the default validator chain after `DanglingContainsValidator`.
4. **Test changes in `OntologyParserTest`**:
   - Rewrite `dependsOnToAbsentPackageProducesNoDiagnostic` → `dependsOnToAbsentPackageProducesDiagnostic`: `package-ontology.ttl` declares `hsd:dependsOn <urn:absent:pkg>`, so assert a `DANGLING_DEPENDS_ON` diagnostic with `targetIri` = `urn:absent:pkg` now appears.
   - Add `overlappingMembershipAcrossPackagesIsDiagnosed`: a fixture with two `hsd:Package` resources that both `hsd:contains` the same `#Widget`; assert a `DUPLICATE_MEMBERSHIP` diagnostic naming `#Widget`.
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

#### Task 4: Delete `packagesAreNotProjectedToAnyArtefact`
**Feedback addressed**: RdfGeneratorTest.java:133 ("This is quite a ridiculous test.").
**Files**: `rdf-generator/src/test/java/org/hypersona/sdk/rdf/generator/RdfGeneratorTest.java`
**What to do**: Remove the whole `packagesAreNotProjectedToAnyArtefact` method (lines ~132-184) — its fuzzy `noneMatch(name.contains("Package" / "widgets"))` assertions are what the author objected to. AC5 ("packages are not projected to any artefact") remains covered by the `JsonSchemaGoldenTest` and JSON-LD-context goldens, which would fail byte-exact if a package artefact were ever emitted. Drop any imports left unused after the removal (`Files.walk` etc., if no longer referenced).

**Tests**: `:rdf-generator:test` compiles and stays green; golden tests unchanged.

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

## Retro

_(to be filled after implementation)_
