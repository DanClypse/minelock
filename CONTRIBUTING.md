# Contributing

How this project is worked on, by people and by AI agents alike. Nothing here depends on AI: every rule is enforced by Git hooks, CI or GitHub settings, and every procedure can be done by hand.

## The project

MineLock is a Minecraft mod (id `minelock`) that brings Deadlock's universal movement tech to Minecraft 26.1.2 on Fabric, designed around an over the shoulder third person camera. It has no runtime dependencies: players install only Fabric Loader and MineLock (no Fabric API). NeoForge and Forge come later. It is an unofficial fan project, not affiliated with or endorsed by Valve, released under the [MIT license](LICENSE). Repository: `DanClypse/minelock`.

Rules that every contributor follows, written for agents but binding on everyone:

- [.claude/rules/minecraft.md](.claude/rules/minecraft.md): engineering rules (verify every API in the decompiled sources, `common` plus loader modules, no runtime dependencies, mixin order, sides and threads, server authority, render API only, stable contracts, build and versions).
- [.claude/rules/minelock.md](.claude/rules/minelock.md): scope, the research limits that Valve's terms set (in Deadlock, setup cfgs, a passive key log and reading captures are automated; playing never is), camera and controls, multiplayer and configuration, interface parity, and how the spec, design and roadmap are defined.
- [.claude/rules/java.md](.claude/rules/java.md): Javadoc, packages, comments and tests in Java.
- [.claude/skills/mod-testing/SKILL.md](.claude/skills/mod-testing/SKILL.md): test levels, the movement course, Prism Launcher and server runs, and the evidence a PR needs.

Machine specific values (launcher paths, JDK, local permissions) go in an untracked `CLAUDE.local.md`, never in Git.

### Order of work

1. Setup PRs: project rules, Fabric scaffold, CI, release from `gradle.properties`, test infrastructure.
2. Defining the mod: prior art, `docs/PARITY.md` with the spec PR, the design PR, then the roadmap in GitHub.
3. The current milestone's tasks: the next task is the first open, unblocked one without an open PR, one task per branch and PR. While PRs wait for review, take independent tasks or stack dependent ones (`Depends on #N`, at most 3 deep).

Questions that should not block work become issues labeled `question` with the proposed default. Measurements or captures only the maintainer can provide are `question` issues assigned to the maintainer, never to-do lists in docs: the doc marks the value as estimated and links the issue. Feedback on how a mechanic feels becomes one issue per point before values change, and `docs/PARITY.md` changes in the same PR as the values.

Decisions that only the maintainer makes: repository settings, merges, tags and releases, publishing to Modrinth or CurseForge, license questions, reacting to a similar existing mod, requirement changes, and anything irreversible outside the project folder.

## Golden rules

- Nothing goes straight to `main`. Every change is a branch and a pull request, merged with squash. The only exception is the first commit of a new repository.
- One concern per branch and PR, linked to at most one issue. Unrelated fixes get their own branch.
- A bug found in `main` is filed as an issue before anyone works on it.
- Never skip hooks (`--no-verify`), never plain force push, never move a published tag.
- Revert on shared branches; reset only local, unpushed work.

## Setup

```bash
npm install          # also installs the Git hooks in .husky/
npm run check        # kit checks, then the project's own checks
```

Node.js runs the shared tooling (hooks, commit checks, text style) in every project, whatever its language. The mod needs JDK 25; Gradle comes through the wrapper (`gradlew`, `gradlew.bat`), and every version lives in `gradle.properties`. VS Code: install the recommended extensions when prompted.

Once per repository, and again whenever `.github/required-checks.txt` changes, a maintainer runs `bash scripts/setup-github.sh` (needs the GitHub CLI, `gh auth login`). It sets squash-only merging, deletes merged branches, and adds a ruleset: PRs required, and the CI jobs listed in `.github/required-checks.txt` must pass on a branch that is up to date with `main`.

## Checks

| Command                                            | Runs                                                                                                      |
| -------------------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| `npm run check`                                    | Everything below. CI runs it on every PR.                                                                 |
| `npm run check:kit`                                | ESLint (JavaScript), Prettier, text style, kit tests in `tools/test/`                                     |
| `npm run test:parity`                              | Tests of the Deadlock measurement tools in `tools/parity/` (dev only)                                     |
| `npm run check:project`                            | `./gradlew check`: Spotless, javac (warnings and missing Javadoc fail), JUnit, headless server game tests |
| `npm run format`                                   | Prettier on Markdown, JSON, YAML and JavaScript                                                           |
| `./gradlew spotlessApply`                          | Format Java                                                                                               |
| `./gradlew build`                                  | The mod jar, in `fabric/build/libs/`                                                                      |
| `./gradlew :fabric:runClient`, `:fabric:runServer` | Dev client and dev server, in `fabric/run/`                                                               |
| `./gradlew :fabric:runClientGameTest`              | Client game tests and screenshots (opens a game window)                                                   |

