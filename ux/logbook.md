# Interaction research logbook

This is Partyboi, a demoparty competition and info screen management system.

Surveyed at `5065c5e` on 2026-12-15, again at `91b852a` with the uncommitted changes on `ux-I1-I2-I6` on 2026-12-16, at `7417e38` with the uncommitted changes on `ux-I4` the same day, and at `5315f68` with those on `ux-I8`. Surveyed again at `dab140c` on `main` on 2026-12-16, after the voting rights redesign, and on 2026-12-17 with the uncommitted `./fixture` on `main` (no change to the pages). On 2026-12-17 the `ux-I*` branches were merged into `main`, so the fixes of I1 to I8 are on it, after the retests above were run. Surveyed again at `4a56636` with the uncommitted changes on `ux-I10`: no page sends the organiser to the setup wizard any more, and every page offers it in a note until the party is set up. A17 changed with it, by the owner's word (dates only). The organiser actions that start at the stage `ready` don't meet the change. Surveyed again at `cdcf7cd` on `main` on 2026-12-18: the I10 change was committed as surveyed, and a dependency update changed no page. Every action now names the fixture's stage it starts at, and the ones whose details the party didn't hold use its own people and entries. Surveyed again the same day at `cdcf7cd` with the uncommitted changes on `ux-I26`: the voting page says the scale under each compo's heading, and "How voting works" no longer does. A3 is marked for a retest. Surveyed again the same day at `86d3052` with the uncommitted changes on `ux-I28`: each vote says what it saved, its points and its entry, in the status line, and in the note at the top of the page when it is posted with scripts off. A3 is marked for a retest. Surveyed again the same day at `bb60d2a` with the uncommitted changes on `ux-I30`: the Info page opens with "Coming up", the next three events, and a button to the whole schedule, which moved to its own page, `/schedule`, counted as Info's in the navigation. A2 is marked for a retest. A17 starts at `/` too, at a party with no schedule, where it meets only "The schedule will be published soon.", now above the organisers' notes on a narrow window and in the same place on its desktop.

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
  so a task names the party's day, not a weekday. The schedule's triggers run on the real clock: an event whose time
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
- **Files for uploads:** none yet. `ux/files/` gets them when an action that needs one can be tested.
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
| A1 | Visitor | Create yourself a user account. | 4 | Phone | 2026-12-16 | Success | 3 |
| A2 | Participant | Find out when the demo compo starts. | 5 | Phone | 2026-12-18 | Success | 3 |
| A3 | Participant | Give your votes in the demo compo. | 5 | Phone | 2026-12-18 | Success | 1 |
| A4 | Participant | Get the right to vote with the key on your ticket. | 4 | Phone | 2026-12-18 | Retest | 1, in A1 |
| A5 | Visitor | See who won the demo compo. | 4 | Phone | 2026-12-18 | Success | 1 |
| A6 | Participant | Send your demo to the demo compo. | 3 | Desktop | | Needs | |
| A7 | Organiser | Tell everyone in the hall that pizza has arrived. | 3 | Desktop | | Untested | |
| A8 | Organiser | Show a ten-minute countdown before the next compo. | 3 | Desktop | | Untested | |
| A9 | Organiser | Show the demo compo's entries in the hall, one after another. | 3 | Desktop | | Untested | |
| A10 | Organiser | Let people vote in the demo compo. | 3 | Desktop | | Untested | |
| A11 | Organiser | Move the demo compo half an hour later. | 3 | Desktop | | Untested | |
| A12 | Participant | Put the final version of your demo in place of the one you sent. | 2 | Desktop | | Needs | |
| A13 | Organiser | Add a compo for 4k intros. | 2 | Desktop | | Untested | |
| A14 | Organiser | Put a demoscene quiz on the schedule. | 2 | Desktop | | Untested | |
| A15 | Organiser | Make vote keys for 100 visitors. | 2 | Desktop | 2026-12-17 | Success | 4, and 2 in A21 |
| A16 | Organiser | Make the demo compo's results public. | 2 | Desktop | | Untested | |
| A17 | Organiser | Give the party its dates. | 1 | Desktop | 2026-12-17 | Success | 3 |
| A18 | Organiser | Let a fellow organiser run the party with you. | 1 | Desktop | | Untested | |
| A19 | Participant | Get a new email to confirm your address. | 2 | Phone | | Untested | |
| A20 | Participant | You've forgotten your password: get back into your account. | 2 | Phone | | Untested | |
| A21 | Organiser | No printed vote keys this year: let everyone who confirms their email address vote. | 1 | Desktop | 2026-12-17 | Success | 7 |
| A22 | Organiser | Let only those who bought a ticket in advance vote, once they've confirmed their address. | 1 | Desktop | 2026-12-17 | Success | 4, in A21 |
| A23 | Organiser | Let everyone who confirms their email address vote, on a site that sends no email. | 1 | Desktop | 2026-12-17 | With trouble | 2, and 3 in A21 |
| A24 | Participant | Find out what you need to do to get the right to vote. | 3 | Phone | 2026-12-18 | Success | 1 |
| A25 | Organiser | Juho lost his ticket: let him vote anyway. | 2 | Desktop | | Untested | |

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
- **I5. "Register" means both creating an account and using a vote key.** Severity 1, open, seen in 1 of 6 runs of A1, and in A4's run of 2026-12-18.
  - *What happened:* on the profile, "Register a vote key" made the tester wonder whether it was the same kind of thing as creating an account. In A4, on the page "Register vote key" with its button of the same name: "clear enough on the page itself, though 'enter' or 'use' would feel more natural to me than 'register'."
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
- **I7. The message after signing up doesn't say whether the account needs the link first.** Severity 1, open again: called fixed on 2026-12-16 ([run](runs/2026-12-16-A1-3.md)), then seen in a later run, and kept open by the owner. Seen in 2 of 6 runs.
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
- **I9. On a phone, a password can't be shown while it's typed.** Severity 1, open, seen in 2 of 6 runs.
  - *What happened:* "on a phone I couldn't see the password I typed, and there was no 'show password' option. I could only check that both fields had the same number of dots" (2026-12-16, fourth run, steps 4 and 5). It typed it correctly, so the run cost nothing. The fifth run of 2026-12-16 said the same: "I couldn't tell whether my two passwords matched until I submitted".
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

