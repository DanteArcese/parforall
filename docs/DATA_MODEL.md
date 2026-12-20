# Data model

All data lives in one local Room database (`parforall.db`). Exported schemas are in
`app/schemas/`. Settings live in DataStore preferences (`settings`).

## Entities

| Table | What it holds | Key fields |
|---|---|---|
| `courses` | A golf course | name, location, center lat/lon, holeCount (9/18), source (MANUAL/OSM), osmType/osmId |
| `holes` | One hole of a course (PK courseId+number) | par, strokeIndex, green center lat/lon (+ `greenEdited`), tee lat/lon (+ `teeEdited`), notes |
| `course_features` | Map shapes (greens, tees, fairways, bunkers, water, hole lines) | holeNumber?, type, points (`lat,lon;…`), closed |
| `tee_sets` | A set of tees | name, color, courseRating, slope, front/back 9 rating+slope, yardages (yards per hole, `4,3,…`) |
| `players` | You and saved friends | name, handicapIndex (manual), isMe |
| `rounds` | A round | courseId (SET NULL on course delete), courseName, holesPlayed (ALL/FRONT_NINE/BACK_NINE), **pars** and **strokeIndexes** snapshots, status, currentHole, countsForHandicap, gamesJson |
| `round_players` | A player in a round | playerId (SET NULL), playerName, isMe, position, tee snapshot (name, color, rating, slope, yardages), handicapIndex, course/playing handicap |
| `hole_scores` | Score of one player on one hole (PK roundPlayerId+holeNumber) | strokes, putts, fairway (HIT/LEFT/RIGHT/SHORT/LONG), penalties, sandShots, firstPuttFeet |
| `shots` | A tracked shot | roundPlayerId, holeNumber, sequence, lat/lon, clubId (SET NULL), clubName, lie, penalty |
| `clubs` | Your bag | name, type, sortOrder, active |

Deleting a course deletes its holes, tee sets and features but **keeps rounds** (they carry a
snapshot of name, pars, stroke indexes and tee data). Deleting a round deletes its players,
scores and shots.

## Schema version history

| Version | App version | Change |
|---|---|---|
| 1 | 0.1 (#2) | Initial schema: courses, holes, course features, tee sets, players, rounds, round players, hole scores, shots, clubs |
