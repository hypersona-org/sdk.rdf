---
name: address-review
description: >
  Addresses PR review feedback by fetching all inline comments, review threads, and SonarQube
  findings for a given PR, reading the affected source files, grouping the work into logical
  tasks, and producing a dependency-aware implementation plan ready for /implement.

  Use this skill whenever the user wants to act on PR review feedback — phrases like
  "address the review comments on PR #N", "fix the sonar findings on #N", "resolve the PR
  feedback", "address the review", or simply "/address-review <pr-number>". Also use it
  proactively when the user asks what still needs fixing on a PR.
---

# address-review

Turn PR review feedback into an actionable implementation plan.

## Input

The argument is a PR number (e.g., `/address-review 97`). The current branch is assumed to be the feature branch under review.

---

## Step 1: Fetch all feedback in parallel

Fetch these three things simultaneously:

**1a. PR details and review threads** — use `mcp__github__pull_request_read` to get:
- PR title, description, head branch, changed file list
- All inline review comments (file + line + body + author)
- All issue-level comments (bot summaries, CI results, human notes)

**1b. SonarQube findings** — resolve the project key (check `.sonarlint/connectedMode.json` or `sonar-project.properties`), then:
- Use `mcp__sonarqube__list_pull_requests` to find the matching PR entry
- Use `mcp__sonarqube__search_sonar_issues_in_projects` with the PR branch to get all open new issues

**1c. Git context** — run `git diff main...HEAD --stat` to confirm which files are in scope.

---

## Step 2: Triage and classify

Go through every piece of feedback and classify it. Use the PR author from the metadata (`pull_request_read` → `author.login`), not a hardcoded name.

| Class | Meaning |
|-------|---------|
| 🔴 **Blocking** | Reviewer marked as "Request Changes" blocker, or raises a correctness / data-integrity / security risk |
| 🟡 **Author comment** | The PR author left an inline remark requesting a change |
| 🔵 **Reviewer suggestion** | Human or bot reviewer left a non-blocking suggestion — worth doing, not hard-blocking |
| ⚪ **SonarQube** | Static analysis finding; include the rule ID and a one-line explanation of why it matters |
| ❌ **Reject** | Feedback that's wrong for this codebase or contradicts project conventions — must be recorded with rationale so it can be posted back to the PR thread |

**On rejecting feedback**: some Sonar findings are wrong for the project (e.g. a rule that wants `@Inject` placement that conflicts with Quarkus CDI conventions), some reviewer suggestions go against ADRs or CLAUDE.md, and some "improvements" introduce risk for no benefit. These should not silently disappear — record them in the plan as Rejected with a one-line rationale. The plan execution step will post the rationale back as a PR reply so the reviewer sees it.

**SonarQube rule cheat-sheet** (expand as needed):
- `S6878` — Prefer record pattern destructuring over pattern-match variable when all fields are accessed
- `S5778` — `assertThatThrownBy` / `assertThrows` lambda should contain only the single call that is expected to throw
- `S1128` — Remove unused import
- `S1135` — Remove `TODO` / `FIXME` comment or create a ticket
- `S3776` — Cognitive complexity too high; extract methods

Look up any unfamiliar rule with `mcp__sonarqube__show_rule` before writing the plan.

---

## Step 2-bis: Clarification gate for ambiguous feedback

Before reading any source file, scan the triaged feedback for items that are genuinely ambiguous — "consider X", "could be cleaner", "is this needed?" — without a concrete ask. For each one, surface it to the user as a numbered question and ask whether to (a) implement a specific concrete change, (b) reject with a rationale to post back, or (c) defer to a follow-up ticket.

Do not guess at the reviewer's intent. Implementing what you *think* they meant is the most common way `/address-review` runs go sideways. A 30-second clarification beats a half-hour rework.

If no items are ambiguous, say so and continue.

---

## Step 3: Read affected source files

For each distinct file referenced across all feedback, read the current version. This is essential — feedback references specific lines that may already have changed since the reviewer looked.

Group files by logical concern as you read:
- Core proxy / builder / jsonld changes (`rdf`)
- Generator changes (writers, ontology proxies, golden + validation resources)
- Quarkus integration (reader/writer/config)
- Tests

---

## Step 4: Group into implementation tasks

Map the classified feedback onto discrete tasks. Each task should:
- Touch a coherent set of files (no cross-cutting mega-tasks)
- Have a clear "done" condition
- Be independently testable

**Grouping heuristics:**
- Multiple Sonar issues of the same rule in the same file → single task
- Author comments touching the same class hierarchy → single task
- Blocking items → always their own task (or lead a task group), listed first
- Pure test-only changes (S5778, S1128) → consolidate into one cleanup task per test area

**File conflict check**: if two logical groups both modify the same file, they must be sequential, not parallel.

---

## Step 5: Present the plan

Use the same format as `/kickoff` so the output feeds directly into `/implement`:

```
## Address Review: PR #<N> — <title>

**Branch**: <head-branch>
**Feedback sources**: <N> inline comments · <N> SonarQube issues

### 🔴 Blocking items
[list any blocking items with file:line and description]

### ❌ Rejected with rationale
[list any feedback being explicitly rejected — Sonar rules wrong for this codebase, suggestions contradicting ADRs/CLAUDE.md, etc. Each line: `<source> @ <file:line> — <one-line rationale>`. /implement will post these as PR replies.]

### Implementation Tasks

| # | Task | Files (new) | Files (modified) | Depends on | Parallel with |
|---|------|-------------|------------------|------------|---------------|
| 1 | ... | —           | ...              | —          | 2             |
| 2 | ... | ...         | ...              | —          | 1             |
| 3 | ... | —           | ...              | 1, 2       | —             |

### Execution Strategy

**Phase 1** (parallel): Tasks N + N
**Phase 2** (sequential): Task N

### Task Details

For each task — what needs to change and why:

#### Task N: <title>
**Feedback addressed**: [list the specific comments/issues]
**Files**: [list with absolute or repo-relative paths]
**What to do**: [concrete description — specific field to add, message to change, pattern to apply]
**Tests**: [what the tests should verify]
```

The `Files (new) / Files (modified)` columns are what `/implement`'s Step 1 expects as input for its file→phase deliverable. Filling them here saves a round-trip.

**Important nuance on SonarQube items**: don't just say "fix S5778". Explain the concrete change — e.g., "extract `new DeleteShapeCommand(shapeId)` into a local variable before the `assertThatThrownBy` lambda so only `handler.handle(cmd)` is inside it."

---

## Step 6: Save the plan

Write the plan to `docs/plans/pr-<N>-review.md` (e.g. `docs/plans/pr-97-review.md`) and commit it with `git add docs/plans/pr-<N>-review.md && git commit -m "chore: add review plan for PR #<N>"`. This makes the plan available to `/implement` across sessions and CI runs.

## Step 7: Await approval

Ask the user to:
1. **Approve** → recommend running `/analyze pr-<N>-review` to cross-check the plan against CLAUDE.md and the codebase before `/implement` runs. Same gate as the kickoff flow.
2. **Modify** → adjust scope, grouping, order, or move items between Implement / Reject lanes
3. **Reject more** → mark additional items as Reject with rationale before planning further

Do NOT write any code during this skill. It produces a plan only.

## Post-implementation expectation

When `/implement` runs the produced plan and reaches Step 6 (PR push), it should also post the **Rejected with rationale** entries as a single PR comment so reviewers see the responses to their feedback rather than wondering why those items weren't addressed. Format the comment as a short markdown list with the source citation and the rationale.