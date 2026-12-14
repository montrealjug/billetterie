# Release notes

## Next release: volunteers, event-day tools and security

A big release for the event day: the volunteers get their own accounts and space, the admins get a redesigned
events board, email tools, data and print pages, and the sign in follows the OWASP recommendations.

### One language at a time (French or English)

- The public pages (home, page of a parent, presence confirmation, feedback, volunteer pages, sign in) are in
  **one language**: an **FR / EN** switch in the header, kept in a cookie; else the language of the browser if it is
  English; else French. The texts of the site are in `ui.properties` (French) and `ui_en.properties` (English).
- The **events and workshops** have a French and an English **title** and **description** (new columns `title_en`,
  `description_en`): the edit forms have both; without English, the English pages show the French text.
- **At the first start** of this version, the old « Français / English » texts are split once into the two languages
  (the « / » of the titles, the « [English] » line or the French then English paragraphs of the descriptions).
  What can only be guessed stays in French and is listed **« to check »** at the top of the Events page, with a link
  to each form; saving the form removes it. **Back up the database before deploying.**
  Nothing is lost: the texts as they were are kept in the new columns `original_title` / `original_description`
  (never shown), and the text written on a « [Français] » / « [English] » line stays. A description is split in
  halves only when its second half reads English (a closing date line stays in French, to check). Rehearsed on a
  database made by `main`: the parents, children and registrations are unchanged, every word of the old texts is
  still shown, and the existing personal links work.
- The **emails** stay in French and English for now (the titles « Français / English »).
- The **Emails** page is grouped by moment (Parents: registration, before the event, after the event; Volunteers;
  Expenses), each email marked **auto** (sent by the site) or **admin** (sent from a button).

### Home page (parents)

- Redesigned home page: the event description in **French / English tabs** (instead of both one after the other).
- The workshops listed by **morning** and **afternoon**.
- No logo above the description (it is already in the header), and no blank line at the top of the description.
- The **workshop names** written « Français / English » follow the language tab: only the French or the English
  part (home page and page of a parent); the « / » inside parentheses (« (après midi / PM) ») is kept.
- The description is **easier to read**: the numbered rules become numbered cards, the bold words stand out,
  the section titles (Horaire, Coûts…) are orange with a line, the empty spacer lines are gone. Put the important
  words in **bold** (`**…**`) in the description of the event (Events › Edit).
- The **registration email** says what it is for: the children are not registered yet, and its button
  « Inscrire mes enfants / Register my children » opens the page to choose their workshops (not just « confirm your
  email »); keep it to come back later. Same for returning parents. Both stay editable in the Emails page.
- The **page of a parent** (opened with that button) has the look of the home page: the event header and the
  workshops by morning and afternoon (the description of the event is on the home page only). On each workshop: the
  seats, a small **+** to add a child, the parent's children (to remove). The added children are marked « to save »
  until the orange **« Save registrations »** button at the bottom, which sends the confirmation email; leaving the
  page before asks first.
- The **QR code** of the check-in is shown in the confirmation, « seat freed up » and last reminder emails (and still
  attached): « show it when you arrive » (block `{qrCode}` of the texts). Scanning it opens the family's check-in page.
- The confirmation email is titled **« Inscription confirmée / Registration confirmed »** (instead of « Mise à jour de
  votre participation ») and lists the children's registrations.
- The **confirmation email** (and « a seat freed up ») has buttons to add the event to a **calendar**: Google Calendar,
  Outlook, and an **.ics** file for Apple Calendar and the others (block `{calendar}` of the editable text). The entry
  goes from the check-in (30 min before the first workshop) to the end of the parents' demonstration (2 h 15 after
  the last one), with each child, their workshop and the waiting list. The .ics is served by
  `/bookings/{signature}/calendar/{eventId}.ics`, authorized by the signed personal link.
