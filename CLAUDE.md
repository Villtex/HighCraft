# HighCraft - notes for Claude

Drug-themed Minecraft mod. Mod id `highcraft`, package `de.highcraft`. Features and changelog: `README.md`.

| | Folder | State |
|---|---|---|
| **Fabric, Minecraft 26.4.1** (Java 25, Loom) | `fabric/`, an own Gradle build | finished (1.5.0), further work happens here |
| NeoForge 1.21.1 (Java 21) + Create add-on | root folder, `src/` | finished (1.4.0), reference, only fixes |

`docs/PLAN.md` parts and status, `docs/TODO.md` open tasks and questions, `docs/NOTES.md` limits, decisions and measurements,
`docs/WORKFLOW.md` subagents, Sonnet tasks, writing skills.

## Ground rules

- **English only**: code, comments, lang files, docs, commits. (Answer the user in the user's language.)
- All drug "chemistry" uses invented in-game ingredients. No real-world synthesis details, ever.
- **Same game as 1.21.1**: ids, recipes, values, config names and behaviour come from `src/main/java`. Read the original instead of
  guessing, improve nothing on the side. New content (Glock, phone, brewery, coca plantation, homes of growers ..) exists only in `fabric/`, list in `docs/NOTES.md`. Differences the new version forces: `docs/NOTES.md`.
- **Look up 26.4.1, do not guess** (skill `api-lookup`): 26.4 changed a lot even since 26.3, memory and tutorials are out of date.
- `src/main/resources` and `fabric/src/generated` are generated (skill `asset-generators`): change the generator or the converter.
- Simplest solution first: vanilla, then Fabric API, then own code. Nothing "for later". Required libraries stay Fabric API + GeckoLib;
  JEI, Sodium, Iris are optional.

## Skills (read before the work, they hold what was checked)

| Work | Skill |
|---|---|
| Porting code, API table, wip workflow | `port-1211-264` |
| Registration, events, storages, attachments, config | `fabric-api-264` (with tried sample code) |
| Signatures, vanilla code, version bump | `api-lookup` |
| Recipes, loot, trades, worldgen, item models | `data-264` |
| Screens, HUD, renderers, particles, drug shader, JEI | `client-render-264` |
| Structures and buildings: looks, pieces, pictures | `structures-264` |
| .. where they stand: slopes, sea, caves, rivers, how often | `structure-terrain` |
| Villagers: beds, jobs, getting stuck, days of life | `villager-paths` |
| Machine models | `geckolib-264` |
| Testing | `server-tests`, by hand `headless-client`, a test that fails only sometimes: `flaky-tests` |
| Merging pull requests, conflicts with `main` | `merge-prs` |
| Textures, models, sounds, generators | `asset-generators` |
| Anything in the root `src/` | `neoforge-1211` |
| Handing work to Sonnet | `sonnet-task` |

## Commands

```bash
tools/setup_container.sh            # once per fresh cloud container (--client for the client tests)
cd fabric
CI=true ./gradlew compileJava -q > build.log 2>&1; grep -n 'error:' build.log | head     # -Pwip: with the unported sources
CI=true ./gradlew build             # jar in build/libs, runs the server tests
CI=true LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 ./gradlew runClientGameTest         # pictures of the scenes
```

The 1.21.1 version: `./gradlew build` in the root folder. The two builds have their own Gradle versions, run each in its own folder.

## Working economically

- Never read large logs or Gradle output yourself: agent `log-reader` or `grep`, `tools/port/wip_errors.py` for javac.
- Compile while working; server and client only when a change is finished.
- Subagents without asking when they save something, at most one big one at a time. New, independent task = new session.
- Short status in the chat after every bigger step: what is done, what came out, what is next.

## Procedure

- "Start part N": read "Rules for every part" and part N in `docs/PLAN.md`, do exactly this part, update the status there and in
  `README.md`, commit, push.
- `docs/TODO.md` holds only real tasks and questions; delete what is done. Remarks and limits go to `docs/NOTES.md`.
- **Every new version of the Fabric mod, without being asked** (user, 2026-12-28), or players cannot update themselves when they join a server:
  1. in the pull request: raise `mod_version` in `fabric/gradle.properties` (three numbers, higher than the last release) and write the changelog in `README.md`;
  2. after the user has merged it: build from `main`, create the GitHub release `v<version>` with the unrenamed jar from `fabric/build/libs` and check that it can be downloaded;
  3. only then tell the user to update the server. If the release cannot be created from the session, send the user the jar and say so.
  Details: skill `server-tests`, "Publishing".
- **Everything that takes long or is hard gets a skill** (user, 2026-12-28), without being asked and in the same task: more than two attempts, more than half an hour, or something found out only by trying.
  Causes, a table "seen / why / instead", the commands, and scripts written along the way as tools in `tools/`, not as throwaways. Look first whether a skill for it exists, read it **before** the work.
- **End of every task, without being asked:** put the important things learned into the matching skill or a new one (rules: `docs/WORKFLOW.md`),
  checked, not assumed; correct what turned out to be wrong there.

## Git

- Work on the branch of the session, one draft pull request per part or topic against `main`. The user merges, or says that you shall (skill `merge-prs`).
- Push only what builds (`CI=true ./gradlew build` in `fabric/`, after changes in `src/` also in the root folder). Unfinished code lives in
  `fabric/wip/java`, which the normal build ignores. Commit early; intermediate states say "work in progress".
- Start of a session: `git fetch origin main` and merge it if the branch is behind.