In CI, the `check` job runs `npm run check` with Java 25, then builds the jar and uploads it as an artifact named `minelock-fabric-<commit>`: the snapshot of each PR, ready for a `mods` folder.

## Workflow

The diagram is in [docs/flows/contribution.md](docs/flows/contribution.md).

1. **Issue.** Bugs: open one with the Bug report form (or `gh issue create --label bug`). Assign yourself before starting.
2. **Branch** from fresh `main`, named `<type>/<issue>-<short-name>`:
   ```bash
   git switch main && git pull --ff-only
   git switch -c fix/57-empty-email
   ```
3. **Commit** small, working steps (format below). Hooks format and check every commit.
4. **Pull request**: `git push -u origin HEAD`, then open a PR to `main`. Its title follows the commit format. Its description is at most 10 lines (`Closes #N`, `Why:`, `Verify:`; CI checks it) because it becomes the commit body on `main`; put details, logs and discussion in PR comments. Use a draft PR for early feedback.
5. **Keep it current.** Before review: `git rebase origin/main` and `git push --force-with-lease`. During review: `git merge origin/main` and a normal push.
6. **Review.** Answer feedback with new commits on the same branch.
7. **Merge.** A maintainer squash merges. Then everyone: `git switch main && git pull`, delete the branch, start the next change from `main`. Never reuse a merged branch.

**Stacked PRs.** A change that needs an unmerged change branches from it and says `Depends on #N`. After the base PR merges, move the stacked branch onto `main` with `git rebase --onto main <old-base-branch> <branch>`, push with `--force-with-lease`, and comment on the PR that you did. This is the one force push allowed during review. Never merge `main` into a stacked branch: the squash commit repeats the base's changes in a new form, so the merge conflicts or duplicates text.

Stuck or something went wrong: [.claude/skills/git-workflow/recovery.md](.claude/skills/git-workflow/recovery.md) covers the common traps with exact commands.

## Planning

New work starts as an approved spec (`docs/SPEC.md`) and design (`docs/DESIGN.md`), each merged through its own PR. The roadmap lives only in GitHub: milestones are releases, features are parent issues, tasks are their sub-issues (one PR each) with blocked-by links, and a GitHub Project shows them as a board, a roadmap and a backlog. Details: [.claude/skills/roadmap/SKILL.md](.claude/skills/roadmap/SKILL.md).

## Commit messages

