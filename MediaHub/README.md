# MediaHub

MediaHub is a Java desktop application designed to help users organize, track and manage their personal media collections in a single place.

The application supports movies, TV series, books and video games, allowing users to keep detailed information, ratings, progress tracking and personal notes for every item.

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
* Clickable people (directors, actors, authors, developers) with profile pages
* Cross-platform font fallback (Segoe UI on Windows, Inter / Noto / DejaVu elsewhere)

### Keyboard Shortcuts

| Shortcut | Action |
|---|---|
| Ctrl+N | New entry |
| Ctrl+F | Search |
| Ctrl+Z / Ctrl+Y | Undo / Redo |
| Ctrl+S | Save now (also automatic) |
| Ctrl+E | Export HTML report |
| Ctrl+G / Ctrl+L | Grid / List view |
| Ctrl+1 / Ctrl+2 | Collection / Statistics |
| Ctrl+, | Settings |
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
* Video games: [RAWG](https://rawg.io/apidocs) (free API key)

Keys are entered in **Settings** and stored locally. Implemented with the JDK's `java.net.http.HttpClient`, no external libraries.

### Import from Other Services

* **Letterboxd** export (`.zip` or any of its `.csv` files): watched films, ratings, diary dates, tags, reviews and watchlist
* **Goodreads** library export (`.csv`): shelves → status, ratings, read dates, pages, publisher, reviews
* Duplicates already in the collection are skipped; the whole import can be undone with Ctrl+Z

### Cover Images

* Custom cover image support
* Drag & drop an image file (or an image from a web browser) onto the entry dialog
* Automatic cover download from the online lookup
* Local image storage

### Statistics Dashboard

* Collection overview
* Yearly completion goal with pace tracking
* Completed per month (last 12 months, stacked by type)
* GitHub-style activity heatmap for the last year
* Media distribution
* Rating statistics
* Category totals
* Top rated entries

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

## Project Status

MediaHub is under active development.

The current version includes a complete media collection management system with statistics, ratings, favorites, cover images and collection tracking.

## Planned Improvements

* SQLite database support
* Recommendation engine
* Plugin architecture

## Author

**Grigoris Liatsos**

GitHub: https://github.com/grigorisliatsos

## Vision

MediaHub aims to become a complete personal media management platform where users can organize, analyze and track all forms of entertainment and learning content from a single application.
