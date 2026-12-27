---
name: sonnet-task
description: "Write a task for a cheaper Sonnet session (docs/tasks/), or work through one as Sonnet."
---

# Tasks for Sonnet

Opus writes an exact task, a **new session with Sonnet** builds it. Saves tokens for medium-sized, clearly described work.

- **Good for it:** JSON and trades, crops and decoration blocks, items, simple block entities after a finished template, game tests, scenes,
  mechanical fixes of one package, documentation.
- **Stays with Opus:** decisions, the drug shader, GeckoLib layers, registration and storage design, bugs that survived two attempts.
- **Too small:** what Opus does in a few steps needs no task. Several small tasks are better than one big one.

## Writing it (Opus)

`docs/tasks/<topic>.md`, commit, push, then tell the user: "New session with Sonnet, effort **<low|medium|high>**, input:
`Work through docs/tasks/<file>.md`", with half a sentence why this effort. low: data, texts, mechanical; medium: blocks/items/menus after a
template with some logic; high: several connected classes.

```markdown
# Task: <title>
For: Sonnet, effort <..> (<why>). Written <date>.
## Goal            what works in the game afterwards, 1-3 sentences
## Read first      skills, the 1.21.1 original, the finished template in fabric/ (file names)
## Steps           1. file, class, what goes in
## Do not touch    files, decisions. Unclear: write the question into docs/TODO.md and finish the rest
## Done when       commands and the expected result (build, game test, RCON command)
## Commit          message; push according to CLAUDE.md
```

Name paths, ids, values and the check exactly. What only this conversation knows has to be in the task.

## Working through it (Sonnet)

Read the task and the skills it names, do exactly the steps, compile early. The same error three times: stop, commit what builds, describe
the problem in `docs/TODO.md`, tell the user that Opus should take over. At the end add `## Result` to the task file, commit, push.