**Insights**

- **I30. The schedule has no place in the navigation, and is the last thing on the Info page.** Severity 2, fixed on 2026-12-18 ([run](runs/2026-12-18-A2-2.md)), seen in 1 of 2 runs.
  - *What happened:* "The bottom bar has no 'Schedule', and the first screen of Info shows nothing about times. I didn't think of scrolling the Info page, because the top of it looked like general practical info (Wi-Fi, rules)" (step 1). It went to Compos instead and scrolled the whole page (steps 2 to 6), then came back and found the schedule "at the very bottom of Info, under Wi-Fi, voting and the code of conduct. On a phone that's several screens down" (step 7).
  - *Why:* the navigation has Info, Compos, Results, Entries and Voting. The schedule is the last section of Info, after the slides the organisers chose to show there, about two screens down on a phone. Its own page, `/schedule`, exists, and no link leads to it. An attendee checks the schedule more often than anything else on the site (A2 is used 5).
  - *Change:* make the schedule a destination of the navigation, with its own page.
  - *Belongs to:* app flow.
  - *Attempts:* 2026-12-18 on `ux-I30`: the Info page opens with "Coming up", the next three public events in the whole schedule's own rows, under their days counted from today ("Today", "Tomorrow", then the date), and a "Full schedule" button to `/schedule`, which the navigation counts as Info's. It is the first thing under "Info" on a phone and the top of the side column in a wide window, and the page refreshes itself when an event starts. Until the organisers have written something for the page, "Coming up" is the page. The whole schedule left the Info page for its own (owner's choice, from Schedule in the navigation bar with Entries in a group behind a menu button on phones, and the schedule moved above the organisers' notes). Retested on 2026-12-18 ([run](runs/2026-12-18-A2-2.md)): the stumble didn't come back. In the first screen the tester saw "Coming up" with "Full schedule" beside it and took the button: "It wasn't in 'Coming up', but the 'Full schedule' button sat right beside it." It found the answer in three commands. After the retest, the eye review of the changed screens led to two changes that don't touch its path: the design system now keeps the rule over a sheet that follows an aside put first in a split of one column, so on a phone the organisers' first note no longer reads as a row of "Coming up", and an Info page with nothing from the organisers no longer says "Nothing to share yet." under "Coming up". The owner called it resolved.
