# Changelog

Notable changes, newest first. Each release build is versioned `0.1.<build>`; entries below are
grouped by feature.

## 0.30.1 — Center of the green (#66)
- **Center distances use the middle of the green.** On holes where OpenStreetMap has a flag mapped, the app used the flag's position as the center. Flags move, so the center, plays-like distance and club suggestion could be off by several yards.
- Courses already on your phone are corrected when you open the app, and restored backups are too. Greens you placed yourself stay where you put them.

## 0.30 — Practice sessions (#64)
- **Practice** (from the Play screen): pick a drill and count each ball with big ✓ and ✗ buttons; Undo fixes a mis-tap.
  - Putting: short putts, a distance ladder and lag putting.
  - Short game: chip it close, bunker escapes and up and down.
  - Range: target practice, fairway finder and free practice.
  - Or name your own drill.
- Choose a distance and club where the drill has them. Save a set any time, or once the suggested number of balls is done.
- **Your progress** shows each drill's success rate (per distance and club) and whether your last 3 sessions are up or down on the ones before.
- Practice sessions are included in backups (backup format version 3; older backups still load). Database version 3 adds two tables; nothing existing changes.

## 0.29 — Distances on the lock screen (#58)
- During a round with GPS distances on, a notification shows the hole and front, center and back of the green (and how it plays), so you can read them on the lock screen without unlocking.
- **◀ Hole** and **Hole ▶** in the notification change the hole; tap it to open the round. It stops by itself when the round is finished or discarded, from its **Stop** button, or after 8 hours.
- Turn it off in Settings → Distances on the lock screen. Android 13 and later asks once for permission to show notifications. Your position stays on the phone.

## 0.28.1 — Hole map fixes (#61)
- **Saved sharp photos now show.** They were read from the phone in the background, but the map wasn't redrawn when they arrived, so it kept showing the blurry live layer until you moved the map.
- A turned hole map no longer shows a strip of map below the distance panel.
- The satellite credit says "(saved sharp photos)" when the course's saved photos are in use, so you can tell them from the live layer.

## 0.28 — Club suggestions (#57)
- The GPS card and the hole map suggest a club for the shot, picked for how far it **plays** (slope, wind, temperature): "Club: 7 Iron (your avg 150 yds)". When the shot sits between two clubs, both are named ("7 Iron or 8 Iron").
- Uses your own average once you've marked 3 shots with a club (My Bag); until then, typical distances for a mid-handicap golfer, labeled as such.

## 0.27 — Plays-like distances (#56)
- Distances now say how far the shot **plays**: uphill adds and downhill takes off, a headwind adds more than a tailwind takes off, and cold air plays longer than warm. On the GPS card under the center number ("Plays like 156" with the reasons), and on the hole map for the target and the green.
- The current wind and temperature show under the distances and refresh every 15 minutes.
- Weather and ground heights come free from Open-Meteo, for the course's location only (never your own position). Ground heights are saved per course after the first time. Turn it off in Settings → Plays-like distances; without signal you get plain distances.

## 0.26.1 — Satellite at full sharpness
- The satellite layer now draws photos at your screen's full resolution. Before, it used a lower-detail version enlarged about 3× (to keep street-map labels readable), so saved sharp photos looked blurry. The street map is unchanged.

## 0.26 — Sharper satellite photos
- **US:** save a course's USGS NAIP aerial photos on your phone (30–60 cm per pixel, several times sharper than before). Greens, bunkers and mowing lines are clear. From the course screen or the hole map's layer menu; about 5–15 MB per course, best on Wi-Fi.
- **More countries:** free government aerial photos for the Netherlands, France, Spain, Switzerland, Austria and Japan, with the satellite layer as the default there too. Save them per course like in the US (Japan shows live only).
- Saved photos work without signal on the course, and show under the course drawing; around the course the live layer fills in.

## 0.25 — Trace missing shapes (#43)
- **Trace** on the hole map: pick green, tee, fairway, bunker, water or penalty area, tap points around its edge (Undo point if you slip), then Finish. Satellite works best.
- Traced shapes are saved with the course for that hole and count right away: hazard carries, the green's front and back, and the drawn map all use them.
- Re-downloading the course from OpenStreetMap keeps your traced shapes and refreshes the rest.
- Tap a shape you traced to delete it. Traced shapes are included in backups (backup format version 2; older backups still load).

## 0.24 — Hole map follows your hole (#49)
- The hole map now frames only the hole you opened. Before, courses from OpenStreetMap could open zoomed out to the whole course.
- Arrows beside the hole number step to the previous or next hole without leaving the map. Going back to scoring lands on the hole you were viewing.

