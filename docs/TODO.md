# Open tasks and questions

Only what really has to be done. Delete finished entries. Remarks and limits: `docs/NOTES.md`.

## Questions for the user

None open.

## Tasks

- `lab_light` is drawn too dark on Fabric: its model says `"shade": false`, which 26.4 ignores. `convert_data.py` has to turn it into
  `"shade_direction_override": "up"` (found while working on the plants, not fixed yet).
- Publish the Fabric jar 1.4.0 (Modrinth, CurseForge): decision of the user.
- Listen to the sounds once in a real client: the cloud has no sound device, only the calls were checked.
- `download/` still holds the 1.2.1 jars that were meant to be temporary (commit 9391e42). Remove or replace them, ask the user.
