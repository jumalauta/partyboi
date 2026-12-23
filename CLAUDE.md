# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Partyboi is a demoparty management system built with Kotlin/Ktor. It handles compo (competition) management, entry
submissions, voting, scheduling, and big-screen displays for demoscene parties.

## Build & Run Commands

```bash
# Dev environment (Docker Compose with PostgreSQL)
docker compose -f docker-compose-dev.yml up

# Build fat JAR
./gradlew buildFatJar

# Run all tests (needs the dev PostgreSQL on localhost:5432; start it with
# `docker compose -f docker-compose-dev.yml up -d db` if not already running)
./gradlew test

# Run a single test class
./gradlew test --tests "party.jml.LoginTest"

# Run a single test method
./gradlew test --tests "party.jml.LoginTest.testFrontPage"
```

The dev server runs on port 8124 (mapped to container port 8123). Default admin credentials: admin/password.

### A party to work with (`./fixture`)

`./fixture <stage> [options]` replaces the dev database and files with a demoparty, Harbour Lights 2026, at a stage:
`empty` (a new install, not set up: every page offers the setup wizard), `ready` (set up a week ahead, only the organiser), `open`,
`entries`, `deadline`, `voting`, `midparty`, `ended`.
`--rule none|everyone|network|confirmed|list` and `--no-tickets` choose how people get voting rights, `--start` the
party's first day (by default the stage falls on today), and `--serve` goes on serving it on port 8130 (mock email,
or `--no-email`). Without `--serve`, restart the dev app afterwards: it caches settings. `./fixture --help` says the
rest. It only runs against a database on this machine.

- The party is `src/fixture` (`Party.kt`), a source set of its own. The visual tests' fixture is the same party at
  `midparty`, plus what only screens need (a sync log, errors, tasks, a duplicate from the fallback instance).
- `FixtureCli.kt` starts the app as the visual tests do, but on `application.yaml` and the real clock, with the work
  queue off while it sets up. The entries' audio and video files are made-up bytes, so it drops the media jobs they
  queue. The script asks Gradle for the classpath (`fixtureLaunch`) and runs Java itself.

## Architecture

**Server-side rendered Kotlin/Ktor app** — no frontend framework. HTML is generated using kotlinx.html DSL. Pages are
rendered as `Renderable` objects (see `templates/Renderable.kt`).

### Pages and the design system

Every page is built from the design system, a git submodule in `designsystem/`
([github.com/ilkkahanninen/designsystem](https://github.com/ilkkahanninen/designsystem)). Clone with
`--recurse-submodules`, or run `git submodule update --init`. Its rules and components are in
`designsystem/components/README.md`.

- `templates/DsPage.kt` is the page: header, navigation, messages and the status line. `form/DsForms.kt` makes forms
  from a `Form<T>`, and `dsIcon` draws an icon from the design system's sprite.
- Write semantic HTML: the element or ARIA role is the component (a `button`, a `table`, `role="menu"`), with a bare
  class only for a variant (`primary`, `destructive`, `lead`). Scripts are the design system's: forms save
  themselves with `data-ds-autosave`, regions refresh with `data-ds-refresh`, rows reorder with `data-ds-reorder`.
- The app has no styles of its own beyond layout in `assets/app.css`, with `--ds-*` tokens only (`AppCssTest`).
  A gap in a component is fixed in the design system, then the submodule's pin moves.
- A form answers both the design system's scripts (204 or the refusal's text) and a plain post (a message and a
  redirect) through `respondToForm` (`templates/FormAnswer.kt`), so every page works without scripts.
- `-PdesignSystem=../designsystem` on any Gradle task builds against a working copy of the design system.
- `./gradlew visualTest` opens every screen in Chromium at four widths and runs the design system's audit on it
  (`src/visualTest`, `Screens.kt`). Every screen is enforced, and it is part of `check` and CI. `-Dscreen=login,vote`
  runs the screens whose names hold those words. The report is in `build/reports/visual`.
- Outside the design system, each with its own stylesheet: the info screen at `/screen` (`assets/screen/`), the
  vote key print sheet (`assets/votekeys.css`) and emails.

### Usability research

Two of the design system's skills are linked into `.claude/skills/` from the submodule, so they follow its pin:
`interaction-research` runs a tester agent that has never seen the app through one action at a time and writes
what it met into `ux/logbook.md` (run reports in `ux/runs/`), and `fix-insights` fixes the logbook's open insights one
at a time on a `ux-I<n>` branch, retesting each fix. Their instructions are in `designsystem/skills/*/SKILL.md`.

### Service layer (`AppServices`)

Central dependency container in `AppServices.kt`. All services receive `AppServices` (not individual dependencies).
Services extend `Service(app)` base class which provides logging and persistent properties.

### Module structure (under `party.jml.partyboi`)

Each feature module typically has:

- `*Repository.kt` — database access using KotliQuery
- `*Page.kt` — HTML rendering with kotlinx.html DSL
- `*Routing.kt` — Ktor route handlers (registered in `plugins/Routing.kt`)
- `admin/` subdirectory — admin-only pages and routes

### Error handling

Uses Arrow's `Either<AppError, T>` throughout (type-aliased as `AppResult<T>`). Errors are typed (`NotFound`,
`Unauthorized`, `ValidationError`, etc.) in `data/AppError.kt`.

