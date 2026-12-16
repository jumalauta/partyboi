# Interaction research logbook

This is Partyboi, a demoparty competition and info screen management system.

Surveyed at `5065c5e` on 2026-12-15, again at `91b852a` with the uncommitted changes on `ux-I1-I2-I6` on 2026-12-16, at `7417e38` with the uncommitted changes on `ux-I4` the same day, and at `5315f68` with those on `ux-I8`.

## Running it for a test

- **Start:** from the repository's root, with the database below running:

  ```sh
  PORT=8130 DB_PORT=5436 DB_DATABASE=partyboi FILES=$PWD/build/ux-data/files SHARED_FILES=$PWD/build/ux-data/shared ./gradlew run -Pdevelopment -q --args="-P:email.mock=true"
  ```

  Then http://127.0.0.1:8130/. `-Pdevelopment` allows the default admin account. `-P:email.mock=true` turns on the mock email service (see Email). Without `--offline` the first build fetches what Gradle lacks.
- **Known state:** an empty party. Only the admin account exists, with no compos, no schedule and no slides. To put it back, stop the app and make a new database held in memory, apart from the dev database on 5432 and the design system's checks on 5435:

  ```sh
  docker image inspect partyboi-ds-db >/dev/null 2>&1 || docker build -q -t partyboi-ds-db db-dev
  docker rm -f partyboi-ux; docker run -d --name partyboi-ux -p 127.0.0.1:5436:5432 -e POSTGRES_PASSWORD=password -e POSTGRES_USER=postgres -e POSTGRES_DB=partyboi --tmpfs /var/lib/postgresql partyboi-ds-db
  until docker exec partyboi-ux pg_isready -h 127.0.0.1 -U postgres; do sleep 1; done
  rm -rf build/ux-data && mkdir -p build/ux-data/files build/ux-data/shared
  ```

  The app migrates the new database when it starts. There is no fuller state yet: see the actions marked **Needs**. On 2026-12-15 the owner agreed to a Gradle task that starts the app with the visual tests' `Fixture`, a full party. It comes in a later round, and then the actions it can start lose their **Needs**.
- **Checking a result:** `docker exec partyboi-ux psql -U postgres -d partyboi -c "select name, email, is_admin, email_verified from appuser"`. The mails the app sent: `curl -s http://127.0.0.1:8130/test/mock-emails`.
- **Accounts:**

  | Role | User | Password |
  |---|---|---|
  | Organiser | `admin` | `password` |

- **Files for uploads:** none yet. `ux/files/` gets them when an action that needs one can be tested.
- **Locale:** en-GB.
- **Email:** the mock service, as a deployed party that sends email. It keeps the mails in memory, so nothing leaves the machine. Until 2026-12-16 this record said the mock was on without the `-P:email.mock=true` above, but with `BREVO_APIKEY` unset the app then has no email service at all: both A1 runs of 2026-12-15 and 2026-12-16 saw that. The owner chose the mock for every run from then on.

## Roles

| Role | Who they are | Starts |
|---|---|---|
| Visitor | Coming to the party, has heard it has a website | Signed out |
| Participant | At the party with an account: sends entries and votes | Signed in as a participant (none in the known state yet) |
| Organiser | Runs the compos, the schedule and the big screen | Signed in as `admin` |

## Actions

| Id | Role | Task | How often | Device | Last tested | Result | Open insights |
|---|---|---|---|---|---|---|---|
| A1 | Visitor | Create yourself a user account. | 4 | Phone | 2026-12-16 | Success | 3 |
| A2 | Participant | Find out when the demo compo starts. | 5 | Phone | | Needs | |
| A3 | Participant | Give your votes in the demo compo. | 5 | Phone | | Needs | |
| A4 | Participant | Get the right to vote with the key on your ticket. | 4 | Phone | | Needs | |
| A5 | Visitor | See who won the demo compo. | 4 | Phone | | Needs | |
| A6 | Participant | Send your demo to the demo compo. | 3 | Desktop | | Needs | |
| A7 | Organiser | Tell everyone in the hall that pizza has arrived. | 3 | Desktop | | Untested | |
| A8 | Organiser | Show a ten-minute countdown before the next compo. | 3 | Desktop | | Untested | |
| A9 | Organiser | Show the demo compo's entries in the hall, one after another. | 3 | Desktop | | Needs | |
| A10 | Organiser | Let people vote in the demo compo. | 3 | Desktop | | Needs | |
| A11 | Organiser | Move the demo compo half an hour later. | 3 | Desktop | | Needs | |
| A12 | Participant | Put the final version of your demo in place of the one you sent. | 2 | Desktop | | Needs | |
| A13 | Organiser | Add a compo for 4k intros. | 2 | Desktop | | Untested | |
| A14 | Organiser | Put the opening ceremony on the schedule. | 2 | Desktop | | Untested | |
| A15 | Organiser | Make vote keys for 100 visitors. | 2 | Desktop | | Untested | |
| A16 | Organiser | Make the demo compo's results public. | 2 | Desktop | | Needs | |
| A17 | Organiser | Give the party its name and dates. | 1 | Desktop | | Untested | |
| A18 | Organiser | Let a fellow organiser run the party with you. | 1 | Desktop | | Needs | |
| A19 | Participant | Get a new email to confirm your address. | 2 | Phone | | Needs | |
| A20 | Participant | You've forgotten your password: get back into your account. | 2 | Phone | | Needs | |

