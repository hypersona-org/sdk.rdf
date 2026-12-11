---
name: review
description: >
  Run a thorough, actionable code review of the current pull request.
  Gets the diff and commit history, applies the code-reviewer checklist
  (architecture, correctness, tests, conventional commits, security, build hygiene),
  and writes a structured Blocker / Major / Minor review to review.md.

  Use when asked to review a PR, audit changes, or run automated code review.
  Run by a fresh reviewer session on one PR at one head SHA (working agreement in hypersona-app).
---

# review

Perform a structured, actionable code review of the changes on this branch compared to `main`.

## Step 1: Gather context AND run deterministic checks first

Run the diff commands AND the actual quality gates in parallel — the deterministic results become ground truth for the LLM review phase, not something the model has to infer.

**Diff + history**:
```bash
git diff origin/main...HEAD
git log origin/main...HEAD --oneline
git diff origin/main...HEAD --stat
```

**Deterministic checks** (run in parallel; capture output):
```bash
./gradlew assemble                                        # compile
./gradlew test jacocoTestReport jacocoTestCoverageVerification   # tests + coverage gate
./gradlew :rdf-generator-gradle:functionalTest 2>/dev/null || true  # plugin tests, if touched
```

Note coverage deltas from the JaCoCo XML reports (`<module>/build/reports/jacoco/test/jacocoTestReport.xml`) — lines added vs. lines covered tells you whether the test suite kept up with the diff. A `jacocoTestCoverageVerification` failure is a hard gate.

If `assemble` or `test` fail, the PR is **automatically Request Changes** — no LLM review needed, just report which gate failed and what to fix.

## Step 2: Parallel narrow reviewers

Split the review into 2-3 specialized passes that run as separate code-reviewer subagent calls in a single message. Each gets the diff plus the deterministic results from Step 1 as ground truth.

**Reviewer A — architecture & correctness** (always run):
- Core `rdf` stays framework-light: no Quarkus/CDI imports, no `rdf-generator` dependency leaking in
- Module dependency direction respected (`rdf` depends on no internal module; `quarkus-rest` → `rdf`; `rdf-generator` → vocabulary + `rdf`) — no inverted edge
- **Immutability**: mutations operate on a *cloned* `Model`; the caller's original is never modified (`as(...)` read-only, `asMutable(...)`/`create(...)` on clones)
- Sealed-union resolution fails fast on ambiguous/unknown `@Type`; setter guard rejects non-members
- Enum/IRI/URI resolvers handle unknown/missing values deliberately (no NPE)
- Public API surface minimal — new `public` only where consumers need it
- Test conventions: AssertJ everywhere, `given/when/then` blocks, real `Model`s over mocks where natural

**Reviewer B — release pipeline & security** (always run):
- Conventional commits: every commit follows `<type>(scope): subject` with the right type for release-please
- No `WIP:`, no merge commits, no bare `update`; breaking API changes use `!` + `BREAKING CHANGE:` footer
- New dependencies declared in `gradle/libs.versions.toml`, referenced as `libs.xxx`
- No hardcoded credentials, no logging of sensitive data
- Untrusted RDF/JSON-LD parsing uses the whitelist/caching document loaders — no unbounded remote context fetch, XXE, or entity expansion
- No user-controlled input to `Runtime.exec()` / `ProcessBuilder` / reflection without validation

**Reviewer C — coverage, generator & hidden complexity** (run when the diff exceeds ~300 lines, touches the generator, or spans multiple modules):
- Patch coverage drop reported by JaCoCo — flag new methods with 0% line coverage
- **Generator changes keep both test layers in sync**: byte-exact `JsonSchemaGoldenTest` goldens AND semantic `JsonSchemaValidationTest` instances (a `valid` + `invalid` pair for new shape behavior)
- Deep nesting (>3 levels), long methods (>30 lines), duplicated logic blocks
- Naming drift (does new code follow existing patterns in the same package — resolvers, writers, annotations?)
- Hidden complexity (premature abstractions, half-finished implementations, dead branches)

Each reviewer should be told to read the **diff plus the specific files touched** — not skim. Each emits its own short findings list (Blocker / Major / Minor) before you aggregate.

## Step 2b: Docs check

Every review checks that the docs match the change (Laurens, 3 Dec 2026). Search `AGENTS.md`, `README.md`, `docs/` in this repository and the hypersona-app engineering docs for every name, annotation, option, error code and number the PR changes. A page that still describes the old behaviour, or new public behaviour with no page, is a Blocker. List the pages you checked in the review.

## Step 3: Aggregate and write review.md

Merge the parallel findings into one structured `review.md` with deduplicated entries grouped by severity. If two reviewers flagged the same line, keep the more specific note.

