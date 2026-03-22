# Review and Fix PR
1. Identify the PR branch and check it out
2. Run `gh pr view --json reviews,comments` to get review feedback
3. Create a plan to address the feedback, prioritising any requested changes or blocking issues.
4. Address each issue systematically
5. Run `./gradlew build` to verify all changes compile and tests pass
6. Commit with a message referencing the review fixes
7. Push the changes