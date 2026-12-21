# Par For All backup format

Settings → Your data → **Back up** saves everything on the phone into one JSON file:
players, clubs, courses (with holes, tees and map features), rounds (with every player's
scores and marked shots) and practice sessions. **Restore** reads that file back. You can use it to move to a
new phone, keep a copy in your own cloud storage, or open it in another tool.

The file is plain text. Nothing is uploaded by Par For All; you choose where it is saved.

## Top level

| Field | Meaning |
|---|---|
| `format` | Always `"parforall-backup"`. Files without it are refused. |
| `version` | Format version, currently `3`. A file from a newer version asks you to update the app. Older files still load (see below). |
| `exportedAt` | When the file was made, in milliseconds since 1970 (UTC). |
| `appVersion` | App version that made it. |
| `players` | People: `name`, `isMe`, `handicapIndex` (or null). |
| `clubs` | Your bag: `name`, `type` (`DRIVER`, `WOOD`, `HYBRID`, `IRON`, `WEDGE`, `PUTTER`), `sortOrder`, `active`. |
| `courses` | Each with `course`, `holes`, `tees`, `features`. A feature's `edited` is `true` for shapes traced in the app (added in version 2; missing means `false`). |
| `rounds` | Each with `round` and `players`; each player has `player`, `scores`, `shots`. |
| `practice` | Practice sessions (added in version 3; missing means none). Each has `session` (`startedAt`, `finishedAt`, `note`) and `sets`: `drillId`, `name`, `area` (`PUTTING`, `SHORT_GAME`, `RANGE`), `distanceMeters` (or null), `clubName`, `attempts`, `successes`. |

Field names inside each record match the app's database tables, described in
[`DATA_MODEL.md`](DATA_MODEL.md). Distances are in metres; coordinates are WGS84 latitude
and longitude; times are milliseconds since 1970 (UTC).

`id` values only link records inside the file. For example, a round's `courseId` points to
a course's `id`, and a shot's `clubId` points to a club. On restore every record gets a new id, and
the links are kept.

## Restoring
- Before anything changes, the app shows what it will add and what it will replace.
- **Players** are matched by name, and "me" is matched to you; a matched player takes the file's handicap index.
- **Clubs** are matched by name.
- **Courses** are matched by OpenStreetMap id, or by name and number of holes. A matched course is replaced by the file's copy.
- **Rounds** are matched by start time and course name. A matched round is replaced, so restoring the same file twice doesn't create duplicates.
- **Practice sessions** are matched by start time; a matched session is replaced.
- Nothing on the phone is deleted unless the file has a matching copy.
- Restoring is all-or-nothing: if anything fails, nothing changes.

The reader is forgiving:
- Unknown fields are ignored.
- Missing fields take their defaults.
- An unknown value in a list of choices, such as a club type, falls back to a default.

A file that can't be read at all gets a plain explanation instead.

## Small example

```json
{
  "format": "parforall-backup",
  "version": 3,
  "exportedAt": 1766246400000,
  "appVersion": "0.1.30",
  "players": [{ "id": 1, "name": "Me", "isMe": true, "handicapIndex": 14.2 }],
  "clubs": [{ "id": 1, "name": "Driver", "type": "DRIVER", "sortOrder": 0, "active": true }],
  "courses": [],
  "rounds": [],
  "practice": []
}
```

## Spreadsheet export (CSV)

**Export rounds (CSV)** writes one row per player per round:
- date, course, holes played, tee, player;
- total strokes, score to par, holes completed;
- putts, fairways hit, greens in regulation, penalties;
- course handicap;
- strokes on holes 1–18 (blank where not played).

Only finished rounds are included. It opens in any spreadsheet app. CSV is export only; use the JSON backup to restore.

## Using an AI assistant with your backup

The backup is a good fit for asking an AI assistant about your game. Remember that it
contains your rounds and the locations of courses you've played, so share it only with
services you trust. A prompt you can start from:

> Attached is a Par For All golf backup (JSON; format described at
> https://github.com/DanteArcese/parforall/blob/main/docs/BACKUP_FORMAT.md). Using the
> finished rounds where I am the player with `isMe: true`, tell me my scoring average by
> par 3/4/5, my putts per round trend, and the three kinds of holes that cost me the most
> strokes over par. Explain your working briefly.

If you edit the file by hand (or have a tool edit it), keep `format` and `version`. The app
will tell you if it can't read the result.