## 0.23 — Green close-up (#42)
- A **Green** button on the hole map zooms in on the green, with its front, center and back marked and labeled with their distances; **Whole hole** goes back.
- Front and back are measured along your line to the pin, so they change with your angle of approach. The panel under the map lists them too.

## 0.22 — Drawn map styles (#45)
- The drawn map has four looks: **Yardage book** (paper and ink), **Bold flat** (mowing stripes, bright labels), **Night** (dark with glowing outlines) and **Sunlight** (black on white for bright sun).
- **Automatic** (the default) follows the app: Yardage book in light mode, Night in dark mode, Sunlight when High contrast is on. Pick any style from the layers menu instead.
- Satellite stays the default where photos exist; the lines and labels over photos use the bold look.
- Distances to the target and from the target to the green are labeled on the map lines.

## 0.21 — Target, distance rings and carry labels (#41)
- Tap the hole map to place a target, then long-press and drag it to fine-tune. Distances from you (or the tee) to the target and from the target to the green update as you drag.
- Distance rings face the green: every 50 yards (or meters), or at your own club distances from My Bag. Change or turn them off from the layers menu.
- Bunkers and water in play show their carry and reach right next to them on the map.

## 0.20 — Map layers (#40)
- Layer button on the hole map with three choices:
  - **Course:** a clean painted view of fairways, greens, bunkers and water on the rough, with no roads or labels.
  - **Street map:** OpenStreetMap.
  - **Satellite:** USGS aerial photos, available in the continental US.
- US courses open in Satellite and other courses in Course; your choice is remembered.
- The map now frames the whole hole from tee to green more reliably.

## 0.19 — On-course polish (#19)
- First-run welcome: your name, yards or meters, and an optional handicap index. Skippable; people already using the app don't see it.
- Keep screen on during a round (Settings, on by default). It applies only on the round and hole map screens.
- GPS runs only while a round or hole map screen is visible. After about 45 seconds standing still it checks less often (every 10 s instead of 2 s) to save battery, and speeds up as soon as you walk.
- High contrast option (Settings → Theme) for bright sunlight, in light and dark.
- Score buttons stay large and usable with the biggest system font sizes.

## 0.18 — Feedback and About (#18)
- Settings → Send feedback opens a pre-filled GitHub issue in your browser with only the app version, Android version and phone model. You review it before anything is sent.
- About screen: version, license (GPL-3.0), source code link, OpenStreetMap attribution and the open-source libraries the app uses.
- Android's automatic cloud backup and device-to-device transfer are explicitly turned off; use Settings → Your data instead.

## 0.17 — Backup, restore and CSV export (#17)
- Settings → Your data: back up everything (players, clubs, courses, rounds, shots) to one JSON file saved wherever you choose, and restore it on any phone.
- Restore shows what will be added or replaced before anything changes, and restoring the same file twice doesn't create duplicates.
- Export your finished rounds as a CSV spreadsheet.
- The backup format is documented in docs/BACKUP_FORMAT.md, with a starter prompt for analysing your game with an AI assistant.

## 0.16 — Share a round (#16)
- Share button on the round summary: send your scorecard as a picture (birdies circled, bogeys boxed, every player) or as plain text, with any app you pick.
- Nothing is uploaded by Par For All; the picture is kept only in the app's private cache until you share the next one.

## 0.15 — Side games (#15)
- Add games when you start a round: Stableford, skins (with carry-overs), match play 1 v 1 or best ball 2 v 2, Nassau (front, back and overall), and scrambles: 4-person, 2 v 2 and 3 v 1.
- Head-to-head games and scrambles can be played as match play or stroke play, gross or net. Net games give strokes by stroke index, off the lowest handicap; scramble teams use standard team allowances.
- Scramble teams enter one score per hole. Scramble rounds don't count for your handicap or your stats, except for the single player in 3 v 1, who plays their own ball.
- Live game status on each hole page and full results on the round summary.

## 0.14 — Play with friends (#14)
- Players list (Settings → Players): the people you play with, each with an optional handicap index.
- Add up to three players to a round, each on their own tee; their course and playing handicaps are worked out for the round.
- Enter everyone's score on each hole page; the scorecard shows each player's handicap strokes as dots.
- Leaderboard (gross or net) in the scorecard sheet and on the round summary.

## 0.13 — Strokes gained (#13)
- Strokes gained off the tee, on approach, around the green and putting, per round (on the round summary) and averaged on the Stats tab, with a plain explanation.
- Uses the shots you mark on the GPS card and the putts you enter; an optional "First putt" distance on each hole makes putting more accurate.
- The baseline is an approximate one written for this app: best for finding your weakest area, not for comparing with tour statistics.

