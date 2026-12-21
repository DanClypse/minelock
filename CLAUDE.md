# Project instructions for Claude Code

Humans must be able to continue this project without AI. Everything you do follows `CONTRIBUTING.md` (the human version of these rules). If you change a convention, update both files in the same PR.

## MineLock

A Minecraft mod (id `minelock`) that brings Deadlock's universal movement tech (stamina, dashes, air jumps, sliding, mantling, wall jumps, air strafing) to Minecraft 26.1.2 on Fabric, designed around an over the shoulder third person camera. No runtime dependencies: players install only Fabric Loader and MineLock. NeoForge and Forge come later. An unofficial fan project, not affiliated with or endorsed by Valve. MIT license. Repository: `DanClypse/minelock`.

- Precedence: the kit (this file, `CONTRIBUTING.md`, `.claude/rules/`, skills, hooks, global rules in `~/.claude/`) first, then the project's rule files, then sensible defaults stated in one line each.
- Domain rules: `.claude/rules/minecraft.md` (engineering, build), `.claude/rules/minelock.md` (scope; Valve's terms, with what may be automated around Deadlock: setup cfgs, a passive key log and reading captures, never playing; camera; multiplayer; interface; how to define the mod), `.claude/rules/java.md`. Testing: the `mod-testing` skill.

## Order of work

At the start of each session, after the session start checks below, take the first step that is not done:

1. Setup PRs (the `project-setup` skill, phase 2; build rules in `.claude/rules/minecraft.md`): project rules, Fabric scaffold, CI, release from `gradle.properties`, test infrastructure. All merged before step 2.
2. Define the mod with the `roadmap` skill and `.claude/rules/minelock.md`: prior art, `docs/PARITY.md` and the spec PR, the design PR, then the roadmap in GitHub.
3. The current milestone's tasks, as in "Working on your own".

## Working on your own

- Once the design is merged and the roadmap exists, work through the current milestone's tasks in dependency order without asking: one task per branch and PR (`<type>/<issue>-<short-name>`).
- The next task is the first open, unblocked task of the current milestone without an open PR. While PRs wait for the user's merge, take independent tasks from `main`, or stack dependent ones (`Depends on #N`, at most 3 deep).
- Questions: open an issue labeled `question` that states your default, then keep working on unblocked tasks. Measurements or captures only the owner can provide are `question` issues assigned to the owner, never to-do lists in docs; the doc marks the value as estimated and links the issue, and the PR that resolves the issue replaces the estimate.
- Feel feedback: turn each point into an issue before changing values; update `docs/PARITY.md` in the same PR as the change.
- Stop and wait only for: repository creation or settings, merges, tags and releases, publishing, license doubts, a similar existing mod, a requirement change, anything irreversible outside the project folder (deleting files, touching the user's Prism instances or worlds, accepting terms), anything Valve's terms in `.claude/rules/minelock.md` do not clearly allow, or the same blocker after three different approaches.

## Lasting instructions live in files

- Anything said only in chat is gone next session. Rules the team keeps go in this file and `CONTRIBUTING.md`; language or domain rules in `.claude/rules/<name>.md` (with `paths`); procedures in `.claude/skills/<name>/SKILL.md`.
- Values for this computer only (paths, accounts, local permissions) go in `CLAUDE.local.md`, which Git ignores. Never put them in committed files.
- New project or new stack: follow the `project-setup` skill.

## Read before acting

- Read the files that govern a task in full before starting it, never skimmed or in parts. `.claude/hooks/required-reading.mjs` blocks commits, PRs, issues, spec, design and kit changes until the files listed in `.claude/required-reading.json` were read whole in this session (again after a context compaction).
- Before defining, designing or planning anything: the `roadmap` skill and its three guides.
- In the message that states your plan, list the constraints from those files that shape the work, in at most 7 lines.

## Session start

Run `git status`, check the branch, `gh pr list --author @me` and the open issues of the current milestone. Read only the docs the next unit needs. Issues and PRs are the record of progress; keep no progress or notes files.

## Commands

- `npm run check`: everything (`check:kit`, `test:parity`, then `check:project`). Run before every push.
- `npm run check:kit`: kit guardrails (ESLint on JavaScript, Prettier, text style, kit tests). Same in every stack.
- `npm run test:parity`: tests of the Deadlock measurement tools in `tools/parity/` (dev only, never shipped).
- `npm run check:project`: `./gradlew check` through `scripts/gradle.mjs` (Spotless, javac with warnings and missing Javadoc as errors, JUnit, headless server game tests).
- `./gradlew build`: the mod jar in `fabric/build/libs/`. `./gradlew spotlessApply`: format Java.
- `./gradlew :fabric:runClient` and `:fabric:runServer`: dev client and dev server (runs in `fabric/run/`).
- `./gradlew :fabric:runClientGameTest`: client game tests and screenshots (opens a game window; local only).
- `npm run format`: apply Prettier.

## Git workflow (hard rules)

1. Never commit or push to `main`, except the single first commit of a new repository and its first push. Never merge PRs yourself; the user merges. `.claude/hooks/guard-git.mjs` and `.husky/` enforce this.
2. Split every request into units before coding. One unit is one reviewable concern: one fix, one feature slice, one refactor or one chore. Each unit gets its own branch from fresh `main` and its own PR. State the plan in at most 5 lines (branch names, order, dependencies), then start.
3. Bug found in existing code (`main`)? Create a GitHub issue first (`gh issue create`, label `bug`), then fix it on its own branch with `Closes #N`. Never fold it into the branch you are on. If the fix is large or risky, file the issue, report its number and wait.
4. Branch names: `<type>/<issue>-<short-name>`, as in `fix/57-empty-email`. Leave out the number when there is no issue.
5. Never use `--no-verify`, plain `--force`, or move a published tag. `--force-with-lease` only on your own branch, and only to rebase before review starts or to move a stacked branch onto `main` after its base PR merged (then comment on the PR that you did). Always move a stacked branch with `git rebase --onto`, never by merging `main` into it: a squash merge repeats the base's changes in a new form.
6. If `gh` is missing or not signed in, stop and tell the user. Never fall back to pushing `main`.

Procedures (branch planning, issue and PR templates, syncing, after-merge cleanup, recovering from mistakes) are in the `git-workflow` skill. Spec, design and roadmap: `roadmap` skill. Releases: `release` skill. Diagrams: `diagrams` skill.

## Commit messages and PRs

- Format: `type(scope)!: subject`. Types: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `perf`, `ci`, `build`, `style`, `revert`.
- `!` marks every breaking change. A `BREAKING CHANGE:` footer may add detail but never replaces `!`.
- Subject: lowercase, imperative, at most 72 characters, no period. Says what changed.
- Body only when the why is not obvious: 1 to 3 short lines. Footers: `Closes #N`, `Refs #N`.
- The PR title becomes the squash commit subject on `main` and the PR description becomes its body. Description: `Closes #N`, `Why:` and `Verify:`, at most 10 lines (CI checks it). Implementation details, full test output, logs and discussion go in PR comments.

## Writing style (code, comments, docs, commits, PRs, issues)

- No em dashes, en dashes, or hyphens and double hyphens used to join clauses (`word - word`). Use periods, commas, colons, semicolons or parentheses.
- No emoji.
- When quoting someone, replace those characters in the quote.
- `npm run check:text` enforces this in Markdown, commit messages and the comments of most languages.

## Documentation

- Document how code works now. Never write history in code or docs: no "fixed", "previously", "now handles", "changed from", no bug narratives. History lives in commit messages, PRs and issues.
- Every public function, class, method, constant and type gets the language's doc comment (JSDoc, Javadoc, rustdoc, XML docs, docstrings) that editors show on hover. Details per language in `.claude/rules/`.
- Before a non-obvious block, add one short comment saying what it does or why. Do not comment obvious lines.
- When behavior described in `README.md`, `docs/ARCHITECTURE.md` or `docs/flows/` changes, update those files in the same PR.
- Never commit summary, report or notes files about your own work. A local log only when the user asks for one, in `.local/` (ignored by Git).
- `README.md` is for players: features, controls, config, compatibility, requirements and the unofficial fan project notice. `docs/` is for developers.

## Versioning and publishing

- release-please sets versions from commit types (Semantic Versioning). Never edit the version (the file named in `release-please-config.json`) or `CHANGELOG.md` by hand. Never create or move tags.
- Breaking (`!`): dropping a Minecraft or loader version, or changing a contract (config keys, packet formats, key mapping ids, public API).
- Publishing to Modrinth or CurseForge, and pushing anywhere except branches of `DanClypse/minelock`, only when the user asks.

## Talking to the user

- Be brief. After work: branch, PR link, one line per notable decision. No recap of the diff.
- Same writing style as the repository.
