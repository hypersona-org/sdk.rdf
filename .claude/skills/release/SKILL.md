Guide the user through the release process for this multi-module library. Releases are fully automated via release-please — do not manually edit `version.txt` or create tags.

## How releases work

1. **Commits on `main`** with conventional commit prefixes are analysed by the `release-please` GitHub Action (`.github/workflows/release-please.yaml`)
2. release-please opens a **Release PR** that bumps `version.txt` and updates `CHANGELOG.md`
3. Merging the Release PR triggers a tag + GitHub Release creation

## Version bump rules

`release-please-config.json` uses `release-type: simple` (version held in `version.txt`). The SDK is past 1.0 (4.x), so the pre-major caps in the config no longer apply:

| Commit type | Version change |
|-------------|---------------|
| `feat` | minor |
| `fix` | patch |
| `feat!` / `BREAKING CHANGE` | major |
| `chore`, `test`, `refactor`, `docs` | no bump |

## Steps to cut a release

1. Ensure all intended changes are merged to `main` with correct conventional commit messages
2. Check the open Release PR on GitHub — confirm the version bump and changelog are correct
3. If the changelog is missing entries, check that commits use the correct type prefix
4. Merging the Release PR publishes the packages, so Laurens decides and merges it. An agent never merges it, creates a tag or starts a publish: report the release PR and its version to him instead.
5. After his merge, the CI pipeline creates the tag and publishes to GitHub Packages, and hypersona-app picks the version up in its own pull request

## Diagnosing a stuck release

- No Release PR open? Check that commits on `main` include at least one `feat` or `fix` commit since the last release
- Wrong version bump? Verify commit types — a missing `feat` prefix will downgrade a minor bump to a patch
- Publish failed? Check that `GITHUB_TOKEN` has `packages: write` permission in the workflow

## Current version

Read `version.txt` in the repo root for the current version.