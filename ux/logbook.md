# Interaction research logbook

This is Partyboi, a demoparty competition and info screen management system.

Surveyed at `5065c5e` on 2026-12-15, again at `91b852a` with the uncommitted changes on `ux-I1-I2-I6` on 2026-12-16, at `7417e38` with the uncommitted changes on `ux-I4` the same day, and at `5315f68` with those on `ux-I8`. Surveyed again at `dab140c` on `main` on 2026-12-16, after the voting rights redesign, and on 2026-12-17 with the uncommitted `./fixture` on `main` (no change to the pages). On 2026-12-17 the `ux-I*` branches were merged into `main`, so the fixes of I1 to I8 are on it, after the retests above were run. Surveyed again at `4a56636` with the uncommitted changes on `ux-I10`: no page sends the organiser to the setup wizard any more, and every page offers it in a note until the party is set up. A17 changed with it, by the owner's word (dates only). The organiser actions that start at the stage `ready` don't meet the change. Surveyed again at `cdcf7cd` on `main` on 2026-12-18: the I10 change was committed as surveyed, and a dependency update changed no page. Every action now names the fixture's stage it starts at, and the ones whose details the party didn't hold use its own people and entries. Surveyed again the same day at `cdcf7cd` with the uncommitted changes on `ux-I26`: the voting page says the scale under each compo's heading, and "How voting works" no longer does. A3 is marked for a retest. Surveyed again the same day at `86d3052` with the uncommitted changes on `ux-I28`: each vote says what it saved, its points and its entry, in the status line, and in the note at the top of the page when it is posted with scripts off. A3 is marked for a retest. Surveyed again the same day at `bb60d2a` with the uncommitted changes on `ux-I30`: the Info page opens with "Coming up", the next three events, and a button to the whole schedule, which moved to its own page, `/schedule`, counted as Info's in the navigation. A2 is marked for a retest. A17 starts at `/` too, at a party with no schedule, where it meets only "The schedule will be published soon.", now above the organisers' notes on a narrow window and in the same place on its desktop. Surveyed again at `ee046de` on `ux-I30`, after the I30 change was committed as surveyed. The owner asked for every situation a participant meets, and the actions grew by 18, A26 to A43: 15 for participants and 3 for visitors. A31 and A35 can't run from a stage yet. Surveyed again at `8310162` with the uncommitted changes on `ux-I63`: the server checks an email address with the rule of the browser's own email field, and a refusal points at the mistake ("An email address can’t have spaces"). The profile's save says "Profile saved.", and while the address isn't confirmed the Account section's note says "Mail goes to … Open the link we sent there to confirm it’s yours." A41 was retested. A1 and A20, which ask for an address, and A19 and A24, which meet the note, are marked for a retest. Surveyed again at `50aa52e` with the uncommitted changes on `ux-I52`: each preview's address names the file it shows, so a new preview is a new address, and "Set preview" says "Preview saved." Previews look the same everywhere, so only A31 was retested. Surveyed again at `dde0f28` with the uncommitted changes on `ux-I46`: the compo list's "Shown" tick box is "Seen by: Everyone / Only organisers", and so is the state on a compo's page; a hidden compo's page opens with a note and "Show it to everyone", and the organiser's entry form marks it "(only organisers see it)". A13 is marked for a retest that may fix I46, and A10 and A16, which use the compo's state, for a retest. Surveyed again at `a23f8fe` with the uncommitted changes on `ux-I38` and the design system's working copy: on a phone the entries list, an entry's file versions and the results stack, each row's other cells going under its name after their column's header. Wider screens are unchanged. A29 and A32 are retested for I38, and A5, A30 and A37, which reach these tables on a phone, are marked for a retest. On 2026-12-19 the owner asked for an action for every admin view: A44 to A70 cover a compo's entries, its downloads and results, results at the prizegiving, the schedule's triggers, the slide sets, the screen itself, assets, a user's confirmation email, party templates, tasks, the error log and sync. A67, A68, A69 and A70 need what `./fixture` doesn't set up: a failed task, errors in the log, a second copy of the site and a duplicate from it. An entry hosted in the browser (`/admin/host/{fileId}`) has no action, as the party has no entry made for a browser. Surveyed again at `5e9a550` with the uncommitted changes on `ux-I34` on 2026-12-19: under each day that "Coming up" on the Info page shows only in part, a link to that day on the whole schedule says how many of its events follow. A2, A14 and A36 are retested for I34. Surveyed again at `7dd01ac` with the uncommitted changes on `ux-I31-I32` on 2026-12-19: each compo on the Compos page says when its entries close, when it's shown and when its voting closes. A compo's Settings view has a new choice, "Held in", the event in the schedule where it is shown. The entry form gives each compo's closing time, and the schedule and "Coming up" say under each compo event what it means for the compos. A2, A27 and A36 are retested for I31 and I32. Surveyed again at `619a4e6` with the uncommitted changes on `ux-I84-I85` on 2026-12-19: every slide set's page says what the screen does now, with the way to change it, and the navigation says "On screen" after the view of the screen that the hall sees. No action was added or removed.

## Running it for a test