- **I31. The Compos page doesn't say when a compo is shown, or when its deadline is.** Severity 1, open, seen in 1 of 2 runs.
  - *What happened:* "I went to Compos because the demo compo is a compo. I expected each compo to say when it's shown, but none of them has a time, nor a link to the schedule. I scrolled the whole long page for nothing" (steps 2 to 5). It was the run's wrong turn, which I30 led to.
  - *Why:* each compo on `/compos` has its name, its rules and "Submit an entry". Its events in the schedule, the deadline and the showing, are tied to it by their triggers, and the page doesn't use them.
  - *Change:* under each compo's name: "Deadline Saturday 21:00. Shown Saturday 22:00."
  - *Belongs to:* app flow.
- **I32. A compo's deadline and its showing look alike in the schedule.** Severity 2, open, seen in 1 of 2 runs.
  - *What happened:* "The first thing I saw was 'PC demo deadline 21:00'. I nearly took that as the answer before seeing 'PC demo compo 22:00' further down. Both rows start with 'PC demo', so they're easy to mix up at a glance" (step 7). The deadline was the last row on the screen, and the showing was below it.
  - *Why:* the schedule gives every event the same row, a time and a name. The app knows which events close a compo's entries (their trigger), but only the name the organisers wrote tells them apart. Had the tester stopped at the deadline, it would have been a false success.
  - *Change:* mark an event that closes a compo's entries as a deadline, with the word and an icon before its name.
  - *Belongs to:* app flow.
- **I34. Under "Coming up", "Tomorrow" holds only its first event, and reads as the whole day.** Severity 2, open, seen in 1 of 1 runs.
  - *What happened:* "'Coming up' has a 'Tomorrow' section showing only breakfast, but the full schedule shows tomorrow (Saturday) is full of events, including the demo compo. Nothing said the list was cut short. If I had read 'Tomorrow' as all of tomorrow, I could have thought there was no demo compo tomorrow. The 'Full schedule' button right beside it kept me from relying on it" (step 1, in the second run).
  - *Why:* "Coming up" shows the next three events in the whole schedule's rows, under their days. In the evening the third falls on the next day, so that day's heading has one row of its twelve, laid out as the full schedule lays out a whole day. Nothing says that more follow. Made by the I30 attempt on `ux-I30`.
  - *Change:* say what the list leaves out, such as "9 more tomorrow" under the day's last row, or end the list at the end of today.
  - *Belongs to:* app copy.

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
- **I27. The compo just shown can be far down the voting page.** Severity 1, open, seen in 3 of 3 runs.
  - *What happened:* "the demo compo had just been shown, but the page opened on Tracked music. It took four scrolls past two other compos to reach PC demo, with no way to jump to a compo" (steps 2 to 6). Checking the votes afterwards took the same scrolls again (steps 10 to 15). In the second run of 2026-12-18 the PC demo was the fourth compo: "On a phone it took six scrolls through three other compos to reach it, and seven more after reloading to check." In the third: "I'd just watched the demo compo, so I expected to reach it more directly, for example with a jump to a compo or with the compo just shown at the top."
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
- **Status:** retest: the voting page it ends on says the scale under each compo's heading (I26, on `ux-I26`). The goal and the way there are the same. From 2026-12-18 it starts at the stage `voting`, with the fixture's unused ticket. Changed on 2026-12-16 at `776a0db`: the page says how this party gives voting rights, and its form for the key shows only while the party prints tickets. The goal is the same.

