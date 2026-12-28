---
name: merge-prs
description: "Merge several open pull requests of HighCraft at once: order, conflicts in generated files, README, handbook, tests and shader, what to test before main is touched. Use when the user says merge, zusammenführen, or when a branch conflicts with main."
---

# Merging pull requests

Only when the user says so in his own words. Tried twice: PRs 10 to 15 and 17 to 21, the second time about 20 conflicts, all of them of the kinds below.

## One pull request

`main` not moved since the build, `mergeable_state` `clean`, no open comments: `gh api -X POST repos/{owner}/{repo}/pulls/<n>/ccr/ready_for_review`, then
`gh api -X PUT repos/{owner}/{repo}/pulls/<n>/merge -f merge_method=merge -f sha=<head that was tested>`.

## Several: put them together on the branch of the session, test once, merge that

Never one by one into `main`: each alone is green, together they break, and `main` would be broken in between. The branches of the other sessions are not touched.

1. `gh api 'repos/{owner}/{repo}/pulls?state=open'`, read every description. Is a session still working on one (`list_sessions`)? Then ask.
2. `git checkout -B <branch of the session> origin/main`, `git fetch origin <their branches>`. Preview: `git merge-tree --write-tree --name-only origin/main origin/<branch>`.
3. Biggest one with new blocks and items first, the drug shader last. `git merge --no-ff -m "Merge pull request <n> (<topic>)" origin/<branch>`.
4. Solve the conflicts (table), then after **every** merge: `python3 tools/port/convert_data.py`, `--check`, compile, commit. Late errors cannot be told apart.
5. At the end: full build (the number of server tests = the sum of all), **all** client scenes (shader, handbook and screens are seen by no server test), `structure_check.py places` for one structure.
6. Push, one pull request that names the others, merge it. GitHub marks the others as merged by itself, because their commits are in `main` now.

## Conflicts

| Where | What to do |
|---|---|
| `fabric/src/generated/**` | never by hand: `git checkout --ours -- fabric/src/generated`, solve the generators, run `convert_data.py` |
| lists: scenes in `ClientTests`, skills, changelog, texts in `fabric_items.py` | both sides: `python3 tools/merge_union.py <files>`, read what it prints |
| `fabric.mod.json` of the tests, `FABRIC_ONLY`, `GeoLayers.GLASS`, `geo_machines.FABRIC` | one list out of both, by hand. A test class that is missing in `fabric.mod.json` fails nothing, its tests just do not run: compare the number |
| `README.md`, line "Fabric is at" | ours plus their new words |
| `junkie_book.py` | a section may have moved in one of them: keep the new place with our texts. Then look at the pages, index and bookmarks have limited room |
| drug shader (`DrugPostEffect`, `drugs.fsh`, `drugs.json`) | uniforms are whole `vec4` in the same order in all three. New value of the other side into a free component (`Drunk` is `View.z`), not a float at the end |
| a renamed class | the merge keeps the rename, but not in new files: `grep` the old name |

- Look at the pictures of the shared screens yourself: all tests were green while a new section ran out of the bottom of the handbook's first page (now `tileHeight()` is checked).
- Two features that never met: go through the pairs (new blocks smaller than a cube and the way finding, machines that need power now and structures with lamps, new drug states and the shader).
- `git diff --diff-filter=U` shows only what is still open, `git grep -nE '^(<<<<<<<|>>>>>>>)'` has to be empty at the end.
