# Module: database

**Scope:** Room tables, identities, write rules, query semantics and schema migrations.
**Read this when:** you change an entity, DAO, query, mapper or the schema version, or debug lost rows or history.

Code: `app/src/main/java/com/singam/lionlibrary/data/local/db/` (`MediaDatabase.kt`, `DatabaseMigrations.kt`,
`dao/`, `entity/`), mappings in `data/mapper/MediaMappers.kt`, schemas in `app/schemas/com.singam.lionlibrary.data.local.db.MediaDatabase/`.

## Tables and identity

Database `media_library_db`, schema **16**. Persisted identities are local row IDs, never TMDB IDs.

| Table | Identity and relations |
| --- | --- |
| `media` | auto `id`; unique nullable `filePath` (movies and raw files); indexed type, title, TMDB ID |
| `episodes` | auto `id`; unique `filePath`; `showId` FK → media, cascade delete; `episodeEndNumber` for combined files |
| `seasons` | `showId` FK, cascade delete; unique `(showId, seasonNumber)` |
| `watch_progress` | composite PK `(mediaId, episodeId)`; movies and raw files use `episodeId = 0`; **no cascade FK** |

Movie rows hold their file URI; identified show rows group episode URIs. TMDB IDs are metadata
references, not file identities (several movie files can share one; movie and TV IDs are separate namespaces).

Schema history worth knowing: 13 added `isWatchlisted`, `addedAt`, `sourceShowTitle`, `sourceSeason`,
`sourceEpisode`, `sourceEpisodeEnd`, `identificationFailure`; 14 added nullable `media.originalLanguage`
(`""` = checked, none); 15 added only `index_episodes_showId_seasonNumber_episodeNumber` for next/previous/next-up ordering.
Subtitle paths, engine choice and Letterboxd timestamps must survive every mapping.

## Writes

- Media and episode inserts use `@Upsert`; metadata updates use `@Update`.
- **Never** a parent `INSERT OR REPLACE`: replacing a show cascades into its episodes and seasons.
- Room may return **-1 for the update branch of an upsert**; keep the known ID.
- History has no cascade: repair must remap history before removing raw rows.
- `markAsStarted`/`markAsWatched`/`markAsUnwatched` run in one transaction and write only while the
  media row exists and the episode belongs to it (same guard as `RoomPlaybackRepository`'s progress
  writes, which also stops a late player save from recreating deleted history).
- `markAsStarted` keeps an existing position.

## Queries

- `MediaDao.browse()` excludes unidentified rows and supports `LibraryQuery`: text, type, exact nullable
  year, watch state, sort, watchlist-only. Literal SQL wildcards are escaped by the repository.
- Genres: `LibraryQuery.genres: Set<String>` matches **any** selected genre, case-insensitive on whole
  names (`MediaItem.hasAnyGenre`), applied in `RoomMediaRepository` after SQL (no genre SQL clause).
- Sorts: title asc/desc, recent, year desc, rating desc; stable title/ID ties; missing ratings last.
  Recent uses `addedAt`, falling back to `lastUpdated` for legacy zeros.
- A show with some completed and some unwatched local episodes is "in progress"; "watched" needs all local episodes.
- The Anime filter includes anime-tagged movies. Watchlist is independent of watch state.
- Jump Back In: the latest visible history row per media (deterministic `lastWatched`/`episodeId`
  order), then by recency. Don't restore the old ambiguous `GROUP BY`. Hidden entries stay hidden.
- Next-up uses the finished file's `episodeEndNumber`, with one `EpisodeDao.getForShows` query and
  one batched history query for the selected successors. See [the thumbnail behavior](ui-design.md#cards-and-lists).
- Old genre values are corrected on read (`storedGenresForDisplay`), not migrated.

## Migrations

`DatabaseMigrations.all` registers non-destructive rebuild paths **6→13 … 12→13**, then additive
**13→14** (`ALTER TABLE media ADD COLUMN originalLanguage`) and **14→15** (`CREATE INDEX IF NOT EXISTS`).
Versions below 6 are not supported; don't promise them.

**15→16** adds nullable credit JSON and its refresh timestamp to the media row. During the upgrade,
valid legacy credit files are copied to matching rows by TMDB ID and movie/series namespace.

Rebuilds create temporary tables, copy rows, replace the parent, then explicitly create the final
episode/season tables with FKs to `media` and copy their rows. This avoids relying on Android SQLite's
legacy rename behaviour for child FKs. Keep indexes and defaults.

Adding a schema version:
1. Bump `version` in `MediaDatabase.kt` and build so the new JSON lands in `app/schemas/`.
2. Add an explicit `Migration(n, n + 1)` to `DatabaseMigrations.all`.
3. Update entities, domain models, `MediaMappers.kt` and queries.
4. Extend `scripts/verify_schema_upgrades.py` fixtures and `DatabaseMigrationTest` (androidTest) with populated rows: IDs, children, subtitles, engines, watchlist, history.
5. Run the script; run the device test on an emulator. Host SQLite checks don't replace Room migration tests.

Tests: `app/src/androidTest/.../data/DatabaseMigrationTest.kt` (6..14 → 15), `LibraryDatabaseTest.kt`;
JVM `NextUpEpisodeTest`, `WatchProgressPolicyTest`.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: `DatabaseMigrationTest` (instrumented, not run).