### Database

- PostgreSQL in production and for tests (tests use the `partyboi_test` database on localhost:5432)
- Flyway migrations in `src/main/resources/db/migrations/`
- KotliQuery for queries (no ORM)
- Connection pool via HikariCP (`db/Database.kt`)
- `DatabasePool` provides Arrow-wrapped query helpers: `session.one()`, `session.many()`, `session.option()`,
  `session.exec()`, `session.updateOne()` — always use these instead of raw KotliQuery `session.run()`. They return
  `AppResult<T>` and `db.transaction {}` auto-rollbacks on `Left`.

### Testing

Tests implement `PartyboiTester` interface which provides:

- `test {}` — sets up Ktor test server using `tests.yaml` config (PostgreSQL on localhost:5432)
- `setupServices {}` — resets database state before each test
- `TestHtmlClient` — HTTP client with cookie support, HTML assertions via skrape{it}
- Tests are end-to-end: they hit HTTP endpoints and assert on rendered HTML

### Config

YAML-based (`tests.yaml` for tests). Environment variables override config values (pattern: `$ENV_VAR:default`).

Behind a reverse proxy, `TRUSTED_PROXIES` (`proxy.trusted`: addresses or ranges, separated by commas) names the
proxies whose `X-Forwarded-For` is believed (`plugins/TrustedProxies.kt`). The visitor's address then reaches
`call.request.origin`, which the login rate limit and the network-address voting rule read. Unset, the header is
ignored, and everyone behind the proxy is one address to both. `tests.yaml` trusts the test engine's client.

### Background services

Started in `Application.kt`: triggers, vote processing, and work queue.

### FFmpeg/Docker integration

FFmpeg runs inside Docker containers for media processing. Files are shared via `DockerFileShare`.

## Naming conventions

Avoid format-specific names (`hires`, `fullsize`, `image`, `jpg`) for entry preview assets. Future previews will include audio snippets and video clips, so use neutral, capability-oriented names like `thumbnail` (small inline representation) and `previewFile` / `preview_file` (the full asset the user opens). The 400px JPEG in the `preview` table's `file_id` column is conceptually the thumbnail; the new full version goes in `preview_file_id`.

## Party templates

`partytemplate/` exports the reusable party setup (general compo rules, party length, time zone, results.txt
header, compos, schedule events incl. their triggers and the compos held in them, info screen slide sets with text/QR-code/Wi-Fi slides — image,
schedule and timer slides plus generated/readonly slides and the ad hoc set are excluded) as a versioned JSON
file and imports it into a fresh instance — from the admin settings page or as step 1 of the setup wizard (import first, with the party start
date asked on the import form; the settings step follows and completes the wizard). The wizard never stands in the
way: until the party is set up, every page an admin opens offers it in a note (`setupNote` in `DsPage.kt`), and
saving Settings sets the party up too. Event times are stored wall-clock relative to the party start
date (`RelativeTime(dayOffset, "HH:mm")`) and remapped to the importing instance's start date; triggers
reference compos by index in the template's compos list and are rewired to the created (or same-named
existing) compo UUIDs. Export and import both show per-item checkbox selection; same-named compos/events are
never duplicated on import. The parsed template travels between the selection and confirm steps in a hidden
base64 form field. Import runs in one `db.transaction` except general rules, which are a property-store write
after commit (the property store is not tx-capable).

## Voting rights

A user can vote when they hold a row in `votekey`. The settings on `/admin/voting` (`VoteSettings` in
`settings/SettingsService.kt`) decide how they get one:
- **Printed tickets** (`voteKeyTickets`, on by default) can be turned off. While off, ticket generating, printing and
  the vote key form answer 404, and tickets disappear from every page. A ticket already entered still gives the
  right.