## Fixes
- Finding courses near you no longer fails at once when OpenStreetMap's server is overloaded (error 502, 503, 504 or 429): the app waits and tries twice more, then suggests searching by name.

## 0.12 — Shot tracking and My Bag (#12)
- "Mark shot" on the GPS card saves where you hit from, with the club and lie. Each shot is measured to your next mark, or to the green center for the last approach.
- My Bag (Settings or Stats): a standard 14-club set to start with; add, rename, change type, remove and reorder clubs.
- Club distance table: average, typical range (middle half), longest and number of shots, leaving out mishits and GPS glitches.
- The GPS card suggests the club you usually hit the distance to the green.

## 0.11 — Stats (#11)
- New Stats tab: scoring average (18 and 9 holes), score to par, par 3/4/5 averages, fairways, greens in regulation, putts per round and per green hit, scrambling, sand saves, penalties, and a birdie/par/bogey breakdown.
- Score trend chart.
- Show the last 5, 10, 20 or all rounds, and 18-hole rounds only.

## 0.10 — Handicap index (#10)
- Unofficial handicap index using World Handicap System rules: net double bogey, score differentials, best 8 of the last 20 (with the table for fewer scores), 9-hole scores, soft and hard caps, maximum 54.0.
- Home card with your index and its trend; a Handicap screen lists your scores and marks the ones that count.
- Course handicap for the chosen tee is shown before you start and fixed for the round; scorecards show the strokes you get on each hole.
- Choose per round whether it counts (when starting or later on the round summary). You can also enter an index you already have.

## 0.9 — Fix course data on the course (#9)
- "Set here" buttons on the GPS card: when standing on the green or tee, save its position for the hole with one tap (with a confirmation that shows GPS accuracy).
- Long-press on the hole map to set the green center or tee at that spot.
- Fixes are saved to the course and kept when the course is downloaded again.

## 0.8 — Hole map (#8)
- "Hole map" on the GPS card opens an OpenStreetMap view of the hole, turned so the green is at the top, with greens, fairways, bunkers, water, the hole line and you.
- Tap anywhere to place a target: distance from you (or the tee) to the target and from the target to the green.
- Hazard list with distance to reach and to carry each bunker and water.
- Map tiles can be hidden; the course shapes and distances still work.

## 0.7 — GPS rangefinder (#7)
- Each hole page shows live distances to the front, center and back of the green, measured along your line to the green.
- GPS accuracy indicator; yards or meters from Settings.
- Location is asked for only when you turn on GPS distances, and never leaves the phone. Scoring works without it.
- Optional: suggest the next hole when you've scored and walk onto the next tee (Settings → On the course, off by default).

## 0.6 — Courses from OpenStreetMap (#6)
- Courses → "Find a course on OpenStreetMap": search by name or find courses near you.
- Downloads holes, pars, stroke indexes, greens, tees, fairways, bunkers and water, and reports anything missing or estimated in plain words.
- "Update from OpenStreetMap" on a downloaded course shows what will change and keeps your own green positions, tees and ratings.

## 0.5 — Round history (#5)
- History tab lists every round, newest first, with date, holes and score.
- Round summary: edit scores (tap a hole on the scorecard or the pencil) and delete a round.
- Home shows your last round.

## 0.4 — Scorecard (#4)
- Start a round from Home or a course: pick tees and 18 holes, front 9 or back 9.
- One page per hole with big +/− buttons (first tap fills in par), putts, tee shot result, penalties and sand shots; green in regulation is worked out for you.
- Running score vs par, scorecard sheet, finish or discard the round. Scores are saved on every tap and the round can be resumed from Home.
- Round summary with scorecard, putts, fairways, greens and penalties.

## 0.3 — Course library (#3)
- Courses tab: search your courses, add one by hand, edit or delete it.
- Per hole par and stroke index; tees with color, course rating, slope, optional 9-hole ratings and hole lengths.
- Plain-language validation (e.g. "Stroke indexes must use each number 1–18 once").

## 0.2 — Data model (#2)
- Local database for courses, tees, rounds, scores, shots, players and clubs (see `docs/DATA_MODEL.md`).

## 0.1 — Foundation (#1)
- Android app skeleton with bottom navigation (Play, Courses, History, Stats, Settings).
- Settings: distance units, light/dark theme.
- In-app updater: checks GitHub Releases daily (or on demand), verifies the download's SHA-256 and installs it.
- CI: tests and lint on every PR; signed releases on every merge to `main`.
