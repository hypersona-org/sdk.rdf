Kick off implementation of a task from the board — gathers context, validates scope, and produces a dependency-aware implementation plan ready for `/implement`.

## Input

The argument is a task number (e.g., `HYP-130`), or the `THU-` number of work from before 31 December 2026. Hypersona tracks work on its own private board, never in GitHub issues.

## Step 1: Fetch the task

Use the Hypersona connector: `find` the task by its `number`, or by its `externalId` for a `THU-` number, and `read` it. Pass the board's persona with every call. A task that came from Linear may hold only a link to its old issue; read the full text and the comments there, and change nothing in it.

Read the full description. If the task is too thin to plan against — no acceptance criteria, no clear user story, or ambiguous scope — flag this to the user before continuing. Ask them to flesh out the issue or provide the missing context inline.

## Step 2: Gather context

**Memory scan (always)**: skim `MEMORY.md` for entries about naming conventions, terminology rules, project-specific feedback, or domain context relevant to this issue. Pass the relevant findings into both the product-owner and architect prompts so the plan respects them from the start.

**Product-owner agent (conditional)**: spawn the **product-owner agent** when the issue lacks explicit acceptance criteria, references a PRD/roadmap milestone that needs validation, or has ambiguous scope. **Skip** when the issue already lists acceptance criteria, points to a concrete file location, and the scope is self-contained (e.g. a follow-on ticket implementing a documented interface). When in doubt, spawn — but state "skipping product-owner: scope is self-evident from the ticket" if you decide not to.

When you do spawn it, ask it to:
- Validate scope against the owner decisions and roadmap in hypersona-app (`docs/engineering/reference/decisions.md`, `roadmap.md`) **only when the SDK's public contract with consuming services is affected**
- Extract acceptance criteria in library terms (which public API call produces which observable RDF / JSON-LD / generated-source result)
- Identify implicit requirements (new resolver wiring, golden + validation test pairs, `rdf-bom` / docs updates, deprecation paths for breaking changes)
- Flag risks and ambiguities — especially breaking-change ripple into consumers

**Decision lookup** — only if the issue references a decision or the product-owner flags an architectural question. Read the matching row in hypersona-app `docs/engineering/reference/decisions.md`; do not fetch decisions speculatively.

## Step 3: Discovery gate — clarifying questions

Before any architect spawn or plan writing, list every ambiguity that would force a guess later. Phrase them as numbered questions and ask the user to answer inline. **Do not proceed until the user answers or explicitly says "your call".**

What counts as an ambiguity that must be surfaced:
- **Library API uncertainty** (how an RDF4J `Model`/`Rio` API, a Titanium JSON-LD framing option, a JavaPoet emission detail, or a Quarkus `MessageBodyReader`/`@ConfigMapping` binding actually behaves) — these are the highest-cost class to defer.
- Scope unclear at the seams (does this ticket also touch the generator / Quarkus layer, or is that follow-up?).
- Design forks (a new annotation vs. extending an existing one? a new proxy resolver vs. builder change?).
- Naming choices the rest of the codebase and *generated code* will inherit (annotation names, generated type-name suffixes like `<Shape><Property>Value`, public method names, IRI/namespace conventions).
- Breaking-change vs. additive decisions on published API, and any visible HTTP/wire-format contract (JSON-LD context shape, JSON Schema field order, media types).

Use the `AskUserQuestion` tool when 2-4 well-defined choices exist; fall back to free-text questions for open-ended ones. Format the questions short — a clear one-liner each, no preamble. If genuinely none exist, say "no clarifications needed — proceeding" and continue.

This is the cheapest possible course-correction step. A 30-second exchange here saves an hour of rework later.

## Step 4: Spec sketch (conditional)

For features that span multiple modules, change a public API/annotation, alter the generator's wire format, or look likely to produce a plan >150 lines, write a one-screen **spec sketch** before the full plan. Save it to `docs/specs/<issue-id>.md`. The sketch covers:

- **Problem**: 1-2 sentences
- **Approach**: bullet list of the 3-5 key design choices and *why* each
- **In scope / Out of scope**: one line each
- **Public API impact**: which types/methods/annotations change; additive or breaking; deprecation path if breaking
- **Success criteria**: 2-3 bullets, testable

Then **ask the user to approve the spec** before the architect produces the full plan. The cost of redirection here is minutes; the cost of rewriting an approved plan is hours.

For small, single-module, mechanical features (e.g. a new XSD type mapping, a new utility method), skip the sketch and go straight to Step 5. When skipping, state "spec sketch skipped: scope is small and single-module".

## Step 5: Architectural planning

Spawn the **java-architect agent** with:
- Issue details
- Acceptance criteria and implicit requirements from product-owner
- Any ADR content fetched in step 2 (if applicable)

The architect should **explore the codebase itself** — it has access to all tools and should read existing proxy resolvers, builder code, generator writers, ontology proxies, and tests to match established patterns. **Do NOT pre-read files yourself before spawning the architect.** Pass the task description and let the architect do its own exploration.

**Resolve every ambiguity before committing the plan.** The architect must not produce "implementer adapts" hedges. If a library binding or API contract depends on third-party behavior (RDF4J `Rio` parser settings, Titanium framing/compaction rules, JavaPoet 1.13 limitations, Quarkus JAX-RS provider resolution, `json-sKema` validation semantics), the architect reads the library docs (via context7 or web), runs a quick probe if needed, and commits to one form in the plan. Every type contract must be unambiguous enough that a tester agent can encode it on the first try.

