# How Claude sessions work here (details)

Short version: `CLAUDE.md`. Taken over from the author's repositories SpaceRS and SQ-Nuclear-263 and adapted.

## Saving tokens

- Logs, crash reports and Gradle output go through the agent `log-reader` (Haiku) or `grep`; analysing and fixing stays in the main session.
- Subagents are fine without asking when they save time or context: broad searches, logs, independent small jobs, a second look at a tricky
  spot. Choose model and effort per job, never `max`. Rule of thumb: Haiku low for reading and summarising, Sonnet low to medium for
  mechanical work, Opus medium to high for normal work.
- At most one big subagent at a time. Do not resume a big one that was interrupted: take the committed state and start a new one with a
  short task. Big ones commit early and write open points into `docs/TODO.md`.
- New, independent task = new session. Long sessions get more expensive with every step.
- Opus points out on its own when a medium-sized, clearly described job suits Sonnet, writes it with the skill `sonnet-task` and names the effort.

## Writing skills

If work produces knowledge that later sessions need, it becomes a skill in `.claude/skills/<name>/SKILL.md` without asking, in the same commit.

- **Yes, always**: it took long or was hard (user, 2026-12-28): more than two attempts, more than half an hour, or only trying showed it. Also when the same procedure is needed again.
  One topic per skill; a skill that grows over 150 lines or 12 KB is split by the question somebody comes with.
- **No**: one-off things, the status of a part (`docs/PLAN.md`), what already stands in `CLAUDE.md`.
- First look for an existing skill to extend. At most about 150 lines, concrete steps, paths, commands.
- `description`: one or two sentences, topic and when it applies. All descriptions are loaded at every start.
- API statements only after a check with javap or a run; say so when something is only researched. Check for stale names:
  `python3 tools/port/api_diff.py <jars> --names-from .claude/skills` (skill `api-lookup`).
- New skill: add it to the table in `CLAUDE.md`.

## Fresh cloud container

`tools/setup_container.sh` installs the Maven mirror (Maven Central answers 429 to the shared address of the cloud), Pillow and NumPy, with
`--client` also Mesa/EGL and xdotool. The first build in `fabric/` downloads Gradle, JDK 25 and Minecraft: two to three minutes.

## Other repositories of the author

Attach read-only with `add_repo` when a pattern is missing here: `villtex/spacers` (Fabric and NeoForge 26.3 in one code base: storages,
menus, GeckoLib, mixins, sounds), `villtex/sq-nuclear-263` (port 1.21.1 -> NeoForge 26.3). Both are on **26.3**: check every line against 26.4.1.