**Runs**

- 2026-12-18 on `main` at `cdcf7cd`, from the stage `voting`, with the mock email: success, 4 commands, no wrong turns. [Report](runs/2026-12-18-A4.md)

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

**Insights**

- **I33. The results page has no list of its compos.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "the Results page has no list of its compos and no way to jump to one. The demo compo is the fourth of seven, so on a phone I scrolled past three full tables before I reached it" (steps 3 to 5). Then "I couldn't tell how many compos the page held without scrolling all the way down", so it scrolled to the end to be sure there was no other demo compo (steps 6 and 7).
  - *Why:* `/results` is every compo's table, one after another, in the compos' order. On a phone a table of seven entries is more than a screen. It is the same pattern as the voting page (I27).
  - *Change:* under the heading, the compos as links to their tables, each with its winner: "PC demo: Saunatonttu Returns: The Steam Strikes Back".
  - *Belongs to:* app flow.

### A6. Send your demo to the demo compo

- **Task:** Send your demo "Cube Dance" by Sanna to the demo compo. The file is cubedance.zip.
- **Role:** Participant, signed in as `Sanna Leinonen`. **Starts at:** `/`, at the stage `open`. **Device:** desktop.
- **How often:** 3. Some attendees, once or a few times a party.
- **Done when:** an entry "Cube Dance" by Sanna with the file cubedance.zip is in the demo compo.
- **Touches:** `/entries`, `/entries/submit`, `/entries/submit/{compoId}`, `entries/`
- **Needs:** cubedance.zip in `ux/files/`
- **Status:** untested

### A7. Tell everyone in the hall that pizza has arrived

- **Task:** The pizza has arrived. Put a message for everyone in the hall on the big screen: "Pizza has arrived at the info desk".
- **Role:** Organiser. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. A few organisers, often during the party.
- **Done when:** the big screen (`/screen`) shows the message.
- **Touches:** `/admin/screen`, `/admin/screen/adhoc`, `infoscreen/`
- **Status:** untested

### A8. Show a ten-minute countdown before the next compo

- **Task:** The next compo starts in ten minutes. Show a countdown to it on the big screen.
- **Role:** Organiser. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. A few organisers, before every compo.
- **Done when:** the big screen shows a timer counting down from about ten minutes.
- **Touches:** `/admin/screen/timer`, `timer/`
- **Status:** untested

### A9. Show the demo compo's entries in the hall, one after another

- **Task:** The demo compo starts now. Show its entries on the big screen one after another, and move to the next entry when one has been shown.
- **Role:** Organiser. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 3. A few organisers, for every compo.
- **Done when:** the big screen has shown the first entry and then the second.
- **Touches:** `/admin/compos/{id}/run`, `/admin/screen/compos`, `compos/admin/`, `infoscreen/`
- **Status:** untested. From 2026-12-18 it starts at the stage `deadline`, with the PC demo's seven entries.

### A10. Let people vote in the demo compo

- **Task:** The demo compo has been shown. Let people vote in it now.
- **Role:** Organiser. **Starts at:** `/`, at the stage `deadline`. **Device:** desktop.
- **How often:** 3. A few organisers, after every compo.
- **Done when:** voting is open in the demo compo.
- **Touches:** `/admin/compos/{id}`, `/admin/compos/{id}/setVoting/{state}`, `compos/admin/`
- **Status:** untested. From 2026-12-18 it starts at the stage `deadline`. The PC demo compo's event at 22:00 on the second day opens voting by itself: test before then.

### A11. Move the demo compo half an hour later

- **Task:** The demo compo is late. Move it half an hour later, so that the schedule people see is right.
- **Role:** Organiser. **Starts at:** `/`, at the stage `midparty`. **Device:** desktop.
- **How often:** 3. A few organisers, several times a party.
- **Done when:** the PC demo compo's start in the schedule is 22:30 on the party's second day, 30 minutes later than it was.
- **Touches:** `/admin/schedule`, `/admin/schedule/events/{id}`, `/admin/schedule/events/{id}/shift`, `schedule/admin/`
- **Status:** untested. From 2026-12-18 it starts at the stage `midparty`, Saturday evening.

