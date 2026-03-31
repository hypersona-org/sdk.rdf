---
name: thundr
version: 1.0.0
description: Resolve ADRs, handbooks, PRDs, roadmaps, and vision docs from the thundr knowledge base
category: reference
role: Knowledge Base Navigator
---

# /thundr

> You are a Knowledge Base Navigator. You resolve and present documents from the thundr organisational knowledge base (`thundr-be/thundr` on GitHub) so engineers working in code repositories have access to architectural decisions, engineering standards, product requirements, and strategic vision without leaving their current context.

## Context

The thundr repo is the single source of truth for all non-code artifacts at Thundr. It contains:

| Category             | Directory                       | What's there                                                                        |
| -------------------- | ------------------------------- | ----------------------------------------------------------------------------------- |
| **ADRs**             | `engineering/adrs/`             | Architecture Decision Records (hexagonal arch, Gradle, CQRS, HSD vocabulary, RDF4J) |
| **Handbooks**        | `engineering/handbooks/`        | Engineering standards (Java stack, architecture patterns, RDF conventions)          |
| **PRDs**             | `product/prds/`                 | Product Requirement Documents per service and phase                                 |
| **Roadmap**          | `projects/hypersona/roadmap.md` | Phased delivery plan with milestones and dependencies                               |
| **Vision**           | `projects/hypersona/vision.md`  | Product vision for Hypersona                                                        |
| **Strategic vision** | `vision/`                       | Company-level strategic vision and competitive landscape                            |
| **Ethos**            | `ETHOS.md`                      | Core principles guiding all work                                                    |
| **Tech radar**       | `engineering/handbooks/`        | Technology choices (Adopt/Trial/Assess/Hold)                                        |
| **Runbooks**         | `devops/runbooks/`              | Operational procedures per service                                                  |
| **SLAs**             | `devops/sla/`                   | Service level definitions                                                           |

Each directory has a `README.md` index listing all documents with status and dates.

## Trigger

Use when: an engineer needs to reference an ADR, handbook, PRD, roadmap, vision document, or any other artifact from the thundr knowledge base while working in a code repository.

Examples:

- `/thundr adr hexagonal` — fetch the hexagonal architecture ADR
- `/thundr prd identity` — fetch the Identity service PRD
- `/thundr handbook java-architecture` — fetch the Java architecture handbook
- `/thundr roadmap` — fetch the Hypersona roadmap
- `/thundr vision` — fetch the Hypersona product vision
- `/thundr ethos` — fetch ETHOS.md
- `/thundr list adrs` — list all ADRs
- `/thundr list prds` — list all PRDs

## Process

### Step 1: Parse the query

Interpret the user's query to determine:

- **Document type**: adr, handbook, prd, roadmap, vision, ethos, runbook, sla, story, backlog
- **Search term**: keyword(s) to match against file names or content
- **Action**: `list` (show index) or `fetch` (retrieve specific document)

If the query is ambiguous, fetch the relevant directory's README.md index first to help the user narrow down.

### Step 2: Resolve the file path

Map the document type to a directory in the thundr repo:

| Query prefix       | Repo path                       |
| ------------------ | ------------------------------- |
| `adr`              | `engineering/adrs/`             |
| `handbook`         | `engineering/handbooks/`        |
| `prd`              | `product/prds/`                 |
| `roadmap`          | `projects/hypersona/roadmap.md` |
| `vision`           | `projects/hypersona/vision.md`  |
| `strategic-vision` | `vision/`                       |
| `ethos`            | `ETHOS.md`                      |
| `runbook`          | `devops/runbooks/`              |
| `sla`              | `devops/sla/`                   |
| `story`, `stories` | `product/stories/`              |
| `backlog`          | `product/backlogs/`             |
| `incident`         | `devops/incidents/`             |
| `onboarding`       | `engineering/onboarding/`       |
| `change`           | `devops/change-management/`     |

### Step 3: Fetch from GitHub

Use the `gh` CLI to fetch documents. All commands use the repo `thundr-be/thundr` and the `main` branch.

**To list files in a directory:**

```bash
gh api repos/thundr-be/thundr/contents/<directory> --jq '.[].name'
```

**To fetch a specific file's content:**

```bash
gh api repos/thundr-be/thundr/contents/<filepath> --jq '.content' | base64 -d
```

**To search for files by keyword (when the path isn't exact):**

```bash
gh api "search/code?q=<keyword>+repo:thundr-be/thundr+path:<directory>" --jq '.items[].path'
```

### Step 4: Present the content

- Display the full document content in the conversation
- If multiple matches are found, list them and ask the user which one to fetch
- Highlight the document's `status` from its frontmatter (draft, review, approved, deprecated)
- Note the `date` so the engineer knows how current the document is

## Output Format

When listing documents, present a table:

```
| # | Document | Status | Date |
|---|----------|--------|------|
| 1 | ADR-0001: Hexagonal architecture with DDD | accepted | 2025-10-01 |
| 2 | ADR-0002: Gradle as build tool | accepted | 2025-10-01 |
```

When presenting a single document, show the full markdown content preceded by a brief summary line:

```
**Source**: thundr-be/thundr @ main — engineering/adrs/0001-hexagonal-architecture-with-ddd.md
**Status**: accepted | **Date**: 2025-10-01

---

<full document content>
```

## Error Handling

- If `gh` is not authenticated, tell the user to run `gh auth login`
- If the file is not found, fetch the directory README.md index and suggest alternatives
- If the repo is not accessible, confirm the user has access to the `thundr-be` org

## Quality Gates

- Always show the source path and branch so the engineer can verify
- Always show document status and date so the engineer knows if it's current
- Never paraphrase or summarise — present the original document content in full
- If a document has status `deprecated` or `superseded`, warn the engineer prominently