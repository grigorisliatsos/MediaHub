# MediaHub

MediaHub is a Java desktop application designed to help users organize, track and manage their personal media collections in a single place.

The application supports movies, TV series, books and video games, allowing users to keep detailed information, ratings, progress tracking and personal notes for every item.

![The collection in list view](docs/screenshots/01-collection.png)

<p align="center"><img src="docs/screenshots/grid-zoom.gif" width="720" alt="Grid view in the dark theme — Ctrl + mouse wheel resizes the cards"></p>

## Features

### Media Collection Management

* Add, edit and delete media items
* Support for Movies, TV Series, Books and Video Games
* Search functionality
* Advanced filtering
* Multiple sorting options

### Rich Media Information

Each item can store detailed information such as:

#### Movies

* Title
* Release year
* Genre
* Director
* Actors
* Watch date
* Rating

#### TV Series

* Title
* Release year
* Genre
* Seasons
* Actors
* Start date
* Completion date
* Current season / episode (progress)
* Rating

#### Books

* Title
* Release year
* Genre
* Author
* Publisher
* Number of pages
* Current page (progress)
* Start date
* Completion date
* Rating

#### Video Games

* Title
* Release year
* Genre
* Developer
* Platform
* Start date
* Completion date
* Rating
* Platinum achievement tracking
* Completion percentage (progress)

### User Experience

* Modern desktop interface with a navigation sidebar
* List view and cover-wall grid view
* Light / Dark / follow-the-system theme (Windows & macOS detection)
* Six selectable accent colours
* Single add/edit dialog with live validation and duplicate detection
* Progress bars on cards and tiles for anything in progress
* Smart lists: "Up next", Favourites, Completed this year
* Saved filters (type + status + rating + search) in the sidebar
* Multi-select (Ctrl/Shift+click) with bulk status, favourite, tag and delete
* Right-click context menu on items
* Undo / Redo with 50 steps of history
* Full keyboard support (see below)
* Star-based rating system, favourites, custom tags, notes
* Clickable people (directors, actors, authors, developers) with profile pages — photo (click or drag & drop), roles, average rating and every entry they appear in
* Adjustable card size in the grid: **Ctrl + mouse wheel** or Ctrl + / − / 0 (remembered per user)
* Adjustable text size in Settings (Small / Normal / Large / Extra large) — the whole interface scales together, including Swing's own dialogs
* Cross-platform font fallback (Segoe UI on Windows, Inter / Noto / DejaVu elsewhere)

### Multiple Users

* Separate profiles on the same computer — each user has their own collection, people, lists, cover images, backups and settings (theme, accent, saved filters, yearly goal)
* Optional password per user, stored only as a salted **PBKDF2-HMAC-SHA256** hash (120,000 iterations, constant-time comparison)
* "Who's using MediaHub?" screen at start-up — shown only when there is more than one user or a password; with a single user the app opens directly, exactly as before
* Switch users from the sidebar or the command palette without restarting; deleting a user moves their folder to `_deleted_…` so it can be recovered
* Fully backwards compatible: the first ("main") user keeps the existing data files in place, nothing is migrated

| Person profile | User selection |
|---|---|
| ![Person profile](docs/screenshots/05-person.png) | ![User selection](docs/screenshots/06-users.png) |

### Memories & History

* **Wrapped** — a shareable year-in-review image (top 5 with covers, person and genre of the year, busiest month, longest streak, hours by type); copy to clipboard or save as PNG
* **On this day** — a small card on the home screen: "one year ago you finished Elden Ring"
* **Rewatch / reread log** — every repeat viewing with its own date, rating and note
* **Quotes** — favourite lines from books and films; a random one greets you at start-up

### Organisation

* **Personal lists** — ranked lists ("My top 10") reordered by drag & drop, and **tier lists** (S/A/B/C/D) with draggable covers
* **Series & franchises** — group *Dune 1 → 6*, see your position and "next in series"
* **Ownership & lending** — physical / digital / streaming, where you own it, and who you lent it to (with a "Lent out" smart list)
* **Command palette (Ctrl+K)** — every command plus quick add: `b: Zorba the Greek, Kazantzakis, 1946 ★5 #classics`
  (prefixes `m:`/`τ:` movie, `s:`/`σ:` series, `b:`/`β:` book, `g:`/`π:` game)