### A1. Create yourself a user account

- **Task:** Create yourself a user account. Call yourself "Sanna". Your email address is sanna@example.com, and the password is yours to choose.
- **Role:** Visitor. **Starts at:** `/`, signed out. **Device:** phone.
- **How often:** 4. Every attendee does it once a party, often on arrival.
- **Done when:** a user named "Sanna" exists, and the browser is signed in as her.
- **Touches:** `/register`, `/login`, `/profile`, `auth/RegistrationPage.kt`, `auth/AuthRouting.kt`, `auth/UserRepository.kt`, `templates/DsPage.kt`
- **Status:** tested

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
- **I5. "Register" means both creating an account and using a vote key.** Severity 1, open, seen in 1 of 6 runs.
  - *What happened:* on the profile, "Register a vote key" made the tester wonder whether it was the same kind of thing as creating an account.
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
- **Role:** Participant. **Starts at:** `/`. **Device:** phone.
- **How often:** 5. Most attendees check the schedule many times during the party.
- **Done when:** the tester names the day and time the schedule has for the demo compo.
- **Touches:** `/`, `/schedule`, `schedule/`, `frontpage/`
- **Needs:** a schedule with a demo compo
- **Status:** untested

### A3. Give your votes in the demo compo

- **Task:** Give your votes in the demo compo. "Cube Dance" was the best, and "Night Drive" second.
- **Role:** Participant with the right to vote. **Starts at:** `/`. **Device:** phone.
- **How often:** 5. Most attendees vote in several compos each party.
- **Done when:** the participant's votes in the demo compo rank "Cube Dance" highest and "Night Drive" second.
- **Touches:** `/vote`, `/vote/{entry}`, `voting/`
- **Needs:** a participant with voting rights, and a demo compo with those entries, open for voting
- **Status:** untested

### A4. Get the right to vote with the key on your ticket

- **Task:** Your ticket has the vote key on it. Use it so that you can vote.
- **Role:** Participant without voting rights. **Starts at:** `/`. **Device:** phone.
- **How often:** 4. Every attendee who votes does it once a party.
- **Done when:** the participant has voting rights.
- **Touches:** `/vote/register`, `voting/`
- **Needs:** a participant account, and an unused vote key to give the tester
- **Status:** untested

### A5. See who won the demo compo

- **Task:** See who won the demo compo, and how many points they got.
- **Role:** Visitor. **Starts at:** `/`, signed out. **Device:** phone.
- **How often:** 4. Most attendees, and people who weren't there, after the party.
- **Done when:** the tester names the winner and their points as the results show them.
- **Touches:** `/results`, `/results.txt`, `compos/`
- **Needs:** published results for a demo compo
- **Status:** untested

### A6. Send your demo to the demo compo

- **Task:** Send your demo "Cube Dance" by Sanna to the demo compo. The file is cubedance.zip.
- **Role:** Participant. **Starts at:** `/`. **Device:** desktop.
- **How often:** 3. Some attendees, once or a few times a party.
- **Done when:** an entry "Cube Dance" by Sanna with the file cubedance.zip is in the demo compo.
- **Touches:** `/entries`, `/entries/submit`, `/entries/submit/{compoId}`, `entries/`
- **Needs:** a participant account, a demo compo open for entries, and cubedance.zip in `ux/files/`
- **Status:** untested

### A7. Tell everyone in the hall that pizza has arrived

- **Task:** The pizza has arrived. Put a message for everyone in the hall on the big screen: "Pizza has arrived at the info desk".
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 3. A few organisers, often during the party.
- **Done when:** the big screen (`/screen`) shows the message.
- **Touches:** `/admin/screen`, `/admin/screen/adhoc`, `infoscreen/`
- **Status:** untested

### A8. Show a ten-minute countdown before the next compo

- **Task:** The next compo starts in ten minutes. Show a countdown to it on the big screen.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 3. A few organisers, before every compo.
- **Done when:** the big screen shows a timer counting down from about ten minutes.
- **Touches:** `/admin/screen/timer`, `timer/`
- **Status:** untested

### A9. Show the demo compo's entries in the hall, one after another

- **Task:** The demo compo starts now. Show its entries on the big screen one after another, and move to the next entry when one has been shown.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 3. A few organisers, for every compo.
- **Done when:** the big screen has shown the first entry and then the second.
- **Touches:** `/admin/compos/{id}/run`, `/admin/screen/compos`, `compos/admin/`, `infoscreen/`
- **Needs:** a demo compo with entries
- **Status:** untested

### A10. Let people vote in the demo compo

- **Task:** The demo compo has been shown. Let people vote in it now.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 3. A few organisers, after every compo.
- **Done when:** voting is open in the demo compo.
- **Touches:** `/admin/compos/{id}`, `/admin/compos/{id}/setVoting/{state}`, `compos/admin/`
- **Needs:** a demo compo with entries
- **Status:** untested