- The **year of birth** of a child: from 18 years ago to this year (instead of « 2005 or later »), the same limits on
  the page and on the server; a refused child gets a clear message (French and English), never the technical one.
- In « Add a child », the parent checks « I understand that I am booking a seat for my child and that I am
  responsible for their attendance at the workshop » (French and English) before « Add » can be clicked.

### Events board (admins)

- **The emails in the order of the workflow**: on the active event, the sendings to the parents are numbered from
  left to right in the order they are sent (all by hand): **① Never got a seat → ② All bookers but ① → ③ 🚸 Without child
  → ④ Confirm (3 days before) → ⑤ Last reminder with the QR code (the day before) → ⑥ Feedback (after)**, each with
  its number of recipients, then « Anytime: » Participants and Waiting list. The volunteers: **① All volunteers →
  👥 Workshops → 🍽 Meals → ② Checked in → ③ Feedback**. The Bookers and Volunteers pages keep the same numbers and
  order; ①②③⑤ and the volunteers' ①② are on the active event only, for the admins.
- **⚙ Defaults** (next to + Create Event): the **default workshops** every new event gets, on its date (box
  « Add the default workshops » of Create Event, checked). Each one has a **Français / English** tab (title and
  description), a time, seats, a waiting list, a workshop type and an **image** (https address). « Start from the
  workshops of … » copies the workshops of the last event: their « titre / title » is split in two, their
  description too (by its « [English] » line, else half of the paragraphs each).
- The **event description** is edited in **Français / English** tabs too; an existing one is split at its
  « [English] » line. The workshop descriptions with an « [English] » line follow the language tab of the public pages.
- A workshop can have its own **image** (https address, in its Edit form), instead of the one of the site.

- **One tab per event**, newest first, with a compact header: date, place, seats taken, waiting lists.
- Long descriptions collapsed (*Description*, *Read more*) so the board stays readable.
- **Search** a child or a parent (name, email) to filter the board.
- Workshops by **morning / afternoon / all**, each with its seats gauge and its participants on the full width.
- **Check-in from the board**: one checkbox per child, plus a ✉ button next to it to email their parent.
- **Undoing a check-in is asked first**: un-checking a checked-in child opens a window with their name;
  « Keep checked in » is the default button, only « Undo check-in » removes it (board, volunteer space and check-in page).
- **Print** the participants and waiting lists of the event, laid out for paper.
- The event's actions are grouped in three rows, **Parents** (emails to the participants, the waiting list, the
  feedback), **Volunteers** (workshops, meals, feedback) and **Event** (activity, print, status, edit, delete),
  with one sober button style instead of a color per button.
- **Create Event** and the section titles moved to the orange header; the pages keep a standard width on desktop
  and use the full width on mobile.
- Each workshop has a **type** (first programming, robotics, Lego Spike, video games, guessed from its title) and a
  **minimum of volunteers**.

### Emails (admins)

- Buttons on each event: **contact the participants**, **contact the waiting list**, and a free message to
  **one parent** (no template).
- **Email templates** page: write **the whole email** (subject, heading and text) of each automatic email,
  with `{variables}`, a `{children}`-like line for a list, `[Button label]({link})` for a button and `---` for a
  separator; a live preview on sample data (the real values of the active event, no `{placeholders}` left).
- Every email popup has a **Delay sending** checkbox: at most 50 emails per minute, to stay under the limits of
  the free email plan.
- **Unsubscribe**: every email to a parent ends with a « Se désabonner / Unsubscribe » link (and the
  `List-Unsubscribe` headers, for the unsubscribe button of the email clients). The parent confirms on a page and can
  subscribe again; they no longer receive the announcements (« Contact all bookers », « contact the bookers without
  child » and « never got a seat ») but still get the emails about their children's registrations. A 🔕 marks them
  in the Bookers page.

### Bookers (admins)

- Compact rows, a scrollable list, a search bar, and filters (active event, children who never came,
  blacklisted only).