### Visual Extras

* **Time tracking** — movie runtimes, episodes × minutes, hours played, estimated reading time; "this year: 312 hours, 41% games"
* **Collaboration graph** — a force-directed network of directors, actors, authors and developers who share entries; drag, zoom, double-click for a profile
* **Cover-tinted detail view** — the detail window takes a soft tint from the cover's dominant colour

### Sync & Notifications

* **Data folder** — move collection, profiles, lists and images into OneDrive / Dropbox to use the same collection on two PCs (relative image paths, automatic reload when the file changes on the other machine)
* **New-season alerts** — once a day the app checks your series on TMDB and tells you about new seasons and upcoming premieres

### Keyboard Shortcuts

| Shortcut | Action |
|---|---|
| Ctrl+N | New entry |
| Ctrl+F | Search |
| Ctrl+Z / Ctrl+Y | Undo / Redo |
| Ctrl+S | Save now (also automatic) |
| Ctrl+E | Export HTML report |
| Ctrl+G / Ctrl+L | Grid / List view |
| Ctrl+1 / 2 / 3 | Collection / Statistics / Lists |
| Ctrl+K | Command palette & quick add |
| Ctrl+W | Year Wrapped |
| Ctrl+, | Settings |
| Ctrl + mouse wheel, Ctrl + / − / 0 | Card size in grid view |
| Arrow keys | Move selection |
| Enter / Ctrl+Enter | Open / Edit selected |
| Delete | Delete selected |
| Ctrl+A | Select all |
| Esc | Clear selection / close dialog |
| F1 | Shortcut help |

### Online Metadata Lookup

Type a title and press **Search online** in the entry dialog: the app fills in year, genre,
people, pages/seasons/platform and downloads the cover.

