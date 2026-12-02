# References index

**Scope:** the list of every private doc in this folder and when to read it (same routing as the repo-root `AGENTS.md`).
**Read this when:** you are inside `References/` and want to find the right file.

This folder is gitignored and private. Start at `../AGENTS.md` if you haven't read it.

## Doc map

| If you are... | Read |
| --- | --- |
| New to the project | [00-overview.md](00-overview.md) (what, who, stack, repo layout), then [02-architecture.md](02-architecture.md) (layers, package map, DI, flows) |
| Setting up, building, installing on a device | [01-setup-and-commands.md](01-setup-and-commands.md) |
| Meeting an unfamiliar term | [03-domain-glossary.md](03-domain-glossary.md) |
| Writing or reviewing any code | [04-conventions.md](04-conventions.md) (mandatory skills, patterns, example files) and [skills/](skills/) |
| Changing settings, env vars, network calls, backup or secrets | [05-config-and-env.md](05-config-and-env.md) |
| Writing or running tests, deciding if you're done | [06-testing.md](06-testing.md) |
| Debugging something odd, or about to delete/simplify code | [07-gotchas.md](07-gotchas.md) |
| Wondering why something is the way it is, or adding a feature | [08-decisions.md](08-decisions.md) |
| Picking up unfinished work | [09-current-state-and-backlog.md](09-current-state-and-backlog.md) |
| Changing entities, DAOs, queries or the schema | [modules/database.md](modules/database.md) |
| Changing folder scanning, filename parsing or TMDB matching | [modules/scanner.md](modules/scanner.md), plus [LIBRARY_FOLDER_STRUCTURES.md](LIBRARY_FOLDER_STRUCTURES.md) (real folder trees the parity test reads) |
| Changing artwork, TMDB repository or Letterboxd | [modules/metadata-and-artwork.md](modules/metadata-and-artwork.md) |
| Touching SAF grants, missing-file cleanup or Delete from device | [modules/storage-and-deletion.md](modules/storage-and-deletion.md) |
| Changing playback, engines, progress, tracks or external play | [modules/player.md](modules/player.md) |
| Changing player gestures, controls, panels or subtitles layout | [modules/player-ui.md](modules/player-ui.md) |
| Changing recap/intro/credits skipping | [modules/skip-segments.md](modules/skip-segments.md) |
| Adding a route or changing screen state | [modules/navigation-and-state.md](modules/navigation-and-state.md) |
| Changing how anything looks, tablets, large text | [modules/ui-design.md](modules/ui-design.md) |
| Changing the poster flight, page shrink or back animations | [modules/transitions.md](modules/transitions.md) |
| Comparing with the Nuvio reference app | [modules/nuvio-reference.md](modules/nuvio-reference.md) (general), [modules/nuvio-reference-screens.md](modules/nuvio-reference-screens.md) (per screen), [modules/nuvio-reference-tokens.md](modules/nuvio-reference-tokens.md) (raw tokens) |
| Building, signing or shipping a release, licences | [modules/release.md](modules/release.md) |
| Looking for the list of all docs | [README.md](README.md) |
| Tracing old history only (don't read for current facts) | [archive/AGENT-2026-11-22.md](archive/AGENT-2026-11-22.md), [archive/DESIGN-2026-11-19.md](archive/DESIGN-2026-11-19.md) |

Also in `` but not docs: `keystore` (release signing key; never commit, never print).
Public docs in the repo: `README.md`, `NOTICE.md`, `docs/PRIVACY.md` (ships with the app).

Folders: `modules/` (subsystem deep dives), `skills/` (mandatory coding skills, also installed in `~/.claude/skills/`), `archive/` (superseded guides kept because they were never in git). `keystore` is the release key, not a doc.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: none.