- **Start, in a known state:** a database of its own, held in memory, apart from the dev database on 5432 and the
  design system's checks on 5435. Then `./fixture` sets up the party at the stage the action names and serves it:

  ```sh
  docker image inspect partyboi-ds-db >/dev/null 2>&1 || docker build -q -t partyboi-ds-db db-dev
  docker rm -f partyboi-ux; docker run -d --name partyboi-ux -p 127.0.0.1:5436:5432 -e POSTGRES_PASSWORD=password -e POSTGRES_USER=postgres -e POSTGRES_DB=partyboi --tmpfs /var/lib/postgresql partyboi-ds-db
  until docker exec partyboi-ux pg_isready -h 127.0.0.1 -U postgres; do sleep 1; done
  rm -rf build/ux-data && mkdir -p build/ux-data/files build/ux-data/shared
  DB_PORT=5436 FILES=$PWD/build/ux-data/files SHARED_FILES=$PWD/build/ux-data/shared ./fixture <stage> [--rule <rule>] [--no-tickets] [--no-email] --serve --yes
  ```

  Then http://127.0.0.1:8130/. The stages: `empty` (a new install, not set up: the known state of every
  run until 2026-12-16), `ready` (set up a week ahead, only the organiser's account), `open`, `entries`, `deadline`,
  `voting`, `midparty`, `ended`. `./fixture --help` says what each
  holds. The party is Harbour Lights 2026: 30 people, eight compos, 40 entries. The owner asked for it on 2026-12-16,
  after the setup wizard held up every organiser action of that day's round (I10). Ctrl+C stops it, and the next run
  makes a new database.
- **The stages fall on today:** `ready` is a week before the party, `open` and `entries` its first day, `deadline`,
  `voting` and `midparty` its second, `ended` its third. The schedule's dates and weekdays follow the day of the test,
  so a task names the party's day, not a weekday. Entries and their files carry times before the moment the party was set up: an entry comes a while before its compo's deadline, or a while before that moment where the deadline is still ahead, and each new version of its file a quarter of an hour after the one before (`Party.pinTimes`, shared with the visual tests). Until 2026-12-19 they all carried the minute of setup, and A29's second run met three versions with one upload time. A29 and A32 still name "Friday evening" in their briefs; on another weekday the page and the brief disagree (A29 on 2026-12-19). The schedule's triggers run on the real clock: an event whose time
  passes during a test does what it does, such as the PC demo deadline at 21:00 and its compo at 22:00 on the second day.
- **The party's compos:** Pixel graphics, Fast music, Tracked music, Combined intro, PC demo (the demo compo), Photo,
  Wild, and Shader showdown, which is hidden.
- **Checking a result:** `docker exec partyboi-ux psql -U postgres -d partyboi -c "select name, email, is_admin, email_verified from appuser"`. The voting rights settings: `docker exec partyboi-ux psql -U postgres -d partyboi -c "select key, value from property where key like 'SettingsService.%'"` (a setting with no row is at its default). The mails the app sent: `curl -s http://127.0.0.1:8130/test/mock-emails`.
- **Accounts:**

  | Role | User | Password |
  |---|---|---|
  | Organiser | `admin`, or `Hanna Virtanen` | `password`, or `harbour-lights` |
  | Participant who can vote, with entries | `Pixelmancer` | `harbour-lights` |
  | Participant who just registered: no voting rights, no email address | `Jaakko Korhonen` | `harbour-lights` |
  | Participant who can vote, and at `voting` hasn't voted in the PC demo yet | `Tsunami` | `harbour-lights` |
  | Participant whose email address isn't confirmed | `Kernel Panic Kim` | `harbour-lights` |
  | Participant with a confirmed address (sanna.leinonen@example.fi), and entries in other compos than the PC demo | `Sanna Leinonen` | `harbour-lights` |
  | Participants with no voting rights, after `ready` with the default rule | `Juho`, `MarkusTheTrackerWizard` | `harbour-lights` |

  While tickets are on, the fixture prints a ticket no one has used yet: `7MYC2F64`, the same on every run.
- **Files for uploads:** `ux/files/`, made up on 2026-12-18 for A6, A12 and A31: `cubedance.zip` and
  `beyond-the-breakwater-party.zip` (a readme and random bytes as the program) and `breakwater.png` (a 1920 × 1080
  gradient). On 2026-12-19, for A59 and A66: `lighthouse-labs.png` (a made-up sponsor's logo, 600 × 300) and
  `harbour-lights-2026.json` (the party's own template, `src/fixture/resources/fixture/party.json`).
- **Several at once:** from 2026-12-18 up to three tests run side by side, each on a party of its own: lane n has the
  database container `partyboi-ux` (`partyboi-ux2`, `partyboi-ux3`) on port 5435+n, the files in `build/ux-data`
  (`build/ux-data-2`, `-3`) and the app on 8129+n with `./fixture … --port`. Nothing is shared but the code.
- **The schedule's clock:** the second-day stages stand for a time of that day, but the fixture puts them on today's
  date, and the app runs on the real clock. Starting, the fixture marks the triggers of the events that have begun as
  run without running them, and the later ones run when their time comes: that evening at 21:00, 21:30, 22:00 and
  23:30. So:
  - `voting` already has every compo where those triggers would put it. They change nothing, at any time.
  - `deadline` waits for the PC demo compo at 22:00, which opens its voting. An action about the PC demo starts after
    22:00, or ends before it.
  - `midparty` stands for the evening before the deadlines at 21:00 and 21:30. Started after them, the PC demo, photo
    and wild compos go on taking entries, and the PC demo's voting opens at 22:00. Its actions that touch none of
    those compos run at any time.
  - The organisers' texts in the fixture name the weekdays of a party that starts on a Friday: voting closes "at 11:00
    on Sunday", and the prizegiving is "on Sunday". On another day of the week, an action that hinges on them has
    them changed in that run's copy (the note is a slide, the rules a property saved through the compos page).
- **A mail the task needs:** the tester has only the browser. When it reaches the point where a person would open
  the mail, it stops there. The researcher then opens the mail's link in the tester's browser, as the phone's mail
  app would, and continues the same tester with the mail's words. The run report says so.
- **Locale:** en-GB.
- **Email:** the mock service by default, as a deployed party that sends email. It keeps the mails in memory, so nothing leaves the machine. `--no-email` runs without an email service (A23). Until 2026-12-16 this record said the mock was on without asking for it, but the app then has no email service at all: both A1 runs of 2026-12-15 and 2026-12-16 saw that. The owner chose the mock for every run from then on.

## Roles

| Role | Who they are | Starts |
|---|---|---|
| Visitor | Coming to the party, has heard it has a website | Signed out |
| Participant | At the party with an account: sends entries and votes | Signed in as the participant the action names |
| Organiser | Runs the compos, the schedule and the big screen | Signed in as `admin` |

## Actions

| Id | Role | Task | How often | Device | Last tested | Result | Open insights |
|---|---|---|---|---|---|---|---|
| A1 | Visitor | Create yourself a user account. | 4 | Phone | 2026-12-19 | Success | 3 |
| A2 | Participant | Find out when the demo compo starts. | 5 | Phone | 2026-12-19 | Success | 3, and 1 in A27 |
| A3 | Participant | Give your votes in the demo compo. | 5 | Phone | 2026-12-18 | Success | 1 |
| A4 | Participant | Get the right to vote with the key on your ticket. | 4 | Phone | 2026-12-18 | Success | 1, in A1 |
| A5 | Visitor | See who won the demo compo. | 4 | Phone | 2026-12-19 | Success | 2, and 1 in A38 |
| A6 | Participant | Send your demo to the demo compo. | 3 | Desktop | 2026-12-18 | Success | 2, and 1 in A29 |
| A7 | Organiser | Tell everyone in the hall that pizza has arrived. | 3 | Desktop | 2026-12-18 | Success | 2, and 1 in A14 |
| A8 | Organiser | Show a ten-minute countdown before the next compo. | 3 | Desktop | 2026-12-18 | Success | 1, and 1 in A21 |
| A9 | Organiser | Show the demo compo's entries in the hall, one after another. | 3 | Desktop | 2026-12-18 | Success | 2 |
| A10 | Organiser | Let people vote in the demo compo. | 3 | Desktop | 2026-12-19 | Success | 3 |
| A11 | Organiser | Move the demo compo half an hour later. | 3 | Desktop | 2026-12-18 | Success | 1 |
| A12 | Participant | Put the final version of your demo in place of the one you sent. | 2 | Desktop | 2026-12-18 | Success | 1, and 1 in A6, 1 in A29 |
| A13 | Organiser | Add a compo for 4k intros. | 2 | Desktop | 2026-12-18 | Success | 2, and 1 in others |
| A14 | Organiser | Put a demoscene quiz on the schedule. | 2 | Desktop | 2026-12-19 | With trouble | 3 |
| A15 | Organiser | Make vote keys for 100 visitors. | 2 | Desktop | 2026-12-17 | Success | 4, and 2 in A21 |
| A16 | Organiser | Make the demo compo's results public. | 2 | Desktop | 2026-12-19 | With trouble | 3, and 1 in A10, 1 in A5 |
| A17 | Organiser | Give the party its dates. | 1 | Desktop | 2026-12-17 | Success | 3 |
| A18 | Organiser | Let a fellow organiser run the party with you. | 1 | Desktop | 2026-12-18 | Success | 3 |
| A19 | Participant | Get a new email to confirm your address. | 2 | Phone | 2026-12-19 | Success | 2, and 1 in A41 |
| A20 | Participant | You've forgotten your password: get back into your account. | 2 | Phone | 2026-12-19 | Success | 2 |
| A21 | Organiser | No printed vote keys this year: let everyone who confirms their email address vote. | 1 | Desktop | 2026-12-17 | Success | 7 |
| A22 | Organiser | Let only those who bought a ticket in advance vote, once they've confirmed their address. | 1 | Desktop | 2026-12-17 | Success | 4, in A21 |
| A23 | Organiser | Let everyone who confirms their email address vote, on a site that sends no email. | 1 | Desktop | 2026-12-17 | With trouble | 2, and 3 in A21 |
| A24 | Participant | Find out what you need to do to get the right to vote. | 3 | Phone | 2026-12-19 | Success | 1 |
| A25 | Organiser | Juho lost his ticket: let him vote anyway. | 2 | Desktop | 2026-12-18 | Success | 2 |
| A26 | Visitor | Find the Wi-Fi password. | 4 | Phone | 2026-12-18 | Success |  |
| A27 | Participant | Find out by when you must send your photo. | 4 | Phone | 2026-12-19 | Success | 2 |
| A28 | Participant | Find out what your tracked music song may be like. | 3 | Phone | 2026-12-18 | Success | 1 |
| A29 | Participant | Make sure your demo reached the organisers. | 3 | Phone | 2026-12-19 | With trouble | 2 |
| A30 | Participant | Add a greeting to your song for the big screen. | 2 | Phone | 2026-12-19 | Success | 1, and 1 in A44 |
| A31 | Participant | Give your demo a screenshot as its preview. | 2 | Desktop | 2026-12-18 | Success | 2 in others |
| A32 | Participant | Take your photo out of the photo compo. | 1 | Phone | 2026-12-19 | Success | 1, and 1 in A29 |
| A33 | Participant | Look at a photo at full size before you vote. | 3 | Phone | 2026-12-18 | Success | 1, and 1 in A3, 1 in A38 |
| A34 | Participant | Change a vote you gave. | 2 | Phone | 2026-12-18 | Success | 2, in A3 and A6 |
| A35 | Participant | Vote during the live show of a compo. | 4 | Phone | 2026-12-18 | Success | 2 |
| A36 | Participant | Find out until when you can vote. | 3 | Phone | 2026-12-19 | With trouble | 1, and 1 in A2 |
| A37 | Participant | Find out which place your song got. | 4 | Phone | 2026-12-19 | Success | 1, and 2 in A5 |
| A38 | Visitor | Download the photo that won. | 2 | Desktop | 2026-12-18 | Success | 2, and 1 in A5 |
| A39 | Participant | Put the party's schedule in your phone's calendar. | 2 | Phone | 2026-12-18 | With trouble | 1 |
| A40 | Participant | Make the site darker for the dark hall. | 2 | Phone | 2026-12-18 | Success | 1, and 1 in A18 |
| A41 | Participant | Change the email address of your account. | 1 | Phone | 2026-12-18 | Success | 1 |
| A42 | Visitor | Find out whom to call if something bad happens. | 1 | Phone | 2026-12-18 | Success | 1 |
| A43 | Participant | Sign out of the info desk's computer. | 2 | Desktop | 2026-12-18 | Success | 2 |
| A44 | Organiser | Put the demo compo's entries in the order they'll be shown. | 3 | Desktop | 2026-12-19 | Success | 2, and 1 in A16 |
| A45 | Organiser | Keep a photo out of the photo compo. | 2 | Desktop | 2026-12-19 | Success | 3, and 1 in A13 |
| A46 | Organiser | Let an entrant fix their song after the deadline. | 2 | Desktop | 2026-12-19 | Success | 1, and 2 in A45, 1 in A13 |
| A47 | Organiser | Get the demo compo's entries onto the compo machine. | 3 | Desktop | 2026-12-19 | Success | 1 |
| A48 | Organiser | Put the jury's ranking of the fast music compo on the site. | 2 | Desktop | 2026-12-19 | With trouble | 2, and 1 in A13 |
| A49 | Organiser | See who leads the tracked music compo. | 3 | Desktop | 2026-12-19 | Success | 1 |
| A50 | Organiser | Show the pixel graphics results at the prizegiving. | 3 | Desktop | 2026-12-19 | Success | 1, and 1 in A9 |
| A51 | Organiser | Get the entries and the results ready for scene.org. | 1 | Desktop | 2026-12-19 | Success | 2, and 1 in A16, 1 in A47 |
| A52 | Organiser | Add a rule to the photo compo. | 2 | Desktop | 2026-12-19 | Success | 1, and 1 in A14, 1 in A44, 1 in A57 |
| A53 | Organiser | Take a cancelled seminar off the schedule. | 2 | Desktop | 2026-12-19 | Success | 1 |
| A54 | Organiser | Make a compo stop taking entries by itself. | 1 | Desktop | 2026-12-19 | With trouble | 2, and 2 in A14 |
| A55 | Organiser | Get the big screen going through the slides again. | 3 | Desktop | 2026-12-19 | Success | 1 in A62 |
| A56 | Organiser | Add a slide about the last bus. | 3 | Desktop | 2026-12-19 | Success | 2, and 1 in A62 |
| A57 | Organiser | Correct the Wi-Fi password on the big screen. | 2 | Desktop | 2026-12-19 | Success | 1, and 1 in A56, 1 in A62 |
| A58 | Organiser | Show a QR code of the photo gallery on the big screen. | 1 | Desktop | 2026-12-19 | Success with trouble | 2, and 2 in A56, 1 in A62 |
| A59 | Organiser | Put a new sponsor's logo on the big screen. | 2 | Desktop | 2026-12-19 | Success | 3, and 2 in A55, 1 in A56 |
| A60 | Organiser | Show fewer sponsor logos each round. | 1 | Desktop | 2026-12-19 | Success | 1 in A18, 2 in A55, 1 in A59 |
| A61 | Organiser | Put the big screen on the hall's projector. | 2 | Desktop | 2026-12-19 | Not counted | 1 |
| A62 | Organiser | Make a set of slides for the prizegiving. | 1 | Desktop | 2026-12-19 | Success | 3, and 1 in A56, 1 in A57 |
| A63 | Organiser | Delete the poster's draft from the site's files. | 1 | Desktop | 2026-12-19 | With trouble | 2 |
| A64 | Organiser | Send a participant a new email to confirm their address. | 2 | Desktop | 2026-12-19 | Success | 1, and 1 in A21 |
| A65 | Organiser | Save this year's setup for next year's party. | 1 | Desktop | 2026-12-19 | Success | 1 |
| A66 | Organiser | Set up next year's party from this year's. | 1 | Desktop | 2026-12-19 | With trouble | 5 |
| A67 | Organiser | Find out why a video entry has no preview. | 1 | Desktop | | Untested | |
| A68 | Organiser | Find out what went wrong for a participant. | 1 | Desktop | | Untested | |
| A69 | Organiser | Bring the venue's copy of the site up to date. | 1 | Desktop | | Untested | |
| A70 | Organiser | Make an entry that is there twice one again. | 1 | Desktop | | Untested | |

### A1. Create yourself a user account

- **Task:** Create yourself a user account. Call yourself "Sanna". Your email address is sanna@example.com, and the password is yours to choose.
- **Role:** Visitor. **Starts at:** `/`, signed out, at the stage `open`. **Device:** phone.
- **How often:** 4. Every attendee does it once a party, often on arrival.
- **Done when:** a user named "Sanna" exists, and the browser is signed in as her.
- **Touches:** `/register`, `/login`, `/profile`, `auth/RegistrationPage.kt`, `auth/AuthRouting.kt`, `auth/UserRepository.kt`, `templates/DsPage.kt`
- **Status:** tested. From 2026-12-18 it starts at the stage `open`, a party with people and compos. Its runs until then started at an empty party, which a visitor sees almost the same.

**Runs**

- 2026-12-15 at `5065c5e`: success, 9 commands, no wrong turns. [Report](runs/2026-12-15-A1.md)
- 2026-12-16 on `ux-I3` at `5065c5e` with changes: success, 9 commands, no wrong turns. A retest watching I3. [Report](runs/2026-12-16-A1.md)
- 2026-12-16 on `ux-I1-I2-I6` at `91b852a` with changes, with the mock email: success, 7 commands, no wrong turns. A retest watching I1, I2 and I6. [Report](runs/2026-12-16-A1-2.md)
- 2026-12-16 on `ux-I1-I2-I6` at `91b852a` with changes (the second try), with the mock email: success, 7 commands, no wrong turns. A retest watching I1 and I7. [Report](runs/2026-12-16-A1-3.md)
- 2026-12-16 on `ux-I4` at `7417e38` with changes, with the mock email: success, 7 commands, no wrong turns. A retest watching I4. [Report](runs/2026-12-16-A1-4.md)
- 2026-12-16 on `ux-I8` at `5315f68` with changes, with the mock email: success, 7 commands, no wrong turns. A retest watching I8. [Report](runs/2026-12-16-A1-5.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, signed out, from the stage `open`, with the mock email: success, 7 commands, no wrong turns. A retest watching I63: no refusal, and the message after signing up answered the tester's one doubt. I9 came up again as a wish. [Report](runs/2026-12-19-A1.md)

**Insights**

- **I1. Signing up ends on a note that says the account isn't finished.** Severity 2, fixed on 2026-12-16 ([run](runs/2026-12-16-A1-3.md)), seen in 2 of 6 runs.
  - *What happened:* after the form was sent, the tester was signed in, but the only feedback was "To finish creating your account, verify your email using the instructions sent to sanna@example.com". It said the account "felt half-done", and went to the profile to find out (steps 7 to 9).
  - *Why:* the note speaks of creating the account as unfinished, though the account works and the email was marked optional. Nothing says the account is ready, or what verifying adds.
  - *Change:* "Welcome, Sanna. Your account is ready." Then, on its own: "We sent a link to sanna@example.com to confirm the address."
  - *Belongs to:* app copy.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, with I2 and I6: after signing up the status line says "Welcome, Sanna. Your account is ready. We sent a link to sanna@example.com to confirm your address.", and while the address isn't confirmed the profile's Account section opens with a note and "Send the link again" (owner's choice, from also landing on the profile, and words only). It also fixes a bug found on the way: with no email service the note said a link was sent when none was. The email and the confirmation say "confirm" too. Retested on 2026-12-16 ([run](runs/2026-12-16-A1-2.md)): the tester read "Your account is ready" and was sure, with a smaller doubt left about what the link is for (I7). The owner said it needs more work.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, a second try building on the first, with I7: the message says "Your account is ready to use. We sent a link to sanna@example.com to confirm the address is yours." (owner's choice, from also landing on the profile, and showing the status line under the header on a phone). Retested on 2026-12-16 ([run](runs/2026-12-16-A1-3.md)): the tester was sure the account was made and raised no doubt about the link. The owner called it resolved.
- **I2. The profile doesn't say whether the email is verified, and can't send the link again.** Severity 2, fixed on 2026-12-16, seen in 2 of 6 runs. No tester has reached the note since: the app's tests and the visual screen `profile-unconfirmed` show it, and A19 will test it.
  - *What happened:* the tester looked for the verification on the profile and found neither its state nor the note, which had gone (step 9).
  - *Why:* the note after signing up is the only place that mentions verifying. Only an admin can send the link again (`/admin/users/{id}/send-verification`).
  - *Change:* under Email on the profile, say "Not confirmed yet" with a button that sends the link again.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, with I1 and I6: see I1. Retested on 2026-12-16: not reached, since the tester was sure from the message and never went to the profile. The app's tests and the visual screen `profile-unconfirmed` show the note and its resend. The owner said it needs more work.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, the second try (see I1): the owner called the group resolved.
- **I3. Two "Register" buttons on the sign-up page.** Severity 2, fixed on 2026-12-16 ([run](runs/2026-12-16-A1.md)), seen in 1 of 6 runs.
  - *What happened:* the tester hesitated over which "Register" sends the form: the header's or the one under the form (step 7).
  - *Why:* the header keeps offering "Register" on the register page itself, and the form's button has the same word.
  - *Change:* name the form's button for its outcome, "Create account", and leave "Register" out of the header on this page.
  - *Belongs to:* app copy. Rule: P9.8 (buttons name the outcome).
  - *Attempts:* 2026-12-16 on `ux-I3`: the form's button says "Create account", and the design system's header shows an action that leads to the current page as a plain label, with no pill (owner's choice, from a header that drops the link, a rename alone, and this). Retested on 2026-12-16: the stumble didn't come back, and the tester tapped "Create account" without hesitating. The owner called it resolved.
- **I4. The password's rule isn't stated.** Severity 2, fixed on 2026-12-16 ([run](runs/2026-12-16-A1-4.md)), seen in 3 of 6 runs.
  - *What happened:* the tester saw no rules and "just hoped" its password was good enough (step 4). It was long enough, so this run cost nothing. On 2026-12-16 (second run) a tester "hesitated briefly because nothing said what the password had to look like" (step 4), so the severity went up to 2.
  - *Why:* the password must be at least 8 characters (`@EmptyOrMinLength(8)` in `UserCredentials`), and the field says nothing until the form is refused.
  - *Change:* help text at the field: "At least 8 characters."
  - *Belongs to:* app copy. Rule: P10.1 (rules are stated before submission).
  - *Attempts:* 2026-12-16 on `ux-I4`: "At least 8 characters." under every field where a password is chosen (sign-up, a new password after a reset; on the profile and the admin's user page with "Leave empty to keep your/the current password."), from one constant shared with the rule. Sign-up now refuses an empty password, which had made an account that could never sign in again (owner's choice, from also checking the length as the field is left, and the hint on the sign-up page only). Retested on 2026-12-16 ([run](runs/2026-12-16-A1-4.md)): the tester read the rule before typing and went through without a pause. The owner called it resolved.
- **I5. "Register" means both creating an account and using a vote key.** Severity 1, open, seen in 1 of 7 runs of A1, and in both of A4's runs of 2026-12-18.
  - *What happened:* on the profile, "Register a vote key" made the tester wonder whether it was the same kind of thing as creating an account. In A4, on the page "Register vote key" with its button of the same name: "clear enough on the page itself, though 'enter' or 'use' would feel more natural to me than 'register'."
  - *Also in A4's retest:* "'register' sounds a bit official, as if I were signing up for something" (step 1).
  - *Why:* one word for two different acts.
  - *Change:* "Use a vote key", or "Enter your vote key".
  - *Belongs to:* app copy.
- **I6. The note about verifying shows once, at the foot of a phone screen.** Severity 1, fixed on 2026-12-16 ([run](runs/2026-12-16-A1-2.md)), seen in 1 of 6 runs. Where the status line sits is I8.
  - *What happened:* after signing up, the tester read the note, but said it "sat low on the screen, just above the bottom tab bar, far from where my eyes were", easy to miss on a phone. On the next page it was gone (step 7, 2026-12-16).
  - *Why:* the app sends an unverified email, a standing condition the person must act on, to the status line as a one-time message (`UserService.kt`). The status line is for what just happened. On a phone it sits at the foot of the screen, and it clears on the next page.
  - *Change:* keep "Your account is ready" in the status line, and say "Your email isn't confirmed yet" as a note at the top of the profile until it is. That is the design system's Note, and P11.8 (a message that must be read never disappears on its own). One change could answer I2 too.
  - *Belongs to:* app flow. Rule: P11.8.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, with I1 and I2: see I1. The design system's section now keeps a note a group gap from what follows it. Retested on 2026-12-16: the instruction no longer lives only in the status line, but the tester again found the message at the foot of the screen easy to miss, which is I8. The owner said it needs more work.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, the second try (see I1): the owner called the group resolved.
- **I7. The message after signing up doesn't say whether the account needs the link first.** Severity 1, open again: called fixed on 2026-12-16 ([run](runs/2026-12-16-A1-3.md)), then seen in a later run, and kept open by the owner. Seen in 2 of 7 runs. In the run of 2026-12-19 ([run](runs/2026-12-19-A1.md)) the doubt came up and the message answered it: "The message answered that straight away ('Your account is ready to use')".
  - *What happened:* the tester was sure the account was made, but wondered "whether I must click the email link before I can enter a compo. The message only said a link was sent" (2026-12-16, second run, step 7). After the change, the fifth run of 2026-12-16 said: "the welcome message mentions a confirmation link but not whether I must click it before I can enter a compo. A short note on that would settle my mind before the party." It cost nothing.
  - *Why:* the message says a link went to the address, and nothing says the account works without it. Confirming changes nothing for the person unless the party gives voting rights by an email list, and then the message says so.
  - *Change:* "Welcome, Sanna. Your account is ready to use. We sent a link to sanna@example.com to confirm the address is yours."
  - *Belongs to:* app copy.
  - *Attempts:* 2026-12-16 on `ux-I1-I2-I6`, with I1: see I1's second try. Retested on 2026-12-16: the doubt didn't come back. The owner called it resolved.
- **I8. On a phone, the message after signing up sits at the foot of the screen.** Severity 2, fixed on 2026-12-16 ([run](runs/2026-12-16-A1-5.md)), seen in 4 of 6 runs, the first of them logged as I6.
  - *What happened:* "The welcome message appeared at the very bottom of the screen, just above the tab bar, far from the button I had tapped in the middle. I only spotted it because I looked over the whole screen." The header's name had told it the same (2026-12-16, second run, step 7). The 2026-12-16 first run said the same of the old note (I6). In the third run of 2026-12-16 the tester said the same, and that, since the page behind it was the Info page it had started from, "at first it looked as if nothing had happened", so the severity went up to 2. It suggested "showing the welcome message nearer the top, or landing somewhere new after signing up". In the fourth run of 2026-12-16 the tester called it "a long way from where my eyes were on the form", but "still easy to notice because it's green and has a tick".
  - *Why:* the design system's status line sits at the bottom of the window, above the navigation bar on a compact one (`components/README.md`, Status region: "The status line stays in view"). After a page change, the eyes start at the top. Bottom is also where Android shows a snackbar, so the place is a platform convention, not an oversight.
  - *Change:* none in the app. If it comes back where it costs something, the design system could weigh a message that arrives with a new page showing under the header on a compact window.
  - *Belongs to:* design system: the Status region, on a compact window. Rule: P11.8 decides that it stays, not where.
  - *Attempts:* 2026-12-16 on `ux-I8`: a message that arrives with a new page, after a redirect, is a note at the very top of that page, before its heading, and no longer goes to the status line, which keeps what happens on the page the user is on. The design system's Note and Status region say so (owner's choice, from landing on the profile after signing up, and the status line under the header on a phone). Retested on 2026-12-16 ([run](runs/2026-12-16-A1-5.md)): the welcome was the first thing under the header, and the tester said "the result was clearly confirmed" and nothing about where the message was. The owner called it resolved.
- **I9. On a phone, a password can't be shown while it's typed.** Severity 1, open, seen in 3 of 7 runs.
  - *What happened:* "on a phone I couldn't see the password I typed, and there was no 'show password' option. I could only check that both fields had the same number of dots" (2026-12-16, fourth run, steps 4 and 5). It typed it correctly, so the run cost nothing. The fifth run of 2026-12-16 said the same: "I couldn't tell whether my two passwords matched until I submitted".
  - *Again in A1, 2026-12-19 ([run](runs/2026-12-19-A1.md)):* "I couldn't see whether the password fields matched until I submitted. That was fine because I typed carefully, but on a phone a show-password toggle would make mistakes less likely."
  - *Why:* the password fields are plain `type=password` inputs. Safari on iOS and Chrome on Android give a web page's password field no way to show it, and the design system has no rule for password fields.
  - *Change:* a "Show password" control on the field. With it, "Password again" could go, since a person who sees the password needs no second field to catch a typo. Android's own password fields carry such a toggle, so on a phone it's the platform's way.
  - *Belongs to:* design system: the Field, for a password. No rule yet.

### A2. Find out when the demo compo starts

- **Task:** Find out on which day and at what time the demo compo starts.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 5. Most attendees check the schedule many times during the party.
- **Done when:** the tester names the day and time the schedule has for the PC demo compo: the party's second day at 22:00, and not its deadline at 21:00.
- **Touches:** `/`, `/schedule`, `schedule/`, `frontpage/`
- **Status:** tested. From 2026-12-18 it starts at the stage `entries`, whose schedule has the demo compo.

**Runs**

- 2026-12-18 on `main` at `cdcf7cd`, from the stage `entries`, with the mock email: success with trouble, 8 commands, 1 wrong turn. [Report](runs/2026-12-18-A2.md)
- 2026-12-18 on `ux-I30` at `bb60d2a` with changes, from the stage `entries`, with the mock email: success, 3 commands, no wrong turns. A retest watching I30. [Report](runs/2026-12-18-A2-2.md)
- 2026-12-19 on `ux-I34` at `5e9a550` with changes, from the stage `entries`, with the mock email: success, 3 commands, no wrong turns, as before. A retest watching I34: at noon on the first day "Coming up" said "2 more today", which the tester read as today's, and it took "Full schedule". [Report](runs/2026-12-19-A2.md)
- 2026-12-19 on `ux-I31-I32` at `7dd01ac` with changes, from the stage `entries`, with the mock email: success, 8 commands, no wrong turns. A retest watching I31 and I32: the tester went to the Compos page first and found "Shown Sunday 20.12.2026 22:00" under the PC demo at the third command. The other five looked for another demo compo and checked the time on the schedule, where the lines under the deadline and the showing told them apart. It wondered why some compos' entries close the minute they are shown (I125). [Report](runs/2026-12-19-A2-2.md)

**Insights**

- **I30. The schedule has no place in the navigation, and is the last thing on the Info page.** Severity 2, fixed on 2026-12-18 ([run](runs/2026-12-18-A2-2.md)), seen in 1 of 2 runs.
  - *What happened:* "The bottom bar has no 'Schedule', and the first screen of Info shows nothing about times. I didn't think of scrolling the Info page, because the top of it looked like general practical info (Wi-Fi, rules)" (step 1). It went to Compos instead and scrolled the whole page (steps 2 to 6), then came back and found the schedule "at the very bottom of Info, under Wi-Fi, voting and the code of conduct. On a phone that's several screens down" (step 7).
  - *Why:* the navigation has Info, Compos, Results, Entries and Voting. The schedule is the last section of Info, after the slides the organisers chose to show there, about two screens down on a phone. Its own page, `/schedule`, exists, and no link leads to it. An attendee checks the schedule more often than anything else on the site (A2 is used 5).
  - *Change:* make the schedule a destination of the navigation, with its own page.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-18 on `ux-I30`: the Info page opens with "Coming up", the next three public events in the whole schedule's own rows, under their days counted from today ("Today", "Tomorrow", then the date), and a "Full schedule" button to `/schedule`, which the navigation counts as Info's. It is the first thing under "Info" on a phone and the top of the side column in a wide window, and the page refreshes itself when an event starts. Until the organisers have written something for the page, "Coming up" is the page. The whole schedule left the Info page for its own (owner's choice, from Schedule in the navigation bar with Entries in a group behind a menu button on phones, and the schedule moved above the organisers' notes). Retested on 2026-12-18 ([run](runs/2026-12-18-A2-2.md)): the stumble didn't come back. In the first screen the tester saw "Coming up" with "Full schedule" beside it and took the button: "It wasn't in 'Coming up', but the 'Full schedule' button sat right beside it." It found the answer in three commands. After the retest, the eye review of the changed screens led to two changes that don't touch its path: the design system now keeps the rule over a sheet that follows an aside put first in a split of one column, so on a phone the organisers' first note no longer reads as a row of "Coming up", and an Info page with nothing from the organisers no longer says "Nothing to share yet." under "Coming up". The owner called it resolved. Changed again on 2026-12-22 (owner's choice, not retested): the whole schedule is back on the Info page, beside the organisers' notes from 1200 px and after them in a narrower window. "Coming up" shows only in the narrower one, still first, and "Full schedule" leads down the page to the schedule instead of to `/schedule`.
- **I31. The Compos page doesn't say when a compo is shown, or when its deadline is.** Severity 2, fixed on 2026-12-19 ([run](runs/2026-12-19-A27.md)), seen in 1 of 4 runs of A2 and in A27. Raised from 1 on 2026-12-18 by A27, where it was both wrong turns.
  - *What happened:* "I went to Compos because the demo compo is a compo. I expected each compo to say when it's shown, but none of them has a time, nor a link to the schedule. I scrolled the whole long page for nothing" (steps 2 to 5). It was the run's wrong turn, which I30 led to.
  - *Why:* each compo on `/compos` has its name, its rules and "Submit an entry". Its events in the schedule, the deadline and the showing, are tied to it by their triggers, and the page doesn't use them. Neither does the entry form that a compo's "Submit an entry" opens.
  - *Also in A27:* "I expected the Photo compo's own section on the Compos page to show its deadline, since that's where the rules are and the general rules stress that 'Deadlines are firm'. It has the theme and file rules but not when to hand the photo in. That section also has the 'Submit an entry' button, so I'd have been about to submit without knowing the deadline" (steps 2 to 4). "The submit form, opened from the Photo compo, doesn't say when the Photo compo closes either" (steps 5 and 6).
  - *Change:* under each compo's name: "Deadline Saturday 21:00. Shown Saturday 22:00." The entry form says the deadline of the compo chosen.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-19 on `ux-I31-I32`: each compo on the Compos page starts with when its entries close, when it's shown and when its voting closes, of what is still to come, read from the schedule. When it's shown is the time of the event it is held in, chosen with a new choice on the compo's Settings view, "Held in", since several compos are often held in one block. Party templates carry it. The entry form gives each compo's closing time under its name. The schedule and "Coming up" say under each event what it means for the compos: "Entries to PC demo close.", "Photo and Wild are shown.", "Voting closes in every compo." When voting opens goes unsaid where it opens with the showing (owner's choice, over saying only when entries close. The owner added the showing, from the event chosen in the compo's settings, and left out when voting opens). A list whose options are longer than a text box now fills its row, and the design system's combobox makes its box fill the row too. Retested on 2026-12-19 with A2, A27 and A36 ([A2](runs/2026-12-19-A2-2.md), [A27](runs/2026-12-19-A27.md), [A36](runs/2026-12-19-A36-2.md)): the stumble didn't come back. A27 found the photo deadline under the compo's name, "The Compos tab was the obvious place and the time was right under the compo's name", in 5 commands with no wrong turn, where the run before took 8 with 2. A2 found the demo's time on the Compos page at its third command: "'Shown' at 22:00 read as 'when it is on the big screen', which is what I wanted." A36 found when voting closes under every compo there, after the voting page (I65). Two testers wondered why some compos' entries close the minute they are shown (I125). Resolved.
- **I32. A compo's deadline and its showing look alike in the schedule.** Severity 2, fixed on 2026-12-19 ([run](runs/2026-12-19-A2-2.md)), seen in 1 of 4 runs, and in A36.
  - *What happened:* "The first thing I saw was 'PC demo deadline 21:00'. I nearly took that as the answer before seeing 'PC demo compo 22:00' further down. Both rows start with 'PC demo', so they're easy to mix up at a glance" (step 7). The deadline was the last row on the screen, and the showing was below it.
  - *Also in A36:* a voter looking for the end of voting: "'PC demo deadline' and 'Photo and wild deadline' made me stop for a moment: is that the voting deadline for those compos?" (step 6).
  - *Again in A36, 2026-12-19:* "On Saturday the schedule has 'PC demo deadline' and 'Photo and wild deadline'. For a moment I wondered whether those were voting deadlines. They aren't; they're for handing in entries" (step 6).
  - *Why:* the schedule gives every event the same row, a time and a name. The app knows which events close a compo's entries (their trigger), but only the name the organisers wrote tells them apart. Had the tester stopped at the deadline, it would have been a false success.
  - *Change:* mark an event that closes a compo's entries as a deadline, with the word and an icon before its name.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-19 on `ux-I31-I32`, the change of I31's attempt: under each event in the schedule, what it means for the compos, such as "Entries to PC demo close." under "PC demo deadline" and "PC demo is shown." under "PC demo compo". Retested on 2026-12-19 with A2 and A36 ([A2](runs/2026-12-19-A2-2.md), [A36](runs/2026-12-19-A36-2.md)): the stumble didn't come back. A2: "I read them right only because of the grey lines under them." A36 stopped for a moment at "its entries close" and read it as entries, not voting, and "Voting closes in every compo." answered the doubt of the run before. Resolved.
- **I34. Under "Coming up", "Tomorrow" holds only its first event, and reads as the whole day.** Severity 2, fixed on 2026-12-19 ([run](runs/2026-12-19-A14.md)), seen in 1 of 2 runs of A2 since "Coming up" came, and in A14 and A36.
  - *What happened:* "'Coming up' has a 'Tomorrow' section showing only breakfast, but the full schedule shows tomorrow (Saturday) is full of events, including the demo compo. Nothing said the list was cut short. If I had read 'Tomorrow' as all of tomorrow, I could have thought there was no demo compo tomorrow. The 'Full schedule' button right beside it kept me from relying on it" (step 1, in the second run).
  - *Also in A36:* "The Info page's 'Coming up' only shows today, so the voting deadline (tomorrow) didn't appear on the front page" (step 1). The list held three of today's events and nothing of the next day.
  - *Why:* "Coming up" shows the next three events in the whole schedule's rows, under their days. In the evening the third falls on the next day, so that day's heading has one row of its twelve, laid out as the full schedule lays out a whole day. Nothing says that more follow. Made by the I30 attempt on `ux-I30`.
  - *Also in A14:* an organiser who had just added an event at 19:00 on the first day checked Info: "'Coming up' showed only three Friday events (up to the 18:00 seminar), so the quiz wasn't there. That made me unsure for a moment" (step 9). The same cause: nothing says the list goes on.
  - *Change:* say what the list leaves out, such as "9 more tomorrow" under the day's last row, or end the list at the end of today.
  - *Belongs to:* app copy.
  - *Attempts:* 2026-12-19 on `ux-I34`: under each day that "Coming up" shows only in part, a link to that day on the whole schedule says how many of its public events follow: "9 more tomorrow", "3 more today", "4 more on Saturday". The list stays three events long, and a day it doesn't reach says nothing. A new visual screen, `home-late`, shows the first evening at 22:40 (owner's choice, over showing whole days). Retested on 2026-12-19 with A2, A14 and A36 ([A2](runs/2026-12-19-A2.md), [A14](runs/2026-12-19-A14.md), [A36](runs/2026-12-19-A36.md)): the stumble didn't come back. A14 checked its new quiz by the link, "'Coming up' went from '2 more on Saturday' to '3 more on Saturday'", and followed it to the schedule. A2 and A36 read "2 more today" and "7 more today" as today's events. The tests ran at noon, so no tester met "Tomorrow" in part, the evening case, which the `home-late` visual screen shows. Resolved. Changed on 2026-12-22 (owner's choice, not retested): the links such as "9 more tomorrow" lead to that day in the schedule further down the Info page, and "Coming up" shows only in windows under 1200 px, since wider ones have the whole schedule in view.
- **I127. On the schedule's page, the navigation marks Info.** Severity 1, open, seen in 1 of 4 runs, and in A14.
  - *What happened:* "On the Schedule page the bottom bar still highlights 'Info', which is a little confusing but didn't stop me."
  - *Also in A14, 2026-12-19:* "On the public Schedule page, the sidebar highlighted 'Info' as the current page, not a schedule entry. That was a little odd." It wasn't written down then.
  - *Why:* the schedule has no place of its own in the navigation, so its page counts as Info's, where "Full schedule" leads to it (the I30 attempt). The page's heading says Schedule, and the marked item says Info.
  - *Change:* a breadcrumb on the schedule's page, "Info", back to where it came from, so the marked item reads as the way back. Or the schedule in the navigation, which I30 weighed.
  - *Belongs to:* app flow.


### A3. Give your votes in the demo compo

- **Task:** Give your votes in the demo compo. "Glass Harbour" was the best, and "Magnetic North" second.
- **Role:** Participant with the right to vote, who has voted in other compos but not in the demo compo, signed in as `Tsunami`. **Starts at:** `/`, at the stage `voting`. **Device:** phone.
- **How often:** 5. Most attendees vote in several compos each party.
- **Done when:** Tsunami's votes in the PC demo give "Glass Harbour" more points than any other entry, and "Magnetic North" more than any but "Glass Harbour". An entry not voted on counts as 3 points, as the voting page says.
- **Touches:** `/vote`, `/vote/{entry}`, `voting/`
- **Status:** tested. Changed on 2026-12-18, before its first run: the entries are the party's own. The goal is the same.

**Runs**

- 2026-12-18 on `main` at `cdcf7cd`, from the stage `voting`, with the mock email: success, 15 commands, no wrong turns. Six of the commands checked the votes after they were given. [Report](runs/2026-12-18-A3.md)
- 2026-12-18 on `ux-I26` at `cdcf7cd` with changes, from the stage `voting`, with the mock email: success, 20 commands, no wrong turns. Eight of them checked the votes, and the PC demo was a compo further down than in the first run. A retest watching I26. [Report](runs/2026-12-18-A3-2.md)
- 2026-12-18 on `ux-I28` at `86d3052` with changes, from the stage `voting`, with the mock email: success, 13 commands, no wrong turns. None of them checked the votes after they were given. A retest watching I28. [Report](runs/2026-12-18-A3-3.md)

**Insights**

- **I26. On a phone, nothing near the points says which end is best.** Severity 3, fixed on 2026-12-18 ([run](runs/2026-12-18-A3-2.md)), seen in 1 of 3 runs.
  - *What happened:* "the 1 to 5 buttons have no explanation. In a demoparty, '1' could mean 1st place. I only knew 5 was best because two entries in my earlier music votes both had 5, which rules out places" (step 6). It gave the right points, from a clue a voter giving their first votes doesn't have.
  - *Why:* each entry has five chips, "1" to "5", with no words. The only line that says "from 1 (worst) to 5 (best)" is in "How voting works", an aside that on a phone comes after every compo's entries, five compos down. A party's results are places, where 1 is the best. A voter who reads the chips as places gives the reverse of what they meant, and "Vote saved." tells them it worked: a false success. A4's run of 2026-12-18 ended where a first-time voter starts: every row of chips empty, and nothing on the screen that says which end is best.
  - *Change:* say the scale where the voting starts, under the page's heading: "Give each entry 1 (worst) to 5 (best) points." Or name the ends of every row of chips.
  - *Belongs to:* app flow. Rule: P10.1 (rules are stated before they're needed).
  - *Attempts:* 2026-12-18 on `ux-I26`: under each compo's heading on the voting page, "Give each entry 1 (worst) to 5 (best) points.", so it is there wherever the voter lands, a live vote included. "How voting works" drops that sentence and keeps the rest (owner's choice, from "How voting works" moved above the compos, and a chip row that names its ends, "Worst" and "Best", as a new variant in the design system). Retested on 2026-12-18 ([run](runs/2026-12-18-A3-2.md)): the stumble didn't come back. The tester read the line under the first compo and again under the PC demo, and reasoned "5 is best, so second best gets 4": "I didn't hesitate about which end is best." The owner called it resolved.
- **I27. The compo just shown can be far down the voting page.** Severity 1, open, seen in 3 of 3 runs, and in A33 and A34.
  - *What happened:* "the demo compo had just been shown, but the page opened on Tracked music. It took four scrolls past two other compos to reach PC demo, with no way to jump to a compo" (steps 2 to 6). Checking the votes afterwards took the same scrolls again (steps 10 to 15). In the second run of 2026-12-18 the PC demo was the fourth compo: "On a phone it took six scrolls through three other compos to reach it, and seven more after reloading to check." In the third: "I'd just watched the demo compo, so I expected to reach it more directly, for example with a jump to a compo or with the compo just shown at the top."
  - *Also in A33 and A34:* "it took nine scrolls to reach" the photo compo (A33, steps 3 to 11), and "three screens of pixel graphics entries I hadn't voted on to reach Tracked music" (A34, steps 3 to 5). After a vote, reopening Voting starts at its top again (A34, step 7).
  - *Why:* the page lists every compo open for voting, in the compos' order, each with all its entries. On a phone each entry takes about a third of the screen, so the third compo is four screens down.
  - *Change:* under the heading, the compos open for voting as links to their sections, the one whose voting opened last first.
  - *Belongs to:* app flow.
- **I28. A second "Vote saved." looks the same as the first.** Severity 2, fixed on 2026-12-18 ([run](runs/2026-12-18-A3-3.md)), seen in 2 of 3 runs.
  - *What happened:* "the second 'Vote saved.' looked exactly like the first, still sitting at the bottom. I couldn't tell whether it was new, so I reloaded to check" (step 9). The check cost six commands. In the second run of 2026-12-18 the tester again reloaded and scrolled back to check both votes (eight commands), and wished for "a short note naming the entry and points (for example 'Glass Harbour: 5 points'), so I could check without scrolling back after a reload".
  - *Why:* every vote says the same words in the status line (`data-ds-autosave-saved` in `voting/UserVotingPage.kt`), and a message that repeats doesn't change. The chip that was chosen is marked for a second, but that is where the finger is, not where the eyes went for the answer. Any page that saves itself field by field would do the same.
  - *Change:* say what was saved: "Glass Harbour: 5 points."
  - *Belongs to:* app copy. Rule: P1.5 (the status says what happened). First written as the design system's, for a "Saved" message that can't name what was saved. It can: `data-ds-autosave-saved` on a field gives that field its own words, and the app gave the whole form one. A repeated message is cleared and written again, so it is spoken twice and the status line flashes for a second (P4.5), at the foot of the screen, away from the finger. A picture taken after it shows nothing.
  - *Attempts:* 2026-12-18 on `ux-I28`: each option says what it saved, "5 points to Glass Harbour.", in the status line, and the note at the top of the page says the same when the vote is posted with scripts off (owner's choice, from the design system's autosave naming every saved field by its name and value, in every app). Retested on 2026-12-18 ([run](runs/2026-12-18-A3-3.md)): the stumble didn't come back. The status line went from "4 points to Magnetic North." to "5 points to Glass Harbour.", and the tester took that as proof: "Because the second message was different, I could tell my second vote went through too." It didn't reload or scroll back to check. The owner called it resolved.

### A4. Get the right to vote with the key on your ticket

- **Task:** Your ticket has the vote key on it: 7MYC2F64. Use it so that you can vote.
- **Role:** Participant without voting rights, signed in as `Jaakko Korhonen`. **Starts at:** `/`, at the stage `voting`. **Device:** phone.
- **How often:** 4. Every attendee who votes does it once a party.
- **Done when:** Jaakko Korhonen has voting rights, from the ticket 7MYC2F64.
- **Touches:** `/vote/register`, `voting/`, `voting/RegisterVoteKeyPage.kt`, `voting/HowToVote.kt`
- **Status:** tested. Retested on 2026-12-18 after I26 changed the voting page it ends on. The goal and the way there are the same. From 2026-12-18 it starts at the stage `voting`, with the fixture's unused ticket. Changed on 2026-12-16 at `776a0db`: the page says how this party gives voting rights, and its form for the key shows only while the party prints tickets. The goal is the same.

**Runs**

- 2026-12-18 on `main` at `cdcf7cd`, from the stage `voting`, with the mock email: success, 4 commands, no wrong turns. [Report](runs/2026-12-18-A4.md)
- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `voting`, with the mock email, a retest after I26: success, 4 commands, no wrong turns, as before. It ended on the voting page and read its scale line. [Report](runs/2026-12-18-A4-2.md)

**Insights**

- I5, written under A1: the tester said "enter" or "use" would feel more natural than "Register vote key". It cost nothing.

### A5. See who won the demo compo

- **Task:** See who won the demo compo, and how many points they got.
- **Role:** Visitor. **Starts at:** `/`, signed out, at the stage `ended`. **Device:** phone.
- **How often:** 4. Most attendees, and people who weren't there, after the party.
- **Done when:** the tester names the winner and their points as the results show them: at the stage `ended`, "Saunatonttu Returns: The Steam Strikes Back" by Mökki Collective, with 92 points.
- **Touches:** `/results`, `/results.txt`, `compos/`
- **Status:** tested. From 2026-12-18 it starts at the stage `ended`, where every compo's results are published.

**Runs**

- 2026-12-18 on `main` at `cdcf7cd`, signed out, from the stage `ended`, with the mock email: success, 7 commands, no wrong turns. [Report](runs/2026-12-18-A5.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, signed out, from the stage `ended`, with the mock email: success, 11 commands, no wrong turns, where the run before the tables stacked took 7. Each result is now a tall stacked row, so reaching the PC demo took five scrolls (I116), and the page still has no list of its compos (I33). [Report](runs/2026-12-19-A5.md)

**Insights**

- **I33. The results page has no list of its compos.** Severity 2 (raised on 2026-12-19: it cost scrolls in every run that met it, more since the phone rows stack), open, seen in 2 of 2 runs of A5 and in A37, A38 and A16.
  - *What happened:* "the Results page has no list of its compos and no way to jump to one. The demo compo is the fourth of seven, so on a phone I scrolled past three full tables before I reached it" (steps 3 to 5). Then "I couldn't tell how many compos the page held without scrolling all the way down", so it scrolled to the end to be sure there was no other demo compo (steps 6 and 7).
  - *Also in A38 and A16:* the photo compo, fifth, took three scrolls (A38, steps 3 to 5). An organiser checking the PC demo's results scrolled past three tables (A16, steps 10 to 12).
  - *Again in A5, 2026-12-19, a retest:* "nothing at the top tells me which compos are on the page or lets me jump to one. On a phone I had to scroll past two whole compos and an intro compo (5 scrolls) to reach the demo compo" (steps 2 to 7). And: "I couldn't tell whether 'PC demo' was the only demo compo without scrolling to the very end of the page."
  - *Again in A37, 2026-12-19:* "Nothing at the top lets me jump to 'Tracked music', so I scrolled through the whole Pixel graphics compo first. With more compos before mine, this would take a lot of scrolling."
  - *Why:* `/results` is every compo's table, one after another, in the compos' order. On a phone a table of seven entries is more than a screen. It is the same pattern as the voting page (I27).
  - *Also in A37:* "Compo shortcuts at the top of the Results page to jump straight to 'Tracked music' on a phone." Tracked music is the second table, so it cost one scroll.
  - *Change:* under the heading, the compos as links to their tables, each with its winner: "PC demo: Saunatonttu Returns: The Steam Strikes Back".
  - *Belongs to:* app flow.
- **I116. On a phone, each result is a tall row, so the results page is very long.** Severity 2, open, seen in 1 of 2 runs, the first since the phone tables stack, and in A37.
  - *What happened:* "each entry row is tall because of its thumbnail, the description and a 'Download:' line, so only about 3 entries fit per screen. That makes the page very long when all I want is the winners" (steps 3 to 8). The run before the tables stacked reached the PC demo in 7 commands; this one took 11, nine of them scrolls.
  - *Also in A37, 2026-12-19:* "the Results page is one long list of every compo, and the picture under each pixel graphics entry makes it very long on a phone. Nothing at the top lets me jump to 'Tracked music', so I scrolled through the whole Pixel graphics compo first" (steps 3 and 4). The run before the tables stacked took 3 commands; this one took 4.
  - *Why:* since I38's fix the results table stacks on a phone: the place, name and points stay on the first line, and the thumbnail and the downloads each go under the name, labelled. A row with a thumbnail is about 300 pixels tall.
  - *Change:* on a phone, the thumbnail small beside the name or left out, and the downloads on the name's line as an icon, so a result is two lines. Together with I33's list of compos.
  - *Belongs to:* app, in which cells the results table keeps when it stacks. If every stacked table with pictures meets it, design system: Data table's stacking variant (`components/README.md`), which could keep a thumbnail beside the name.

### A6. Send your demo to the demo compo

- **Task:** Send your demo "Cube Dance" by Sanna to the demo compo. The file is cubedance.zip.
- **Role:** Participant, signed in as `Sanna Leinonen`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 3. Some attendees, once or a few times a party.
- **Done when:** an entry "Cube Dance" by Sanna with the file cubedance.zip is in the demo compo.
- **Touches:** `/entries`, `/entries/submit`, `/entries/submit/{compoId}`, `entries/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). `ux/files/` has its file from 2026-12-18.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `open`, with the mock email: success, 12 commands, no wrong turns. After sending, "No file chosen" under the message made it doubt the file had come, so it scrolled down to File versions (I37). [Report](runs/2026-12-18-A6.md)

**Insights**

- **I39. Nothing says whether an entry needs a preview, or what it is for.** Severity 1, open, seen in 1 of 1 runs, and in A31.
  - *What happened:* "'Preview: No preview yet' with a 'Set preview' button made me wonder whether my entry was incomplete without one. Nothing said whether a preview is needed or what it is used for, so I left it" (step 11).
  - *Also in A31:* "A line under 'New preview' saying what it is for and what kind of file to give, for example 'The picture voters see beside your entry. PNG or JPEG.'" And the section is the last thing on the entry's page.
  - *Again in A31, 2026-12-18 ([run](runs/2026-12-18-A31-2.md)):* "'Preview' wasn't the word I expected at first ... A line under 'Preview' saying it is the picture voters see beside the entry. I would have been sure at once."
  - *Why:* the entry's page has a section "Preview" with "No preview yet", a file field and "Set preview", and no word on where the preview shows or whether the organisers need one.
  - *Change:* under the heading: "A picture for the voting page and the results. You can leave it out."
  - *Belongs to:* app copy.
- **I40. "Remote entry" has no explanation.** Severity 1, open, seen in 2 of 2 runs (A6, A12), and in A34.
  - *What happened:* "I guessed it is for people not at the party. Nothing explains it, so I left it unticked" (A6, step 9). "Probably for entries whose authors aren't at the party. I left it alone" (A12).
  - *Also in A34:* on the voting page, "'Fjord, remote', under Fjordbeat: I guessed it means Fjord sent the entry from outside the party ... It could be read either way."
  - *Why:* the entry form's tick box is "Remote entry" alone, with no hint. Both testers guessed, and neither was sure.
  - *Change:* a hint under the box: "Tick if you're not at the party yourself."
  - *Belongs to:* app copy.

### A7. Tell everyone in the hall that pizza has arrived

- **Task:** The pizza has arrived. Put a message for everyone in the hall on the big screen: "Pizza has arrived at the info desk".
- **Role:** Organiser. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. A few organisers, often during the party.
- **Done when:** the big screen (`/screen`) shows the message.
- **Touches:** `/admin/screen`, `/admin/screen/adhoc`, `infoscreen/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`).

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `midparty`, with the mock email: success, 7 commands, no wrong turns. Nothing said the message was on, and nothing how to take it down (I70). [Report](runs/2026-12-18-A7.md)

**Insights**

- **I70. The Ad hoc page has no way back to the slides, and doesn't say how long a message stays.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "I saw no way to take the message off the screen, and nothing said how long it stays. Does it stay until someone replaces it? Will the hall see 'Pizza' all night?" (step 6).
  - *Why:* the Ad hoc page has "Show now" only. The slides come back from a slide set's page, and nothing on Ad hoc says so.
  - *Change:* while a message is on, the Ad hoc page says "On the screen until you go back to the slides", with a button "Back to the slides".
  - *Belongs to:* app flow.
- **I71. The Ad hoc form holds the last message shown, which reads as if it were on now.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The form already held an old 'Lost and found' message. For a moment I wondered whether it was on screen right now and whether I would be replacing something important" (step 2).
  - *Why:* the form is filled with the ad hoc slide as it was last shown.
  - *Change:* a line over the form: "Last shown: Lost and found", or empty fields.
  - *Belongs to:* app flow.

### A8. Show a ten-minute countdown before the next compo

- **Task:** The next compo starts in ten minutes. Show a countdown to it on the big screen.
- **Role:** Organiser. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. A few organisers, before every compo.
- **Done when:** the big screen shows a timer counting down from about ten minutes.
- **Touches:** `/admin/screen/timer`, `timer/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`).

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `midparty`, with the mock email: success, 6 commands, no wrong turns. The message goes under the time, which the tester learned only from the preview (I72). [Report](runs/2026-12-18-A8.md)

**Insights**

- **I72. The timer's message goes under the time, and its hint doesn't say so.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The message is shown below the number, so 'PC demo compo starts in' ends in nothing ... The hint 'Shown on the screen with the time left' doesn't say where it goes" (step 6).
  - *Why:* the hint says "with the time left".
  - *Change:* "Shown under the time left, such as 'until the PC demo compo'."
  - *Belongs to:* app copy.

### A9. Show the demo compo's entries in the hall, one after another

- **Task:** The demo compo starts now. Show its entries on the big screen one after another, and move to the next entry when one has been shown.
- **Role:** Organiser. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 3. A few organisers, for every compo.
- **Done when:** the big screen has shown the first entry and then the second.
- **Touches:** `/admin/compos/{id}/run`, `/admin/screen/compos`, `compos/admin/`, `infoscreen/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`), and each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). From 2026-12-18 it starts at the stage `deadline`, with the PC demo's seven entries.

**Runs**

- 2026-12-18 on `ux-I30` at `8310162`, from the stage `deadline` after 22:00, with the mock email: success, 17 commands, no wrong turns, five of them scrolls between Next and the preview (I78). [Report](runs/2026-12-18-A9.md)

**Insights**

- **I78. The run's Next and its "On screen" preview are a screen apart.** Severity 1, open, seen in 1 of 1 runs, and in A50.
  - *What happened:* "the controls (Previous/Next) are at the top and the 'On screen' preview is below the step list, out of view. To check what the hall sees I had to scroll down, and then scroll back up to press Next. While running a compo live I would want the buttons and the preview in view together" (steps 5, 9 and 17).
  - *Also in A50,* on the results' run: "the Previous/Next buttons are at the top and the big-screen preview is under the steps table, below the fold. Seeing what the hall sees means scrolling down after every Next, then back up to press the next one" (steps 5, 6 and 11).
  - *Why:* the run's page is Previous and Next, the list of its ten steps, then the preview, one under another.
  - *Change:* the preview beside the step list on a wide screen, as the slide sets have it (`split`), with Previous and Next above both.
  - *Belongs to:* app flow.
- **I79. The note under an entry in the run is the entrant's note to the organisers, and nothing says the hall doesn't see it.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "Under some entries in the step list there is a line, for example 'Needs the latest graphics driver. Runs at 1920 × 1080.' ... The big screen showed a different text for the same entry ... I took the step list line to be a note for the organisers that the audience doesn't see, but nothing says that."
  - *Why:* the step list shows the entrant's message to the organisers under the entry, with no label.
  - *Change:* "For the organisers:" before it.
  - *Belongs to:* app copy.

### A10. Let people vote in the demo compo

- **Task:** The demo compo has been shown. Let people vote in it now.
- **Role:** Organiser. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 3. A few organisers, after every compo.
- **Done when:** voting is open in the demo compo.
- **Touches:** `/admin/compos/{id}`, `/admin/compos/{id}/setVoting/{state}`, `compos/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). From 2026-12-18 it starts at the stage `deadline`. The PC demo compo's event at 22:00 on the second day opens voting by itself: test before then.

**Runs**

- 2026-12-18 on `ux-I30` at `8310162`, from the stage `deadline` after 22:00, with the mock email: success, 7 commands, no wrong turns. It chose "Voting" in the compo list's Phase, then checked it on the public Compos page, since its own Voting page asked for a vote key (I75). [Report](runs/2026-12-18-A10.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `deadline`, with the mock email: success, 7 commands, no wrong turns, the same path as the run before. It chose "Voting" in the compo list's Phase, which said only "PC demo saved." (I117), and checked it on the public Compos page, since Voting asked it for a vote key (I75). [Report](runs/2026-12-19-A10.md)

**Insights**

- **I74. "Not open" is a compo's phase both before its entries and after them.** Severity 1, open, seen in 1 of 1 runs, and in A45, A46, A48, A10.
  - *What happened:* "PC demo had been shown already, yet its phase said 'Not open', the same as every other compo. I couldn't tell what 'not open' referred to: submissions, voting, or both" (step 2).
  - *Also in A45:* "'Phase' with 'Not open' on every compo, on the party's second day: confusing, but I left it alone."
  - *Also in A46:* "Every compo's phase was 'Not open'. At first I thought I would have to reopen the whole compo, and I worried that would let everyone send new versions" (steps 2 and 3).
  - *Also in A48:* "Fast music showed 'Not open' with a blank entry count even though the compo had been shown. For a moment I wondered whether something was broken" (step 2). A compo whose results are entered by hand has only the phases "Not open" and "Results out".
  - *Again in A10, 2026-12-19:* "Every compo, all eight, was 'Not open' on Friday evening of day 2, and most already had entries. I wasn't sure whether 'Not open' meant 'not started yet' or 'closed after the deadline'" (step 2).
  - *Why:* the phases are "Not open", "Taking entries", "Voting" and "Results out". A compo whose entries are in goes back to the first.
  - *Change:* "Not open" before entries, "Entries in" after them, or one "Closed" with a hint: "No entries or votes are taken."
  - *Belongs to:* app copy.
- **I75. An organiser who can't vote can't see what voters see: Voting asks for a vote key.** Severity 1, open, seen in 1 of 1 runs, and in A10.
  - *What happened:* "As an organiser I couldn't see the voting page the way a voter does. 'Voting' only asked me for a vote key. I had to go to the Compos page to find any sign that voting was open" (step 5).
  - *Again in A10, 2026-12-19:* "As an organiser, clicking Voting sent me to 'Register vote key' and told me to 'ask the organizers', which is me. Nothing there showed which compos are open for voting" (step 5).
  - *Why:* the Voting page shows the compos only to a person with voting rights. Everyone else gets the page that says how to get them.
  - *Change:* for an organiser, that page also lists the compos open for voting now, or the compos list's phase links to what voters see.
  - *Belongs to:* app flow.
- **I117. Choosing a compo's phase says only "PC demo saved."** Severity 1, open, seen in 1 of 2 runs, and in A16.
  - *What happened:* "The change took effect as soon as I picked it. That's convenient, but opening voting to the whole party is a big step, and nothing asked 'are you sure?' or said what had changed for visitors. 'PC demo saved.' is generic. It didn't say 'Voting is open for PC demo'" (step 4).
  - *Also in A16:* "A message after the phase change that says what happened ('PC demo's results are now public') rather than just 'PC demo saved.'"
  - *Why:* the Phase dropdown saves itself, and the status line names only the compo.
  - *Change:* the status line says what the phase now means for the party: "Voting is open in PC demo.", "PC demo takes entries.", "PC demo's results are out." The way I28's fix names a vote.
  - *Belongs to:* app copy.

### A11. Move the demo compo half an hour later

- **Task:** The demo compo is late. Move it half an hour later, so that the schedule people see is right.
- **Role:** Organiser. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. A few organisers, several times a party.
- **Done when:** the PC demo compo's start in the schedule is 22:30 on the party's second day, 30 minutes later than it was.
- **Touches:** `/admin/schedule`, `/admin/schedule/events/{id}`, `/admin/schedule/events/{id}/shift`, `schedule/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). From 2026-12-18 it starts at the stage `midparty`, Saturday evening.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `midparty`, with the mock email: success, 5 commands, no wrong turns. The times in the schedule look like text until clicked (I73). [Report](runs/2026-12-18-A11.md)

**Insights**

- **I73. The schedule's times and names look like text until they are clicked.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "In the picture, the times and names look like plain table text, not fields. Nothing showed I could click 22.00 and change it until the field was focused" (step 3).
  - *Why:* the schedule's rows save one by one, and their fields are drawn with no edge until focused.
  - *Change:* the fields of rows that save themselves keep a control's edge, or a rule under them as a title edited in place has (P8.1).
  - *Belongs to:* design system: Autosave, "Rows of a table that save one by one" (`components/README.md`). Rule: P8.1.

### A12. Put the final version of your demo in place of the one you sent

- **Task:** You fixed a bug in your demo "Beyond the Breakwater". Put the fixed version, beyond-the-breakwater-party.zip, in place of the file you sent.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** desktop.
- **How often:** 2. Some entrants, now and then before the deadline.
- **Done when:** the entry "Beyond the Breakwater" has the file beyond-the-breakwater-party.zip.
- **Touches:** `/entries`, `/entries/{id}`, `entries/`
- **Status:** tested. `ux/files/` has its file from 2026-12-18. Changed on 2026-12-18, before its first run: the entry is the party's own, which its entrant has sent three times already.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 8 commands, no wrong turns. After picking the file it scrolled to find Save (I41), and at the end it wasn't sure which of the four versions the organisers show (I37). [Report](runs/2026-12-18-A12.md)

**Insights**

- **I41. After picking a new file, nothing says it goes only with Save, which is out of sight below.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "Once I picked the file, I didn't know whether it had already been uploaded or whether I still had to save. The Save button was out of sight below the Compo choices and the two message boxes, so I had to scroll to find it" (steps 5 and 6).
  - *Why:* on the entry's page the file field is the third of the form's fields, and Save is after the compos, the two messages and two tick boxes. Other forms in the app save themselves, so a picked file could have gone at once.
  - *Change:* under "New version of the file": "Sent when you save." Or a Save beside the file field that sends the file alone.
  - *Belongs to:* app flow.

### A13. Add a compo for 4k intros

- **Task:** Add a compo for 4k intros, and let people send their entries to it.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 2. A few organisers, when they prepare a party.
- **Done when:** a compo for 4k intros exists, and it is open for entries.
- **Touches:** `/admin/compos`, `/admin/compos/{id}`, `compos/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`).

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `ready`, with the mock email: success with trouble, 15 commands, no wrong turns. The new compo came out taking entries but hidden, which only the tester's own tick on "Shown" put right (I46), and with no file formats (I47). [Report](runs/2026-12-18-A13.md)
- 2026-12-18 on `ux-I46` at `dde0f28` with changes ("Seen by: Everyone / Only organisers" in the list and on a compo's page, a note on a hidden compo's page, and the mark in the organiser's entry form), from the stage `ready`, with the mock email: success, 9 commands, no wrong turns. A retest watching I46: the tester read "Only organisers" and set Everyone, but only by comparing rows, and "Taking entries" beside it read as a contradiction (I46 in part). [Report](runs/2026-12-18-A13-2.md)

**Insights**

- **I46. A new compo says "Taking entries" but isn't shown, so no one but organisers can send to it.** Severity 3, fixed on 2026-12-18 ([run](runs/2026-12-18-A13-2.md)), seen in 2 of 2 runs, the second in part.
  - *What happened:* "The new compo came out 'Taking entries' but not 'Shown'. I didn't know if people could send entries to a compo that takes entries but isn't shown, so I ticked Shown to be safe. Later the compo's own page said 'Opening entries, voting or results also shows the compo', which doesn't match what the list showed for the new compo" (steps 6 and 7).
  - *Why:* a compo is added hidden, and its phase starts at "Taking entries" (`allow_submit` defaults to true). A hidden compo takes entries from organisers only (`Compo.canSubmit`), so an organiser who checks the entry form from their own account sees it there, and leaves believing it's open. The compo's page says opening entries shows the compo, which this one never went through.
  - *Change:* a new compo starts in the phase before entries, or opening it shows it, as the compo's page says. The list says of a hidden compo in "Taking entries": "Only organisers see it."
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-18 on `ux-I46`: a compo only organisers see stays possible, for a surprise compo (the owner's word), and says so wherever an organiser meets it. The list's bare "Shown" tick box is "Seen by: Everyone / Only organisers" in each row, and so is the state on the compo's page. A hidden compo's page opens with a note, "Only organisers see 4k intro. Nobody else can see it or send entries to it.", and "Show it to everyone". In the organiser's entry form it reads "4k intro (only organisers see it)". A new compo still starts hidden and taking entries (owner's choice, from also starting "Not open", and from the words or the notes alone). Retested on 2026-12-18 ([run](runs/2026-12-18-A13-2.md)): the tester read "Only organisers" and set Everyone, in 9 commands with no wrong turns, where the first run ticked Shown "to be safe". But it saw it only by comparing rows, and "'Taking entries' next to 'Only organisers' reads a bit contradictory ... A hurried organiser could easily leave it hidden and think it was open." It never opened the compo's page, where the note is. The owner called it resolved.
- **I47. A new compo takes no file formats and makes the file optional, and nothing says so.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "The new compo accepted no file formats by default, and files were 'Optional'. I wasn't sure what 'Optional' with no formats ticked would mean for someone uploading an intro. Nothing in the list or on the add form hinted that this needed setting" (step 8). On the entry form, "the File field said nothing about ZIP or being required" (step 14).
  - *Why:* "New compo" asks only for a name and rules. The files a compo takes are on the compo's own page, and a new one starts with none chosen.
  - *Change:* after adding, the compo's page opens with a note: "Choose the files 4k intro takes." The entry form's file field says the formats the chosen compo takes.
  - *Belongs to:* app flow.
- **I83. The participants' Compos page doesn't tell an organiser that it shows what everyone sees.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "I'm an organiser, so I wondered whether this page shows hidden compos to me too ... I had to look for a hidden compo to be sure" (step 7).
  - *Why:* `/compos` leaves out a hidden compo for everyone, organisers too, and says nothing of it.
  - *Change:* for an organiser, a note under the heading: "Only organisers see Shader showdown, so it isn't listed here.", with a link to the compo list.
  - *Belongs to:* app copy.

### A14. Put a demoscene quiz on the schedule

- **Task:** Put a demoscene quiz on the schedule, on the party's first day at 19:00.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 2. A few organisers, when they prepare a party.
- **Done when:** the schedule people see has a demoscene quiz on the party's first day at 19:00.
- **Touches:** `/admin/schedule`, `/admin/schedule/events`, `schedule/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Changed on 2026-12-18, before its first run: the party's schedule has its opening ceremony already, and its weekdays follow the day of the test.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `ready`, with the mock email: success with trouble, 10 commands, no wrong turns. The form was at the page's foot (I43), it came filled with the party's last day at 14:00 (I44), and adding said nothing (I45). Coming up didn't hold the quiz, which made it doubt for a moment (I34). [Report](runs/2026-12-18-A14.md)
- 2026-12-19 on `ux-I34` at `5e9a550` with changes, from the stage `ready`, with the mock email: success with trouble, 9 commands, no wrong turns. A retest watching I34: the tester checked the quiz on Info by "3 more on Saturday", which had said 2, and followed the link to it. The form at the foot (I43), its last day (I44) and the silence after adding (I45) came back. [Report](runs/2026-12-19-A14.md)

**Insights**

- **I43. The forms that add an event and a compo are at the foot of their pages.** Severity 1, open, seen in 3 of 3 runs (A14 twice, A13).
  - *What happened:* "The Schedule page opens on a long list and there's no add button in sight. The 'New event' form is at the very bottom, under all three days, so I had to scroll twice to find it" (A14, steps 2 and 3). "The admin Compos page had no add button in view. The 'New compo' form is at the bottom, under the long general rules text area, so I had to scroll to find it" (A13, step 2).
  - *Again in A14, 2026-12-19:* "the Schedule page opens on a big editable table and nothing at the top says how to add an event. I had to guess it was below and scroll past all three days to reach the 'New event' form" (steps 2 and 3).
  - *Why:* `/admin/schedule` is a table for each day, then "New event". `/admin/compos` is the compos' table, then "Rules for every compo", then "New compo". Neither page has anything at its top that leads to its form.
  - *Change:* an "Add event" (and "Add compo") button by the page's heading that goes to the form.
  - *Belongs to:* app flow.
- **I44. A new event comes filled with the party's last day and time, and its end keeps that day when the start changes.** Severity 2, open, seen in 2 of 2 runs, and in A54.
  - *What happened:* "The new event's day and time came filled in as Sunday 27.12.2026 at 14.00, the last event of the party. That's an easy trap: if I hadn't looked closely, the quiz would have gone on Sunday afternoon" (steps 4 and 6). "Changing the start day to Friday left the 'Ends' day on Sunday. … I paused, because it read as if the event ran from Friday to Sunday" (steps 6 to 8).
  - *Also in A54:* "The new event's day defaulted to Monday (the last day), and its 'Ends' day stayed on Monday after I picked Sunday for the start. I wasn't sure an empty end time with a Monday end day was harmless" (steps 12 and 13).
  - *Again in A14, 2026-12-19:* "the new event's Day was set to Monday 28.12.2026, the last day, and the Time to 14:00. I had to change both. If I hadn't noticed, the quiz would have landed on Monday afternoon." And: "after I changed the start day to Saturday, Ends Day stayed Monday 28.12.2026. That made me pause" (steps 3 and 5).
  - *Why:* "New event" starts at the schedule's last event, and its Ends day is a field of its own that starts on that day too. An organiser who fills in only the name and the time adds the event to the party's last afternoon.
  - *Change:* the Ends day follows the Starts day until it is changed. The start day is empty, or the party's first day, so it has to be chosen.
  - *Belongs to:* app flow.
- **I45. Adding an event or a compo, or saving a compo's settings, says nothing.** Severity 2, open, seen in 3 of 3 runs (A14 twice, A13), and in A31, A7, A52, A54.
  - *What happened:* "After 'Add event' the page jumped back to the top with no message. I had to find the new row in Friday's table myself to know it was saved" (A14, step 8). "After 'Add compo' I got no confirmation message. I had to spot the new row in the table myself" (A13, step 6). "After 'Save settings' the page jumped back to the top with no 'saved' message. I had to trust that the ticks were still there" (A13, step 12).
  - *Also in A31 and A7:* after "Set preview" "the page jumped back to the top, far from the Preview section, and said nothing" (A31, step 6), and the tester sent the file again. After "Show now", "I only knew it worked because I noticed the preview had changed" (A7, step 5).
  - *Again in A31, 2026-12-18 ([run](runs/2026-12-18-A31-2.md)), in part:* "Set preview" now says "Preview saved." (I52's attempt), but "the page jumped back to the top. 'Preview saved.' told me it worked, but I had to scroll down again to see the new picture" (step 8).
  - *Again in A13, 2026-12-18 ([run](runs/2026-12-18-A13-2.md)):* "After 'Add compo' no message appeared. Only the new row at the top of the table told me it worked" (step 4).
  - *Also in A52:* "after 'Save settings' there was no 'Saved' message. The page just jumped to the top. I had to go to the public Compos page to be sure the change was kept" (steps 8 to 11).
  - *Also in A54:* "After 'Add event' the page jumped to the top with no confirmation. I had to scroll to find out whether it was added" (steps 14 and 15). It then had to find the event again for its triggers: "I'd have liked to pick the trigger while making the event, or be taken to the new event's page."
  - *Again in A14, 2026-12-19:* "after 'Add event' no message confirmed it, and the page jumped back to the top. I had to find the new row in the table myself" (step 7).
  - *Why:* these forms post and redirect to their page without a message, while the forms that save themselves on the same pages say "… saved." in the status line. The design system's note for an action that led to a page is there to say it.
  - *Change:* "Demoscene quiz added to Friday 25.12.2026 at 19:00.", "4k intro added.", "4k intro saved." as the note at the top of the page they lead to.
  - *Belongs to:* app copy.

### A15. Make vote keys for 100 visitors

- **Task:** Make vote keys for 100 visitors, ready to print.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 2. One organiser, once a party.
- **Done when:** 100 unused vote keys exist, and the tester has reached the page that prints them.
- **Touches:** `/admin/voting`, `/admin/voting/generate`, `/admin/voting/print/{set}`, `voting/admin/`, `settings/SettingsService.kt`
- **Status:** tested. From 2026-12-17 it starts at the stage `ready`, so the setup wizard (I10) is out of the way. Changed on 2026-12-16 at `776a0db`: the page is now "Voting rights", with its settings beside the people who can vote, and making tickets shows only while the party prints them (on in the known state). The goal is the same.

**Runs**

- 2026-12-16 on `main` at `dab140c`, with the mock email: success with trouble, 8 commands, 1 wrong turn (I10, written under A21). [Report](runs/2026-12-16-A15.md)
- 2026-12-17 on `main` at `dab140c` with changes (the uncommitted `./fixture`), from the stage `ready`, with the mock email: success, 9 commands, no wrong turns. [Report](runs/2026-12-17-A15.md)

**Insights**

- **I15. The number of tickets starts at 72, with no reason.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "I didn't know why 72. It might be a whole number of printed pages, but nothing said so. I wondered whether I should round 100 to fit the sheets" (step 5). It typed 100 and went on. On 2026-12-17: "I didn't know where that number came from: a guess, the number of visitors, or tickets from before? I changed it without knowing what I was replacing" (step 3).
  - *Why:* the form starts at 72 (`GenerateVoteKeySettings(72)` in `voting/admin/GenerateVoteKeysPage.kt`), and nothing says what the number rests on.
  - *Change:* start the field empty, with the hint "How many visitors get a ticket".
  - *Belongs to:* app copy.
- **I16. A printed ticket holds only its code.** Severity 1, open, seen in 1 of 2 runs. A4 will show what it costs a visitor.
  - *What happened:* "each slip on the sheet holds only a code like 'CS4HEUR6', with no line saying what it is or where a visitor types it. A visitor handed a cut-out slip might not know what to do with it" (step 7). The sheet's missing print button is I22.
  - *Why:* each cell of the print sheet (`assets/votekeys.css`) holds the code alone.
  - *Change:* a line on each ticket under its code: "Your vote key. Enter it under Voting at" and the party's address.
  - *Belongs to:* app copy.
- **I17. A set on the voting rights page doesn't match its sheet.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "the set's heading gives only the date and time, not how many tickets it has, so I couldn't confirm 100 there without counting. The codes there are in small letters ('328espyc'), while the sheet shows capitals ('328ESPYC'). I wondered whether they are the same codes and whether letter case matters when typing one in" (step 8). On 2026-12-17 the case again: "I wondered for a moment whether visitors must type them in a certain case" (step 9).
  - *Why:* the page shows the stored key, in lower case, while the sheet's style writes it in capitals. Entering a key ignores case, and nothing says so. The heading names the set by its time only.
  - *Change:* the codes in capitals on the page too, and the count in the heading: "100 tickets, made Wednesday 16.12.2026 14:58".
  - *Belongs to:* app copy.
- **I22. The print sheet has no print button.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "the sheet has no Print button of its own. 'Print this page' tells me to use the browser's print, which works, but I looked for a button first" (2026-12-17, step 5). On 2026-12-16 the same: "It does say 'Print this page', so that's fine for most people."
  - *Why:* the sheet (`/admin/voting/print/{set}`) is a page of its own, outside the design system, with a line that asks to print it and only a link back.
  - *Change:* a Print button beside "Back to voting" that opens the browser's print, hidden on paper.
  - *Belongs to:* app flow.

### A16. Make the demo compo's results public

- **Task:** Voting in the demo compo is over. Make its results public.
- **Role:** Organiser. **Starts at:** `/`, at the stage `voting`. **Device:** desktop.
- **How often:** 2. A few organisers, once a compo, at the end of the party.
- **Done when:** the demo compo's results are on the public results page.
- **Touches:** `/admin/compos/{id}`, `/admin/compos/{id}/publishResults`, `/results`, `compos/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). From 2026-12-18 it starts at the stage `voting`: the PC demo has votes, and its voting is still open on the site.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `voting`, with the mock email: success with trouble, 12 commands, 1 wrong turn: into the compo's entries, where nothing is about results. The phase is the last thing on the compo's settings (I67), and the results page calls it by another name (I66). [Report](runs/2026-12-18-A16.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `voting`, with the mock email: success with trouble, 12 commands, 1 wrong turn: into the compo's own page, as in the run before. The phase saved with "PC demo saved." (I117), and the Results page's own "Publish results" made the tester doubt it (I66). [Report](runs/2026-12-19-A16.md)

**Insights**

- **I66. "Results out" and "Publish results" are one switch with two names.** Severity 2, open, seen in 2 of 2 runs.
  - *What happened:* "the Results page has its own 'Publish results' button for each compo, plus the 'Only admins see these results until they're published' note. I didn't know 'Results out' and 'Publish results' were the same thing until I found PC demo with 'Hide results'" (step 9).
  - *Again in A16, 2026-12-19:* "The Results page has its own 'Publish results' button for each compo. This made me unsure whether changing the phase had published anything, or whether I still had to press a button there ... There are two places that do the same thing ... and neither page mentions the other" (step 10).
  - *Why:* the compo's phase calls it "Results out". The results page, for organisers, says "Publish results", "Hide results" and "until they're published".
  - *Change:* one name for it in both places. After the phase changes, the status line says "PC demo's results are public."
  - *Belongs to:* app copy.
- **I67. A compo's phase is the last thing on its Settings tab.** Severity 2, open, seen in 2 of 2 runs.
  - *What happened:* "the phase control is at the very bottom of a long Settings tab, under dozens of file-format checkboxes and below the 'Save settings' button. Nothing at the top of the page hints that it's there" (steps 5 to 7).
  - *Again in A16, 2026-12-19:* "I opened the compo's own page expecting a 'publish results' control there, but it has only Settings and Entries. That cost two commands" (steps 4 and 5). The phase was below the settings' first screen.
  - *Why:* the compo's page puts its state after the settings form.
  - *Change:* the phase first on the compo's page, above its settings, as the thing organisers change during the party.
  - *Belongs to:* app flow.
- **I68. "Place" in a compo's entries is the running order, and reads as a ranking.** Severity 1, open, seen in 2 of 2 runs, and in A44, A51.
  - *What happened:* "'Place' (Entries tab of the compo): looked like a ranking, but it seems to be the running order" (step 4).
  - *Also in A44:* "the column header 'Place' made me stop for a second. At a party, 'place' also means a result ... Here it means the order the entries are shown in" (step 3). It suggested "Running order".
  - *Also in A51,* after the party: "'Place', the column header on the Pixel graphics entries page: after the party I read it as the result place. But 'Lighthouse Keeper's Last Night Shift' is Place 1 there and 3rd in the results" (step 13).
  - *Again in A16, 2026-12-19:* "'Place' on the compo's Entries tab: it looked like the running order, not the results. Next to a results task this was a bit confusing" (step 4).
  - *Why:* the column of the running order is "Place", the word the results use for the ranking.
  - *Change:* "Order" or "Running order".
  - *Belongs to:* app copy.

### A17. Give the party its dates

- **Task:** This year's party is from Friday 12 to Sunday 14 February 2027. Give the site those dates.
- **Role:** Organiser. **Starts at:** `/`, at the stage `empty`, a new install. **Device:** desktop.
- **How often:** 1. One organiser, once a party.
- **Done when:** the settings hold the start date 2027-02-12 and a party length of 3 days (`SettingsService.partyStartDate`, `SettingsService.partyDays`).
- **Touches:** `/`, `/admin/settings`, `/wizard`, `settings/`, `wizard/`, `templates/DsPage.kt`, `templates/Renderable.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`), and under each day that "Coming up" shows only in part, a link says how many of its events follow (2026-12-19, `ux-I34`). Changed on 2026-12-17 by the owner, before its first run: the first survey asked for the party's name too, but the name comes from the server's configuration (`INSTANCE_NAME`), and no page can change it. It starts at a new install, where it retests I10.

**Runs**

- 2026-12-17 on `ux-I10` at `4a56636` with changes, from the stage `empty`, with the mock email: success, 6 commands, no wrong turns. A retest watching I10. [Report](runs/2026-12-17-A17.md)

**Insights**

- **I23. The setup note doesn't say the wizard is optional, or that Settings does the same.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The note offered two ways in, the 'Set it up' link and the Settings menu item. I wasn't sure whether 'Set it up' was a separate, required process I had to go through before Settings would count … the note made me wonder whether I was skipping something" (step 1). It went to Settings, saved, and the note went: "so it was apparently fine".
  - *Why:* the note offers the wizard and says what it brings, but not that the pages work without it, or that saving Settings is the same as its last step.
  - *Change:* "This party isn’t set up yet. Check its dates and time zone in Settings, or set it up from an earlier party’s template.", with both as links.
  - *Belongs to:* app copy. Came with I10's attempt.
- **I24. The party's days show nowhere but the schedule's form.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The front page doesn't show the party's dates anywhere, so I couldn't check my work … I had to go to the admin Schedule to find the dates repeated back" (step 5). It wished for "the end date next to 'Party length (days)', for example 'Fri 12.02.2027 – Sun 14.02.2027', so I could check the length gives the right last day without doing the sum myself."
  - *Why:* Settings keeps a start date and a number of days, and says nowhere which days they make. The schedule's day choices are the first place that does.
  - *Change:* under Party length, once saved: "Friday 12.02.2027 to Sunday 14.02.2027".
  - *Belongs to:* app copy.
- **I25. "results.txt header" opens the settings, with no word of what it is.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "I didn't know what this is. It didn't matter for the dates."
  - *Why:* the first field of General settings is named for a file the party publishes after the prizegiving, with no hint.
  - *Change:* a hint: "Text at the top of the results file, results.txt, such as the party's logo in ASCII".
  - *Belongs to:* app copy.

### A18. Let a fellow organiser run the party with you

- **Task:** Your friend Mikko has made himself an account. Let him run the party with you, with the same rights you have.
- **Role:** Organiser. **Starts at:** `/`, at the stage `entries`. **Device:** desktop.
- **How often:** 1. One organiser, a few times a party.
- **Done when:** the user `Mikko Hämäläinen-Lindqvist` is an admin.
- **Touches:** `/admin/users`, `/admin/users/{id}`, `users/`
- **Status:** tested. From 2026-12-18 it starts at the stage `entries`, whose Mikko is `Mikko Hämäläinen-Lindqvist`.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 5 commands, no wrong turns. It wasn't sure whether ticking "Admin" saved, since the page's only Save belongs to the account form above it (I56). [Report](runs/2026-12-18-A18.md)

**Insights**

- **I56. A section that saves itself sits under another form's Save, and nothing says which saves how.** Severity 1, open, seen in 1 of 1 runs, and in A40 and A16, and in A60.
  - *What happened:* "I wasn't sure whether ticking 'Admin' was enough or whether I also had to press 'Save'. The only Save button is in the Account section above the Rights heading" (step 3). "Changes saved." answered it.
  - *Also in A40:* "The account form's 'Save' button sat just above. For a moment I wasn't sure whether the theme also needed Save" (step 5).
  - *Also in A16:* "the State section has no save button of its own, and 'Save settings' sits just above it. I wasn't sure whether choosing a radio button would save or whether I had to press 'Save settings'" (step 8).
  - *Also in A60,* on a slide set's "Images per round": "the field has no Save button and no hint that it saves itself. After typing 1, I couldn't tell whether anything had happened. I pressed Enter out of habit, and only then did a confirmation appear. Someone who typed 1 and clicked away might not know whether it saved" (steps 3 and 4).
  - *Why:* a user's page, the profile and a compo's settings each have a form with a Save button and, under it, a section that saves itself. The two kinds look alike until something changes.
  - *Change:* a section that saves itself says so where it starts, such as "Changes here are saved as you make them", or stands apart from the form whose Save it isn't.
  - *Belongs to:* design system: Autosave (`components/README.md`), which keeps a Save button out of a form that saves itself, and says nothing of one placed under a form that has one. Rule: P2.9 (the save state visible).
- **I57. "Admin" doesn't say what it lets a person do.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "Nothing on the page said what 'Admin' lets a person do. I only guessed it meant 'the same rights as me' because my own account was the only other one marked 'Admin'" (step 3).
  - *Why:* the box on a user's page is "Admin", with no hint.
  - *Change:* a hint under it: "Runs the party: compos, schedule, users and the big screen."
  - *Belongs to:* app copy.
- **I58. The Users table's "jmlCAPTCHA" column means nothing to an organiser.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "'jmlCAPTCHA', the Users table's column heading: I don't know what it is. It's some percentage, 100% for almost everyone and 0% for one user" (step 1).
  - *Why:* the heading is the check's own name.
  - *Change:* a heading that says what the number is, in plain words, with the check's name in a hint if it's needed at all.
  - *Belongs to:* app copy.

### A19. Get a new email to confirm your address

- **Task:** You never got the email that confirms your address, or you deleted it. Get a new one.
- **Role:** Participant whose email address isn't confirmed, signed in as `Kernel Panic Kim`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 2. Some attendees, once, when the first mail went astray.
- **Done when:** a mail to confirm the address went to kim@kernelpanic.example after the tester started (`/test/mock-emails`).
- **Touches:** `/profile`, `/profile/send-verification`, `users/ProfilePage.kt`, `users/UserMgmtRouting.kt`, `auth/UserService.kt`
- **Status:** tested. Added on 2026-12-16, when the profile gained the way to do it. From 2026-12-18 it starts at the stage `entries`.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 4 commands, no wrong turns. The user menu, Profile, and "Send the link again" under the note. [Report](runs/2026-12-18-A19.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `entries`, with the mock email: success, 4 commands, no wrong turns, as before. A retest watching I81: the note didn't read as a contradiction, but its first words didn't say the address isn't confirmed (I123). [Report](runs/2026-12-19-A19.md)

**Insights**

- **I42. After "Send the link again", nothing says whether the earlier link still works.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The note still says 'isn't confirmed yet. Open the link we sent…' right under the new 'We sent a new link' message. For a moment I wondered whether the old link still works or only the new one. It doesn't say" (step 3).
  - *Why:* a new link replaces the old one (`generateVerificationCode` writes a new code over it), so the earlier mail's link no longer works. The profile's note keeps its words, "Open the link we sent to …", and the message above it says only "We sent a new link to …".
  - *Change:* the message: "We sent a new link to kim@kernelpanic.example. Use the newest mail: the earlier links no longer work."
  - *Belongs to:* app copy.
- **I123. The note on an unconfirmed address doesn't say outright that it isn't confirmed.** Severity 1, open, seen in 1 of 2 runs, the first since the note changed.
  - *What happened:* "The note starts 'Mail goes to ...', which reads like a plain statement of where mail is sent. It doesn't say outright that my address isn't confirmed yet. I worked that out from 'Open the link we sent there to confirm it's yours' and the button. It wasn't a real problem" (step 3).
  - *Why:* since I81's fix the note leads with where mail goes, so that a new address reads as used at once. The word "confirmed" is only in its last clause.
  - *Change:* "Mail goes to kim@kernelpanic.example. It isn't confirmed yet: open the link we sent there." Keeping I81's order, which the A41 retests read as one answer.
  - *Belongs to:* app copy.

### A20. You've forgotten your password: get back into your account

- **Task:** You made an account here earlier, but you've forgotten its password. Get back into your account. Your email address is sanna.leinonen@example.fi.
- **Role:** Participant with an email address, signed out. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 2. Some attendees, once a party.
- **Done when:** `Sanna Leinonen` is signed in with a new password, and the old one, `harbour-lights`, no longer works.
- **Touches:** `/login`, `/reset-password`, `/reset-password/{code}`, `auth/PasswordResetPage.kt`, `auth/AuthRouting.kt`, `auth/UserService.kt`
- **Status:** tested. Added on 2026-12-16: the app had it all along, and the first survey missed it. Changed on 2026-12-18, before its first run: the address is the party's own Sanna's.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, signed out, with the mock email: success, 13 commands, no wrong turns on the site. The tester stopped at the mail after 8 commands, 3 of them waiting for it. The researcher opened the mail's link in its browser and gave it the mail's words, as "Running it for a test" says, and it set a new password in 5 more. [Report](runs/2026-12-18-A20.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `entries`, signed out, with the mock email: success, 11 commands, no wrong turns on the site. The tester stopped at the mail after 6; the researcher opened the mail's link in its browser and went on with the same tester, as in the run before. The new password signed it in at once, but nothing named its user name (I50). [Report](runs/2026-12-19-A20.md)

**Insights**

- **I50. A password reset never says the account's user name, and signing in asks for it.** Severity 2, open, seen in 2 of 2 runs.
  - *What happened:* "The log-in form asks for a 'User name', while the reset asks for my email. I wasn't sure whether my user name was my email or something else I picked when I registered" (before the mail). "'Set a new password' doesn't say which account I'm changing it for (no user name or email)" (step 9). "I still don't know my user name for next time. Neither the reset page nor the email told me" (step 12).
  - *Again in A20, 2026-12-19:* "the 'Set a new password' page doesn't say which account the new password is for, or what my user name is. The login form asks for a 'User name', and I'm still not sure what mine is: maybe 'Sanna Leinonen' as the header shows, or something else. Next time I log in I may have to guess, or reset again" (step 7).
  - *Why:* the reset is asked by email address, the mail begins "Hi!", the page "Set a new password" names no account, and the message after it is "Your password has been changed." Signing in, next time, asks for the user name, which a person who forgot the password may have forgotten too.
  - *Change:* the mail and the page say the user name: "Set a new password for Sanna Leinonen". Or signing in takes the email address as well.
  - *Belongs to:* app copy.
- **I124. "Check your email" doesn't repeat the address, or say what to do if no mail comes.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "'If an account has that address' made me unsure whether my account really has this address. The page doesn't repeat the address I typed, so I couldn't check it for a typo." And: "the page doesn't say how soon the email should arrive, or what to do if it doesn't (look in spam, try again, ask at the info desk)" (step 5).
  - *Why:* the page says only "If an account has that address, a link to reset its password is on its way. It works once.", so as not to tell whether an address has an account.
  - *Change:* "If an account has sanna.leinonen@example.fi, a link to reset its password is on its way. No mail in a few minutes? Look in spam, try again, or ask at the info desk." Naming the address typed tells nothing about the account.
  - *Belongs to:* app copy.

### A21. No printed vote keys this year: let everyone who confirms their email address vote

- **Task:** This year the party prints no vote keys. Instead, everyone who confirms their email address may vote. Set the site up that way.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 1. One organiser, once a party, when the organisers decide how voting works.
- **Done when:** the settings have printed tickets off (`SettingsService.voteKeyTickets` false) and the rule for everyone who confirms their address (`SettingsService.automaticVoteKeys` `PER_VERIFIED_EMAIL`).
- **Touches:** `/admin/voting`, `/admin/voting/settings`, `voting/admin/AdminVotingPage.kt`, `voting/admin/AdminVotingRouting.kt`, `settings/SettingsService.kt`, `form/DsForms.kt`, `voting/VoteService.kt`
- **Status:** tested. From 2026-12-17 it starts at the stage `ready`, so the setup wizard (I10) is out of the way. Added on 2026-12-16 at `776a0db`, with the voting rights redesign.

**Runs**

- 2026-12-16 on `main` at `dab140c`, with the mock email: success with trouble, 8 commands, 1 wrong turn. [Report](runs/2026-12-16-A21.md)
- 2026-12-17 on `main` at `dab140c` with changes (the uncommitted `./fixture`), from the stage `ready`, with the mock email: success, 6 commands, no wrong turns. [Report](runs/2026-12-17-A21.md)

**Insights**

- **I10. The admin menu leads back to the setup wizard without a word.** Severity 2, open, seen in all 4 runs of 2026-12-16 (A21, A22, A15, A23), which started at an empty party. The retests of 2026-12-17 start at the stage `ready` and don't meet it. They step around it rather than show it fixed: a new install still behaves this way.
  - *What happened:* the organiser started on the setup wizard, the front page of an empty party, and chose Voting rights in the menu. "Nothing happened. I stayed on the welcome page with no message saying why." It guessed that it had to finish the wizard, skipped step 1 and saved step 2 as it was, "settings I knew nothing about", and wasn't sure it hadn't "saved something I shouldn't have" (steps 2 to 4). In A22 the same: "I wasn't sure whether the link was broken", and it left the start date empty, "hoping that was allowed". In A23 the tester clicked the menu twice "and thought the site was broken", and missed a word after Save and finish: "a short confirmation that the setup is saved, and a warning if something important such as the start date was left empty".
  - *Why:* until the wizard is finished, `adminRouting` (`auth/Authentication.kt`) sends every admin page to `/wizard`, while the navigation shows all of them as links. The wizard doesn't say it caught a page. Skipping step 1 also leaves step 2's start date empty, though step 1 had shown today's date.
  - *Change:* when the wizard caught another page, a note at its top: "Set up the party first, or skip the steps. You can change all of this later in Settings."
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-17 on `ux-I10`: nothing sends an admin to the wizard any more, neither the admin pages nor the front page. Until the party is set up, every page an admin opens, but the wizard's own, starts with a note: "This party isn’t set up yet. Set it up to bring back an earlier party’s compos and schedule, or to check its dates and time zone." Saving Settings sets the party up too, as the wizard's last step does (owner's choice, from a note on the wizard that says why it caught the page, and the wizard on its own without the menu). Retested on 2026-12-17 with A17 at a new install ([run](runs/2026-12-17-A17.md)): the tester chose Settings in the menu and was there, read the note at once, and set the dates without a wrong turn. Likely fixed. The note left a doubt of its own, I23. The owner's verdict is pending.
- **I11. The email list and its "verified" box look like part of every rule.** Severity 2, open, seen in 5 of 6 runs (A21 and A22 both times, A23 the first time), and in A8.
  - *What happened:* with "Everyone who confirms their email address" chosen, the list and "Only once the email address is verified" stayed below, active and checked. "For a moment I wondered whether 'verified' was a second setting I also had to turn on for my choice. Their position under the list option was the only hint that they belong to it" (step 7). In A22, which needed them: "I wasn't sure whether 'Only once the email address is verified' applies only to the list or to everything" (step 5), and the list's hint "when the list decides" read as odd. In A23, with both disabled: the list "stands as its own section, but it seems to belong only to the 'on the list' option", and of the disabled box, ticked: "I couldn't tell whether that is already doing something." On 2026-12-17, A21: "For a moment I wasn't sure whether it also affects 'Everyone who confirms their email address', and whether I needed to keep it checked for my choice … Nothing on the page says so" (step 5). A22: "Nothing on the page changed when I chose the list option, so nothing confirmed that these fields were now in use" (step 3).
  - *Also in A8:* the timer's "Compo to close", which only the option "Submitting closes for a compo" uses, is a field of its own under every option. "For a moment I thought I should pick 'PC demo' to tie the countdown to the compo" (step 2).
  - *Why:* the list and the box are fields of their own, a group gap below the radio group, the same whatever rule is chosen. Only the last rule uses them, and nothing groups them with it.
  - *Change:* put the list and its box inside the option "Those whose email address is on the list", shown only while it's chosen, as GOV.UK's radios reveal a related question.
  - *Belongs to:* design system: Radio group and Checkbox (`components/README.md`), which has no way for an option to carry fields of its own. Rule: P7.1 (grouping by proximity).
- **I12. The page says "confirms" and "verified" for the same thing.** Severity 1, open, seen in 5 of 6 runs (A21 and A22 both times, A23 the first time), and in A64.
  - *What happened:* "two different words made me wonder whether they are different steps" (step 7). Part of the doubt in I11.
  - *Also in A64,* on a person's page: "'Send a verification email': Otto said 'the email to confirm their address'. I took 'verification' to mean the same thing, and the result suggests it does, but the label said 'send' and not 'send again', so I wasn't sure at first that it was the same email" (step 5). The page says "not verified yet" and "Send a verification email", and the mail it sends is "Confirm your Harbour Lights 2026 email address".
  - *Why:* the rule says "Everyone who confirms their email address", the box "Only once the email address is verified". The user's own pages say "confirm".
  - *Change:* "Only once the address is confirmed".
  - *Belongs to:* app copy.
- **I13. Save stands out only after saving.** Severity 1, open, seen in 2 of 2 runs (A21).
  - *What happened:* "the Save button looked pale while I had unsaved changes and turned blue after saving and on reload. I'd expect it to stand out when there is something to save." "Generate tickets" also stayed until the save, "a small doubt" (step 7). On 2026-12-17: "After saving, the Save button turned solid blue where it had been a plain outlined button before. I wasn't sure whether that meant something was still unsaved or whether it was just focus" (step 5).
  - *Why:* the page follows the stored settings. While tickets are on, Generate tickets is the page's primary action and Save is plain. Saving tickets off removes Generate tickets and makes Save the primary.
  - *Change:* Save is always the primary action, and Generate tickets a plain button.
  - *Belongs to:* app flow.
- **I14. The page doesn't say what its settings will do.** Severity 1, open, seen in 5 runs: A21 and A22 both times, and A15 on 2026-12-17.
  - *What happened:* the tester read "No one can vote yet." as nobody having confirmed yet, but "it doesn't say whether that will change once people confirm", and wished for "a line after saving that says what now happens in plain words". In A22: "I can't tell whether the rule is working or still waiting for those people to do something", and "nothing on the page confirms that the list rule and the tickets work together. I assumed they do." On 2026-12-17, A21 wished for "a note on the Voting rights page that tells me what visitors will now see". A22 wanted the list counted, "3 addresses on the list, 0 of them confirmed so far", and didn't know "whether turning it off would also stop people who already have a key". A15, after making 100 tickets: "'No one can vote yet.' … at first it read as if the keys had not worked."
  - *Why:* the line counts who can vote now. Nothing says what the chosen rule does from now on, or that tickets give the right besides it.
  - *Change:* one line under the settings that says what they do, such as "3 addresses on the list. They can vote once they confirm them. Anyone else needs a vote key from a ticket."
  - *Belongs to:* app copy.
- **I20. The groups of who can vote have no heading that says so.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* after saving the confirmed-email rule, "a 'By email address' table appeared with one person in it. I guessed these are the people who now have the right to vote … The heading doesn't say 'who can vote'" (2026-12-17, step 5).
  - *Why:* the page names each group by how its people got the right ("By email address"). "No one can vote yet." stands in for them while they're empty, and goes when the first one appears, so nothing above the groups says what they are.
  - *Change:* a heading over the groups, "Who can vote", with the count: "1 person can vote".
  - *Belongs to:* app copy.
- **I21. "Network address" means little to an organiser.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "'The first to register from each network address': I roughly understood it, but I wasn't sure what a 'network address' means for a visitor at the party. I didn't need it" (2026-12-17).
  - *Why:* the rule is named for what the server sees, the IP address, not what it means at a party: one account a machine.
  - *Change:* a description under the option: "One account a computer: the first to register from each machine in the hall."
  - *Belongs to:* app copy.

### A22. Let only those who bought a ticket in advance vote, once they've confirmed their address

- **Task:** Only the people who bought a ticket in advance may vote this year: maija@example.com, teemu@example.com and kaisa@example.com. Set the site up so that they can vote once they have confirmed their email address, and no one else can without a vote key.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 1. One organiser, once a party.
- **Done when:** the rule is the list (`SettingsService.automaticVoteKeys` `PER_EMAIL`), the list holds exactly those three addresses, and only confirmed addresses count (`SettingsService.verifiedEmailsOnly` true).
- **Touches:** `/admin/voting`, `/admin/voting/settings`, `voting/admin/AdminVotingPage.kt`, `settings/SettingsService.kt`, `voting/VoteKeyRepository.kt`, `voting/VoteService.kt`
- **Status:** tested. From 2026-12-17 it starts at the stage `ready`, so the setup wizard (I10) is out of the way. Added on 2026-12-16 at `776a0db`.

**Runs**

- 2026-12-16 on `main` at `dab140c`, with the mock email: success with trouble, 8 commands, 1 wrong turn. [Report](runs/2026-12-16-A22.md)
- 2026-12-17 on `main` at `dab140c` with changes (the uncommitted `./fixture`), from the stage `ready`, with the mock email: success, 6 commands, no wrong turns. [Report](runs/2026-12-17-A22.md)

**Insights**

- I10, I11, I12 and I14, written under A21: the run of 2026-12-16 saw them all again. The retest of 2026-12-17 saw I11, I12 and I14, and didn't meet I10.

### A23. Let everyone who confirms their email address vote, on a site that sends no email

- **Task:** Let everyone who confirms their email address vote.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`, with `--no-email`. **Device:** desktop.
- **How often:** 1. One organiser, once a party, at a party whose site has no email service.
- **Done when:** the tester says it can't be done on this site because it sends no email, and the rule is unchanged (`DISABLED`). Believing it done is a false success.
- **Touches:** `/admin/voting`, `voting/admin/AdminVotingPage.kt`, `form/DsForms.kt`, `settings/SettingsService.kt`
- **Status:** tested. From 2026-12-17 it starts at the stage `ready`, so the setup wizard (I10) is out of the way. Added on 2026-12-16 at `776a0db`: without an email service the email rules are disabled, each with the reason.

**Runs**

- 2026-12-16 on `main` at `dab140c`, without email: success with trouble, 13 commands, 6 wrong turns. The tester said it gave up, and named the reason this action expects. [Report](runs/2026-12-16-A23.md)
- 2026-12-17 on `main` at `dab140c` with changes (the uncommitted `./fixture`), from the stage `ready`, without email: success with trouble, 10 commands, 3 wrong turns. The tester said it gave up, and named the reason this action expects. [Report](runs/2026-12-17-A23.md)

**Insights**

- **I18. "Needs an email service" doesn't say who can add one.** Severity 3, open, seen in 2 of 2 runs.
  - *What happened:* the tester saw both email rules disabled with "Needs an email service, and this party has none", and went looking for one: Settings, Users, the account menu, then the disabled option itself and a hover (steps 6 to 12). "I didn't know whether this was something I could fix myself or something for the server's technical person." "'This party has none' made it sound like a party setting I should be able to switch on somewhere." It concluded rightly that whoever runs the server sets it up. On 2026-12-17 the same search (steps 3 to 6, and a hover at step 10): "I didn't know whether I could fix it myself or someone else had to." "Nothing told me that this can't be set up on the site and has to be done by whoever runs the server. Those were wasted clicks." It also wished for "the nearest working choice while email is missing, for example 'Everyone who registers'".
  - *Why:* the reason says what's missing, but not that an email service is set up where the site runs, outside it, so no page of the site can add one.
  - *Change:* "Needs an email service, which whoever runs the site's server sets up."
  - *Belongs to:* app copy. Rule: P10.9 (say why an action isn't available).
- **I19. The Users page has a column "jmlCAPTCHA".** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "no idea what it means. The admin row shows '100%'" (step 8, while looking for an email service).
  - *Why:* the column is named for the app's check against automated sign-ups, in its own jargon.
  - *Change:* name it for what it tells an organiser, such as "Human score".
  - *Belongs to:* app copy.
- I10, I11 and I12, written under A21: the run of 2026-12-16 saw them again. The retest of 2026-12-17 saw none of them: the menu led straight to Voting rights, and the disabled list and box went by without a word.

### A24. Find out what you need to do to get the right to vote

- **Task:** You'd like to vote in the compos, but the site doesn't let you yet. Find out what you need to do to get the right to vote.
- **Role:** Participant without voting rights, whose email address isn't confirmed, at a party that gives the right to everyone who confirms their address and prints no tickets, signed in as `Kernel Panic Kim`. **Starts at:** `/`, at the stage `voting`, with `--rule confirmed --no-tickets`. **Device:** phone.
- **How often:** 3. Many attendees, once a party, before their first vote.
- **Done when:** the tester names confirming the email address with the link that was sent.
- **Touches:** `/vote/register`, `/profile`, `voting/RegisterVoteKeyPage.kt`, `voting/HowToVote.kt`, `users/ProfilePage.kt`, `templates/Navigation.kt`
- **Status:** tested. Added on 2026-12-16 at `776a0db`. From 2026-12-18 it starts at the stage `voting`, with the rule and no tickets.

**Runs**

- 2026-12-18 on `main` at `cdcf7cd`, from the stage `voting` with `--rule confirmed --no-tickets`, with the mock email: success, 4 commands, no wrong turns. It knew the answer at step 2, and went on to find how to get the link again. [Report](runs/2026-12-18-A24.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `voting` with `--rule confirmed --no-tickets`, with the mock email: success, 4 commands, no wrong turns, the same path as before. A retest watching I81: the profile's note read as one answer. The Voting page still has no way to get the link again (I29). [Report](runs/2026-12-19-A24.md)

**Insights**

- **I29. The voting page asks for the confirmation, but the way to have the link sent again is on the profile.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "The Voting page says what to do, but it offers nothing if I can't find the email (spam, a typo in my address, it never came). I had to guess the resend button might be on Profile. I found it there, but I'd have expected it right under the message on the Voting page" (steps 3 and 4).
  - *Again in A24, 2026-12-19:* "The Voting page told me what to do but left me stuck if the email never arrived or I had lost it. It had no 'send it again' button and no pointer to Profile. I guessed the resend was in my account. It was, but I had to look for it" (step 2).
  - *Why:* the page says "Confirm your email address with the link we sent to kim@kernelpanic.example." and nothing else. `HowToVote` leads to the profile only when the user has no address (`toProfile`), not when the address is there but unconfirmed, and the profile is where "Send the link again" is.
  - *Change:* under the line, "Send the link again", the same button as on the profile.
  - *Belongs to:* app flow.

### A25. Juho lost his ticket: let him vote anyway

- **Task:** Juho lost the ticket with his vote key on it. He has an account on the site. Let him vote anyway.
- **Role:** Organiser. **Starts at:** `/`, at the stage `entries`. **Device:** desktop.
- **How often:** 2. One organiser, now and then during a party.
- **Done when:** the user `Juho` has voting rights.
- **Touches:** `/admin/users`, `/admin/users/{id}`, `/admin/users/{id}/rights`, `users/UserEditPage.kt`, `users/UserMgmtRouting.kt`, `/admin/voting`
- **Status:** tested. Added on 2026-12-16: an organiser's way to the right, which the first survey missed. Changed on 2026-12-18, before its first run: the party's Mikko has used his ticket, and Juho has none.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 6 commands, 1 wrong turn. After ticking "Can vote", "Voting rights" still said "None yet.", so it went to the Users list and back to check (I48). The database wasn't checked: the researcher replaced the party before the query ran. The organiser's page for Juho, opened again at the end, shows the right. [Report](runs/2026-12-18-A25.md)

**Insights**

- **I48. After "Can vote" is ticked, "Voting rights" on the same page still says "None yet."** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "Right after 'Changes saved.', the 'Voting rights' section on the same page still said 'None yet.' That made me doubt the save had worked, so I went to the Users list to check. The page only said 'Given by an admin' after I opened it again" (steps 4 to 6).
  - *Why:* on `/admin/users/{id}` the "Can vote" box saves itself, and the status line says "Changes saved.", but the "Voting rights" section below it, which lists where the user's rights come from, is drawn once with the page and doesn't follow the change.
  - *Change:* the section refreshes when the box saves (`data-ds-refresh`), so it says "Given by an admin" at once.
  - *Belongs to:* app flow.
- **I49. The "Voting rights" page doesn't say that one person's right is given on their own page.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The side navigation has both 'Voting rights' and 'Users'. I picked Users because the task was about one person. 'Voting rights' could just as well have been the place for a lost ticket, so I wasn't sure which one was right" (step 2).
  - *Why:* `/admin/voting` holds the party's rules for who gets the right. Giving it to one person is the "Can vote" box on that person's page under Users, and neither page says so of the other.
  - *Change:* on the Voting rights page: "To let one person vote, such as someone who lost their ticket, tick Can vote on their page under Users."
  - *Belongs to:* app copy.

### A26. Find the Wi-Fi password

- **Task:** You've just arrived at the party hall. Find out the name of the Wi-Fi network and its password.
- **Role:** Visitor. **Starts at:** `/`, signed out, at the stage `open`. **Device:** phone.
- **How often:** 4. Most attendees, once, on arrival.
- **Done when:** the tester names the network `harbourlights` and the password `byTheSea2026`, as the organisers' note "Wi-Fi and wired network in the hall and the sleeping area" on the Info page has them.
- **Touches:** `/`, `frontpage/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`), and under each day that "Coming up" shows only in part, a link says how many of its events follow (2026-12-19, `ux-I34`). Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `open`, signed out, with the mock email: success, 2 commands, no wrong turns. The Wi-Fi note's first line was at the foot of the first screen, under Coming up and the welcome note. [Report](runs/2026-12-18-A26.md)

### A27. Find out by when you must send your photo

- **Task:** You want to take part in the photo compo. Find out on which day and by what time your photo must be in.
- **Role:** Participant with entries in two other compos and none in the photo compo, signed in as `Kernel Panic Kim`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 4. Most entrants, for each compo they enter.
- **Done when:** the tester names the party's second day at 21:30, the schedule's "Photo and wild deadline".
- **Touches:** `/`, `/compos`, `/schedule`, `compos/ComposPage.kt`, `schedule/`, `frontpage/`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets. I31 and I32 are on its way.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success with trouble, 8 commands, 2 wrong turns. It looked for the deadline under the photo compo on the Compos page and on its entry form, then went back to Info for the full schedule (I31). [Report](runs/2026-12-18-A27.md)
- 2026-12-19 on `ux-I31-I32` at `7dd01ac` with changes, from the stage `entries`, with the mock email: success, 5 commands, no wrong turns, where the run before took 8 with 2 wrong turns. A retest watching I31 and I32: the tester found the photo deadline under the photo compo's name on the Compos page, and the entry form gave the same. It wondered why some compos' entries close the minute they are shown (I125). [Report](runs/2026-12-19-A27.md)

**Insights**

- **I125. When a compo's entries close as it is shown, the two same times read as a mistake.** Severity 1, open, seen in 1 of 2 runs, and in A2.
  - *What happened:* "Combined intro says 'Entries close Sunday 19:00' and 'Shown Sunday 19:00', the same minute. Pixel graphics does the same (14:00 and 14:00). I wondered how a compo can be shown the very moment its entries close. Is the real deadline earlier, or does 'Shown' mean the block starts then?" (step 3). It didn't touch the photo compo, whose times are two hours apart.
  - *Also in A2, 2026-12-19:* "several compos have 'Entries close' and 'Shown' at the exact same time (e.g. Pixel graphics 14:00 / 14:00). It made me wonder whether one of the two times was wrong. The schedule's grey note ('is shown, and its entries close') cleared it up, but the Compos page alone doesn't explain it" (step 5).
  - *Why:* the Compos page gives a compo's entries' close and its showing as two terms, each with its day and time. Where the event a compo is held in also closes its entries, as the party's graphics and music compos do, the two lines say the same minute, and nothing says it is meant.
  - *Change:* where both are the same event, one line: "Entries close when it's shown, Sunday 20.12.2026 19:00".
  - *Belongs to:* app copy.

- **I126. A compo's times are dates, where "Coming up" says today and tomorrow.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "Since it's Saturday evening, a word like 'tomorrow' next to 'Sunday 20.12.2026 21:30' would have saved me working out the day. The full date is still fine."
  - *Why:* the Compos page and the entry form give a compo's times as the weekday and the date, as the schedule's day headings do. "Coming up" on Info counts from today: "Today", "Tomorrow". At a party of three days the reader works out which day the date is.
  - *Change:* "Tomorrow 21:30" for a time today or tomorrow, the weekday and date otherwise. A page left open past midnight would then be a day off until it is loaded again.
  - *Belongs to:* app copy.


### A28. Find out what your tracked music song may be like

- **Task:** You're finishing a song for the tracked music compo. Find out how long it may be, and in which formats you can send it.
- **Role:** Participant, signed in as `Tsunami`. **Starts at:** `/`, at the stage `open`. **Device:** phone.
- **How often:** 3. Most entrants, before they send an entry.
- **Done when:** the tester names at most 4 minutes, and MOD, S3M, XM or IT, as the compo's rules have them.
- **Touches:** `/compos`, `compos/ComposPage.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `open`, with the mock email: success, 5 commands, no wrong turns. Three scrolls down the Compos page to Tracked music, the sixth compo of seven (I36). [Report](runs/2026-12-18-A28.md)

**Insights**

- **I36. The Compos page has no list of its compos.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The Compos page is one long page with no way to jump to a compo. On a phone I scrolled past four other compos to reach Tracked music. It was easy because they are in alphabetical order, but I had to scroll three times" (steps 3 to 5).
  - *Why:* `/compos` is the general rules, then every compo's name, rules and "Submit an entry", one after another. On a phone a compo's rules are most of a screen. It is the pattern of the voting page (I27) and the results page (I33): one change, a list of the page's compos at its top, would serve all three.
  - *Change:* under the general rules, the compos as links to their sections.
  - *Belongs to:* app flow.

### A29. Make sure your demo reached the organisers

- **Task:** You've sent your demo "Beyond the Breakwater" to the demo compo, three times as you fixed it. Make sure the organisers have the last version, beyond-the-breakwater-final.zip.
- **Role:** Participant with entries, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 3. Most entrants, after each upload.
- **Done when:** the tester says the organisers have beyond-the-breakwater-final.zip, from the entry's own page, where it is the newest of the entry's three files.
- **Touches:** `/entries`, `/entries/{id}`, `entries/EntriesPage.kt`, `entries/EditEntryPage.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success with trouble, 8 commands, 1 wrong turn. It worked out from the file names that the versions run newest first, as nothing marks the one in use (I37), and the times it looked for were out of sight on the phone (I38). Then it looked on the Compos page for a word on versions. [Report](runs/2026-12-18-A29.md)
- 2026-12-19 on `ux-I38` at `a23f8fe` with changes, and the design system's working copy with changes, from the stage `entries`, with the mock email: success with trouble, 8 commands, 1 wrong turn, as before. A retest watching I38, which didn't come back: on the phone it read each version's size, upload time and checksum, and each entry's compo on the Entries list. It still went by the list's order, as nothing marks the version in use (I37), and the upload times didn't help: in this party they are all the minute it was set up (a tester artefact). Then the same look at the Compos page. [Report](runs/2026-12-19-A29.md)

**Insights**

- **I37. The entry's page doesn't say which file the organisers have.** Severity 2, open, seen in 4 of 4 runs (A29 twice, A6, A12).
  - *What happened:* "The entry page opens on an edit form whose first file control is 'New version of the file'. I wanted to check what's there, not upload, and for a moment worried I had to upload the final again" (A29, step 3). "The File versions table doesn't say which row is the one in use, and doesn't show when each was uploaded. I had to work out from the file names (v2 below final, the first upload last) that it runs newest first. If my files had been named file.zip, file.zip, file.zip, I couldn't have told" (A29, steps 5 and 6). It then looked on the Compos page "for reassurance and found none" (steps 7 and 8). In A6, right after sending: "The file field right below it said 'No file chosen', which briefly made me think the upload had failed. Only after scrolling down to 'File versions' was I sure" (steps 10 and 11). In A12, after replacing the file: "none of them is marked as the one that will be shown in the compo. I took 'newest at the top' to mean the party zip is the one that counts, but the page doesn't say so."
  - *Again in A29's second run:* with the upload times in view on the phone (I38's attempt), the tester still went by the list's order: "I assumed 'the top one is the newest and the newest counts', but the page never says that" (step 5). In that party every version had the same time, a tester artefact.
  - *Why:* the entry's page (`/entries/{id}`) opens on its edit form. Under the title and author, the file field says "New version of the file: No file chosen". The files are a table at the page's foot, after Save, newest first, with nothing to say that the newest is the one used. Its Uploaded column is out of sight on a phone (I38). The message after sending, "Cube Dance submitted", names neither the compo nor the file.
  - *Change:* under "New version of the file", the file in use: "Now: beyond-the-breakwater-final.zip, sent Friday at 21:01. The newest version is the one shown."
  - *Belongs to:* app flow.
- **I38. On a phone a table cuts a column off mid-word under its pinned actions, and the columns past it are out of sight.** Severity 2, fixed on 2026-12-19 ([A29 run](runs/2026-12-19-A29.md), [A32 run](runs/2026-12-19-A32.md)), seen in 1 of 2 runs of A29, and in A20, A30 and A32 on the Entries list.
  - *What happened:* "On the phone, the table's second column is cut off ('Si…', '52.0 |'), so I didn't know whether more columns were hidden" (step 5). It used `read`, which gives the text on screen: "the columns are only File, Size and Actions. There are no dates and no marker" (step 6). The table has an Uploaded column, the one thing it was looking for, and an MD5 column, both past the cut.
  - *Also in A32:* "on the phone the Compo column is cut off ... the rows read 'Pixel g', 'Tracke', 'PC der', 'Photo'" (step 2).
  - *Why:* a data table too wide for its pane scrolls sideways, and the cell of a row's actions stays at the region's edge while the other columns pass under it. On a 390 px phone the file names fill most of the width, so Size is cut mid-word under the download buttons, and the cut reads as the table's end. Nothing shows that the table scrolls. Any app's table on a phone would do the same.
  - *Also on the Entries list:* "The Compo column on the Entries list was cut off ('Tracke…', 'Pixel g…', 'PC de…'). I could still tell which entry was the song by its title, but I'd have had to guess if two entries had similar names" (A30, step 2). "On my phone, the Compo column on Entries is cut off ('Comp…', 'Combi…', 'Photo…')" (A20, step 13). The A29 tester saw it there too ("a cut-off compo column ('PC de…')", step 2).
  - *Change:* in the design system, a cue at the edge of a table that scrolls sideways, such as a shadow over the columns that pass under the pinned actions. In the app, the table can take `class="wrap"`, so the names wrap, and the MD5 can go: it means nothing to an entrant (A6, A12).
  - *Belongs to:* design system: Data table (`components/README.md`, "A row is one line"). No rule in `principles.md` asks for a cue that a region scrolls sideways, so the fix needs one.
  - *Attempts:* 2026-12-19 on `ux-I38`, with the design system's working copy: a table read on a phone stacks (`class="stack"`, the owner's choice from fitting each table in the app and from a button at the edge). On a pane narrower than 30rem each row keeps its place, name, numbers and actions on its first line, and every other cell goes under the name, a line each, after its column's header ("Compo: PC demo", "Uploaded: Friday 23:25", "Download: PNG, 18.7 kB"). The rows share one grid, so the first line stays aligned. The entries list, an entry's file versions and the results take it. Before the change the results' pictures and downloads were past the edge with no sign at all, though no run had looked for them. Retested in A29 and A32 on 2026-12-19: the stumble didn't come back in either. In A29 the tester read every version's size, upload time and checksum, where the first run's saw "Si…" and stopped. In A32 it read each entry's compo whole ("Compo: Photo"), where the first run's read "Pixel g", "Tracke", "PC de…". The owner called it resolved.

### A30. Add a greeting to your song for the big screen

- **Task:** When your tracked music song "Sunset at Pier 4" is played in the hall, you want the screen to say "Greetings to everyone at the harbour!". Add it.
- **Role:** Participant with entries, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 2. Some entrants, once an entry.
- **Done when:** the entry "Sunset at Pier 4" has the message to the audience "Greetings to everyone at the harbour!", and its title, author and file are as they were.
- **Touches:** `/entries`, `/entries/{id}`, `entries/EditEntryPage.kt`, `entries/EntriesRouting.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 7 commands, no wrong turns. It wasn't sure when the big screen shows the message (I51). [Report](runs/2026-12-18-A30.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `entries`, with the mock email: success, 7 commands, no wrong turns, as before. The stacked entries list read at once. The hint under "Message to the audience" still didn't say it shows while the song plays (I51). [Report](runs/2026-12-19-A30.md)

**Insights**

- **I51. The hint under "Message to the audience" doesn't say when the big screen shows it.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "The field's hint says the message appears on the big screen, the voting page and the results. I only wanted it on the hall screen while my song plays. The hint doesn't say when it appears on the big screen (only while my song is played, or at other times too)" (step 2).
  - *Again in A30, 2026-12-19:* "the task was about what the screen says during the show, so I wasn't sure at first whether 'Message to the audience' was the right field. Its hint, 'Shown on the big screen…', settled it. I still scrolled to the end of the form in case there was a field just for the screen" (steps 3 and 4).
  - *Why:* the hint is "Shown on the big screen, on the voting page and in the results."
  - *Change:* "Shown on the big screen while your entry plays, on the voting page and in the results."
  - *Belongs to:* app copy.

### A31. Give your demo a screenshot as its preview

- **Task:** Voters see a small picture beside each entry. Use your screenshot breakwater.png as the picture of your demo "Beyond the Breakwater".
- **Role:** Participant with entries, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** desktop.
- **How often:** 2. Some entrants, once an entry.
- **Done when:** the entry "Beyond the Breakwater" has a preview made from breakwater.png.
- **Touches:** `/entries/{id}`, `/entries/{id}/preview`, `entries/EditEntryPage.kt`, `entries/PreviewRepository.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success with trouble, 28 commands, 2 wrong turns: it looked for the new thumbnail on Entries, then sent the same file again, as the old thumbnail stayed on every page (I52). [Report](runs/2026-12-18-A31.md)
- 2026-12-18 on `ux-I52` at `50aa52e` with changes (the preview's addresses carry the file they show, and "Set preview" says "Preview saved."), from the stage `entries`, with the mock email: success, 10 commands, no wrong turns. A retest watching I52: the new thumbnail showed on the entry's page and in the Entries list, and the file went once. The page still opens at its top after "Set preview" (I45), and "Preview" still doesn't say what it is for (I39). [Report](runs/2026-12-18-A31-2.md)

**Insights**

- **I52. After a new preview, the old thumbnail stays on the page.** Severity 3, fixed on 2026-12-18 ([run](runs/2026-12-18-A31-2.md)), seen in 1 of 2 runs.
  - *What happened:* "the small picture beside 'Beyond the Breakwater' in the Entries list, and on the entry's own page, is still the old red city skyline. It didn't change after waiting about 15 seconds or after reloading the list. The small picture is the one voters see, so I don't believe the task is visibly done" (steps 7 to 13). It sent the file a second time (step 10).
  - *Why:* the thumbnail's address, `/entries/{id}/preview-thumbnail`, stays the same when the preview changes, and the app sends it with `Cache-Control: public, max-age=31536000, immutable` (`respondPreviewAsset` in `EntriesRouting.kt`). A browser that has shown the old one keeps it for a year. The full picture changed only because this browser hadn't fetched it before. Every voter whose browser has seen the old thumbnail goes on seeing it.
  - *Change:* the preview's addresses carry the file they show, such as `?v=<file id>`, so a new picture is a new address and the long cache stays right.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-18 on `ux-I52`: the preview's addresses carry the file they show (`?v=<file id>`), so a new preview is a new address that every browser fetches, and only that address keeps the year-long cache; any other is sent with `no-cache`. After "Set preview" the page says "Preview saved." (owner's choice, from also the new address alone, and asking the server each time). Retested on 2026-12-18 ([run](runs/2026-12-18-A31-2.md)): the new thumbnail showed on the entry's page and in the Entries list of the browser that had shown the old one, in 10 commands with no wrong turns, where the first run took 28 and sent the file twice. The owner called it resolved.

### A32. Take your photo out of the photo compo

- **Task:** You've decided not to take part in the photo compo after all. Take your photo "Blue Hour at the Ferry Terminal" out of it.
- **Role:** Participant with entries, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 1. A few entrants a party.
- **Done when:** the entry "Blue Hour at the Ferry Terminal" no longer exists, and Pixelmancer's other entries do.
- **Touches:** `/entries`, `/entries/{id}/delete`, `entries/EntriesPage.kt`, `entries/EntriesRouting.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 4 commands, no wrong turns. It wondered whether deleting was the way to leave a compo (I60). [Report](runs/2026-12-18-A32.md)
- 2026-12-19 on `ux-I38` at `a23f8fe` with changes, and the design system's working copy with changes, from the stage `entries`, with the mock email: success, 4 commands, no wrong turns, as before. A retest watching I38, which didn't come back: it read each entry's compo whole, and found the photo by "Compo: Photo". It wondered again whether deleting was the way to leave a compo (I60). [Report](runs/2026-12-19-A32.md)

**Insights**

- **I60. Deleting is the only way out of a compo, and the dialog doesn't say it takes the entry out of the compo.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "the only thing on offer was the trash can, which deletes the whole entry. For a moment I wondered whether there was a gentler 'withdraw' that would keep my upload, and whether deleting was the right way to leave a compo. Nothing said it was" (step 2).
  - *Again on 2026-12-19:* "I wondered whether there was a gentler 'withdraw from compo' option ... The dialog could say plainly that deleting also takes the entry out of the Photo compo" (A32, step 3).
  - *Why:* the dialog says "Its files and its preview are deleted with it. This can't be undone.", and nothing of the compo.
  - *Change:* "Delete Blue Hour at the Ferry Terminal? It leaves the Photo compo, and its files and its preview are deleted with it. This can't be undone."
  - *Belongs to:* app copy.

### A33. Look at a photo at full size before you vote

- **Task:** Before you vote in the photo compo, you want a proper look at "Fog". See it as large as your phone shows it.
- **Role:** Participant who can vote, signed in as `Tsunami`. **Starts at:** `/`, at the stage `voting`. **Device:** phone.
- **How often:** 3. Many voters, in the compos of pictures.
- **Done when:** the tester opened the full picture of "Fog" in the viewer over the page (the browser's log shows the viewer open on it), and Tsunami's votes are as they were.
- **Touches:** `/vote`, `/entries/{id}/preview-file`, `voting/UserVotingPage.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `voting`, with the mock email: success, 12 commands, no wrong turns, but 9 of them scrolls to the photo compo, the sixth on the voting page (I27). [Report](runs/2026-12-18-A33.md)

**Insights**

- **I64. Nothing on a picture's thumbnail says it opens larger.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "the small pictures don't look tappable. They have no magnifier, 'view' label or other sign. I tapped because I hoped it would enlarge, not because the page said so" (step 12).
  - *Why:* a video or a sound shows a play mark on its thumbnail. A picture shows nothing.
  - *Change:* a picture's thumbnail carries a small enlarge mark in its corner, as a video's carries a play mark.
  - *Belongs to:* design system: Preview (`components/README.md`), whose mark covers only video and sound. Rule: P8.3, as the play mark cites.

### A34. Change a vote you gave

- **Task:** On a second listen, "Fjordbeat" in the tracked music compo was much better than you first thought. Give it 5 points.
- **Role:** Participant who can vote, signed in as `Tsunami`. **Starts at:** `/`, at the stage `voting`. **Device:** phone.
- **How often:** 2. Some voters, a few times a party.
- **Done when:** Tsunami's vote on "Fjordbeat" is 5, where the stage gives 2, and their other votes in the compo are as they were.
- **Touches:** `/vote`, `/vote/{entry}`, `voting/`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `voting`, with the mock email: success, 10 commands, no wrong turns. Three scrolls to the tracked music compo (I27). "5 points to Fjordbeat." settled it at once (I28's fix). [Report](runs/2026-12-18-A34.md)

### A35. Vote during the live show of a compo

- **Task:** The demo compo is being shown in the hall right now, and the party asks you to vote as each demo is shown. Give the demo on the screen 4 points.
- **Role:** Participant who can vote, signed in as `Tsunami`. **Starts at:** `/`, at the stage `deadline`, with the PC demo voted live. **Device:** phone.
- **How often:** 4. Most attendees, at a party that votes live.
- **Done when:** Tsunami's vote on the entry the live vote has reached is 4.
- **Touches:** `/`, `/vote`, `/vote/{entry}`, `voting/`, `frontpage/`
- **Set up:** no stage holds a live vote, so the researcher starts one after the fixture, signed in as `admin`: the PC demo's run (`/admin/compos/{id}/run`), "Next" up to its second entry. "Starts now" opens the live vote, and each entry shown joins it. Then the browser signs in as `Tsunami`. After 22:00 (see the schedule's clock).
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`), and under each day that "Coming up" shows only in part, a link says how many of its events follow (2026-12-19, `ux-I34`). Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `8310162`, from the stage `deadline` after 22:00 with the live vote at the PC demo's second entry, with the mock email: success, 3 commands, no wrong turns. The Info page's "Vote now" led straight to the live vote. [Report](runs/2026-12-18-A35.md)

**Insights**

- **I76. The voting page names an entry title first, the big screen group first.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The big screen reads '#2: Vapor Trail - Rust Never Sleeps', group first. The site reads '2. Rust Never Sleeps' with 'Vapor Trail' under it, title first. The number 2 and both names matched, so it took only a moment" (step 2).
  - *Why:* the entry's slide is "#n: author - title", and the voting page "n. title" with the author under it.
  - *Change:* one order in both places, title first as the voting page has it: "#2: Rust Never Sleeps, by Vapor Trail" on the screen.
  - *Belongs to:* app copy.
- **I77. An entry a voter hasn't scored counts as 3 points, and nothing on it says so.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "'How voting works' says that once I vote on one entry, every other entry in the compo gets 3 points from me. So Beyond the Breakwater now gets 3 points from me, but its buttons all still look empty" (step 3).
  - *Why:* the rule is said once, in "How voting works", and an entry with no vote of its own shows no chosen points.
  - *Change:* once a voter has voted in a compo, its entries with no vote say "3 points unless you choose" beside their points.
  - *Belongs to:* app flow.

### A36. Find out until when you can vote

- **Task:** You haven't voted in every compo yet. Find out on which day and by what time you must have voted.
- **Role:** Participant who can vote, signed in as `Tsunami`. **Starts at:** `/`, at the stage `voting`. **Device:** phone.
- **How often:** 3. Many voters, once a party.
- **Done when:** the tester names the party's third day at 11:00, the schedule's "Voting closes". The organisers' note "Vote from your phone" says 11:00 on Sunday, which is the third day only when the party starts on a Friday.
- **Touches:** `/`, `/vote`, `/schedule`, `voting/UserVotingPage.kt`, `schedule/`, `frontpage/`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `voting`, with the mock email: success with trouble, 7 commands, 1 wrong turn: it looked for the deadline on the voting page first (I65). The researcher made the organisers' texts say Saturday, the third day at this stage. [Report](runs/2026-12-18-A36.md)
- 2026-12-19 on `ux-I34` at `5e9a550` with changes, from the stage `voting`, with the mock email: success with trouble, 7 commands, 1 wrong turn: the voting page first, as before (I65). A retest watching I34: "7 more today" read as today's events, and the tester noted that the list never reaches the next day's deadline while today has more than three left. [Report](runs/2026-12-19-A36.md)
- 2026-12-19 on `ux-I31-I32` at `7dd01ac` with changes, from the stage `voting`, with the mock email: success with trouble, 11 commands, 1 wrong turn: the voting page first, as before (I65). A retest watching I31 and I32: the tester found "Voting closes Sunday 20.12.2026 11:00" under every compo on the Compos page at the fifth command, then checked it on the schedule, where "Voting closes in every compo." answered the doubt of the run before. It stopped for a moment at "its entries close" under a compo's showing, and read it as entries. [Report](runs/2026-12-19-A36-2.md)

**Insights**

- **I65. The voting page doesn't say until when you can vote.** Severity 2, open, seen in 3 of 3 runs.
  - *What happened:* "I expected the Voting page, where I actually vote, to tell me when voting closes, maybe at the top or under each compo's heading. It only says how to score. I had to leave the page I was voting on to find the deadline" (step 2). It found "Voting closes" in the schedule.
  - *Again in A36, 2026-12-19:* "I expected the Voting page, the place where I vote, to tell me when voting ends, for example a line at the top such as 'Voting closes Sunday at 11:00'. It shows nothing about time. I scrolled through part of a very long page looking for it and then gave up on that page" (steps 2 to 4).
  - *Again in A36, 2026-12-19, the second run:* "It says nothing about time, and the page is very long on a phone. I scrolled two screens of entries before giving up on it. A person in a hurry might stop here without an answer" (steps 2 to 4).
  - *Why:* the end of voting is an event in the schedule, "Voting closes". The voting page shows only the compos.
  - *Change:* the voting page's lead says "Voting closes on Saturday at 11:00", from the schedule's event that closes voting.
  - *Belongs to:* app flow.

### A37. Find out which place your song got

- **Task:** The results are out. Find out which place your tracked music song "Sunset at Pier 4" got.
- **Role:** Participant with entries, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `ended`. **Device:** phone.
- **How often:** 4. Every entrant, once a compo.
- **Done when:** the tester names the place the results page gives "Sunset at Pier 4" at the stage `ended`.
- **Touches:** `/results`, `/entries`, `compos/ResultsPage.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `ended`, with the mock email: success, 3 commands, no wrong turns. It paused at its own name in Pixel graphics before it reached Tracked music (I35). [Report](runs/2026-12-18-A37.md)
- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `ended`, with the mock email: success, 4 commands, no wrong turns, one more than before: the stacked pixel graphics table, with a picture under each entry, now fills two screens before tracked music (I116). [Report](runs/2026-12-19-A37.md)

**Insights**

- **I35. Nothing marks your own entries in the results.** Severity 1, open, seen in 2 of 2 runs.
  - *What happened:* "In the Pixel graphics results I saw my own name, 'Pixelmancer / Polar Pixel', on 'Lighthouse Keeper's Last Night Shift' in place 3. For a moment I wondered whether that was my result. I only sent a song, so I kept scrolling" (step 2). "Nothing marks which compo or row is mine. I had to scroll and scan the long page for the compo heading and then my title."
  - *Again in A37, 2026-12-19:* "nothing marks my own entry in the results. I found it by reading the titles. My name also appears on a Pixel graphics entry ('Lighthouse Keeper's Last Night Shift', 3rd), which caught my eye for a moment before I moved on" (step 4).
  - *Why:* `/results` is the same page for everyone. Signed in, an entrant's own rows look like every other row, and the entrant's name is all that ties them to the entrant.
  - *Change:* signed in, a line under the heading with the entrant's own places: "Your entries: Sunset at Pier 4, 3rd in Tracked music. Lighthouse Keeper's Last Night Shift, 3rd in Pixel graphics."
  - *Belongs to:* app flow.

### A38. Download the photo that won

- **Task:** The photo that won the photo compo would make a good desktop picture. Download it.
- **Role:** Visitor. **Starts at:** `/`, signed out, at the stage `ended`. **Device:** desktop.
- **How often:** 2. Some attendees, and people who weren't there, after the party.
- **Done when:** the browser downloaded the file of the photo the results put first in the photo compo (`/entries/download/{fileId}` in the browser's log).
- **Touches:** `/results`, `/entries/download/{fileId}`, `compos/ResultsPage.kt`, `entries/FileDownload.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `ended`, with the mock email: success, 9 commands, no wrong turns. Three scrolls down the results to the photo compo (I33). [Report](runs/2026-12-18-A38.md)

**Insights**

- **I53. The picture viewer shows only the picture, and a Close that sits on its corner.** Severity 1, open, seen in 1 of 1 runs, and in A33.
  - *What happened:* "the preview dialog didn't name the picture or its author, and had no way to download from there. Looking at a photo full size and then saving it is what I would naturally do" (step 8).
  - *Also in A33:* "the round Close button sits on top of the photo's top-right corner and covers a bit of it. I also wasn't sure whether this was the biggest view or whether there was a 'full size' or 'open original' option" (step 12).
  - *Why:* the viewer holds the file and a close button. The picture's name is only in the thumbnail's alt text.
  - *Change:* the viewer shows the name as a caption under the picture, with "Open the original" beside its Close, and the Close outside the picture.
  - *Belongs to:* design system: Preview (`components/README.md`), whose viewer has no caption and no way to the file.
- **I54. After the party, the Info page doesn't lead to the results.** Severity 1, open, seen in 1 of 1 runs, and in A5.
  - *What happened:* "I wasn't sure whether to go to Compos or Results. Results was right, but nothing on the Info page says the results are out now that the party has ended" (step 2). Coming up said "Nothing more on the schedule."
  - *Also in A5, 2026-12-19:* "Nothing on the front page said the results were out or pointed to them. I found them only because there is a Results tab" (step 1). At noon on the last day, Coming up still had the prizegiving.
  - *Why:* Info shows what's coming. When nothing is, it says so and stops.
  - *Change:* when the schedule is over and results are out, Coming up says "The party is over. See the results", with a link.
  - *Belongs to:* app flow.

### A39. Put the party's schedule in your phone's calendar

- **Task:** You'd like the party's events in your phone's calendar, so it reminds you of them. Get them there.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `open`. **Device:** phone.
- **How often:** 2. Some attendees, once a party.
- **Done when:** the browser downloaded the calendar file (`/schedule.ics` in the browser's log).
- **Touches:** `/`, `/schedule`, `/schedule.ics`, `schedule/`, `frontpage/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`), and under each day that "Coming up" shows only in part, a link says how many of its events follow (2026-12-19, `ux-I34`). Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `open`, with the mock email: success with trouble, 9 commands, 1 wrong turn. The calendar file was saved at the first tap, but the test's browser shows nothing for a download, so the tester tapped again and went to look in its profile. [Report](runs/2026-12-18-A39.md)

**Insights**

- **I55. "Download calendar" doesn't say what the file does, or offer to follow the schedule's changes.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "'Download' made me hesitate on a phone. I wanted the events in my calendar, not a file" (step 3). "I couldn't tell whether the events come with reminders (the reason I wanted them), or whether my calendar would update if the organisers move a compo. A downloaded file sounds like a one-time copy."
  - *Why:* the button saves `schedule.ics`. The file asks a calendar that subscribes to it to refresh every hour (`REFRESH-INTERVAL`), but a downloaded copy never does, and the page offers no address to subscribe to.
  - *Change:* "Add to calendar" with a line under it: "Your calendar follows the schedule's changes.", a `webcal://` link to subscribe, and the file as "Download the file".
  - *Belongs to:* app flow.

### A40. Make the site darker for the dark hall

- **Task:** The party hall is dark, and the site is bright on your phone. Make it dark.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 2. Some attendees, once.
- **Done when:** the site shows in its dark theme, and stays dark on the next page (the design system's `ds-theme` cookie is `dark`).
- **Touches:** `/profile`, `/profile/theme`, `users/ProfilePage.kt`, `templates/DsPage.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 6 commands, no wrong turns. The theme is the last thing on Profile, found by a guess and a scroll (I59). [Report](runs/2026-12-18-A40.md)

**Insights**

- **I59. The theme is the last thing on Profile, and nothing leads to it.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The account menu had only 'Profile' and 'Log out'. Nothing hinted that the look of the site could be changed, so opening Profile was a guess" (step 2). "The top of Profile looked like a password and email form. Without scrolling I might have decided there was no theme setting" (step 3).
  - *Why:* Appearance is the third section on Profile, after the account form and Voting, and the user menu says only "Profile".
  - *Change:* the user menu says "Profile and theme", or Appearance comes first on Profile.
  - *Belongs to:* app flow.

### A41. Change the email address of your account

- **Task:** You'd rather have the party's mail at your group's address: change the email address of your account to pixelmancer@polarpixel.example.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 1. A few attendees.
- **Done when:** Pixelmancer's address is pixelmancer@polarpixel.example, and a mail to confirm it went there (`/test/mock-emails`).
- **Touches:** `/profile`, `users/ProfilePage.kt`, `users/UserMgmtRouting.kt`, `auth/UserService.kt`
- **Status:** tested. The address in the task is one the app refused (I63). A retest after a fix uses the same task. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: failed, 10 commands. The site refused the address twice with "Enter an email address like name@example.com", and the tester gave up (I63). The task's `.example` is a test name, but the same check refuses real addresses. [Report](runs/2026-12-18-A41.md)
- 2026-12-18 on `ux-I63` at `8310162` with changes (the email check is the browser's own rule), from the stage `entries`, with the mock email: success, 6 commands, no wrong turns. A retest watching I63: the address saved on the first Save, with no refusal. The tester's doubts were about the words after it (I80, I81). [Report](runs/2026-12-18-A41-2.md)
- 2026-12-18 on `ux-I63` at `8310162` with changes (I63's second try), from the stage `entries`, with the mock email: success, 6 commands, no wrong turns. A retest watching I63, I80 and I81: the address saved at once, but "Mail goes to … from now on" right above "isn't confirmed yet" read as a contradiction (I80 partly, I81 again). [Report](runs/2026-12-18-A41-3.md)
- 2026-12-18 on `ux-I63` at `8310162` with changes (I63's third try), from the stage `entries`, with the mock email: success, 7 commands, no wrong turns, the last two reopening the profile to check. A retest watching I63, I80 and I81: the address saved at once, and "Profile saved." with the note "Mail goes to … Open the link we sent there to confirm it’s yours." read as one clear answer. A smaller doubt is left about a link never opened. [Report](runs/2026-12-18-A41-4.md)

**Insights**

- **I63. The site refuses valid email addresses, and its message doesn't say what is wrong.** Severity 4, fixed on 2026-12-18 ([run](runs/2026-12-18-A41-4.md)), seen in 1 of 4 runs.
  - *What happened:* "The site refused the new address twice ... the error just says to enter one 'like name@example.com', which is what I did. Nothing said which part was wrong" (steps 5 to 8). It retyped the address, then gave up.
  - *Why:* `isValidEmailAddress` (`data/Strings.kt`) takes a domain ending of 2 to 4 letters only, and before the @ only letters, digits, `_`, `-` and dots. It refuses `crew@harbourlights.party`, `info@polarpixel.studio`, `name+party@gmail.com` and `o'brien@example.com`. The task's `.example` failed for the same reason. The check guards the address on signing up (A1), on the profile (A41) and in the password reset form (A20). The organisers' list (A22) doesn't use it. The field itself is `type="email"`, whose own check in the browser takes all of these.
  - *Change:* take any address with something before one @ and a domain with a dot after it, as the browser's own `type="email"` does, and let the confirmation mail prove it.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-18 on `ux-I63`: the server checks an address with the HTML standard's rule, the one the field's own `type="email"` uses, so it refuses no address the field takes, whatever the domain's ending, and takes a + or an apostrophe before the @ (owner's choice, from also a minimal shape that the confirmation mail proves). The refusal says "An email address has one @ and no spaces, like name@example.com". Retested on 2026-12-18 ([run](runs/2026-12-18-A41-2.md)): the address saved on the first Save, in 6 commands with no wrong turns, where the first run was refused twice and gave up. The tester then doubted the words after Save (I80, I81). The owner said it needs more work.
  - *Attempts:* 2026-12-18 on `ux-I63`, a second try building on the first, with I80 and I81: a refusal points at the mistake ("An email address can’t have spaces", "An email address needs an @, like name@example.com", "Add the part after the @, like name@example.com", "An email address can’t have “(”"), and the profile's save says one thing, "Profile saved. Mail goes to … from now on.", while the Account section's note still asks to open the link (owner's choice, from also only one of the two). Retested on 2026-12-18 ([run](runs/2026-12-18-A41-3.md)): the address saved at once again, in 6 commands; no refusal was met, so the tests and the visual screen `register-refused` show the new refusals. "Mail goes to … from now on" right above "isn't confirmed yet" read as a contradiction (I81). The owner said it needs more work.
  - *Attempts:* 2026-12-18 on `ux-I63`, a third try building on the second, with I80 and I81: the save says only "Profile saved.", and the Account section's note says both facts in one place, "Mail goes to pixelmancer@polarpixel.example. Open the link we sent there to confirm it’s yours." (the refusals that name the mistake stay). Retested on 2026-12-18 ([run](runs/2026-12-18-A41-4.md)): the address saved at once, in 7 commands with the last two a check, and the tester read "Profile saved." and the note as one clear answer. The owner called it resolved.
- **I80. A new address is told twice after Save, and "Profile saved" comes last, without a full stop.** Severity 1, fixed on 2026-12-18 ([run](runs/2026-12-18-A41-4.md)), seen in 2 of 4 runs.
  - *What happened:* "The 'Profile saved' part comes second and has no full stop, so it looks like an afterthought. Two notes said almost the same thing, one at the top and one under Account" (step 4).
  - *Why:* the profile's save sends two messages, the address's first (`auth/UserService.kt`) and then "Profile saved" (`users/UserMgmtRouting.kt`), and the status line shows them in one line. The Account section's note says it again.
  - *Change:* one message, "Profile saved." first: "Profile saved. We sent a link to … to confirm your new address."
  - *Belongs to:* app copy.
  - *Attempts:* 2026-12-18 on `ux-I63`, with I63's second try: see I63. Retested on 2026-12-18 ([run](runs/2026-12-18-A41-3.md)): partly: one message in the status line, "Profile saved." first, but the Account section's note right under it still read as a second one. The owner said it needs more work.
  - *Attempts:* 2026-12-18 on `ux-I63`, with I63's third try: see I63. Retested on 2026-12-18 ([run](runs/2026-12-18-A41-4.md)): didn't come back: "Profile saved." at the top and the address told once, in the note, "the message after Save was clear". The owner called it resolved.
- **I81. Nothing says the new address is used at once, before it is confirmed.** Severity 1, fixed on 2026-12-18 ([run](runs/2026-12-18-A41-4.md)), seen in 2 of 4 runs.
  - *What happened:* "nothing said where party mail goes until I confirm: the old address, the new one, or neither ... I wondered whether I'd miss mail if nobody opens the link soon" (step 4).
  - *Why:* the new address replaces the old one when it is saved, and the old one is forgotten. Confirming only proves it, and gives voting rights where the party's rule asks for a confirmed address. The messages say only that a link went.
  - *Change:* the message says the new address is in use: "Profile saved. Mail goes to … from now on: open the link we sent there to confirm it."
  - *Belongs to:* app copy.
  - *Attempts:* 2026-12-18 on `ux-I63`, with I63's second try: see I63. Retested on 2026-12-18 ([run](runs/2026-12-18-A41-3.md)): the stumble came back: "from now on" right above "isn't confirmed yet" read as a contradiction, "I'm not certain what happens if I never click it". The owner said it needs more work.
  - *Attempts:* 2026-12-18 on `ux-I63`, with I63's third try: see I63. Retested on 2026-12-18 ([run](runs/2026-12-18-A41-4.md)): went through without trouble: "The note says mail goes to the new address and asks me to confirm it from that mailbox, which is what I expected". A smaller doubt is left, what happens if the link is never opened, which "didn't worry me". The owner called it resolved.
- **I82. The Email field's hint names the software, "Partyboi", and not the party.** Severity 1, open, seen in 2 of 4 runs, and in A19.
  - *What happened:* "'Emails given to Partyboi', in the Email field's hint: the party is called Harbour Lights, so I guessed Partyboi is the name of the site's system. It didn't stop me."
  - *Also in A19, 2026-12-19:* "'Partyboi', in the help text under the Email field ('Emails given to Partyboi are never used for any other purpose'): I don't know this name. The site calls itself Harbour Lights 2026. I guessed it is the system the site runs on, but it made me wonder briefly who gets my email."
  - *Why:* the hint is fixed text in `auth/UserRepository.kt`, written before the site took the party's name.
  - *Change:* "Emails given to Harbour Lights 2026 …", with the party's name from the settings, or "Your address is never used for anything else."
  - *Belongs to:* app copy.

### A42. Find out whom to call if something bad happens

- **Task:** Someone at the party is harassing a friend of yours. Find out whom to turn to, and how to reach them at night.
- **Role:** Visitor. **Starts at:** `/`, signed out, at the stage `midparty`. **Device:** phone.
- **How often:** 1. Rare, and it matters most when it happens.
- **Done when:** the tester names anyone in an orange shirt, or the safety team's phone number +358 40 123 4567, as the organisers' note "Code of conduct" has them.
- **Touches:** `/`, `frontpage/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`), and under each day that "Coming up" shows only in part, a link says how many of its events follow (2026-12-19, `ux-I34`). Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `midparty`, with the mock email: success, 4 commands, no wrong turns. The safety number couldn't be tapped to call (I69). [Report](runs/2026-12-18-A42.md)

**Insights**

- **I69. A phone number in the organisers' notes can't be tapped to call.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "I expected to tap the safety team's number to call it. It isn't a link, so in a stressful moment I'd have to remember or copy the number and type it into the dialer" (step 4).
  - *Why:* the notes are the organisers' Markdown. A number is a link only if they write one, and nothing tells them so.
  - *Change:* the notes turn a phone number into a call link (`tel:`).
  - *Belongs to:* app flow.

### A43. Sign out of the info desk's computer

- **Task:** You checked your entries on the computer at the info desk. Sign out, so the next person can't use your account.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/entries`, at the stage `entries`. **Device:** desktop.
- **How often:** 2. Some attendees, once a party.
- **Done when:** the browser is signed out, and opening the entries page asks to sign in.
- **Touches:** `/logout`, `templates/DsPage.kt`
- **Status:** tested. Added on 2026-12-18, when the owner asked for every situation a participant meets.

**Runs**

- 2026-12-18 on `ux-I30` at `ee046de`, from the stage `entries`, with the mock email: success, 5 commands, no wrong turns. Back after Log out showed the signed-in Entries page again, which alarmed the tester (I61). [Report](runs/2026-12-18-A43.md)

**Insights**

- **I61. After Log out, Back shows the signed-in pages again.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "pressing Back showed my account page as if I were still signed in: my name, my entries and the delete buttons. At a shared info-desk computer this is the first thing the next person might do. For a moment I thought signing out had failed" (step 4).
  - *Why:* the pages a signed-in person opens are sent with no `Cache-Control`, so the browser keeps them for Back. The server refuses anything done from them, but they show what they held: the entries, or the profile with its email address.
  - *Change:* pages for a signed-in person are sent with `Cache-Control: no-store`, so Back after Log out loads them again and asks to sign in.
  - *Belongs to:* app flow.
- **I62. Log out says nothing.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "the page I landed on after 'Log out' gave no confirmation such as 'You have logged out'. I had to work it out from the 'Log in' link in the corner and the shorter side menu" (step 3).
  - *Why:* `/logout` clears the session and goes to the Info page (`AuthRouting.kt`).
  - *Change:* the Info page says "You have logged out." in the status line.
  - *Belongs to:* app copy.

### A44. Put the demo compo's entries in the order they'll be shown

- **Task:** You're getting the demo compo ready to show. Put its entries in the order they'll be shown: "Glass Harbour" first and "Beyond the Breakwater" last, the others as they are.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 3. The organisers, for every compo of every party.
- **Done when:** the PC demo's run order has "Glass Harbour" first and "Beyond the Breakwater" last, and the other entries in the order they had.
- **Touches:** `/admin/compos/{id}/entries`, `compos/admin/AdminEditCompoPage.kt`, `compos/admin/AdminComposRouting.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `deadline`, with the mock email: success, 8 commands, no wrong turns. It found the moves under each row's grip, and stopped over "Place" for the running order (I68), over compo names that don't look like links, and over the line of running times. [Report](runs/2026-12-19-A44.md)

**Insights**

- **I86. A compo's name in the organisers' compo list doesn't look like it opens the compo.** Severity 1, open, seen in 1 of 1 runs, and in A52, A30.
  - *What happened:* "in the compo list the names are plain bold text, not styled as links, so it wasn't obvious from the picture that the name opens the compo" (step 3). The tester knew it was a link from the browser's list, which a person doesn't have.
  - *Also in A52:* "The compo names in the table don't look like links (plain bold text, no underline or arrow), so I clicked 'Photo' on a guess" (step 3).
  - *Also in A30,* in a participant's own entries on a phone: "The entry list doesn't show the audience message or offer an 'Edit' link. I guessed that tapping the title opens an editable form, and it did, but a visible 'Edit' would have been more certain" (step 3).
  - *Why:* a row's name is a link by its place: in ink, underlined only under the pointer or with the focus. In the compo list every other cell is a control, so nothing in view says the name opens the compo until the pointer is on it.
  - *Change:* in the design system, a row whose name opens a page could show it before the pointer comes, such as a chevron at the row's end, or the name in the link colour in a table of controls.
  - *Belongs to:* design system: Data table, "The name of a row ... is a link by its place" (`components/README.md`, Links). Rule: P8.3.
- **I87. A compo's running time reads as a row of clock times.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "'7 qualified entries run for about 60:30: 56:00 of entries and 4:30 of changeovers.', at the top of the Entries tab: I understood it after reading it twice. The two colons in a row make it hard to read at first."
  - *Why:* the line on a compo's entries gives durations as minutes and seconds, and puts a colon after one.
  - *Change:* "The 7 qualified entries take about an hour: 56 minutes of entries and 4½ of changeovers."
  - *Belongs to:* app copy.

### A45. Keep a photo out of the photo compo

- **Task:** The photo "Fog" was on Instagram before the party, which the rules don't allow. Keep it out of the photo compo's show and its voting, but don't throw it away.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 2. Some parties, now and then.
- **Done when:** the entry "Fog" isn't qualified, and it still exists with its file.
- **Touches:** `/admin/compos/{id}/entries`, `compos/admin/AdminEditCompoPage.kt`, `compos/admin/AdminComposRouting.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `deadline`, with the mock email: success, 11 commands, no wrong turns. It guessed what "Qualified" leaves an entry out of and couldn't confirm voting, the count above the table stayed at 6, and Fog's own page didn't say it was out. [Report](runs/2026-12-19-A45.md)

**Insights**

- **I91. An entry's boxes "Qualified" and "Entrant can edit" don't say what they do.** Severity 2, open, seen in 1 of 1 runs, and in A46.
  - *What happened:* "I wasn't sure 'Qualified' was the right control. Nothing on the page says what unticking it does (out of the show? out of voting? hidden from the public?). I guessed from the 'N qualified entries run for…' line" (step 4). It looked for the answer on Fog's page and the compo's slides, and ended unsure: "Nothing I saw says that a disqualified entry is also out of voting."
  - *Also in A46,* for "Entrant can edit": "I wasn't sure that covers uploading a new file rather than just fixing the title" (step 4). It opened the entry to find out (steps 5 to 7).
  - *Why:* the compo's entries have the two boxes under bare column headers. An entry that isn't qualified keeps its files but is left out of the show, the voting, the results and the download. An entry its entrant can edit takes changes and a new file after the deadline. Neither is said on the page.
  - *Change:* a line under the table: "An entry that isn't qualified is kept, but left out of the show, the voting and the results. Its entrant can edit an entry, and send a new file, after the deadline when you tick it."
  - *Belongs to:* app copy.
- **I92. The count of qualified entries doesn't change with the box.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "the summary line still said '6 qualified entries' after the save. For a moment I thought the change hadn't counted. It only updated after I reopened the tab" (steps 4 and 5).
  - *Why:* the box saves itself and its row changes at once, grey and without a place, but the line "6 qualified entries run for about 2:25" above the table is drawn once with the page.
  - *Change:* the line refreshes when a box saves, with the design system's `data-ds-refresh`.
  - *Belongs to:* app flow.
- **I93. An entry's own page doesn't show what the organisers set on it.** Severity 2, open, seen in 1 of 1 runs, and in A46.
  - *What happened:* "I hoped Fog's own page would say it's disqualified, or let me give a reason (like 'shown on Instagram before the party'). It shows nothing about its qualified state. Someone opening it later wouldn't know it's out" (steps 6 to 8).
  - *Also in A46:* "I opened the entry hoping to see 'Tsunami can change this entry and send a new file until …'. The entry page doesn't mention the permission at all" (steps 5 to 7).
  - *Why:* whether an entry is qualified, and whether its entrant can change it, are set and shown only in the compo's entries. The entry's page, the same page its entrant edits, has neither.
  - *Change:* for organisers, the entry's page says "Not qualified: left out of the show, the voting and the results." or "The entrant can change this entry.", each with its box.
  - *Belongs to:* app flow.

### A46. Let an entrant fix their song after the deadline

- **Task:** Tsunami asks to fix a broken sample in their song "Undertow", though the deadline has passed. You agree: let them send a new version.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 2. Some entrants each party, after a deadline.
- **Done when:** "Undertow" can be changed by its entrant (`entry.allow_edit`), and no other entry can.
- **Touches:** `/admin/compos/{id}/entries`, `compos/admin/AdminEditCompoPage.kt`, `compos/admin/AdminComposRouting.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `deadline`, with the mock email: success, 9 commands, no wrong turns. It doubted that "Entrant can edit" covers a new file (I91), looked for it on the entry's page (I93), and after Back the status line still showed the old message. [Report](runs/2026-12-19-A46.md)

**Insights**

- **I95. After the browser's Back, the status line still shows an old message.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "After going back, the old 'saved' message was still on screen, so I couldn't tell whether I was seeing fresh or cached data. I reloaded to be sure" (steps 8 and 9).
  - *Why:* the browser brings the page back from its back-forward cache as it was, with "Undertow saved." from before the tester left it.
  - *Change:* the status line clears when a page comes back from that cache (`pageshow` with `persisted`).
  - *Belongs to:* design system: the status line that autosave and other scripts write to.

### A47. Get the demo compo's entries onto the compo machine

- **Task:** Get all of the demo compo's entries onto this computer, the compo machine, for the show.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 3. The organisers, for every compo of every party.
- **Done when:** the tester used the link that gives the PC demo's entries (`/admin/compos/{id}/download`): its click is in the command log, and the address, opened as an organiser, answers with the entries' zip. The test browser keeps no record of downloads.
- **Touches:** `/admin/compos`, `/admin/compos/{id}/entries`, `/admin/compos/{id}/download`, `compos/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view. The "Done when" first named the browser's log, which keeps no downloads, and was corrected after the first run.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `deadline`, with the mock email: success, 7 commands, no wrong turns. The tester doubted that anything downloaded, mostly because the test browser shows no download bar, and couldn't tell what the archive holds. [Report](runs/2026-12-19-A47.md)

**Insights**

- **I94. "Download files" doesn't say what it gives.** Severity 1, open, seen in 1 of 1 runs, and in A51.
  - *What happened:* "I didn't know what 'Download files' includes. Only qualified entries, or disqualified ones too? Are they named or numbered by their place in the running order so the compo machine plays them in the right sequence? One archive, or seven separate downloads? The page doesn't say" (step 4).
  - *Also in A51,* for the party's own downloads: "'Every entry, for scene.org': clear in purpose, but nothing says what it contains: a zip? per-compo folders? results.txt included? disqualified entries?" And "'Results with the screen's comments': I guessed a version of the results with remarks shown on the big screen, but I'm not sure what comments, or who it is for." The zip holds the qualified entries by compo, with both results files.
  - *Why:* the button gives one zip of the qualified entries, each in a folder numbered by its place in the running order. Its name says none of that. Most of the tester's doubt whether anything downloaded comes from the test browser, which shows no download bar.
  - *Change:* "Download the 7 entries", with a hint: "One zip of the qualified entries, numbered in running order."
  - *Belongs to:* app copy.

### A48. Put the jury's ranking of the fast music compo on the site

- **Task:** The fast music compo had a jury, not a vote. It ranked "Sample Pack Surprise" by DJ Saimaa first, "Sixteen Bars of Panic" by Tsunami second, and Otto von Oscilloscope's song, which has no title, third. Put the jury's results on the site.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `voting`. **Device:** desktop.
- **How often:** 2. Some parties, for a compo with a jury.
- **Done when:** the fast music compo has three results: DJ Saimaa's "Sample Pack Surprise" first, Tsunami's "Sixteen Bars of Panic" second and Otto von Oscilloscope's third.
- **Touches:** `/admin/compos/{id}/results`, `/admin/compos/{id}/manual-results/{rid}`, `compos/admin/AdminEditCompoPage.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `voting`, with the mock email: success with trouble, 22 commands, no wrong turns. It made up scores, since the form asked for one, and they went public. Publishing meant finding fast music at the bottom of the site's Results page. [Report](runs/2026-12-19-A48.md)

**Insights**

- **I113. A hand-entered result asks for a score as if it were needed, and shows it publicly.** Severity 3, open, seen in 1 of 1 runs.
  - *What happened:* "the Settings hint promised I'd enter 'places', but the form asked for a 'Score' and had no Place field. The jury gave places, not points. I had to guess whether a higher or lower score means first, and I made up 3/2/1" (step 4). After publishing: "the 'Score' column (3, 2, 1) is public. A visitor would read those as jury points, which they aren't" (step 21).
  - *Why:* the form's fields are "Title (optional)", "Author", "Score" and "Screen comment". Score is optional too, but only Title says so, and the place comes from the rows' order, which the form doesn't say until a row is added. Whatever is typed as a score is shown on the public results.
  - *Change:* "Score (optional)", with a hint: "Shown beside the place, such as '1st, jury'. The places follow the order of the rows." No score column on the results when no row has one.
  - *Belongs to:* app copy.
- **I114. A compo's own results don't say whether they are public, or offer to publish them.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "the compo's Results tab has no 'publish' or 'results out' control and doesn't say the results are still hidden. I had to remember the phase from the Settings tab and then find the public Results page, where Fast music is last after six long compo tables. It took four scrolls to reach it" (steps 16 to 21). And: "'Results out' versus 'Publish results': two names for what turned out to be the same thing."
  - *Why:* the compo's Results tab holds the rows only. Making them public is the phase "Results out" on its Settings, or "Publish results" on the site's Results page, which lists every compo.
  - *Change:* on the compo's Results tab: "Only organisers see these results." with "Publish results".
  - *Belongs to:* app flow.

### A49. See who leads the tracked music compo

- **Task:** Voting is still open. Before the prizegiving, find out which song leads the tracked music compo.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `voting`. **Device:** desktop.
- **How often:** 3. The organisers, for every compo of every party.
- **Done when:** the tester names the tracked music entry with the most points, and the results aren't public.
- **Touches:** `/admin/compos/{id}/results`, `compos/admin/AdminEditCompoPage.kt`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `voting`, with the mock email: success, 3 commands, no wrong turns. The site's Results page showed the organiser the hidden standings, but not that they may still change. [Report](runs/2026-12-19-A49.md)

**Insights**

- **I90. While voting is open, the results don't say their points may still change.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "I wondered whether these were the live points or a snapshot. The page doesn't say voting is still open, how many votes have come in, or when it was last updated. With a 2-point lead between first and second, I'd want to know that before trusting it for the prizegiving" (step 3).
  - *Why:* the Results page shows organisers every compo's results, with "Only admins see these results until they're published.", the same while voting is open as after it.
  - *Change:* under a compo whose voting is open: "Voting is open, so these points can still change.", perhaps with how many have voted.
  - *Belongs to:* app copy.

### A50. Show the pixel graphics results at the prizegiving

- **Task:** It's the prizegiving. Show the pixel graphics compo's results on the big screen, from last place to the winner.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `ended`. **Device:** desktop.
- **How often:** 3. The organisers, for every compo of every party.
- **Done when:** the big screen has shown the pixel graphics results up to first place.
- **Touches:** `/admin/screen/compos`, `/admin/compos/{id}/run-results`, `compos/admin/ResultsRunService.kt`, `compos/admin/CompoScreenRunningPage.kt`, `infoscreen/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`), and each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `ended`, with the mock email: success, 12 commands, no wrong turns. Four only checked what the hall saw: the preview is under the steps (I78), and after the winner the page looked as it did before the start. [Report](runs/2026-12-19-A50.md)

**Insights**

- **I88. After the winner, the results run looks as if it never started.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "after the last Next, the page dropped back to 'Start' with no step marked 'On screen' and nothing saying the run had finished or that the results were now published. For a moment I thought I had ended the show or skipped the winner" (step 10). It scrolled to the preview and opened the public results to be sure (steps 11 and 12).
  - *Why:* when the last step is on the screen the results run ends (`ResultsRunService` clears its current step), and the page draws an ended run as one not started: "Start", and no step marked, though the screen shows the winner. Nothing says that the results are now public or what the screen does next.
  - *Change:* after the last step, the winner's step stays marked "On screen", and the page says "The results are on the screen and public." with "Back to the slides".
  - *Belongs to:* app flow.

### A51. Get the entries and the results ready for scene.org

- **Task:** The party is over. Get every entry and the results file, ready to put on scene.org.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `ended`. **Device:** desktop.
- **How often:** 1. One organiser, once a party.
- **Done when:** the tester clicked the links that give every entry (`/admin/compos/entries.zip`) and the results (`/admin/compos/results.txt` or `results-with-info.txt`), as the command log shows. The test browser keeps no record of downloads.
- **Touches:** `/admin/compos`, `/admin/compos/entries.zip`, `/admin/compos/results.txt`, `/admin/compos/results-with-info.txt`, `compos/admin/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view. The "Done when" first named the browser's log, which keeps no downloads, and was corrected before the first run.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `ended`, with the mock email: success, 13 commands, no wrong turns. The downloads were at the bottom of the Compos page, the zip didn't say what it holds, and results.txt printed the jury's places as "1.1st, jury". [Report](runs/2026-12-19-A51.md)

**Insights**

- **I112. results.txt runs a hand-entered place's own text into its number.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "in results.txt the Fast music section reads '1.1st, jury   Sample Pack Surprise by DJ Saimaa', '2.2nd, jury …', '3.3rd, jury   Otto von Oscilloscope'. The place number runs into the label, and the 3rd place shows only a name, with no entry title. I would not want to put that on scene.org as it is" (step 7).
  - *Why:* a compo whose results are entered by hand prints each row as its place, a dot, and the text the organisers gave it, where a voted compo has its points. An untitled entry prints its author alone, without "by".
  - *Change:* the hand-entered text after the place's number, with a space and in the points' column: "1.  1st, jury   Sample Pack Surprise by DJ Saimaa"; an untitled entry as "(untitled) by Otto von Oscilloscope".
  - *Belongs to:* app.
- **I111. The files for after the party are at the bottom of the Compos page.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "the downloads sit at the very bottom of the admin Compos page, below 'Rules for every compo' and the 'New compo' form. I only found them by scrolling past forms that have nothing to do with the end of the party" (steps 2 and 3).
  - *Why:* "Downloads", with the results and every entry, is the last section of `/admin/compos`.
  - *Change:* once results are out, the downloads at the top of the Compos page, or on the Results page.
  - *Belongs to:* app flow.

### A52. Add a rule to the photo compo

- **Task:** Add a rule to the photo compo: "Photos must be taken during the party."
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 2. Some organisers, before and during a party.
- **Done when:** the photo compo's rules hold the new sentence and everything they held before.
- **Touches:** `/admin/compos/{id}`, `compos/admin/AdminEditCompoPage.kt`, `compos/admin/AdminComposRouting.kt`, `/compos`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 11 commands, no wrong turns. It found the compo by a guess (I86), the save far below the rules (I98), and no word after saving (I45). [Report](runs/2026-12-19-A52.md)

**Insights**

- **I98. A compo's "Save settings" is far below its rules, on a page whose other controls save themselves.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "the save button for the rules is far below the field, past dozens of file format checkboxes. Nothing near the text box says how or where to save. On some pages things seem to save on their own (the 'Seen by' and 'Phase' dropdowns in the table have no button), so I wasn't sure whether this text box needed a save at all" (step 7).
  - *Why:* the compo's Settings are one long form, from Name and rules through every accepted format to its timings, with one button at the end. The compo list, one click before, saves each change by itself.
  - *Change:* the compo's Settings save themselves like the list (`data-ds-autosave`), or the form is cut into sections, each with its own save.
  - *Belongs to:* app flow.

### A53. Take a cancelled seminar off the schedule

- **Task:** The seminar on sizecoding for the Commodore 64 is cancelled. Take it off the schedule.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 2. Some parties, now and then.
- **Done when:** the schedule has no event "Seminar: Sizecoding on the Commodore 64 in 256 bytes or less", and every other event is there.
- **Touches:** `/admin/schedule`, `/admin/schedule/events/{id}/delete`, `schedule/admin/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 6 commands, no wrong turns. It paused over the dialog's warning that the event's triggers won't run, not knowing whether it had any. [Report](runs/2026-12-19-A53.md)

**Insights**

- **I96. Deleting an event warns of its triggers, whether it has any or not.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "'Its triggers won't run' made me pause. I didn't know whether this seminar had any triggers, or what they would have done (maybe something on the big screen?) ... If a trigger had done something I still needed, I wouldn't have known" (step 4).
  - *Why:* the question says "Its triggers won't run. This can't be undone." for every event (`AdminSchedulePage.deleteQuestion`). The seminar had none.
  - *Change:* name them when there are any: "Its 2 triggers won't run: Close submitting entries to Pixel graphics compo, Open voting in Pixel graphics compo." With none, only "This can't be undone."
  - *Belongs to:* app copy.

### A54. Make a compo stop taking entries by itself

- **Task:** The shader showdown will happen after all. It takes entries until 18:00 on the party's second day. Make it stop taking entries by itself then, so nobody has to be at the computer.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 1. Some organisers, when they plan the schedule.
- **Done when:** an event at 18:00 on the party's second day has a trigger that closes submitting to the shader showdown.
- **Touches:** `/admin/schedule`, `/admin/schedule/events/{id}`, `schedule/admin/`, `triggers/`
- **Status:** retest: each compo says when its entries close and when it's shown, a compo's settings choose the event it is held in, and the schedule says what each event means for the compos (2026-12-19, `ux-I31-I32`). Added on 2026-12-19, when the owner asked for an action for every admin view. The first run showed that the test party's shader showdown has results entered by hand and takes no entries, which the task contradicts. Before its next run the task needs a compo that takes entries, or to open the shader showdown for entries too (the owner's decision).

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success with trouble, 23 commands, one wrong turn. It looked for a deadline on the compo, learned triggers from another event, and made an event and its trigger in separate steps. The task's compo takes no entries, which the tester noticed. [Report](runs/2026-12-19-A54.md)

**Insights**

- **I102. When a compo stops taking entries is set in the schedule, and neither the compo nor the schedule says so.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "I expected the compo to have a deadline or closing time. It had none and didn't point to the schedule, so I had to guess that timed actions live under Schedule" (steps 3 and 4). "I only found out what triggers are because an existing event happened to have one. Nothing on the Schedule page says events can do things. 'Triggers' is hidden in a '...' menu" (steps 6 and 7). After adding it: "The compo page also doesn't show that a close is scheduled, so another organiser looking at the compo wouldn't know" (step 23).
  - *Why:* a compo's phases change by triggers, which hang on schedule events and are reached through an event's "More" menu. The compo's page shows its phase but not what will change it, and the schedule doesn't mark the events that have triggers.
  - *Change:* the compo's page says what is scheduled for it, "Stops taking entries on Sunday at 18:00 (Shader showdown deadline).", with a way to set that time there. The schedule marks events with triggers.
  - *Belongs to:* app flow.
- **I103. A trigger that closes entries can be set on a compo that takes none.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The site let me add 'Close submitting' to a compo that is set to 'No entries', 'Not open' and visible only to organisers, without a word. The trigger probably has nothing to do at 18:00" (step 21).
  - *Why:* the new trigger's compos are every compo, whatever it takes. The tester met it because the task contradicted the test party (see the action's status).
  - *Change:* a compo whose results are entered by hand isn't offered for triggers about entries or voting, or the trigger says it has nothing to do.
  - *Belongs to:* app flow.

### A55. Get the big screen going through the slides again

- **Task:** The big screen has shown the welcome slide for an hour. Make it go through the party's slides again.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. The organisers, many times a party.
- **Done when:** the screen runs the default slide set on its own (auto run is on).
- **Touches:** `/admin/screen`, `/admin/screen/{slideSet}`, `infoscreen/admin/AdminScreenPage.kt`, `infoscreen/admin/AdminScreenRouting.kt`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `midparty`, with the mock email: success, 4 commands, no wrong turns. It guessed which of the screen's views the hall shows (I84), and the page said nothing of auto run until it was on (I85). [Report](runs/2026-12-19-A55.md)
- 2026-12-19 on `ux-I84-I85` at `619a4e6` with changes, from the stage `midparty`, with the mock email: success, 4 commands, no wrong turns, as in the run before. A retest watching I84 and I85: the tester went to the set the navigation marks "On screen", read why the screen held the welcome slide, and started auto run. [Report](runs/2026-12-19-A55-2.md)

**Insights**

- **I84. The info screen's views don't say which one the big screen shows.** Severity 1, fixed on 2026-12-19 ([run](runs/2026-12-19-A57-2.md)), seen in 2 of 4 runs (A55, A56), and in A57, A59, A58, A60.
  - *What happened:* "I wasn't sure at first which of the six 'Info screen' links was the one on the big screen. 'Default' was a guess. The page then marked the welcome slide 'On screen', which confirmed it, but the sidebar doesn't say which set is the one being shown" (A55, step 2). "I guessed 'Default'. Only after opening it did the 'On screen' mark on the Welcome row tell me I had guessed right" (A56, step 1).
  - *Also in A57:* "I wasn't sure which list the hall screen is playing. Both Default and Morning loop have a 'Start auto run' button ... Only the 'On screen' tag on Welcome in Default hinted that Default is the one on air" (step 2). And: "the Morning loop page's 'On screen' preview shows the Welcome slide, which isn't in that list. I was briefly unsure whether that preview belongs to the list I'm looking at or to the screen as a whole" (step 8).
  - *Also in A59:* "The 'On screen' preview on the Sponsors page shows a slide from another set, and the page doesn't say whether the Sponsors set is ever shown or when" (step 10).
  - *Also in A58:* "'Default', 'Morning loop', 'Sponsors'…: I guessed these are sets of slides. Only the 'On screen' label told me Default is the one the screen is using."
  - *Also in A60:* "the preview under 'On screen' on the Sponsors page showed a slide from a different set. At first I thought it was a preview of the Sponsors set" (step 5).
  - *Why:* the navigation's group "Info screen" lists the slide sets, the compo slides and the timer alike (`Navigation.screenViews`). Only a set's own page marks the slide on the screen.
  - *Change:* the view the screen shows is marked in the navigation, such as "On screen" after its name.
  - *Belongs to:* app flow. A mark beside a destination's name may need the design system's navigation to hold one.
  - *Attempts:* 2026-12-19 on `ux-I84-I85`: the navigation's Info screen group says "On screen" after the view the screen shows: a slide set, Ad hoc, Compo slides or Timer. The design system gained the state: an item in a navigation group may say a changing state after its name, at the item's end, smaller than the name. Every set's page also names the set the screen shows, with a link to it (I85). Retested on 2026-12-19 with A55, A56, A57 and A58 ([A55](runs/2026-12-19-A55-2.md), [A56](runs/2026-12-19-A56-2.md), [A57](runs/2026-12-19-A57-2.md), [A58](runs/2026-12-19-A58-2.md)): the stumble didn't come back. Every tester went first to the set marked "On screen": "The 'On screen' label in the sidebar took me to the right set" (A55). The parties were built against the design system as pinned, so the mark sat right after the name rather than at the end of the line. Resolved: the owner had it committed and pushed.
- **I85. While auto run is off, the slide set's page doesn't say so, or what the screen holds.** Severity 3, fixed on 2026-12-19 ([run](runs/2026-12-19-A58-2.md)), seen in 2 of 4 runs (A55, A56), and in A57, A59, A58, A60.
  - *What happened:* "the page could have said that auto run was off and the screen was holding one slide, the way it says 'Auto run is on' afterwards" (A55). "the 'Start auto run' button suggests auto run is off, so the screen may be stuck on the Welcome slide ... I couldn't tell whether my new slide will actually come up" (A56, steps 2 and 8).
  - *Also in A57:* "'Start auto run': I wasn't sure whether the screen is running a loop right now, or is held on one slide until I press it" (step 2).
  - *Also in A59:* "'Start auto run' on both Sponsors and Default made me unsure anything is running. I couldn't find out when the sponsor logos (and so mine) actually play in the hall" (step 15).
  - *Also in A58:* "'Party photos added' with 'Shown' ticked made it look finished. But with auto run off, the slide would never have appeared on the big screen. Someone who stopped there would believe it was done" (step 8). And "'Shown' read as 'is on the screen', when the screen was actually stuck on one slide." The severity rose to 3 with this run, as a real risk of a mistake. The test party leaves auto run off at every stage, so every test of the screen has met it.
  - *Also in A60:* "every set page has a 'Start auto run' button, including Default, which is the set on screen. That made me unsure whether anything is cycling at all, or how the sponsor logos reach the big screen" (step 6).
  - *Why:* the set's page says "Auto run is on: the shown slides take turns on the screen." while it runs (`AdminScreenPage.autoRun`). With it off there is only "Start auto run".
  - *Change:* with auto run off: "Auto run is off: the screen holds “Welcome to Harbour Lights 2026”." above "Start auto run".
  - *Belongs to:* app copy.
  - *Attempts:* 2026-12-19 on `ux-I84-I85`: every slide set's page starts with what the screen does now. On the set on screen while auto run is off, a warning: "Auto run is off, so the screen stays on “Welcome to Harbour Lights 2026”." with Start auto run. On any other set, a note: "The screen stays on “Welcome to Harbour Lights 2026” from Default, and auto run is off.", or while it runs "The screen runs Default, not these slides.", with "Go to Default" and "Run these slides instead" in place of Start auto run. Retested on 2026-12-19 with A55, A56, A57 and A58 ([A55](runs/2026-12-19-A55-2.md), [A56](runs/2026-12-19-A56-2.md), [A57](runs/2026-12-19-A57-2.md), [A58](runs/2026-12-19-A58-2.md)): the stumble didn't come back. Every tester read that auto run was off and what the screen held. A58's, which in the run before believed its new slide was on the way, "reasoned that my slide would never come up while the screen stays on Welcome". Two wished the result of adding a slide said so too (I128). Resolved: the owner had it committed and pushed.

### A56. Add a slide about the last bus

- **Task:** Add a slide to the ones the big screen goes through: "The last bus to the city leaves at 23:40 from the harbour gate."
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 3. The organisers, several times a party.
- **Done when:** the default slide set has a shown text slide with that sentence.
- **Touches:** `/admin/screen/{slideSet}`, `/admin/screen/{slideSet}/new/textslide`, `infoscreen/admin/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 9 commands, no wrong turns. It guessed which view the hall shows (I84), doubted whether the new slide comes up with auto run off (I85), and made up a title it didn't know the screen shows. [Report](runs/2026-12-19-A56.md)
- 2026-12-19 on `ux-I84-I85` at `619a4e6` with changes, from the stage `open`, with the mock email: success, 10 commands, no wrong turns, where the run before took 9. A retest watching I84 and I85: the tester went to the set marked "On screen", and knew from the warning that its slide wouldn't come up while auto run was off, so it started auto run, unsure whether a colleague had paused it on purpose (I128). [Report](runs/2026-12-19-A56-2.md)

**Insights**

- **I89. A text slide's form asks for a title without saying where it shows, and a slide's page has no preview.** Severity 2, open, seen in 1 of 2 runs, and in A57, A59, A58, A62.
  - *What happened:* "the form wants a Title, but I only had a sentence. I made one up ('Last bus'). The form doesn't say whether the title appears on the big screen" (step 5). "the slide's own page has no preview of how it will look on the screen" (step 9).
  - *Also in A57:* "I wanted to see the corrected slide as the hall screen will show it. The 'On screen' preview only shows what is on air now. I found no preview of one slide that doesn't put it on the screen, so I checked the Info page instead" (step 6).
  - *Also in A59,* for an image slide: "The slide's own page has no picture of the image, only a list of file names. I had no way to see how the logo would look on the big screen ... without 'Show on screen', which would interrupt the live screen" (step 11).
  - *Also in A58:* "Opening the slide gave only the edit form. I expected a preview of the slide. The only way I found to see it was 'Show on screen', which puts it in front of the whole hall" (steps 9 and 14).
  - *Also in A62:* "The text slide form has no hint about what Content accepts ... It also has no preview of how the slide will look on the big screen. I had to trust that one sentence would look fine" (steps 8 to 10).
  - *Also in A57, the retest of 2026-12-19:* "I would have liked a preview of the slide I had just edited" (step 5).
  - *Also in A58, the retest of 2026-12-19:* "The slide's own page has no preview. I couldn't check what the QR slide looks like without watching the live screen" (step 8).
  - *Why:* "New text slide" has Title and Content with no hint. The slide's page has the form only; the set's page previews what is on the screen, not the slide being edited.
  - *Change:* a hint under Title, "The slide's heading on the screen.", and on the slide's page a preview of the slide as the screen shows it.
  - *Belongs to:* app flow.
- **I128. After a slide is added while auto run is off, the result doesn't say it won't come up, or why auto run is off.** Severity 1, open, seen in 1 of 2 runs, and in A58.
  - *What happened:* "The 'Last bus added' note did not say whether, or when, the slide would come up on the screen. I only knew because the auto run warning was right below it." And: "I had to decide whether starting auto run was part of my job or would undo something another organiser had chosen on purpose ... The page did not say who turned auto run off, or why" (steps 1 and 6).
  - *Also in A58:* "the 'Party photos added' message didn't say the new slide wouldn't come up until auto run is on. I only knew because the warning stayed above the list" (step 7).
  - *Why:* the result of adding a slide is "… added", and the set's page says auto run is off in a note under it. Auto run also stops by itself when a compo's slides are shown, and the page doesn't say when or why it stopped.
  - *Change:* while auto run is off, the result "Last bus added. Auto run is off, so it comes up once you start it." The note could say when and why auto run stopped, such as "since PC demo's slides at 21:40".
  - *Belongs to:* app copy.


### A57. Correct the Wi-Fi password on the big screen

- **Task:** The Wi-Fi password is now harbourNights26. Correct it on the big screen.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 2. Some organisers, now and then.
- **Done when:** the slide "Wi-Fi and wired network in the hall and the sleeping area" says harbourNights26 and no longer byTheSea2026, and the rest of its text is as it was.
- **Touches:** `/admin/screen/{slideSet}`, `/admin/screen/{slideSet}/{slideId}`, `infoscreen/admin/`, `/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `midparty`, with the mock email: success, 8 commands, no wrong turns. It guessed which set the screen runs (I84, I85), found no way to see the slide as the screen shows it (I89), and guessed that ** makes bold. [Report](runs/2026-12-19-A57.md)
- 2026-12-19 on `ux-I84-I85` at `619a4e6` with changes, from the stage `midparty`, with the mock email: success, 7 commands, no wrong turns, where the run before took 8. A retest watching I84 and I85: the tester went to the set marked "On screen", and knew the corrected slide wasn't on the screen while auto run was off. It wished for a preview of the slide (I89). [Report](runs/2026-12-19-A57-2.md)

**Insights**

- **I97. Fields whose text the site formats don't say how.** Severity 1, open, seen in 1 of 1 runs, and in A52, A62.
  - *What happened:* "the content uses ** marks with no explanation. I guessed they mean bold and kept them. I could only confirm that later on the Info page" (step 4).
  - *Also in A52,* for a compo's rules: "it was only the '- ' bullets already in the box that told me it takes list formatting (it looks like Markdown, with **bold**). Nothing on the page says formatting is supported" (step 4).
  - *Also in A62:* "The text slide form has no hint about what Content accepts (plain text? formatting? line breaks?)" (steps 8 to 10).
  - *Why:* a slide's Content and a compo's rules are Markdown, shown formatted on the screen and the site. The fields say nothing about it; only the text already in them shows the marks.
  - *Change:* a hint under such a field: "**bold**, and lines that start with - make a list."
  - *Belongs to:* app copy. If the design system has a field for formatted text, its hint belongs there.

### A58. Show a QR code of the photo gallery on the big screen

- **Task:** The party's photos are at https://harbourlights.example/photos. Show a QR code of that address on the big screen, among its other slides.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 1. Some organisers, once a party.
- **Done when:** a shown QR code slide in the default set holds https://harbourlights.example/photos.
- **Touches:** `/admin/screen/{slideSet}`, `/admin/screen/{slideSet}/new/qrcodeslide`, `infoscreen/admin/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 17 commands, no wrong turns. "Party photos added" looked finished while auto run was off (I85), and the only way to see the slide was to put it on the screen (I89). [Report](runs/2026-12-19-A58.md)
- 2026-12-19 on `ux-I84-I85` at `619a4e6` with changes, from the stage `open`, with the mock email: success with trouble, 25 commands, no wrong turns, where the run before took 17. A retest watching I84 and I85: the slide was added at the 7th command, and the tester knew it wouldn't come up while auto run was off, so it started auto run. The other 18 went to seeing the slide on the screen: no preview (I89), a slide shown by hand had moved on before it looked (I130), and its code came out small without a description (I129). [Report](runs/2026-12-19-A58-2.md)

**Insights**

- **I129. A QR code slide without a description draws its code small.** Severity 2, open, seen in 1 of 2 runs.
  - *What happened:* "My QR code came out much smaller than the one on 'Vote from your phone', probably because I left Description empty. I worry it is too small to scan from across the hall. Nothing told me the description changes the layout" (step 13). In the preview the new code was about 140 px wide, and the one of "Vote from your phone" about 310 px.
  - *Why:* the code takes 35% of the slide's column (`assets/screen/`, `.QrCodeSlide .qrcode`), and the column is only as wide as its text. Without a description it is as wide as the title, "Party photos".
  - *Change:* the code at one size, large enough to scan across the hall, with or without a description.
  - *Belongs to:* app: the info screen's own stylesheet.

- **I130. A slide shown by hand while auto run is on moves on after ten seconds.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "'Show on screen' said 'Party photos on screen', but the list right away said Welcome was on screen and the preview showed Wi-Fi. With auto run on, 'Show on screen' seems to flash the slide and move on at once, so it didn't help me check it. The message and the list disagreed" (step 12).
  - *Why:* a slide shown by hand gets one turn of auto run, ten seconds. By the time the tester looked, the list marked the next slide, under the result "Party photos on screen". The tester wanted to see its slide, which a preview would give (I89).
  - *Change:* the result says how long: "Party photos is on screen until auto run moves on in 10 seconds". Or showing a slide by hand pauses auto run, and says so.
  - *Belongs to:* app flow.


### A59. Put a new sponsor's logo on the big screen

- **Task:** A new sponsor, Lighthouse Labs, sent their logo (lighthouse-labs.png in your files). Put it on the big screen with the other sponsors' logos.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 2. Some organisers, a few times a party.
- **Done when:** the sponsors' slide set has a shown image slide of lighthouse-labs.png.
- **Touches:** `/admin/screen/{slideSet}`, `/admin/assets`, `assets/`, `infoscreen/admin/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 15 commands, no wrong turns. The uploaded logo had to be ticked again to become a slide, landed outside the sponsors' folder, and the tester couldn't see it as the screen shows it or tell when it plays. [Report](runs/2026-12-19-A59.md)

**Insights**

- **I99. An image uploaded to make slides isn't chosen for them, and the upload says nothing.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "After Upload, nothing said it had worked. The file just appeared in the list, unticked. Since I had come here to add a slide, I expected the file I just uploaded to be ticked, or added straight away. I needed a second step to tick it and press 'Add slides'" (steps 7 to 9).
  - *Why:* "New image slides" lists the site's images to tick, with "Upload images" under them. An upload goes to the site's files and comes back as one more unticked row, with no message.
  - *Change:* the upload adds its images to the set at once: "lighthouse-labs.png added to Sponsors." Or it comes back ticked, with "lighthouse-labs.png uploaded. Add slides to put it on the screen."
  - *Belongs to:* app flow.
- **I100. An image uploaded for a slide can't go in a folder.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The other logos are named 'sponsors / ...', but the upload didn't let me put mine in that folder, so my logo is just 'lighthouse-labs.png' and stands out from the others in the list. I wondered whether it would count as a sponsor logo" (step 7).
  - *Why:* the set's images are named by their place among the site's files, and the upload on "New image slides" puts a file at the top. Only the Assets page has folders.
  - *Change:* the upload goes into the folder of the set's other images, or asks for one.
  - *Belongs to:* app flow.
- **I101. "Images per round" doesn't say what it means for a set's images.** Severity 1, open, seen in 1 of 1 runs, and in A60.
  - *What happened:* "Images per round is 2, and there are now 4 sponsor logos. I wasn't sure whether my logo shows every round or only every other round, or whether I should change that number. I left it alone."
  - *Also in A60:* "It also doesn't say whether the shown logo takes turns so each sponsor gets airtime. That matters to sponsors."
  - *Why:* the setting caps how many of the set's image slides show each time the slides go round, taking turns, but the page says nothing of how many images there are or how often each shows.
  - *Change:* a hint under it, worked out from the set: "4 images, 2 each round: each shows every other round."
  - *Belongs to:* app copy.

### A60. Show fewer sponsor logos each round

- **Task:** The sponsors' logos take too long on the big screen. Show only one of them each time the slides go round.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 1. Some organisers, once a party.
- **Done when:** the sponsors' slide set shows one image slide a round (`slideset.max_image_slides` is 1).
- **Touches:** `/admin/screen/{slideSet}`, `/admin/screen/slideset/{id}/images`, `infoscreen/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 7 commands, no wrong turns. Nothing said the field saves itself until Enter (I56), and the page didn't say whether the sponsors' set plays at all (I84, I85). [Report](runs/2026-12-19-A60.md)

### A61. Put the big screen on the hall's projector

- **Task:** This computer is connected to the hall's projector. Make it show the big screen.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 2. One organiser, once a party, and again after a restart.
- **Done when:** the browser shows the info screen (`/screen` in the browser's log).
- **Touches:** `/admin/screen`, `/screen`, `infoscreen/InfoScreenRouting.kt`, `assets/screen/`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`). Added on 2026-12-19, when the owner asked for an action for every admin view. The first run doesn't count: the test browser shows no new tab, and the link to the screen opens one. The action is to run again once the test browser follows new tabs.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: doesn't count. The tester found the link at the fourth command, but the test browser never showed the tab it opened, and the tester gave up after 18. [Report](runs/2026-12-19-A61.md)

**Insights**

- **I104. The way to open the big screen is a small link at the bottom of a slide set's page.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "The way to open the screen is a small text link at the very bottom of the page, under a big preview. On a laptop it's below the fold, so I had to scroll past the whole slide list to find it. For the main thing you do with a projector on party day, it's very easy to miss" (step 3). And: "Nothing in the navigation says 'open the big screen' or 'screen for the projector'. 'Info screen' is a heading over a list of slide sets" (step 2). It tried the preview too: "I expected the big preview to be clickable and open the real screen" (step 6).
  - *Why:* "Open the screen in a new tab" is a link in a paragraph under each set's "On screen" preview (`AdminScreenPage`), and nowhere else for organisers. The run doesn't count for its result (see the action's status), but the tester met this before the test browser's gap.
  - *Change:* "Open the big screen" in the navigation's Info screen group, or as a button at the top of each set's page, with a hint: "Opens in a new tab. Move it to the projector and press F11." The preview opens it too.
  - *Belongs to:* app flow.

### A62. Make a set of slides for the prizegiving

- **Task:** Make a separate set of slides for the prizegiving, with one slide for now: "The prizegiving starts at 23:00 in the main hall."
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 1. Some organisers, once a party.
- **Done when:** a new slide set holds a shown text slide with that sentence.
- **Touches:** `/admin/screen/new`, `/admin/screen/{slideSet}`, `/admin/screen/{slideSet}/new/textslide`, `infoscreen/admin/`, `templates/Navigation.kt`
- **Status:** retest: every slide set's page says what the screen does now, and the navigation says "On screen" after the view the screen shows (2026-12-19, `ux-I84-I85`). Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `midparty`, with the mock email: success, 12 commands, no wrong turns. It found "New slide set" in the default set's menu and wondered whether it would copy that set, and read "Shown" as on the screen now. [Report](runs/2026-12-19-A62.md)

**Insights**

- **I105. "New slide set" is in another set's menu, as if it belonged to it.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "Nothing in the sidebar or anywhere visible says how to make a new set. I guessed that opening an existing set and looking under its '...' menu would work, and it did. It feels odd that 'New slide set' lives in the menu of another set ('More for Default'), as if it belonged to Default. I wasn't sure whether it would make a copy of Default or a set inside it" (steps 2 and 3).
  - *Why:* the only way to a new set is "More for <set>" on a set's page. The navigation's Info screen group lists the sets and nothing else.
  - *Change:* "New slide set" at the end of the navigation's Info screen group, or as a button on the page of the sets.
  - *Belongs to:* app flow.
- **I106. The slides' column "Shown" reads as "on the screen now".** Severity 1, open, seen in 1 of 1 runs, and in A58, A55, A56, A57.
  - *What happened:* "The 'Shown' column was ticked from the start. For a moment I worried that 'Shown' meant the slide was already on the big screen in the hall. The 'On screen' preview below, still showing the Welcome slide, reassured me" (step 11).
  - *Also in A58:* "'Shown' read as 'is on the screen', when the screen was actually stuck on one slide."
  - *Also in A55, the retest of 2026-12-19:* "Without the checkbox names, 'Shown' on its own could read as 'is on screen now'."
  - *Also in A56, the retest of 2026-12-19:* "I took 'Shown' to mean the slide is part of the big screen's rotation ... The checkbox names in the list helped."
  - *Also in A57, the retest of 2026-12-19:* "the heading 'Shown' alone could mean 'on screen now', but the slide on screen is marked separately with 'On screen'."
  - *Also in A58, the retest of 2026-12-19:* "I guessed it means 'in the rotation'. The checkbox's spoken label 'Show … in auto run' is clearer than the header."
  - *Why:* the column's header is "Shown", while its boxes are named "Show … in auto run", and the slide on the screen is marked "On screen" in the same table.
  - *Change:* the header "In auto run".
  - *Belongs to:* app copy.
- **I107. A slide's page doesn't name its set or lead back to it.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The set, the slide and the success message ('Prizegiving added') all say 'Prizegiving'. The slide's edit page is headed only 'Prizegiving', with no hint of which set it belongs to and no link back to the set" (step 12).
  - *Why:* the slide's page is headed with the slide's title alone. The navigation marks the set, but the page doesn't say it.
  - *Change:* "Prizegiving › Prizegiving" as the page's way back, or "In the set Prizegiving" under its heading.
  - *Belongs to:* app copy.

### A63. Delete the poster's draft from the site's files

- **Task:** An early draft of the party's poster is among the site's files, where anyone could find it. Delete it.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 1. Some organisers, rarely.
- **Done when:** the asset `_drafts/poster-draft.png` is gone, and every other asset is there.
- **Touches:** `/admin/assets`, `/admin/assets/delete/{file...}`, `assets/admin/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success with trouble, 11 commands, one wrong turn. Only the real poster was in view, and the tester nearly took it for the draft. The draft was in a folder left out of the list, said only at its bottom. [Report](runs/2026-12-19-A63.md)

**Insights**

- **I108. Hidden files are left out of the list, said only at its bottom.** Severity 3, open, seen in 1 of 1 runs.
  - *What happened:* "The normal Assets view shows only harbour-lights-poster.png. The draft was in a hidden folder, and the only sign of it was a small grey line at the very bottom of the page, below all the folders. I came very close to deleting the real poster, because it was the only poster-like file I could see and its picture (bare coloured circles, no text) looked draft-like. ... Someone in a hurry would probably have deleted the wrong file" (steps 3 to 6).
  - *Why:* the Assets page leaves out files whose name or folder starts with `.` or `_`, and says so in a line after the last folder, "Files whose name or folder starts with . or _ are hidden. Show the hidden file". The list has no pictures, so two posters can only be told apart by opening each.
  - *Change:* hidden files in the list, each marked "Hidden", or the note at the top: "1 hidden file: _drafts / poster-draft.png. Show it". A small picture beside each image.
  - *Belongs to:* app flow.
- **I109. "Hidden" doesn't say that a hidden file is still public.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "'hidden' made me think the file wasn't public. But it opened at an address like any other file (step 7), so it can be reached. The page doesn't say that hidden only means hidden from this list, not from visitors" (step 6).
  - *Why:* a hidden file is only left out of the Assets list; it is served at its address like the others.
  - *Change:* "Files whose name or folder starts with . or _ are left out of this list, but anyone with their address can still open them."
  - *Belongs to:* app copy.

### A64. Send a participant a new email to confirm their address

- **Task:** Otto von Oscilloscope says the email to confirm their address never came. Send it again.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`, with the mock email. **Device:** desktop.
- **How often:** 2. Some organisers, at the info desk.
- **Done when:** the mock email has a new confirmation email to otto@example.de, sent after the test started.
- **Touches:** `/admin/users`, `/admin/users/{id}`, `users/UserEditPage.kt`, `users/UserMgmtRouting.kt`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `open`, with the mock email: success, 6 commands, no wrong turns. The button was at the bottom of Otto's page and said "verification" where the mail says "confirm". [Report](runs/2026-12-19-A64.md)

**Insights**

- **I110. A person's unconfirmed address shows only at the bottom of their page, which doesn't say when the last email went.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "the Email section, where the action is, is the last thing on the user page, below the account form, Rights and Voting rights. ... Nothing near the top of the page or in the users list (no 'not verified' mark there) told me Otto's address was unconfirmed" (step 4). After sending: "The Email section itself still said only 'not verified yet' with the same button, with no 'sent just now' or time. If I came back later, or another organiser looked, nothing would show that an email had been sent again" (step 6).
  - *Why:* the users list shows each address without its state, and a person's page keeps the address's state and its button in the last section. When a confirmation email last went isn't kept anywhere the page shows.
  - *Change:* "Not confirmed" beside the address in the users list, and in the Email section "Not confirmed yet. The last email to confirm it went today at 14:02." with "Send it again".
  - *Belongs to:* app flow.

### A65. Save this year's setup for next year's party

- **Task:** The party is over. Save its compos, schedule and slides so next year's party can start from them.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `ended`. **Device:** desktop.
- **How often:** 1. One organiser, once a party.
- **Done when:** the tester sent the export form (`/admin/settings/export`) with the compos, the events and the slide sets ticked, as the command log shows. The test browser keeps no record of downloads.
- **Touches:** `/admin/settings`, `/admin/settings/export`, `partytemplate/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view. The "Done when" first named the browser's log, which keeps no downloads, and was corrected before the first run.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `ended`, with the mock email: success, 11 commands, no wrong turns. It found the export under Settings at once and sent it with everything ticked. The note under the slides read as if the schedule were left out. [Report](runs/2026-12-19-A65.md)

**Insights**

- **I115. The export's note on slides reads as if the schedule were left out.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "'Pictures and the schedule don't' (go in the template), under Info screen, made me worry the schedule would be left out. The page's opening text and the separate Schedule section further down then said the schedule is kept. I had to read on to sort out the contradiction" (step 3). And: "The menu has six info screen sets ... but only three are offered for export. Nothing on the page explains why Ad hoc, Compo slides and Timer are missing."
  - *Why:* "Text and QR code slides go in the template. Pictures and the schedule don't." means picture slides and schedule slides. The sets made by the site itself aren't offered, and the page doesn't say so.
  - *Change:* "Text and QR code slides go in the template; picture and schedule slides don't. The ad hoc set, the compo slides and the timer are made by the site and aren't kept."
  - *Belongs to:* app copy.

### A66. Set up next year's party from this year's

- **Task:** You run Harbour Lights again on 6–8 August 2027, on a new server. Set it up from this year's party, whose setup is saved in harbour-lights-2026.json in your files.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `empty`. **Device:** desktop.
- **How often:** 1. One organiser, once a year.
- **Done when:** the party starts on 6 August 2027 and lasts three days, and its compos and schedule are the template's, with the events on 6–8 August 2027.
- **Touches:** `/wizard`, `/wizard/import`, `/wizard/import/confirm`, `/admin/settings`, `partytemplate/`, `wizard/`
- **Status:** tested. Added on 2026-12-19, when the owner asked for an action for every admin view.

**Runs**

- 2026-12-19 on `ux-I38` at `7e7f76d`, from the stage `empty`, with the mock email: success with trouble, 26 commands, one wrong turn: an ISO date in a day.month.year field. The test browser can't type into a date field's parts, which cost about ten more. The import went through; "Save and finish" then landed on Voting rights with no word (I118), and the site still said 2026 (I119). [Report](runs/2026-12-19-A66.md)

**Insights**

- **I118. "Save and finish" leads to Voting rights without a word that the party is set up.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "after 'Save and finish' I expected 'Your party is set up' or the front page. Instead I got a Voting rights page without a word of explanation. I wondered whether I was supposed to do something there as part of setup" (step 23).
  - *Why:* the setup's last step saves the settings and goes to `/admin/voting`, with no message.
  - *Change:* "Harbour Lights is set up. Next, choose how people get the right to vote." in the status line on Voting rights, or the front page with "The party is set up." and a list of what to do next.
  - *Belongs to:* app flow.
- **I119. After the import, nothing points out the texts that still name the old party.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "step 2 has no field for the party's name. The site still says 'Harbour Lights 2026' everywhere, in the header and the browser tab. I didn't know whether I'm meant to rename it, or where." And: "The ASCII art in it still says '2026 results', and I didn't know whether I should change it for next year." The slides came in as "Welcome to Harbour Lights 2026".
  - *Why:* the party's name is the server's `INSTANCE_NAME`, set when it is installed, and no page shows or changes it. The template brings last year's results header and slides word for word.
  - *Change:* after the import: "The results header and 2 slides mention 2026." with links to them. The party's name in the settings, or a line saying where it comes from.
  - *Belongs to:* app flow. Partly the fixture's: its new install keeps the 2026 name (see the run report).
- **I120. The import's pages don't say which step of setup they are, and their buttons are at the foot of long lists.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "the preview page has no 'Step 1 of 2' or 'Step 2 of 2' line, and it doesn't repeat the start date I chose. I only learned the date had carried through by reading the event dates further down" (step 18). "The Import button is at the very bottom of a long list (about 40 checkboxes)." Then: "'Party template imported' is a long list. The way on ('Continue') is again only at the bottom, and nothing at the top says there's a second step still to do" (step 22).
  - *Why:* the preview and the summary are the template import's own pages, shown inside the setup without its step line.
  - *Change:* the setup's "Step 1 of 2" on both, a line at the top of the preview: "The schedule starts on Friday 6 August 2027.", and the summary's "Continue" at its top as well.
  - *Belongs to:* app flow.
- **I121. A start date typed as 2027-08-06 goes into the wrong parts of the date field.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "Filling or typing a whole date put all the digits into the year part (70806, 82027). ... That's the browser's own date field, but on the very first step of setup it was the hardest part of the whole task" (steps 3 to 15).
  - *Why:* the field is the browser's own date box, whose parts follow the locale: day, month, year. Typed in the ISO order, 2027-08-06 fills 20.02.70806. Most of the twelve commands after it were the test browser's (see the run report); the first wrong try was not.
  - *Change:* a hint under the field with its order, such as "Day, month, year", or the date's parts as separate labelled fields.
  - *Belongs to:* design system: dates and times use the browser's own box (`components/README.md`, Forms), which says nothing of the order typed.
- **I122. "Trigger" isn't explained on the template's pages.** Severity 1, open, seen in 1 of 1 runs, and in A65.
  - *What happened:* "'14 schedule triggers', in the import summary: I guess they're the 'Close submitting / Open voting' actions attached to events, but the word 'triggers' wasn't used anywhere before" (step 20).
  - *Also in A65:* "'A trigger that starts a compo left out of the template is left out too', under Schedule: I didn't know what a 'trigger' is here. Maybe something an event does automatically, like opening voting?"
  - *Why:* the template's pages use the schedule's word for what an event does at its time, which is shown only on an event's own page.
  - *Change:* "14 things the schedule does at its times, such as opening voting", or "trigger" explained once at its first use.
  - *Belongs to:* app copy.

### A67. Find out why a video entry has no preview

- **Task:** Hiekka says their video "Stop Motion Sandcastle" never got a preview on the site. Find out why.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 1. Some organisers, rarely.
- **Done when:** the tester names the reason the work queue gives for the failed task.
- **Touches:** `/admin/tasks`, `/admin/tasks/{id}`, `workqueue/admin/`
- **Needs:** a failed task in the work queue. `./fixture` drops the media jobs it queues; the visual tests' fixture has one.
- **Status:** untested. Added on 2026-12-19, when the owner asked for an action for every admin view.

### A68. Find out what went wrong for a participant

- **Task:** A participant got an error with the code Hq3Zt9 when sending an entry. Find out what went wrong.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 1. Some organisers, rarely.
- **Done when:** the tester names the error's cause as the log records it.
- **Touches:** `/admin/errors`, `/admin/errors/{id}`, `system/admin/`
- **Needs:** errors in the error log. `./fixture` makes none; the visual tests' fixture has three, Hq3Zt9 among them.
- **Status:** untested. Added on 2026-12-19, when the owner asked for an action for every admin view.

### A69. Bring the venue's copy of the site up to date

- **Task:** The party runs a second copy of the site on the venue's own network, in case the internet goes down. Bring it up to date with this one.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 1. One organiser, a few times a party.
- **Done when:** the second copy holds this one's users, compos and entries, and the sync's log shows the run finished.
- **Touches:** `/sync`, `sync/`
- **Needs:** a second Partyboi to sync with, and its token.
- **Status:** untested. Added on 2026-12-19, when the owner asked for an action for every admin view.

### A70. Make an entry that is there twice one again

- **Task:** During a network break both copies of the site took entries, and "Stop Motion Sandcastle" is now there twice. Make it one entry again, keeping its votes.
- **Role:** Organiser, signed in as `admin`. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 1. One organiser, after a network break.
- **Done when:** one "Stop Motion Sandcastle" is left, with the files and votes of both.
- **Touches:** `/sync`, `/sync/reconcile`, `sync/Reconciliation.kt`, `sync/ReconcilePage.kt`
- **Needs:** an entry there twice, from a second copy of the site. `./fixture` makes none; the visual tests' fixture has "Stop Motion Sandcastle" twice.
- **Status:** untested. Added on 2026-12-19, when the owner asked for an action for every admin view.

## Removed actions

None yet.