## Reference checklist (used by the reviewers above, kept here as the canonical source)

Work through every changed file. For each finding, record the exact file path and line number.

### Architecture & module boundaries

- **Core `rdf`** must stay framework-light — flag any Quarkus/CDI import (`@ApplicationScoped`, `@Inject`, `jakarta.ws.rs.*`) or dependency on `rdf-generator`/`quarkus-*` inside the core module.
- **Dependency direction**: `rdf` → nothing internal; `rdf-generator` → `rdf-generator-vocabulary` + `rdf`; `quarkus-rest` → `rdf`; `quarkus-rdf` → `rdf` + `quarkus-rest`. An inverted edge is a blocker.
- **Immutability**: every mutation must operate on a cloned model. A path that mutates the caller's original `Model` is a blocker.
- **API surface**: no unnecessary `public` on internal helpers.

### Correctness

- Logic is sound; edge cases and null/empty inputs handled (missing predicate, absent `@Id`, empty `List<T>` getters).
- No silent exception swallowing (empty catch blocks, log-and-continue without re-throw).
- `UnionResolver` fails fast on ambiguous/unknown `rdf:type`; the write-side guard rejects non-members.
- Enum (`@RdfEnum`/`@RdfValue`) mapping is bidirectional and handles unknown IRIs deliberately.

### Tests

- New public behavior has at least one test; new branches are covered.
- All assertions use AssertJ (`assertThat(...)`) — no JUnit `assertEquals`, `assertTrue`, etc.
- Tests follow `// given / // when / // then` structure; names follow `shouldXxxWhenYyy` or `shouldXxx`.
- `@ParameterizedTest` + `@MethodSource` used where multiple input variants exist.
- Generator changes update BOTH `JsonSchemaGoldenTest` and `JsonSchemaValidationTest`.

### Conventional Commits — CRITICAL (malformed commits silently break the release pipeline)

Check every commit message from the log:

- Every commit starts with one of: `feat:`, `fix:`, `chore:`, `test:`, `refactor:`, `docs:`
- Breaking changes use `feat!:` / `fix!:` plus a `BREAKING CHANGE:` footer
- No `WIP:`, no bare `update`, no merge commits
- Optional scope is lowercase: `feat(proxy): ...`, `fix(jsonld): ...`
- A change that alters public API behavior without `!` is mislabelled — flag it

### Code quality

- No deep nesting (> 3 levels), overly long methods (> 30 lines), or duplicated logic blocks.
- No hardcoded credentials, secrets, or environment-specific values in source.
- No unnecessary `public` on internal helpers.
- Lombok used where it would remove boilerplate; no hand-rolled getters/builders.

### Build hygiene

- New dependencies declared in `gradle/libs.versions.toml` and referenced as `libs.xxx` — not hardcoded.
- No snapshot (`-SNAPSHOT`) dependencies in production code.
- New published module reflected in `rdf-bom`.
- No unused imports that would trigger a SonarQube finding.

### Security

- Untrusted RDF/JSON-LD input does not enable unbounded remote document fetching, XXE, or entity expansion — the whitelist/caching document loaders are used where appropriate.
- No user-controlled input passed to `Runtime.exec()`, `ProcessBuilder`, or reflection APIs without validation.
- No logging of sensitive data.

## review.md template

Use the Write tool to create `review.md` with the structure below. Every finding must cite the file path and line number, and say exactly what needs to change and why.

---

```
## Code Review

### Summary
[2–4 sentences: what does this PR do, and what is your overall quality assessment?]

### Findings

#### Blockers
Must fix before merge: broken logic, security issue, immutability violation, inverted module dependency, missing conventional commit prefix, missing test for new public behavior.

- **`path/to/File.java:42`** — [Concrete description of the problem and exactly what must change to fix it.]

_No blockers._ (if applicable)

#### Major
Should fix: missing test coverage, SonarQube-failing code smell, generator golden/validation drift, mislabelled breaking change, significant correctness concern.

- **`path/to/File.java:17`** — [Description and suggested fix.]

_No major issues._ (if applicable)

#### Minor
Nice to fix: naming, style, minor readability.

- **`path/to/File.java:88`** — [Description.]

_No minor issues._ (if applicable)

### Commit Messages

[List non-conforming commits and the corrected form:]
- `update proxy logic` → `fix(proxy): correct URI return for absent @Id`

_All commit messages follow Conventional Commits._ (if applicable)

### Verdict

**PASS** / **FAIL** on `<head SHA>`

[One sentence justifying the verdict. Post it as one GitHub review on that SHA; the verdict in the body is what counts, because reviews post from Laurens's account and show as comments.]
```