- **One automatic rule** (`AutomaticVoteKeys`): no one, everyone who registers, the first from each network address,
  everyone who confirms their email address, or the addresses on a list (optionally only once confirmed).
- The two email rules have `needsEmail`. Without an email service (`app.email.isConfigured()`), they and the list's
  fields are disabled with the reason. The save refuses them and keeps the stored list as it was.
- `VoteService` grants on the `propertyUpdated` signal of the rule, the list or "verified only", so choosing a rule
  reaches users who already qualify. `saveSettings` stores the rule last for that reason.
- A user who can't vote still has Voting in the navigation. It leads to `/vote/register`, which says how to get the
  right (`HowToVote`, `voting/HowToVote.kt`) and shows the vote key form only while tickets are on.

## Time zones of single days

The party's time zone is in Settings (`TimeService.timeZone`). A day can have its own (`timeZoneOverrides`), for a party
that travels. Organisers choose them at `/admin/schedule/time-zones`, which the note under each Schedule heading leads to
(`timeZoneNote` in `schedule/SchedulePage.kt`).
- Show an event's time in the zone of its own date: `Instant.toDate()`, then `TimeService.timeZoneAt(date)`, or
  `toLocalTimeString()`. `Instant.dateIn` decides the date where the zone changes at midnight.
- `ScheduleTimeZones.save` either keeps the events' clock times, which moves the events and resets their triggers, or
  keeps their moments. Changing the party's zone in Settings always keeps the moments.
- Party templates don't carry the days' zones.

## Info screen image slide throttling

Image slides are low priority: `slideset.max_image_slides` (NULL = unlimited) caps how many image slides show
per rotation pass, round-robining through the set's visible image slides so every one eventually airs. The
selection logic is a pure function in `infoscreen/SlideRotation.kt` (unit-tested in `SlideRotationTest`); the
per-set round-robin cursor is an `InfoScreenService` persisted property (`imageCursors`, a `Map<String, Int>`).
The setting is edited on `/admin/screen/{slideSet}` (Images per round, a form that saves itself, POST
`/admin/screen/slideset/{id}/images`, empty = unlimited) and travels with party templates.
Manual paths (show-this-slide, presentation stepping) bypass the throttle on purpose. Note: `upsertSlideSet`
deliberately does not touch `max_image_slides` (it re-runs on every boot for the builtin sets).

## Text limits on info screen slides

`infoscreen/SlideSpace.kt` calculates how many lines a slide's text takes, and `spaceErrors()` of a slide refuses a
save that takes too many: 8 lines on text and QR code slides and in an entry's message to the audience, 4 in a Wi-Fi
slide's description and a timer's message. A long title or author leaves fewer. The limit is for reading across the
hall, stricter than what overflows.
- The measures are the default theme's, whatever theme is in use, so the limit doesn't change with the theme. If
  `screen.css` changes its sizes or padding, measure them again. `/screen/examples` shows the fullest slides allowed, for
  theme authors, and `SlideSpaceTest` checks that every example passes.
- Forms check it as validation. Slides the app makes itself aren't checked, stored longer ones still show, and a party
  template's import leaves out slides that are too long and says so.
- A schedule day isn't limited but split into pages of 12 lines (`ScheduleSlide.page`). `InfoScreenService.showNext`
  steps through a day's pages, then the days.

## Sync reconciliation

Sync (`sync/`) merges whole tables by primary key with last-writer-wins and never propagates deletions. When two
instances both accept submissions (e.g. a fallback instance on party day), the same prod or person becomes two
unrelated UUID rows after a merge. `ReconciliationService` (`sync/Reconciliation.kt`) addresses this: it detects
duplicate candidates (entries by file checksum or normalized title+author within a compo; users by the rename
suffix the sync collision resolver appends, or equal email) and offers transactional admin merges at
`/sync/reconcile` — files and votes are repointed to the surviving row, ballot collisions resolve to the higher
points, and the loser row is deleted. New `entry`/`appuser` rows carry an `origin` column stamped from
`INSTANCE_ID` so admins can see which instance each copy came from. The two-instance scenario incl. reconciliation
is exercised end-to-end by `./gradlew syncHarness` (Phase C'/E) and unit-tested in `ReconciliationTest`.

Still unaddressed by design: deletions do not propagate over sync (avoid deleting rows during a split-brain
window), and a stale sync direction still overwrites newer edits silently (no timestamps compared).