Create a git commit following the Conventional Commits specification required by this project's release-please pipeline.

## Rules

1. Run `git diff --staged` to review what is staged. If nothing is staged, run `git status` and ask the user what to include.
2. Determine the correct type:
   - `feat` — new capability visible to library consumers (pre-1.0: **patch** bump, via `bump-patch-for-minor-pre-major`)
   - `fix` — bug fix (**patch** bump)
   - `chore` — build, tooling, dependencies, CI (no version bump)
   - `test` — tests only (no version bump)
   - `refactor` — internal restructure with no behaviour change (no version bump)
   - `docs` — documentation only (no version bump)
   - Breaking change (`feat!` / `BREAKING CHANGE:`) — **minor** bump pre-1.0 (via `bump-minor-pre-major`)
3. Scope is optional but encouraged when the change targets a specific area: `feat(proxy):`, `fix(jsonld):`, `feat(rdf-generator):`.
4. For breaking changes: append `!` to the type (`feat!:`) and include a `BREAKING CHANGE: <description>` footer.
5. Subject line: imperative mood, lowercase, no period, ≤72 characters.
6. Body (optional): explain *why*, not *what*.

## Commit format

```
<type>[!]: <subject>

[optional body]

[BREAKING CHANGE: <description>]
```

## Examples

```
feat(proxy): support java.net.URI return types on @Predicate getters
fix(jsonld): handle empty @context in WhitelistDocumentLoader
chore: bump io.quarkus:quarkus-rest to 3.35.2
feat!: @Id methods return URI instead of String

BREAKING CHANGE: @Id-annotated methods now return java.net.URI instead of String.
```

After constructing the message, create the commit with `git commit -m "..."`.