- The number of **check-ins and no-shows** of each parent.
- The **newest bookers first**. The ones who left their email for the active event but have **no child registered**
  to it get a « 🚸 No child » marker, a filter, a count on their contact button, and come **first** in the
  « contact all bookers » sending.
- **Blacklist** a parent (⚫ next to their name): they can't register children anymore, and no booking link is
  emailed to them.
- The volunteers' **alerts** about their children: ⚠️ once per open alert, the notes in a popup, *Mark as handled*.
- **Contact all bookers for the active event**: a popup with a ready-made, editable promotion email, sent to
  every confirmed parent **except the blacklisted ones**, with or without the ones who registered and never came.
- *Send reminder* and *Contact recent bookers* show the email in a popup before sending, like in Events.
- **① Contact first the bookers who never got a seat**: the same promotion email, to send before « Contact all
  bookers », to the parents whose children never had a seat (always on a waiting list, or never registered; a child
  checked in counts as a seat); the ones who waited on a list first. **Once per parent and event**: the parents
  who got ① are remembered, so **② becomes « all bookers but ① »** (they don't get the same email twice), and
  sending ① again only reaches the new ones (✓ N: already contacted). As long as ① is not sent, ② includes them.

### Presence confirmation

- In the confirmation email: the children, then « Ajoutez l'événement à votre calendrier maintenant » and the calendar
  buttons, then the button to check the registrations, then the alert.
- The emails' texts can put words in bold (`**words**`) and have an **alert** line (`!! IMPORTANT : the text`): its
  title bigger, bold and orange (the color of the buttons), the rest bold.
- The **confirmation email** says, in a « ⚠ IMPORTANT » paragraph, that a confirmation of presence will be asked
  by email 3 days before the event.
- A **✉ Confirm** button (Parents row of each event) emails the parents of the **seated** children whose presence is
  not confirmed yet (a new sending skips the ones who answered): same popup as the others, its default text is
  editable in the Emails page (« Booker attendance »).
- Its text is short: a second confirmation of the presence, with only the button to confirm.
- Its button opens the parent's page (signed personal link): **one box per child with a seat**, and
  **« Je confirme leur présence / I confirm their presence »**, grey until every child with a seat is checked (also
  checked by the server); the waiting list has nothing to confirm. Opening the link alone confirms nothing (mail scanners).
  A child who can't come anymore is removed from the page of the registrations.
- On the events board, a green **« ✓ Confirmé »** badge next to each confirmed child (with the date in its tooltip), and the number of
  confirmed children on the ✉ Confirm button.

### Parents' feedback

- A **✉ Feedback** button (Parents group) on each event emails the parents of the children who **came** (checked in),
  once each, never the blacklisted ones; the email is shown in a popup before sending (template *Booker
  feedback* in the Emails page).
- Its button opens the parent's form with their personal link (no account): their children who came and their
  workshop, a rating from 1 to 5 and a comment; they can change their answer. A parent whose children did not come
  gets a message, not the form.
- A **⭐ Parents' feedback** bar under each event shows the number of answers and the average; its arrow unfolds
  each rating with the children and their workshop, and the comment (also on a page of its own).

### Volunteers

- **Volunteers** page (admins): create, edit, delete; the number of events of each volunteer; check-in on the event
  day; email all of them or the ones checked in.
- **Import from CSV**: one column with the name (*last first* or *first last*), an optional email; importing
  the same file twice does not create duplicates.
- **Diet**: none, vegetarian, vegan, the main allergies and a note; edited by the admins or by the volunteer.
- **Personal link** (no account needed): the volunteer says whether they come to the next event and chooses their
  meal. The **Meals** page sums the choices, grouped or by person.
- On that page the volunteer who comes also chooses **their workshop** among the ones of the event (or « wherever
  the team needs me »); an admin can still change it on the 👥 Volunteers page. The signed-in volunteers reach the
  page from **« Ma participation »** in the header of their space.
- The Volunteers page lists, with an active event, the ones who **accepted** first, then the ones who **did not
  answer**, then the ones who said **no**, each part with its title.
- **Default workshop** of a volunteer: chosen under their name on the Volunteers page, at any time (an active event
  or not). A new event uses it for every volunteer.
- **👥 Volunteers** page of an event: the volunteers of each workshop against its minimum (5-7: 3, 8-10: 3,
  10-12: 2, video games: 2), with what is missing. Below, the **workshop of each volunteer at this event**: an admin
  moves a volunteer for this event only (marked « ↪ this event »), without changing their default workshop.
- The past events, and the volunteers' feedback, keep the workshop where the volunteer was, even when their default
  workshop changes later.
- **Accounts**: a *✉ Invite* button next to each volunteer without account emails them a link to choose their
  password (template editable in the Emails page; the link works once, for 7 days; the username is their email
  address). An admin can also set a username and a password. Signed in, the volunteer sees **the event of the day
  only**, without the admin actions: they **comment** on a child or **report** an issue (⚠️ for the admins).
- In their space, every volunteer reads the **⭐ parents' feedback** on the event (the names of the parents, never
  their emails).
