# Open tasks and questions

Only what really has to be done. Delete finished entries. Remarks and limits: `docs/NOTES.md`.

## Questions for the user

- Cartel villa: is the shape right, and which details (see below)?

## Tasks

- Publish the Fabric jar 1.5.0 (Modrinth, CurseForge): needs the accounts of the user. Read their rules on mods that update themselves first (`autoUpdate`), a search found nothing definite.
- Every version also as a GitHub release, or players cannot update themselves: skill `server-tests`, "Before a release". None exists yet.
- Try the self-update once on Windows: there the old jar is locked while the game runs (deleted at the next start, only tried on Linux).
- Listen to the sounds (also the four of the Glock) once in a real client: the cloud has no sound device. The files themselves are fine (mono, no clipping, similar loudness).
- New structures (user, 2026-12-28), all very rare like the smugglers' cove (`docs/NOTES.md`), one after the other, Fabric only. First the overall shape with pictures, details after the answer of the user. In the
  Junkie's Handbook they belong to the topic "Hideouts":
  1. **Cartel villa**, savanna and sparse jungle: white villa with pool, lab in the cellar, vault with the best loot, pillagers as guards, no villagers.
     The shape stands (`tools/gen_villa.py`, `-Pscene=villa`), pictures shown on 2026-12-28. Open until the user has answered: furniture in the house, details; then README, NOTES, Junkie's Handbook, version.