### A11. Move the demo compo half an hour later

- **Task:** The demo compo is late. Move it half an hour later, so that the schedule people see is right.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 3. A few organisers, several times a party.
- **Done when:** the demo compo's start in the schedule is 30 minutes later than it was.
- **Touches:** `/admin/schedule`, `/admin/schedule/events/{id}`, `/admin/schedule/events/{id}/shift`, `schedule/admin/`
- **Needs:** a schedule with a demo compo
- **Status:** untested

### A12. Put the final version of your demo in place of the one you sent

- **Task:** You fixed a bug in "Cube Dance". Put the fixed version, cubedance-final.zip, in place of the file you sent.
- **Role:** Participant. **Starts at:** `/`. **Device:** desktop.
- **How often:** 2. Some entrants, now and then before the deadline.
- **Done when:** the entry "Cube Dance" has the file cubedance-final.zip.
- **Touches:** `/entries`, `/entries/{id}`, `entries/`
- **Needs:** a participant with the entry "Cube Dance" in a demo compo still open for entries, and cubedance-final.zip in `ux/files/`
- **Status:** untested

### A13. Add a compo for 4k intros

- **Task:** Add a compo for 4k intros, and let people send their entries to it.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 2. A few organisers, when they prepare a party.
- **Done when:** a compo for 4k intros exists, and it is open for entries.
- **Touches:** `/admin/compos`, `/admin/compos/{id}`, `compos/admin/`
- **Status:** untested

### A14. Put the opening ceremony on the schedule

- **Task:** Put the opening ceremony on the schedule, on Friday at 18:00.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 2. A few organisers, when they prepare a party.
- **Done when:** the schedule people see has the opening ceremony on Friday at 18:00.
- **Touches:** `/admin/schedule`, `/admin/schedule/events`, `schedule/admin/`
- **Status:** untested

### A15. Make vote keys for 100 visitors

- **Task:** Make vote keys for 100 visitors, ready to print.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 2. One organiser, once a party.
- **Done when:** 100 unused vote keys exist, and the tester has reached the page that prints them.
- **Touches:** `/admin/voting`, `/admin/voting/generate`, `/admin/voting/print/{set}`, `voting/admin/`
- **Status:** untested

### A16. Make the demo compo's results public

- **Task:** Voting in the demo compo is over. Make its results public.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 2. A few organisers, once a compo, at the end of the party.
- **Done when:** the demo compo's results are on the public results page.
- **Touches:** `/admin/compos/{id}`, `/admin/compos/{id}/publishResults`, `/results`, `compos/admin/`
- **Needs:** a demo compo with votes, voting closed
- **Status:** untested

### A17. Give the party its name and dates

- **Task:** This year's party is "Winter Jam", from Friday 12 to Sunday 14 February 2027. Give the site that name and those dates.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 1. One organiser, once a party.
- **Done when:** the site shows the name "Winter Jam", and its settings hold those dates.
- **Touches:** `/admin/settings`, `/wizard`, `settings/`, `wizard/`
- **Status:** untested

### A18. Let a fellow organiser run the party with you

- **Task:** Your friend Mikko has made himself an account. Let him run the party with you, with the same rights you have.
- **Role:** Organiser. **Starts at:** `/`. **Device:** desktop.
- **How often:** 1. One organiser, a few times a party.
- **Done when:** the user Mikko is an admin.
- **Touches:** `/admin/users`, `/admin/users/{id}`, `users/`
- **Needs:** a user named Mikko
- **Status:** untested

### A19. Get a new email to confirm your address

- **Task:** You never got the email that confirms your address, or you deleted it. Get a new one.
- **Role:** Participant whose email address isn't confirmed. **Starts at:** `/`. **Device:** phone.
- **How often:** 2. Some attendees, once, when the first mail went astray.
- **Done when:** a second mail to confirm the address went to the participant (`/test/mock-emails`).
- **Touches:** `/profile`, `/profile/send-verification`, `users/ProfilePage.kt`, `users/UserMgmtRouting.kt`, `auth/UserService.kt`
- **Needs:** a participant account whose email address isn't confirmed
- **Status:** untested. Added on 2026-12-16, when the profile gained the way to do it.

### A20. You've forgotten your password: get back into your account

- **Task:** You made an account here earlier, but you've forgotten its password. Get back into your account. Your email address is sanna@example.com.
- **Role:** Participant with an email address, signed out. **Starts at:** `/`. **Device:** phone.
- **How often:** 2. Some attendees, once a party.
- **Done when:** the participant is signed in with a new password, and the old one no longer works.
- **Touches:** `/login`, `/reset-password`, `/reset-password/{code}`, `auth/PasswordResetPage.kt`, `auth/AuthRouting.kt`, `auth/UserService.kt`
- **Needs:** a participant account with the email address sanna@example.com
- **Status:** untested. Added on 2026-12-16: the app had it all along, and the first survey missed it.

## Removed actions

None yet.