* Books: [Open Library](https://openlibrary.org) (no key needed)
* Movies & TV series: [TMDB](https://www.themoviedb.org) (free API key or read-access token, Greek or English results)
  — the number of actors fetched is configurable in Settings (4–15 or all); for series the cast of **all seasons** is used, ordered by episode count
* Video games: [RAWG](https://rawg.io/apidocs) (free API key)

Keys are entered in **Settings** and stored locally. Implemented with the JDK's `java.net.http.HttpClient`, no external libraries.

### Import from Other Services

* **Letterboxd** export (`.zip` or any of its `.csv` files): watched films, ratings, diary dates, tags, reviews and watchlist
* **Goodreads** library export (`.csv`): shelves → status, ratings, read dates, pages, publisher, reviews
* Duplicates already in the collection are skipped; the whole import can be undone with Ctrl+Z

### Cover Images

* Custom cover image support
* Drag & drop an image file (or an image from a web browser) onto the entry dialog — or **directly onto a card or tile in the collection** (with a drop highlight; undo with Ctrl+Z)
* Automatic cover download from the online lookup
* Local image storage

### Statistics Dashboard

![Statistics](docs/screenshots/03-statistics.png)

* Collection overview
* Yearly completion goal with pace tracking
* Completed per month (last 12 months, stacked by type)
* GitHub-style activity heatmap for the last year
* Media distribution
* Rating statistics
* Category totals
* Top rated entries
* **Year in review** — pick any year (or "All time") at the top of the tab: completions by type, average rating, hours, started and newly added entries, comparison with the previous year, month-by-month chart and heatmap for that year, its best entries and everything completed, month by month
* **Year by year** comparison in the all-time view (click a year to open its review)
* HTML report and Wrapped card for the selected year

### Data Persistence

* JSON-based storage
* Automatic saving after every change (atomic write, no half-written files)
* Rolling backups: a snapshot on every start-up, last 5 kept, restorable from the app
* Manual import/export support (JSON / CSV)
* Local image management

## Technologies Used

* Java
* Java Swing
* Object-Oriented Programming (OOP)
* JSON Persistence (hand-written parser, no dependencies)
* `java.net.http.HttpClient` for online lookups
* `SwingWorker` for background work
* File Handling
* Collections Framework

The project has **zero external dependencies** — only the JDK (21+).

## Running

Only a JDK (21+) is needed:

```sh
javac -encoding UTF-8 -d out src/*.java
java -cp out Main
```

In IntelliJ IDEA just open the folder and run `Main`.

## Tests

The `test/` folder contains **46 tests** with a small, dependency-free test runner (JUnit-style: one fresh instance per `testXxx()` method, non-zero exit code on failure), so the project keeps its zero-dependency rule:

```sh
./run-tests.sh            # Linux / macOS
run-tests.bat             # Windows
./run-tests.sh FmtTest    # a single test class
```

They focus on the places where a bug would cost data or security:

* **`JsonCodec`** — a collection with every type and every field (quotes, new lines, Greek, emoji, rewatch log, quotes, franchise order, lending) survives a write/read round trip byte-for-byte; old or hand-edited files are read leniently; corrupt files give a clear error instead of an obscure exception
* **`UserStore`** — the password never appears in the file, the same password gives different hashes (random salt), deleted users stay recoverable, a corrupt users file never locks out the main user
* **`MediaItemFactory`, `PersonStore`, `Fmt`** — type labels (including the old unaccented ones from early CSV files), strict date validation (31/02 rejected, 29/02/2024 accepted), accent- and case-insensitive name matching

## Continuous Integration & Windows Installer

[`.github/workflows/build.yml`](.github/workflows/build.yml) runs on every push and pull request:

1. **Linux** — compiles, runs all tests and uploads `MediaHub.jar` as a build artifact
2. **Windows** — builds an **`.msi` installer** with `jpackage` (WiX Toolset 3.14 is downloaded by the workflow): per-user install (no administrator rights), Start-menu and desktop shortcuts, the app icon, and a fixed upgrade code so every new version upgrades the previous one in place
3. **Tag `v*`** — additionally publishes a GitHub Release with the `.msi` and the `.jar`

```sh
git tag v1.2.0
git push origin v1.2.0
```

User data (collection, users, images) lives in the user's home folder — or the data folder chosen in Settings — never inside the installation, so upgrading or reinstalling never touches it.

For a quick local app-image (as before):

```
jpackage --type app-image --name MediaHub --input out/artifacts/MediaHub_jar --main-jar MediaHub.jar --main-class Main --icon MediaHub.ico
```

## Architecture

The code is organised in small classes with a single responsibility each. `Main` (~1,150 lines) holds the application state — collection, filters, selection, undo/redo — and the load/save flow; every screen lives in its own class that receives a reference to `Main`.

| Area | Classes |
|---|---|
| Model | `MediaItem`, `Movie`, `Series`, `Book`, `VideoGame`, `Status`, `MediaItemFactory` |
| Persistence | `JsonCodec`, `ImportExport`, `ExternalImport`, `Backups`, `ImageStore`, `PersonStore`, `ListStore`, `UserStore`, `DataFolder` |
| Screens | `Sidebar`, `MainArea`, `ItemCards`, `ItemEditor`, `ItemViewer`, `PersonView`, `StatsView`, `ListsPanel`, `SettingsDialog`, `NoticesDialog`, `UserDialogs`, `CommandPalette`, `Shortcuts` |
| Charts & export | `DonutChart`, `MonthlyChart`, `ActivityHeatmap`, `CollabGraph`, `WrappedCard`, `ReportExporter` |
| Online | `MetadataLookup` (TMDB, RAWG, Open Library, Google Books), `SeasonWatcher` |
| Look & feel | `Theme` (palette, light/dark), `Fonts` (fonts & text size), `Ui` (shared components), `Fmt` (formatting), `GlyphIcon`, `HoverCard`, `ChipButton`, `RatingPanel`, `ImageDrop`, `WrapLayout`, `SplashScreen`, `AppIcon`, `SystemTheme` |

`Main.java` used to be a single 5,100-line file; it has been split into the classes above without any change in behaviour.

## Project Status

MediaHub is under active development.

The current version includes a complete media collection management system with statistics, ratings, favorites, cover images and collection tracking.

## Planned Improvements

* Recommendation engine ("what to watch / read next", based on your own ratings, genres and people)
* SQLite database support
* Plugin architecture

## Author

**Grigoris Liatsos**

GitHub: https://github.com/grigorisliatsos

## Vision

MediaHub aims to become a complete personal media management platform where users can organize, analyze and track all forms of entertainment and learning content from a single application.
