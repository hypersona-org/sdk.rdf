---
name: analyze
description: >
  Cross-check an approved implementation plan against CLAUDE.md, ADRs, and the
  current codebase before /implement begins. Emits a findings table covering
  coverage gaps, vague language, domain-rule violations, and library-binding
  guesses. Blocks /implement until findings are resolved or explicitly waived.

  Use after /kickoff produces a plan and before /implement runs. Also useful
  when a stalled plan needs a sanity check.
---

# analyze

Read-only pass over an approved plan to surface issues that will become rework if `/implement` runs against them.

## Input

The argument is the issue ID matching a file under `docs/plans/` (e.g. `HYP-202` → `docs/plans/HYP-202.md`). If no argument is given, find the most-recently modified file in `docs/plans/` and confirm with the user before continuing.

## Step 1: Load the plan and the guardrails

Read in this order:
1. `docs/plans/<issue-id>.md` — the plan.
2. `docs/specs/<issue-id>.md` — the spec sketch (if it exists; only present for complex features).
3. `CLAUDE.md` (project root) — the non-negotiable rules.
4. Any ADR explicitly referenced in the plan or spec. Do NOT speculatively read all ADRs.

If the plan is missing entirely, stop and tell the user to run `/kickoff <issue-id>` first.

## Step 2: Run the four checks

Work through each check below. For every finding, cite the **exact line** in the plan and what's wrong. Build a single findings table; do not stream findings as you go.

### 2a. Coverage matrix

Verify every acceptance criterion in the plan maps to:
- at least one phase / task, AND
- at least one test case in the test strategy section.

Flag any:
- AC with no task: `AC #N has no task in the implementation plan`.
- Task with no AC backing: `Task #M ("...") does not trace to any acceptance criterion — out of scope or missing AC?`
- AC mentioning a behavior but no test for it.

### 2b. Vague-language scan

Grep the plan for terms that hide an unmeasurable requirement:
- "fast", "performant", "scalable", "robust", "secure", "user-friendly", "clean", "idiomatic"
- "etc.", "and so on", "as needed", "if possible"
- "implementer adapts", "as appropriate", "or equivalent"

For each hit: flag the exact phrase and ask for a concrete criterion (a number, a specific behavior, an exact emitted-source shape). The `/kickoff` skill bans "implementer adapts" hedges — finding one in a plan is a regression.

### 2c. Domain-rule check

Scan the plan and any code snippets it contains for violations of CLAUDE.md rules:
- Any Quarkus/CDI import or annotation leaking into the core `rdf` module (the core stays framework-light).
- Any mutation path that touches the caller's original `Model` instead of a clone (immutability is non-negotiable).
- Any new internal-only helper proposed as `public` (keep the published API surface minimal).
- Any inverted module dependency edge (`rdf` must not depend on `rdf-generator` or Quarkus; check the direction).
- Any generator change that updates only one of the two test layers — both `JsonSchemaGoldenTest` (byte-exact) and `JsonSchemaValidationTest` (semantic) must move together.
- Any hardcoded dependency version (must be in `gradle/libs.versions.toml`, referenced as `libs.xxx`).
- Any breaking change to published API without a `!` + `BREAKING CHANGE:` footer or a deprecation path.
- Any commit-message proposal that isn't Conventional Commits.

### 2d. Library-binding probe

For every external library API the plan names (RDF4J, Titanium JSON-LD, JavaPoet, Quarkus JAX-RS, Jackson, json-sKema, Mockito, etc.), verify the architect actually confirmed the binding behavior — not just guessed.

Heuristic: search the plan for known footgun patterns and flag them as "needs probe":
- RDF4J `Rio` parser/writer settings (base URI handling, datatype/language-tag normalization, blank-node round-tripping).
- Titanium JSON-LD framing/compaction options and `@context` scoping (type-scoped 1.1 contexts behave differently from flat ones).
- JavaPoet 1.13 limitations — it **cannot** emit `sealed`/`permits`/`non-sealed`; sealed unions require raw-source templating + regex post-processing. A plan that asks JavaPoet to emit a sealed type directly is wrong.
- Quarkus JAX-RS `MessageBodyReader`/`Writer` provider resolution and media-type matching; `@ConfigMapping` binding for `Optional<List<String>>`.
- Jackson `@JsonInclude(NON_EMPTY)` / field-only `@JsonAutoDetect` / `@JsonPropertyOrder` interactions that affect the byte-exact golden output.
- `json-sKema` validation semantics (open-world `additionalProperties`, `$ref` resolution against `$id`).
- Any third-party API where a recent version changed behavior.

For each one, ask: did the architect document the verified behavior, or did they assume? If assumed, this is a high-cost ambiguity — flag for resolution before `/implement` runs.

## Step 3: Produce the findings table

Write findings as a single markdown table grouped by severity:

```
## /analyze findings — <issue-id>

### Blockers (must resolve before /implement)
| # | Location | Finding | Suggested fix |
|---|---|---|---|
| 1 | plan:line 47 | "implementer adapts" hedge on Titanium framing option | Architect must verify framing behavior and commit to one form |
| 2 | plan:line 62 | AC #3 ("schema rejects unknown enum member") has no validation instance | Add an `<Enum>.invalid.jsonld` to JsonSchemaValidationTest |

### Concerns (should resolve, can waive with rationale)
| # | Location | Finding | Suggested fix |
|---|---|---|---|
| 3 | plan:line 89 | "clean JSON-LD output" — unmeasurable | Pin the exact `@context` shape expected in the golden file |

### Clean
- [check name]: no issues
- [check name]: no issues
```

If there are no findings at all, say so plainly and stop. Do not invent issues to pad the report.

## Step 4: Block or unblock /implement

State explicitly:
- **Blockers found**: do NOT run `/implement` yet. List the questions / decisions needed.
- **Concerns only**: ask the user "proceed anyway?" — record the rationale for any waived concern in the plan's "Risks / Open Questions" section before continuing.
- **Clean**: tell the user `/implement <issue-id>` is good to go.

## Notes

- This is a read-only skill. Never edit the plan, never edit code.
- It is fast — the goal is to add minutes here to save hours later. If a check is taking long, narrow it.
- Run it once after `/kickoff` approval. Re-run it if the plan is materially edited.
