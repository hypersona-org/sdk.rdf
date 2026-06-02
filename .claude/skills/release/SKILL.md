Guide the user through the release process for this multi-module library. Releases are fully automated via release-please — do not manually edit `version.txt` or create tags.

## How releases work

1. **Commits on `main`** with conventional commit prefixes are analysed by the `release-please` GitHub Action (`.github/workflows/release-please.yaml`)
2. release-please opens a **Release PR** that bumps `version.txt` and updates `CHANGELOG.md`
3. Merging the Release PR triggers a tag + GitHub Release creation

## Version bump rules (pre-1.0)

The `release-please-config.json` sets both `bump-minor-pre-major: true` and `bump-patch-for-minor-pre-major: true`, with `release-type: simple` (version held in `version.txt`). Net effect pre-1.0:

| Commit type | Version change |
|-------------|---------------|
| `feat` | `0.X.Y` → `0.X.(Y+1)` (patch — demoted by `bump-patch-for-minor-pre-major`) |
| `fix` | `0.X.Y` → `0.X.(Y+1)` (patch) |
| `feat!` / `BREAKING CHANGE` | `0.X.Y` → `0.(X+1).0` (minor — capped by `bump-minor-pre-major`) |
| `chore`, `test`, `refactor`, `docs` | no bump |

After the first stable `1.0.0`, these caps lift and `feat` resumes bumping minor, breaking changes bump major.

## Steps to cut a release

1. Ensure all intended changes are merged to `main` with correct conventional commit messages
2. Check the open Release PR on GitHub — confirm the version bump and changelog are correct
3. If the changelog is missing entries, check that commits use the correct type prefix
4. Approve and merge the Release PR
5. The CI pipeline will create the tag and publish to GitHub Packages automatically

## Diagnosing a stuck release

- No Release PR open? Check that commits on `main` include at least one `feat` or `fix` commit since the last release
- Wrong version bump? Verify commit types — a missing `feat` prefix will downgrade a minor bump to a patch
- Publish failed? Check that `GITHUB_TOKEN` has `packages: write` permission in the workflow

## Current version

Read `version.txt` in the repo root for the current version.