[Conventional Commits](https://www.conventionalcommits.org), checked by commitlint on every commit and on PR titles.

```
type(scope)!: subject

Optional body: why the change was needed, 1 to 3 short lines.

Closes #57
```

| Type                             | Use for                               | Version bump |
| -------------------------------- | ------------------------------------- | ------------ |
| `feat`                           | New behavior                          | minor        |
| `fix`                            | Bug fix                               | patch        |
| `perf`                           | Faster, same behavior                 | patch        |
| `refactor`                       | Restructure, same behavior            | none         |
| `docs`                           | Documentation only                    | none         |
| `test`                           | Tests only                            | none         |
| `chore`                          | Upkeep, dependencies                  | none         |
| `ci`, `build`, `style`, `revert` | Pipelines, build, formatting, reverts | none         |

- `!` after the type or scope marks a breaking change (callers must change something). Always use it; a `BREAKING CHANGE:` footer can add detail.
- Subject: lowercase, imperative ("add", not "added"), 72 characters at most, no period.
- The PR title and description become the single commit on `main`, so `git log` and `git blame` lead straight to the reason for every line.

## Writing style

Applies to code, comments, docs, commit messages, PRs and issues:

- No em dashes, en dashes, or hyphens used to join clauses (`word - word`, `word -- word`). Use periods, commas, colons, semicolons or parentheses.
- No emoji. Quotes are adjusted to match.

`scripts/check-text.mjs` enforces this on every commit and in CI: dashes and emoji in every text file, spaced hyphens in Markdown, commit messages and the comments of most languages (C-like, `#`, HTML/XML and docstrings). ESLint's `local/comment-style` rule shows the same problems in the editor for JavaScript.

## Documentation

- **Code is documented where it is defined.** Every public function, class, method, constant and type has the language's doc comment, which editors show on hover and use for navigation. Per-language details: `.claude/rules/`.
- **`README.md` is for players** (features, controls, config, compatibility, requirements, the unofficial fan project notice); `docs/` is for developers.
- **Docs describe the present.** No "fixed", "previously" or "now handles" in code or docs. The history of a line is in `git log -p` and `git blame`, which link to the PR and issue.
- **Short inline comments** before non-obvious blocks say what the next lines do or why. Obvious code gets none.
- **Processes get diagrams.** Flows that cross modules live in `docs/flows/` as Mermaid diagrams with a table mapping nodes to code. Guide: [.claude/skills/diagrams/SKILL.md](.claude/skills/diagrams/SKILL.md). The map of the codebase is [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- Code, diagrams and docs change in the same PR.

## Lint and format

Each language uses its own standard formatter and linter, run by `check:project` and on staged files at commit time. For JavaScript: ESLint finds code problems and Prettier formats, joined by `eslint-config-prettier`. Do not add `eslint-plugin-prettier`: formatting is Prettier's job alone. Prettier also formats Markdown, JSON and YAML in every project. For Java: Spotless with google-java-format (2 space indent, as in `.editorconfig`), and javac with `-Xlint:all,-classfile -Xdoclint:all/protected -Werror`; lint-staged formats staged `*.java` files through `scripts/gradle.mjs`.

## Versions and releases

[Semantic Versioning](https://semver.org): `MAJOR.MINOR.PATCH`. release-please reads commit types on `main` and keeps a release PR open with the next version and `CHANGELOG.md`. Merging that PR tags the version and publishes a GitHub Release. Below 1.0.0, `feat` bumps the patch and `!` bumps the minor. The version lives in one file: `mod_version` in `gradle.properties`, between the `x-release-please` markers, named in `release-please-config.json`. Jar names add the game version as build metadata (`minelock-fabric-0.1.0+mc26.1.2.jar`); the version inside the mod stays `0.1.0`. Each GitHub Release gets the built jar attached. Never edit the version or the changelog by hand, and never move a published tag. Details: [.claude/skills/release/SKILL.md](.claude/skills/release/SKILL.md).

Breaking changes include dropping a Minecraft or loader version and changing a contract: config keys, packet formats, key mapping ids or public API. Publishing to Modrinth or CurseForge happens only when the maintainer asks.

CI does not run on PRs opened with the default `GITHUB_TOKEN`. Either merge the release PR with the admin bypass option (on by default in `setup-github.sh`) or add a fine-grained personal access token with Contents and Pull requests write access as the repository secret `RELEASE_PLEASE_TOKEN`.

## Forks

Without write access: fork on GitHub, clone your fork, `git remote add upstream <original-url>`, branch, push to your fork, and open the PR against upstream `main`. Sync with `git fetch upstream && git merge upstream/main` on your `main`. Keep your fork's `main` a clean copy; work only on branches.

## What enforces what

Every rule is checked in more than one place, so it holds with or without an AI agent.

| Rule                                        | Claude Code                       | Your machine                           | GitHub                                 |
| ------------------------------------------- | --------------------------------- | -------------------------------------- | -------------------------------------- |
| No commits or pushes to `main`              | `.claude/hooks/guard-git.mjs`     | `.husky/pre-commit`, `.husky/pre-push` | Ruleset from `scripts/setup-github.sh` |
| No plain force push, no skipped hooks       | `guard-git.mjs`                   |                                        | Ruleset blocks force pushes to `main`  |
| Commit format, `!` for breaking changes     | `CLAUDE.md`                       | `.husky/commit-msg` (commitlint)       | CI job `pr-meta` checks PR titles      |
| Short PR descriptions (10 lines)            | `CLAUDE.md`, `git-workflow` skill |                                        | CI job `pr-meta`                       |
| Kit works on Windows                        |                                   |                                        | CI job `kit-windows`                   |
| No en or em dashes, spaced hyphens or emoji | `CLAUDE.md`                       | `commit-msg`, lint-staged, ESLint      | CI jobs `check` and `pr-meta`          |
| Lint, format, tests                         | `CLAUDE.md`                       | lint-staged on every commit            | CI job `check` on every PR             |
| Key instructions read before acting         | `required-reading.mjs` hook       |                                        |                                        |
| These guardrails stay in place              | `project-setup` skill             | `tools/test/kit-contract.test.js`      | CI job `check`                         |
| Version numbers and changelog               | `release` skill                   |                                        | release-please                         |
| Merging PRs                                 | Asks before `gh pr merge`         |                                        | Squash only, checks required           |

To change a rule, change it in every column, in `CLAUDE.md` and in this file, in one PR.

## The kit

This project started from a Git workflow kit. Its files keep the workflow working in any stack; change them only to improve the workflow itself, in their own PR:

- `.claude/hooks/`, `.claude/settings.json`, `.claude/required-reading.json` (projects add their own rules to it), `.claude/skills/` (`git-workflow`, `roadmap`, `release`, `diagrams`, `project-setup`)
- `.husky/`, `commitlint.config.js`, `scripts/check-text.mjs`, `scripts/setup-github.sh`, `.github/required-checks.txt` (projects add their own checks to it)
- `tools/` (text style rules, ESLint plugin, kit tests; `tools/parity/`, the Deadlock measurement tools, is MineLock's own), the `pr-meta` and `kit-windows` jobs in `.github/workflows/ci.yml`
- The `check:kit` and `test:kit` scripts in `package.json`

`tools/test/kit-contract.test.js` fails if an adaptation removes one of these guardrails.

## AI agents

Claude Code reads `CLAUDE.md` (rules), `.claude/rules/` (language and domain rules), `.claude/skills/` (procedures), `.claude/settings.json` (a hook that blocks commits and pushes to `main`) and, on each person's computer, `CLAUDE.local.md` (machine-specific values, not in Git). They follow this file. A person can pick up any branch, issue or PR an agent left and continue with the steps above.
