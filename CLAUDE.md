# Par For All — project rules

Free, open-source (GPL-3.0) Android golf app: scoring, GPS distances, shot tracking, stats,
handicap and side games with **nothing behind a paywall**. Feature references: TheGrint,
18Birdies, Arccos. Never copy their names, icons, text or artwork.

Build order and status: [`docs/PLAN.md`](docs/PLAN.md). Data model: [`docs/DATA_MODEL.md`](docs/DATA_MODEL.md).
Workflow: owner files issues; Claude implements each on its own branch, opens a PR that
closes it, merges when CI is green (merge to `main` publishes a signed release that the
in-app updater installs).

## Hard rules
- Local-first. No accounts, no analytics, no ads, no crash reporting services.
- Never log personal data (locations, names, scores) in release builds.
- No secrets in source. Signing material lives in CI secrets / an ignored `local.properties`.
- Original branding only.
- Verify dependency versions in official repositories (maven.google.com, Maven Central,
  Gradle plugin portal) before adding or upgrading anything.
- Every network destination is listed below. A new one needs the owner's approval, recorded here with a date.

## Network destinations
| Host | Purpose | Sends | Approved |
|---|---|---|---|
| `api.github.com` | In-app updater: latest release info | nothing but the request | 2026-12-20 (workflow doc) |
| `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com` | Updater APK download (redirects); "Send feedback" opens a pre-filled issue in the browser | nothing | 2026-12-20 (workflow doc) |
| `overpass-api.de` | Download golf course geometry from OpenStreetMap | course id / search area | 2026-12-20 (owner chose OpenStreetMap course data) |
| `nominatim.openstreetmap.org` | Search golf courses by name | the typed search text | 2026-12-20 (owner chose OpenStreetMap course data) |
| `tile.openstreetmap.org` | Map tiles for the hole map | tile coordinates of the viewed area | 2026-12-20 (owner chose OpenStreetMap maps) |
| `basemap.nationalmap.gov` | USGS aerial photos (Satellite layer on the hole map, continental US) | tile coordinates of the viewed area | 2026-12-20 (owner approved USGS imagery) |
| `imagery.nationalmap.gov` | USGS NAIP aerial photos saved per course (US), on the golfer's request | the course's area (map coordinates) | 2026-12-21 (owner approved NAIP per-course download) |
| `service.pdok.nl` | Aerial photos, Netherlands (live and saved per course) | tile coordinates | 2026-12-21 (owner approved free national photo sources) |
| `data.geopf.fr` | Aerial photos, France (IGN; live and saved per course) | tile coordinates | 2026-12-21 (owner approved free national photo sources) |
| `www.ign.es` | Aerial photos, Spain (PNOA; live and saved per course) | tile coordinates | 2026-12-21 (owner approved free national photo sources) |
| `wmts.geo.admin.ch` | Aerial photos, Switzerland (swisstopo; live and saved per course) | tile coordinates | 2026-12-21 (owner approved free national photo sources) |
| `mapsneu.wien.gv.at` | Aerial photos, Austria (basemap.at; live and saved per course) | tile coordinates | 2026-12-21 (owner approved free national photo sources) |
| `cyberjapandata.gsi.go.jp` | Aerial photos, Japan (GSI; live only, not saved) | tile coordinates | 2026-12-21 (owner approved free national photo sources) |
| `api.open-meteo.com` | Weather and ground heights for plays-like distances (can be turned off in Settings) | the course's location (weather: rounded to ~1 km; heights: a grid over the course), never the golfer's position | 2026-12-21 (owner chose plays-like distances needing this service) |

Network code must send a generic `User-Agent` (`ParForAll-Android`) and no personal data.

## Stack
- Kotlin, Jetpack Compose (Material 3), Navigation Compose (type-safe routes), single `:app` module.
- AGP 9 with built-in Kotlin; version catalog in `gradle/libs.versions.toml`.
- Room (schemas exported to `app/schemas`), DataStore preferences for settings.
- kotlinx.serialization for JSON; plain `HttpURLConnection` for HTTP (no extra network libs).
- osmdroid for maps (OpenStreetMap tiles, no API key). Platform `LocationManager` for GPS (no Google Play services).
- Manual DI: `AppContainer`, exposed to Compose via `LocalAppContainer`.
- Tests: JUnit4 + Truth; Robolectric for Room and Compose UI tests.

## Where things are
- `app/src/main/java/app/parforall/`
  - `AppContainer.kt`, `MainActivity.kt`, `ParForAllApp.kt`
  - `ui/` navigation root, routes, theme, shared components
  - `data/` storage: `settings/` (DataStore), `db/` (Room)
  - `domain/` pure logic (scoring, geometry, handicap, stats, games) — no Android imports
  - `feature/<name>/` screens + ViewModels per feature
  - `update/` GitHub Releases updater
- `.github/workflows/release.yml` CI (tests + lint on PRs; signed release on `main`)

## Working agreements
- One branch per issue (`feature/<n>-name`, `fix/name`) from latest `origin/main`; PR body starts with `Closes #n`.
- Small files, feature packages; tricky math in pure functions in `domain/` with unit tests.
- Run `./gradlew testDebugUnitTest lintDebug` before pushing.
- Schema changes: bump DB version, add migration + migration test, commit schema JSON, bump backup format version, update `docs/DATA_MODEL.md`.
- Update `docs/PLAN.md` and `CHANGELOG.md` with every feature.
- Ask the owner before expensive-to-reverse decisions (schema shape changes after release, new SDK/service, new network destination).
