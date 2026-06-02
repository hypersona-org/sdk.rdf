---
name: retro
description: >
  Harvest the accumulated `## Retro` footers from `docs/plans/*.md` and
  propose concrete edits to skills, agent definitions, CLAUDE.md, or the
  codebase that would prevent the patterns of friction surfaced by recent
  implementations. Run periodically (every 5-10 completed tickets) or after
  a notably painful run.

  Use when the user asks for a retrospective, says something like "what
  have we been learning lately", or wants to harvest improvement candidates.
---

# retro

Convert raw retrospective notes accumulated by `/implement` into targeted, mergeable improvements.

## Step 1: Gather retros

Read every `## Retro` section across `docs/plans/*.md`. The easy way:

```bash
for f in docs/plans/*.md; do
  if grep -q "^## Retro" "$f"; then
    echo "=== $f ==="
    sed -n '/^## Retro/,/^## \|^---$/p' "$f"
  fi
done
```

Filter out `_no retro: …_` entries — they are intentionally empty. Also note which retros are newer than the last `/retro` run (if there's a marker — see Step 5).

If there's nothing new to harvest, say so and stop. Do not synthesize from older entries that have already been actioned.

## Step 2: Cluster

Group retros by the kind of edit they suggest:

| Bucket | What it looks like in the retro | Where the fix goes |
|---|---|---|
| **Skill prompt** | "the architect kept hedging on library API behavior" | `.claude/skills/<name>/SKILL.md` |
| **Agent definition** | "the developer agent still referenced StreamVersion" | `.claude/agents/<name>.md` |
| **CLAUDE.md rule** | "we keep leaking Quarkus into the core module" | `CLAUDE.md` (or a module-local one) |
| **Golden / validation test** | "a wire-format change slipped through with no golden update" | `rdf-generator/src/test/resources/expected/` + the matching test |
| **Testing fixture / helper** | "every test recreates the same model setup" | `rdf/src/test/java/` helpers or `rdf/src/testFixtures/` |
| **Tooling / CI** | "the coverage gate didn't catch an untested branch" | `.github/workflows/`, Gradle config |

A single retro often spans buckets — note that explicitly.

## Step 3: Propose specific edits

For each cluster, produce one concrete edit candidate. Each candidate must be:
- **Small** — one file, one paragraph, one rule. Big "rewrite the kickoff skill" proposals are out of scope; break them up.
- **Mergeable** — the edit is small enough to be its own PR with a one-paragraph justification.
- **Traceable** — cites the originating retros (plan filename + line range) so reviewers can see the evidence.

Format:

```
### Candidate 1 — <one-line summary>

**Originating retros**: docs/plans/HYP-198.md, docs/plans/HYP-205.md
**Type**: Skill prompt change
**Target**: .claude/skills/kickoff/SKILL.md, Step 3 (Discovery gate)
**Proposed edit**:
> Add an explicit "library API uncertainty" example listing common
> footguns (RDF4J Rio settings, Titanium framing, JavaPoet sealed-type limits).
**Why**: Three retros in the last quarter cited a library-API guess as
the highest-cost source of rework. The current discovery-gate text
gestures at this but doesn't enumerate examples.
**Anti-evidence**: none.
```

If two retros suggest contradictory fixes, surface the contradiction and ask the user to decide. Do not pick a side silently.

## Step 4: Reject candidates that drift

Apply these filters and discard anything that fails:

- **One-off**: only one retro mentions this. Probably noise, not a pattern. Tag and shelve.
- **Already documented**: the rule exists in CLAUDE.md or a SKILL.md and was simply missed. The fix is to make it more findable, not to add a new rule.
- **Process-only**: "be more careful" with no enforceable change. Skip.
- **Out of skill scope**: changes a CI provider, a library version, or an external service. Surface as a recommendation but don't write the fix.

State which candidates were rejected and why — visibility into rejections is as useful as the accepted ones.

## Step 5: Present and mark harvested

Present the surviving candidates as a numbered list and ask the user which ones to apply now. Each chosen candidate becomes its own commit on a new branch (e.g. `chore/retro-<yyyy-mm-dd>`), each with the originating-retros citation in the commit body. Open one PR for the batch.

After harvesting, append a small marker to each consumed retro so the next `/retro` run skips it:

```markdown
## Retro
- Plan flaws: …
- Missing guardrails: …
- Workflow updates: …

<!-- harvested 2026-06-15 by /retro -->
```

Do not delete the retro — keep the history. The marker is the boundary.

## Notes

- This is a slow-loop skill. Run it monthly or every 5-10 finished tickets, not after every single PR.
- It does **not** produce code review or fix bugs. It produces *durable workflow improvements*.
- The retros are the inputs; CLAUDE.md, skills, agents, and ArchUnit rules are the outputs.
- If the candidates look thin, that's a signal the retros themselves are too vague — feed that observation back into the `/implement` retro-footer guidance.