- **Roles** (🛡 menu under each volunteer, Volunteers page), each with the rights of the ones below:
  - **Volunteer**: their space (the event of the day, the parents' feedback, their expenses and feedback);
  - **Workshop lead**: also **comments** and **reports** on the children, sees the **check-ins** and **👥 Workshops**
    (who helps in which workshop and the volunteers' feedback, read only);
  - **Check-in**: also **checks the children in and out**, from the event of the day or the page of a family's
    **QR code** (with the confirmation before undoing);
  - **Organizer**: also everything about the events (board, creation and edition, default workshops, emails to the
    parents and volunteers, meals, workshops, notes on the children, QR codes), **without deleting anything**; not
    the Bookers, Volunteers, Emails and Data pages;
  - **Admin**: everything.

  The pages only show what the role can do (no Delete button for an organizer, for instance). A role change ends the
  volunteer's sessions: a removed right stops at once. The « moderators » of a previous build become **Check-in**.
- The volunteers say if they come **in the morning and/or the afternoon** (two boxes, at least one); the admins see
  the periods next to « attending », and the workshops page counts a volunteer only in the periods they come for.
- The Volunteers page lists the volunteers **of the active event first**, then the others, each part in
  alphabetical order.
- **Expenses**: in their space, the volunteers send the photo (or PDF) of their receipts, with the amount, the date,
  a description and the event. The receipt is **required**. The page says what it must show: the **complete,
  itemized receipt** with the GST and QST, not a bank statement line. The photos are resized before sending and
  lose their metadata. **No receipt is kept by the site**: it is emailed, attached, to **quebec@devoxx4kids.org**
  (`EXPENSES_EMAIL`) with the expense's details; the expense is still listed for the review. If the email fails,
  nothing is saved and the volunteer is asked to try again.
- **Receipts review**: a *Receipts to review or reimburse only* checkbox in the Volunteers page shows the
  volunteers with receipts to handle; their 🧾 badge opens the receipts to **approve** or **reject**. A rejection
  opens the rejection email (a template, filled with the amount, the description and the reason), sent as is,
  edited, or not sent. An approved receipt is marked **💸 Reimbursed** with the first name of the organizer who
  paid it back; the volunteer sees it.
- **Meals**: the *Meals* button of an event shows its meal options and the volunteers' choices, by meal or by
  person, with their dietary needs and who has not chosen yet.
- **Feedback**: a *✉ Feedback* email to the volunteers of the event links to a form (rating 1 to 5 and a comment);
  the answers and the average are on the 👥 Volunteers page, each with its **workshop**.
- On the Events board, the **active event** is open by default.

### Data (admins)

- **Data** page, minimalist: key figures (children registered, families, no-show rate, volunteers' check-ins) and
  charts (children per event, no-show rate, returning families, children by age), for **all** the events,
  **one year** or **one event**, without dates to type.
- **Volunteers' expenses**: to review, to reimburse, reimbursed; the approved expenses per event and what each
  organizer reimbursed.

### Security

Following the OWASP ASVS and cheat sheets (details in the README, *What protects the admins' and volunteers'
sessions*):

- **CSRF protection** of every change under `/admin`, the sign in form included; the logout is a `POST`.
- **Brute force protection**: 5 failed sign ins for a username from one client lock it for this client for 15
  minutes (50 from any clients lock it for everyone): nobody can lock the admins out from their own computer.
- **Passwords of the volunteers**: BCrypt, 8 characters minimum, 72 bytes maximum, no common password, not the
  username. A new password, a new username or the deletion of a volunteer **ends their sessions**.
- A volunteer only gives a feedback on an event they came to; a volunteer who can't sign in anymore is refused
  even with an open session.
- **Security headers**: Content-Security-Policy, HSTS, `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy:
  same-origin` (the personal links never leak), Permissions-Policy.
- The emails' links use the configured address of the site (`APP_BASE_URL`), never the `Host` header of the
  request (Host header injection: a forged personal link could have pointed to another site).
- The Tailwind script of the admin pages is **pinned with its integrity hash**.
- Sign in: the page asked before signing in is reopened afterwards (a page, never the logout); clearer error
  messages, in French and English.

### Upgrade notes

- The schema is updated by Hibernate (new tables `volunteer`, `volunteer_participation`, `meal_option`,
  `participant_note`, `email_template`; `volunteer_allergy`; new columns on `activity` and `booker`). A **local** database created
  with an earlier version of the volunteers needs the `ALTER TABLE` of the README (*Database schema changes*).
- `APP_BASE_URL` is set to `https://billetterie.devoxx4kids.montrealjug.org` in `fly.toml` (see the README).
- New table `default_workshop`; new columns `volunteer.role` (default `VOLUNTEER`), `volunteer_participation.morning` /
  `afternoon`, `activity.image_url`; `activity_participant.confirmation_time` is now used (presence confirmation).
- New tables `expense_receipt` and `booker_feedback`, new columns of `volunteer` for the invitations, `heading` / `body` of
  `email_template`: created by Hibernate at startup. A local database of a previous build may keep an unused
  `receipt_file` table and `intro` / `outro` columns: harmless.
- The emails customized with a previous build of this branch (intro / outro texts) go back to their defaults.
- New columns `booker.unsubscribe_time` (null: subscribed) and `booker.first_contact_event_id` (the event announced
  with ①; null: never), created by Hibernate at startup.
- New columns `event.original_title`, `event.original_description`, `activity.original_title`,
  `activity.original_description`: the texts before the French / English split, created by Hibernate at startup.
- Set long random values for `ADMIN_PASSWORD` and `ACTUATOR_PASSWORD` in production.
- The logout is now a `POST` (the *Logout* button of the header); an old `GET /admin/logout` bookmark no
  longer signs out.

### Tests

232 unit and integration tests, among them the roles (organizer, check-in, workshop lead), the volunteers' periods and order, the bookers without child, the bold and alert lines of the emails, the year of birth of a child, the presence confirmation, the calendar links and .ics file, the box to check before adding a child, the default workshops and the French / English texts, the split of the bilingual workshop names, the registration email's text, the check-in from the volunteer space, the confirmation before undoing a check-in, the workshop of a volunteer per event, the parents' feedback (who is asked, who can answer), the editable emails (escaping, buttons), the throttled sending, the
promotion recipients (blacklist, no-shows), the reimbursements, the volunteers' space, the CSV import, the workshops staffing, the
blacklist, the invitations, the expense receipts, the CSRF protection, the lockout, the end of the sessions, the
security headers, the address of the emails' links, and a check of every endpoint of the app.