### A12. Put the final version of your demo in place of the one you sent

- **Task:** You fixed a bug in your demo "Beyond the Breakwater". Put the fixed version, beyond-the-breakwater-party.zip, in place of the file you sent.
- **Role:** Participant, signed in as `Pixelmancer`. **Starts at:** `/`, at the stage `entries`. **Device:** desktop.
- **How often:** 2. Some entrants, now and then before the deadline.
- **Done when:** the entry "Beyond the Breakwater" has the file beyond-the-breakwater-party.zip.
- **Touches:** `/entries`, `/entries/{id}`, `entries/`
- **Needs:** beyond-the-breakwater-party.zip in `ux/files/`
- **Status:** untested. Changed on 2026-12-18, before its first run: the entry is the party's own, which its entrant has sent three times already.

### A13. Add a compo for 4k intros

- **Task:** Add a compo for 4k intros, and let people send their entries to it.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 2. A few organisers, when they prepare a party.
- **Done when:** a compo for 4k intros exists, and it is open for entries.
- **Touches:** `/admin/compos`, `/admin/compos/{id}`, `compos/admin/`
- **Status:** untested

### A14. Put a demoscene quiz on the schedule

- **Task:** Put a demoscene quiz on the schedule, on the party's first day at 19:00.
- **Role:** Organiser. **Starts at:** `/`, at the stage `ready`. **Device:** desktop.
- **How often:** 2. A few organisers, when they prepare a party.
- **Done when:** the schedule people see has a demoscene quiz on the party's first day at 19:00.
- **Touches:** `/admin/schedule`, `/admin/schedule/events`, `schedule/admin/`
- **Status:** untested. Changed on 2026-12-18, before its first run: the party's schedule has its opening ceremony already, and its weekdays follow the day of the test.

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
- **Status:** untested. From 2026-12-18 it starts at the stage `voting`: the PC demo has votes, and its voting is still open on the site.

### A17. Give the party its dates

- **Task:** This year's party is from Friday 12 to Sunday 14 February 2027. Give the site those dates.
- **Role:** Organiser. **Starts at:** `/`, at the stage `empty`, a new install. **Device:** desktop.
- **How often:** 1. One organiser, once a party.
- **Done when:** the settings hold the start date 2027-02-12 and a party length of 3 days (`SettingsService.partyStartDate`, `SettingsService.partyDays`).
- **Touches:** `/`, `/admin/settings`, `/wizard`, `settings/`, `wizard/`, `templates/DsPage.kt`, `templates/Renderable.kt`
- **Status:** tested. Changed on 2026-12-17 by the owner, before its first run: the first survey asked for the party's name too, but the name comes from the server's configuration (`INSTANCE_NAME`), and no page can change it. It starts at a new install, where it retests I10.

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
- **Status:** untested. From 2026-12-18 it starts at the stage `entries`, whose Mikko is `Mikko Hämäläinen-Lindqvist`.

### A19. Get a new email to confirm your address

- **Task:** You never got the email that confirms your address, or you deleted it. Get a new one.
- **Role:** Participant whose email address isn't confirmed, signed in as `Kernel Panic Kim`. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 2. Some attendees, once, when the first mail went astray.
- **Done when:** a mail to confirm the address went to kim@kernelpanic.example after the tester started (`/test/mock-emails`).
- **Touches:** `/profile`, `/profile/send-verification`, `users/ProfilePage.kt`, `users/UserMgmtRouting.kt`, `auth/UserService.kt`
- **Status:** untested. Added on 2026-12-16, when the profile gained the way to do it. From 2026-12-18 it starts at the stage `entries`.

### A20. You've forgotten your password: get back into your account