Ask the architect to produce:

### 5a. Implementation tasks
Break the work into discrete tasks, each scoped to a single module and concern. Follow the natural dependency order — core first, then dependents:

| Module | Concern | Typical tasks |
|--------|---------|--------------|
| rdf | proxy | new annotation + resolver, invocation-handler dispatch, union/enum handling |
| rdf | builder | fluent builder methods, `ModelWithId` threading |
| rdf | jsonld | converter / document-loader behavior |
| rdf-generator-vocabulary | — | new `hsd:` constants |
| rdf-generator | generator | JavaInterface / JsonLdContext / JsonSchema writers, ontology proxies |
| rdf-generator-gradle | plugin | task/extension wiring |
| quarkus-rest / quarkus-rdf | rest | reader/writer/config, CDI wiring |
| rdf-bom | — | version aggregation for new modules |

### 5b. Dependency graph
For each task, identify **Depends on** (which tasks must complete first) and which are **Independent** (can start immediately). Core `rdf` changes generally precede `rdf-generator` and `quarkus-rest` changes that consume them.

### 5c. Parallelization strategy
Identify which tasks can run in parallel (multiple tester→developer pairs) vs. sequential. Good parallel candidates:
- Tasks that touch different files and don't share new types
- A core proxy change in `rdf` alongside an unrelated generator-vocabulary addition
- Golden-test fixtures alongside the writer that produces them only if they don't edit the same files

Must be sequential:
- A `quarkus-rest` change that references a new core method
- A generator writer that depends on a new ontology-proxy accessor in the same phase
- Any two tasks that would create or modify the same file (including test files and golden resources)

### 5d. Type contracts
For every new public type, annotation, method signature, and generated-output shape the plan introduces, specify the **exact signature**. This is the single source of truth tester and developer agents use — preventing API drift between phases.

Example:
```
@interface RdfLanguage { String value(); }            // new annotation, package org.hypersona.sdk.rdf.proxy
LangStringResolver.resolve(Model m, Resource s, IRI predicate, String lang) -> Optional<String>
Person.label() : String                               // getter dispatch: GETTERS map entry, lang-tag aware
```
For generator changes, pin the exact emitted source / JSON shape (it is asserted byte-exact by golden tests). For any type identical to a documented pattern in the codebase (e.g. "matches `EnumRdfValueResolver`"), reference the file path instead of re-typing the signature.

### 5e. Test strategy
For each task, specify what the tests should verify:
- **Proxy/annotation behavior** → unit tests binding a real `Model` (built from Turtle/JSON-LD via `ModelTestHelpers`): getters return expected values, setters mutate a *clone* only, unions fail fast on ambiguous `@Type`, enums round-trip
- **Builder** → unit tests asserting the produced `Model`/`ModelWithId` contains the expected triples
- **JSON-LD** → round-trip tests (RDF→JSON-LD→RDF), document-loader security behavior
- **Generator** → BOTH layers: `JsonSchemaGoldenTest` (byte-exact wire format) AND `JsonSchemaValidationTest` (a matching `valid` + `invalid` JSON-LD instance pair); for Java emission, assert on generated source
- **Quarkus** → reader/writer tests for each media type (Turtle, N-Quads, RDF/XML, JSON-LD); `@QuarkusTest` where CDI wiring is involved
- **Gradle plugin** → `functionalTest` via TestKit

## Step 6: Save and present the plan

Write the complete plan to `docs/plans/<issue-id>.md` (e.g. `docs/plans/HYP-130.md` or `docs/plans/gh-42.md`) and commit it with `git add docs/plans/<issue-id>.md && git commit -m "chore: add implementation plan for <issue-id>"`. This makes the plan available to `/implement` across sessions and CI runs.

`/implement` works on a single `feature/<issue-id>` branch — do not propose per-phase sub-branches.

```
## Kickoff: [issue title]

**Source**: [HYP-NNN]
**Scope**: [In scope / Needs clarification / Out of scope]

### Acceptance Criteria
[from product-owner]

### Implementation Plan

| # | Task | Module | Concern | Files | Depends on | Parallel with |
|---|------|--------|---------|-------|------------|---------------|
| 1 | ... | rdf | proxy | ... | — | 2 |
| 2 | ... | rdf-generator-vocabulary | — | ... | — | 1 |
| 3 | ... | rdf-generator | generator | ... | 1, 2 | — |
| 4 | ... | quarkus-rest | rest | ... | 1 | — |

### Execution Strategy

**Phase 1** (parallel): Tasks 1 + 2 simultaneously
**Phase 2** (sequential): Task 3 (depends on 1, 2)
**Phase 3** (sequential): Task 4

### Type Contracts
[exact signatures for all new public types, annotations, methods, and generated-output shapes]

### Implicit Requirements
[from product-owner]

### Risks / Open Questions
[from product-owner + architect]
```

## Step 7: Await approval

Ask the user to:
1. **Approve** the plan as-is → ready for `/analyze` then `/implement`
2. **Modify** — adjust tasks, dependencies, or parallelization
3. **Reject** — too much ambiguity, needs issue refinement first

Once approved, recommend running `/analyze <issue-id>` next to cross-check the plan against `CLAUDE.md` and any referenced ADRs before `/implement` begins.

Do NOT write any code during kickoff. This skill produces a spec (when applicable) and a plan only.
