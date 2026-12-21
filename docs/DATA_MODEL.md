# Data model

All data lives in one local Room database (`parforall.db`). Exported schemas are in
`app/schemas/`. Settings live in DataStore preferences (`settings`).

## Entities

| Table | What it holds | Key fields |
|---|---|---|
| `courses` | A golf course | name, location, center lat/lon, holeCount (9/18), source (MANUAL/OSM), osmType/osmId |
| `holes` | One hole of a course (PK courseId+number) | par, strokeIndex, green center lat/lon (+ `greenEdited`), tee lat/lon (+ `teeEdited`), notes |
| `course_features` | Map shapes (greens, tees, fairways, bunkers, water, hole lines) | holeNumber?, type, points (`lat,lon;…`), closed, `edited` (traced by the golfer; re-downloading the course keeps these and replaces the rest) |
| `tee_sets` | A set of tees | name, color, courseRating, slope, front/back 9 rating+slope, yardages (yards per hole, `4,3,…`) |
| `players` | You and saved friends | name, handicapIndex (manual), isMe |
| `rounds` | A round | courseId (SET NULL on course delete), courseName, holesPlayed (ALL/FRONT_NINE/BACK_NINE), **pars** and **strokeIndexes** snapshots, status, currentHole, countsForHandicap, gamesJson (see below) |
| `round_players` | A player in a round | playerId (SET NULL), playerName, isMe, position, tee snapshot (name, color, rating, slope, yardages), handicapIndex, course/playing handicap |
| `hole_scores` | Score of one player on one hole (PK roundPlayerId+holeNumber) | strokes, putts, fairway (HIT/LEFT/RIGHT/SHORT/LONG), penalties, sandShots, firstPuttFeet |
| `shots` | A tracked shot | roundPlayerId, holeNumber, sequence, lat/lon, clubId (SET NULL), clubName, lie, penalty |
| `clubs` | Your bag | name, type, sortOrder, active |
| `practice_sessions` | A practice session | startedAt, finishedAt (null while going on), note |
| `practice_sets` | One drill in a session (CASCADE on session delete) | drillId (built-in id or `custom`), name, area (PUTTING/SHORT_GAME/RANGE), distanceMeters?, clubName, attempts, successes |

Deleting a course deletes its holes, tee sets and features but **keeps rounds** (they carry a
snapshot of name, pars, stroke indexes and tee data). Deleting a round deletes its players,
scores and shots.

## Schema version history

| Version | App version | Change |
|---|---|---|
| 1 | 0.1 (#2) | Initial schema: courses, holes, course features, tee sets, players, rounds, round players, hole scores, shots, clubs |
| 2 | 0.1.52+ (#43) | `course_features.edited` (INTEGER NOT NULL DEFAULT 0). Existing shapes become downloaded shapes. Migration `MIGRATION_1_2`, tested by `MigrationTest`. |
| 3 | 0.1.66+ (#64) | New tables `practice_sessions` and `practice_sets`. Nothing existing changes. Migration `MIGRATION_2_3`, tested by `MigrationTest`; backup format version 3. |

## Games (`rounds.gamesJson`)
A JSON list of games (`domain/games/Games.kt`), empty string for none. Each entry has a `type`:
`stableford`, `skins`, `match` (1 v 1 or best ball 2 v 2), `nassau` or `scramble`
(`FOUR_PERSON`, `TWO_V_TWO`, `THREE_V_ONE`). Players are referred to by `round_players.position`
(0 = you). Head-to-head games store `scoring` (`MATCH` or `STROKE`) and `net`. Scramble team
members share one score, stored on every member's `hole_scores` row. A round counts for your
handicap and stats only if you are in no scramble team. Unknown or unreadable JSON is treated as
no games.

## Backups

The JSON backup (Settings → Your data) contains every table above, with records serialized under their
field names. Its format and version are described in [`BACKUP_FORMAT.md`](BACKUP_FORMAT.md). A schema change bumps
`Backup.VERSION` when old files would no longer read correctly, and the reader keeps accepting older versions.