- **Task:** You made an account here earlier, but you've forgotten its password. Get back into your account. Your email address is sanna.leinonen@example.fi.
- **Role:** Participant with an email address, signed out. **Starts at:** `/`, at the stage `entries`. **Device:** phone.
- **How often:** 2. Some attendees, once a party.
- **Done when:** `Sanna Leinonen` is signed in with a new password, and the old one, `harbour-lights`, no longer works.
- **Touches:** `/login`, `/reset-password`, `/reset-password/{code}`, `auth/PasswordResetPage.kt`, `auth/AuthRouting.kt`, `auth/UserService.kt`
- **Status:** untested. Added on 2026-12-16: the app had it all along, and the first survey missed it. Changed on 2026-12-18, before its first run: the address is the party's own Sanna's.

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
- **I11. The email list and its "verified" box look like part of every rule.** Severity 2, open, seen in 5 of 6 runs (A21 and A22 both times, A23 the first time).
  - *What happened:* with "Everyone who confirms their email address" chosen, the list and "Only once the email address is verified" stayed below, active and checked. "For a moment I wondered whether 'verified' was a second setting I also had to turn on for my choice. Their position under the list option was the only hint that they belong to it" (step 7). In A22, which needed them: "I wasn't sure whether 'Only once the email address is verified' applies only to the list or to everything" (step 5), and the list's hint "when the list decides" read as odd. In A23, with both disabled: the list "stands as its own section, but it seems to belong only to the 'on the list' option", and of the disabled box, ticked: "I couldn't tell whether that is already doing something." On 2026-12-17, A21: "For a moment I wasn't sure whether it also affects 'Everyone who confirms their email address', and whether I needed to keep it checked for my choice … Nothing on the page says so" (step 5). A22: "Nothing on the page changed when I chose the list option, so nothing confirmed that these fields were now in use" (step 3).
  - *Why:* the list and the box are fields of their own, a group gap below the radio group, the same whatever rule is chosen. Only the last rule uses them, and nothing groups them with it.
  - *Change:* put the list and its box inside the option "Those whose email address is on the list", shown only while it's chosen, as GOV.UK's radios reveal a related question.
  - *Belongs to:* design system: Radio group and Checkbox (`components/README.md`), which has no way for an option to carry fields of its own. Rule: P7.1 (grouping by proximity).
- **I12. The page says "confirms" and "verified" for the same thing.** Severity 1, open, seen in 5 of 6 runs (A21 and A22 both times, A23 the first time).
  - *What happened:* "two different words made me wonder whether they are different steps" (step 7). Part of the doubt in I11.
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

**Insights**

- **I29. The voting page asks for the confirmation, but the way to have the link sent again is on the profile.** Severity 1, open, seen in 1 of 1 runs.
  - *What happened:* "The Voting page says what to do, but it offers nothing if I can't find the email (spam, a typo in my address, it never came). I had to guess the resend button might be on Profile. I found it there, but I'd have expected it right under the message on the Voting page" (steps 3 and 4).
  - *Why:* the page says "Confirm your email address with the link we sent to kim@kernelpanic.example." and nothing else. `HowToVote` leads to the profile only when the user has no address (`toProfile`), not when the address is there but unconfirmed, and the profile is where "Send the link again" is.
  - *Change:* under the line, "Send the link again", the same button as on the profile.
  - *Belongs to:* app flow.

### A25. Juho lost his ticket: let him vote anyway

- **Task:** Juho lost the ticket with his vote key on it. He has an account on the site. Let him vote anyway.
- **Role:** Organiser. **Starts at:** `/`, at the stage `entries`. **Device:** desktop.
- **How often:** 2. One organiser, now and then during a party.
- **Done when:** the user `Juho` has voting rights.
- **Touches:** `/admin/users`, `/admin/users/{id}`, `/admin/users/{id}/rights`, `users/UserEditPage.kt`, `users/UserMgmtRouting.kt`, `/admin/voting`
- **Status:** untested. Added on 2026-12-16: an organiser's way to the right, which the first survey missed. Changed on 2026-12-18, before its first run: the party's Mikko has used his ticket, and Juho has none.

## Removed actions

None yet.
