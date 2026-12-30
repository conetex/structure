# Copilot agent workflow

- In a GitHub-hosted remote-agent environment, first ask the user which branch to work on unless they have already
  specified one. Then check out that branch and pull its latest changes before editing. After completing the work,
  commit and push the changes to that branch unless the user explicitly asks otherwise.
- In a local IDE such as IntelliJ, do not push unless the user explicitly asks.
- Preserve unrelated working-tree changes and integrate remote updates without discarding commits. Resolve conflicts
  carefully; if safe integration or pushing is blocked, report the blocker instead of force-pushing.
