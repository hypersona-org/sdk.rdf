Execute an approved implementation plan using TDD. This skill consumes plans produced by `/kickoff`.

## Prerequisites

An approved implementation plan should exist in the conversation (typically from `/kickoff` or `/address-review`). If no plan exists in the conversation, check `docs/plans/` for a matching file (e.g. `docs/plans/HYP-130.md`, `docs/plans/gh-42.md`, or `docs/plans/pr-97-review.md`). If a plan file is found, load it and proceed. If nothing is found, ask the user whether to run `/kickoff` first or describe the work inline.


## Step 1: Review the plan and create the feature branch

Read the implementation plan and identify:
- **Phase order**: the dependency sequence phases must follow
- **Parallel opportunities**: independent tasks within the same phase that can run simultaneously

**Before declaring any tasks parallel**, enumerate the concrete files each task will touch (from the plan's "Files" column) and check for overlaps. If two tasks share even one file — including test files — they must be sequential. Do not rely solely on the plan's stated dependencies; derive the conflict check yourself from the file lists.

**Produce a file→phase table as the first deliverable.** Post it to the user before any agent is spawned, e.g.:

| Phase | Files (new) | Files (modified) |
|---|---|---|
| 1 | `rdf/.../proxy/Foo.java`, `rdf/.../proxy/FooTest.java` | — |
| 2 | `rdf-generator/.../FooWriter.java` | `rdf/.../proxy/Foo.java` |

This makes parallel-vs-sequential decisions auditable, surfaces accidental overlaps before agents start, and gives the user one chance to catch a missing file.

**Before any other action**, create the feature branch:
```bash
git checkout -b feature/<issue-id>
```

All commits go into this branch.

**If the plan has 3+ phases**, call `TaskCreate` once per phase + one for "full test + review + PR" so progress is visible. For shorter plans, skip task tracking — it's overhead.

## Step 2: Execute one phase at a time

Work through phases in dependency order. **Complete, verify, and commit each phase before starting the next.**

For each phase:

### 2a. Spawn tester + developer (per task in phase)

**Scope**: Each tester→developer pair covers exactly one task (e.g. "proxy resolver only", "JsonSchema writer only", "Quarkus reader only"). Do not bundle multiple tasks into one agent call.

**For sequential tasks within a phase**: run one tester→developer pair, verify, commit, then start the next.

**For parallel tasks within a phase**: spawn multiple tester→developer pairs simultaneously in a single message — one pair per independent task. They must not touch the same files.

Tester agent instructions:
- Read the relevant existing source files first — types it tests may already exist on the branch
- Write failing tests based on the acceptance criteria and type contracts from the plan
- Pass working directory explicitly
- No isolation

Developer agent instructions:
- Read the test files the tester produced before starting
- Implement only what is needed to make those tests pass — nothing more
- Same working directory, no isolation
- **When removing or replacing a method/type**: grep for all remaining callers before finishing and update them. Do not leave the old method in place "for compatibility" — a passing test suite does not prove there are no stale callers in other files.
- **Test-contract correction**: if implementation reveals the test contract was wrong (wrong method name, wrong property style, wrong library API), the developer fixes BOTH the test and the production code in the same edit and reports the deviation in their summary. Do NOT spawn a fresh tester for this — round-tripping costs more than the correction.
- **End every report with one of four status tags** so the orchestrator (you) knows how to proceed:
  - `STATUS: DONE` — work complete, tests green, no concerns.
  - `STATUS: DONE_WITH_CONCERNS` — work complete, tests green, but flag something to revisit (e.g. a workaround you'd undo later, a subtle invariant). Include the concern in the report.
  - `STATUS: BLOCKED` — cannot complete the task without a decision (ambiguous API, missing context, conflicting requirements). State exactly what you need.
  - `STATUS: NEEDS_CONTEXT` — task as specified is too large or has unclear scope. Suggest a split.
  
  Bad work is worse than no work. A subagent is expected to use BLOCKED rather than guess.

### 2a-bis. Spec-compliance reviewer (separate from final code review)

After the developer reports `DONE` or `DONE_WITH_CONCERNS`, but BEFORE committing the phase, spawn a fresh **code-reviewer agent** scoped to *spec compliance only* (not full code review — that's Step 4):

- Pass: the plan task text, the developer's diff (`git diff` against the phase's starting commit), and the test files the tester produced.
- Ask it specifically: "Does the developer's diff match the plan task scope? Is there *missing* work? Is there *extra* work the plan didn't ask for? Are the tests asserting on the right behavior?"
- The reviewer must **read code, not the report** — the implementer's summary may misrepresent what shipped.

If the reviewer finds missing or extra work, instruct the developer agent (same one, via SendMessage) to adjust. Re-run the spec-compliance reviewer on the updated diff. Do not commit the phase until spec compliance passes.

Skip this step only for trivial mechanical phases (e.g. "rename method X to Y across the codebase"). When skipping, state why.

### 2b. Verify — with evidence

A phase is not complete on a developer's claim. Run the tests yourself in the same message that announces phase completion, and paste the relevant output (the `BUILD SUCCESSFUL` line plus any failing-test names if relevant). "Should pass," "looks correct," "the developer ran it" — treat all of these as not-yet-verified.

```bash
./gradlew :<module>:test
# generator changes also: ./gradlew :rdf-generator:test
# gradle plugin changes:   ./gradlew :rdf-generator-gradle:functionalTest
```

Fix any failures before proceeding to the next phase. If a parallel pair introduces a conflict, resolve it before committing.

### 2c. Commit

Commit after each phase passes. Use a scoped conventional commit message referencing the phase:
```
feat(proxy): support language-tagged literal getters (HYP-130)
```

One phase = one commit. Do not accumulate work across phases.

### 2d. Report progress

Tell the user which phase completed, what was committed, and what comes next.

---

Repeat steps 2a–2d for every phase until all tasks in the plan are complete.

## Step 3: Test the affected modules

After all phases are done, run tests for the modules the diff touches plus their direct dependents — not the full suite. Compute the affected set from `git diff --stat main...HEAD` and the module dependency graph (`rdf` ← `quarkus-rest` ← `quarkus-rdf`; `rdf-generator-vocabulary` ← `rdf-generator` ← `rdf-generator-gradle`, `rdf-generator` also → `rdf`).

```bash
# Example for a core (rdf) change — re-test it and its dependents
./gradlew :rdf:test :quarkus-rest:test :rdf-generator:test
# Plugin change: also ./gradlew :rdf-generator-gradle:functionalTest
```

Run `./gradlew test jacocoTestCoverageVerification` (the full suite + coverage gate) only when the diff touches the core `rdf` module or spans several modules.

**Classify failures.** For each failure:
- **In scope** = the failing test lives in a module the diff touches, or asserts on behavior the diff changed → fix in place. A `jacocoTestCoverageVerification` failure on newly added code is in scope — add tests.
- **Out of scope** = different module untouched by the diff, or an environment error (network timeout fetching a remote JSON-LD context, transient I/O) → report to the user and proceed. Don't burn cycles diagnosing flakes that aren't your branch's fault.

## Step 4: Final review

Spawn the **code-reviewer agent** with:
- The original issue context and acceptance criteria
- A pointer to the implementation plan in `docs/plans/<issue-id>.md` (the reviewer reads it; do not paste it inline)
- The full diff: `git diff main...HEAD`

The reviewer focuses on what the plan could NOT anticipate, not on re-verifying that planned tasks landed (passing tests already prove that). Tell it to check:
- All acceptance criteria have corresponding tests
- Core `rdf` stays framework-light (no Quarkus/CDI leaking in)
- Immutability preserved (mutations on cloned models only)
- Module dependency direction respected; no inverted edges
- Generator changes keep golden + validation layers in sync
- Conventional commit readiness; breaking API changes carry `!` + footer
- Security implications (untrusted RDF/JSON-LD parsing), naming drift, hidden complexity, anything the plan didn't foresee

Only ask the reviewer for a "plan adherence" pass when phases were skipped or the diff diverged materially from the plan. Otherwise it duplicates work and lengthens the review.

## Step 5: Append a retro to the plan

Before pushing, append a `## Retro` section to `docs/plans/<issue-id>.md` and commit it with `chore: add retro for <issue-id>` (`chore` so release-please ignores it). Three terse bullets max, **only if there's something worth saying** — otherwise write `_no retro: implementation matched the plan with no surprises._` and move on:

- **Plan flaws**: what was wrong, vague, or missing in the plan that cost time to discover. One sentence.
- **Missing guardrails**: a rule the codebase should have made unmissable but didn't (a golden/validation test, a CLAUDE.md line, a typed constraint, a `@Deprecated` shim). One sentence.
- **Workflow / agent updates**: a concrete edit to a SKILL.md, an agent definition, or `CLAUDE.md` that would prevent this class of friction. One sentence.

These accumulate over time. `/retro` (run periodically) consumes the accumulated entries and proposes the actual edits.

## Step 6: Push and finalize PR

If the review passes, push the branch and either create or update the PR.

**For `/kickoff`-produced plans (`docs/plans/<issue-id>.md`)**:
```bash
git push -u origin feature/<issue-id>
gh pr create ...
```

**For `/address-review`-produced plans (`docs/plans/pr-<N>-review.md`)**:
The branch is already the head of an existing PR — push the new commits, do NOT create a new PR. After pushing, check the plan for a `## ❌ Rejected with rationale` section. If present, post it as a single PR comment so reviewers see the responses to their feedback:
```bash
git push origin <branch>
gh pr comment <N> --body "$(sed -n '/^## ❌ Rejected/,/^## /p' docs/plans/pr-<N>-review.md | head -n -1)"
```
The comment closes the loop — silently dropping reviewer feedback erodes trust; an explicit "we chose not to do X because Y" preserves it.

## Escape hatches

- **Reviewer flags blockers**: fix them with the developer agent, then **re-run the code-reviewer agent on the updated diff** before pushing — do not skip the second review pass
- **Tests fail**: investigate root cause, fix in place — do not discard work
- **Plan needs adjustment mid-implementation**: update the plan in the conversation and continue from the current phase
- **Agents interrupted mid-run**: before re-spawning, run `git status` and `git diff` to understand what partial changes were already written to disk — do not redo work that is already in place