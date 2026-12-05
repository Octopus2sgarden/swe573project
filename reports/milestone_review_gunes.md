# Milestone Review – Indigenous Crafts Platform

**Course:** SWE 573, Boğaziçi University · **Student:** Seda Güneş · **Date:** 5 December 2026 · **Code state:** `main` at [`4d391dc`](https://github.com/Octopus2sgarden/swe573project/commit/4d391dc)

This review covers the period from the MVP milestone (report submitted 30 Nov, live demo in class on **1 Dec 2026**) to today.
The MVP report is [reports/m2_gunes.md](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/reports/m2_gunes.md); this document only repeats what is needed to see what changed.
Evidence links point to commit `4d391dc` so they do not move.

| What | Link |
|---|---|
| Deployment | https://13-63-28-61.sslip.io (started on request – please tell me before testing) |
| Swagger UI | https://13-63-28-61.sslip.io/api/swagger-ui.html |
| Pull requests since the demo | [#98](https://github.com/Octopus2sgarden/swe573project/pull/98) – [#104](https://github.com/Octopus2sgarden/swe573project/pull/104) |
| Requirements (SRS) | [wiki/Requirements](https://github.com/Octopus2sgarden/swe573project/wiki/Requirements) |

## 1. Project Status

**At the 1 Dec demo (MVP, tag `milestone-2`)** the deployed system had: registration and login (JWT in an HttpOnly cookie), guest browsing,
adding/editing/deleting crafts (story, steps, dimensions, ontology terms, photos, video links, places), hierarchical ontology,
accent-insensitive search with term filters, map, compare, favorites, comments, user profiles, an admin page and Swagger UI, with 15 demo users and 42 crafts.
It did **not** have: profile pictures, content reports, change history, logging, following/notifications, email verification, Google login.

**Instructor feedback at the demo** (what was missing): (1) crafts made of **parts**, each with its own size, color and material;
(2) a **report** button on crafts; (3) a **story section** where the creator and other users tell stories about a craft, as a tab next to comments;
(4) an **admin review of reports**.

**What changed since the demo (2–5 Dec):** all four feedback items are implemented, plus profile photo, following users with a home feed,
in-app notifications and activity logging. Seven pull requests, five new database migrations (V10–V14), 25 new unit tests (63 → 88).

| PR | What was added | Migration | Closes |
|---|---|---|---|
| [#98](https://github.com/Octopus2sgarden/swe573project/pull/98) | Craft parts: name, description, size, materials and colors (from the ontology) | V10 | #96 |
| [#99](https://github.com/Octopus2sgarden/swe573project/pull/99) | Stories tab next to comments; the creator's own story is written in the add-craft form | V11 | #97 |
| [#100](https://github.com/Octopus2sgarden/swe573project/pull/100) | Report a craft (6 reasons), admin Reports tab (dismiss / remove craft / suspend author), in-app notification bell | V12 | #48 |
| [#101](https://github.com/Octopus2sgarden/swe573project/pull/101) | Profile photo (upload, replace, delete; shown in the header) | – | #63 |
| [#102](https://github.com/Octopus2sgarden/swe573project/pull/102) | Follow users; "From people you follow" on the home page; NEW_CRAFT notification; follower counts on profiles | V13 | #59 |
| [#103](https://github.com/Octopus2sgarden/swe573project/pull/103) | Activity log, admin Activity tab (crafts per day, action counts, latest actions), request ids in server logs | V14 | #64 |
| [#104](https://github.com/Octopus2sgarden/swe573project/pull/104) | Bug fixes: grey map tiles in hidden tabs; compare list cleared on login/logout | – | part of #49 |

**What does not work (yet):** change history, email verification, Google login, email notifications, search logging, reporting comments or users
(only crafts can be reported), automatic database backups. See section 3.

## 2. Requirements Addressed (since the demo), with Evidence

Code = main class; Test = unit test class; Deployed = where to see it on the live site.

| ID | Requirement | Status | Code | Test | Deployed |
|---|---|---|---|---|---|
| New (feedback) | Craft parts with size, color, material | Completed | [CraftPart](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftPart.java), [V10](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/resources/db/migration/V10__craft_parts.sql) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java) (parts tests) | add craft → Parts; craft page |
| New (feedback) | Stories by the creator and other users | Completed | [StoryService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/story/StoryService.java), [V11](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/resources/db/migration/V11__craft_story.sql) | [StoryServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/story/StoryServiceTest.java) | craft page → Stories tab |
| FR-7.8 | Report content | Partial (crafts only, not comments/users) | [ReportService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/report/ReportService.java), [V12](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/resources/db/migration/V12__reports_notifications.sql) | [ReportServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/report/ReportServiceTest.java) | craft page → Report |
| FR-8.5 | Admin views and resolves reports | Completed | [ReportService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/report/ReportService.java), [admin.html](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/frontend/pages/admin.html) | [ReportServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/report/ReportServiceTest.java) | admin → Reports |
| FR-2.1 | Profile with picture, bio, location | Completed (was Partial) | [ProfileService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/profile/ProfileService.java) | [ProfileServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/profile/ProfileServiceTest.java) (avatar tests) | profile → Change photo |
| FR-7.6 | Follow users, feed of their contributions | Completed | [FollowService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/follow/FollowService.java), [V13](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/resources/db/migration/V13__user_follow.sql) | [FollowServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/follow/FollowServiceTest.java) | profile → Follow; home page |
| (changed) | Notifications: in-app bell instead of email | Completed | [NotificationService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/notification/NotificationService.java) | via [ReportServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/report/ReportServiceTest.java) | header bell → notifications page |
| FR-8.2 | Crafts added over a time period | Completed | [ActivityStatsService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/activity/ActivityStatsService.java) | – (manual) | admin → Activity |
| NFR-5.1 | Log user activity | Partial (logins and contributions; not searches) | [ActivityLogService](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/activity/ActivityLogService.java), [V14](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/resources/db/migration/V14__logging.sql) | [ActivityLogServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/test/java/org/indigenouscrafts/platform/activity/ActivityLogServiceTest.java) | admin → Activity |
| NFR-5.2 | Log errors with enough detail | Completed | [RequestLoggingFilter](https://github.com/Octopus2sgarden/swe573project/blob/4d391dc/backend/src/main/java/org/indigenouscrafts/platform/activity/RequestLoggingFilter.java) | – (manual: `X-Request-Id` header, server logs) | `docker compose logs backend` |

**Overall requirement status now:** 33 completed, 8 partial, 1 not started, 4 deferred to future work, 3 dropped
(at the MVP: 26 completed, 7 partial, 8 not started, 1 dropped). Partial items unchanged since the MVP: logout, place picker and compare
(no unit test), field guidance, Wikidata link (column only), NFR-1 (not load-tested).

## 3. Requirements Deferred or Dropped, with Justification

All deferred items are in the GitHub milestone **"Future work"** (issues kept open).

| ID | Requirement | Decision | Justification |
|---|---|---|---|
| FR-1.2 | Email verification (#54) | Deferred | Needs a mail service and domain; not needed to try the core workflow |
| FR-1.4 | Google login (#53) | Deferred | Needs a Google Cloud OAuth client and a fixed domain; password login covers all features |
| FR-3.16 | Change history (#57) | Deferred | Planned for this period; the instructor's feedback items had priority. The activity log already records *who* changed a craft and *when*, but not *what* |
| FR-7.7 | Email notifications (#61) | Deferred | Replaced for now by in-app notifications (bell); email has the same mail-service dependency as FR-1.2 |
| FR-7.5 | Follow a craft (#60) | Dropped | I chose to follow **users** (FR-7.6) instead: a feed of people's new crafts is more useful for a small community than updates to one craft |
| FR-6.6, FR-8.4 | Search logging and search statistics | Dropped (future work) | Activity logging was kept for contributions; logging every search adds a write to the busiest read path for a statistic that is not needed for the demo |
| NFR-5.3 | Regular database backups | Not started | Will be documented as a manual `pg_dump` step in the deployment guide; automatic backups are future work |

## 4. Design Changes and the Reasoning Behind Them

- **Parts as their own tables** (`craft_part`, `craft_part_dimension`, `craft_part_term`) instead of free text: parts can then reuse the
  ontology for material and color (so a part made of "wool" is found by the same filter) and the same dimension units as the craft.
  `CraftPart` is saved with the craft (cascade + orphan removal), so the form sends the whole list and the server keeps it in sync.
- **Stories separate from comments** (`craft_story`): stories are long (up to 10 000 characters), have an optional title and are shown in their own tab;
  the creator's story is marked ("by the creator") from the craft's owner, not stored twice. Only the author edits; author or admin deletes (soft delete).
- **Notifications brought in from future work:** once admins can remove crafts and suspend users, the affected users must be told why.
  So a simple `notification` table and a bell in the header were added (types: craft removed, account suspended, report reviewed, new craft from someone you follow).
  In-app instead of email because email needs external accounts (see FR-7.7).
- **One open report per user and craft:** a partial unique index in the database (only for `OPEN` reports) stops the same user from reporting
  the same craft again while the first report is open. Removing a craft closes all its open reports at once.
- **Follow users instead of crafts** (my decision on 5 Dec, see section 3). The new-craft notification is sent from the controller, not from
  `CraftService`, because `FollowService` already uses `CraftService`; calling it back would be a circular dependency.
- **Activity log that never breaks the user's action:** logging runs in its own transaction (`REQUIRES_NEW`) and catches its own errors,
  so a logging failure cannot roll back, for example, a saved craft.
- **Request ids in logs:** each request gets an id (also returned as `X-Request-Id`), so an error a user sees can be found in the server log;
  5xx errors are logged as ERROR, requests slower than 2 s as WARN; log files are rotated (3 × 10 MB) on the server.
- **Profile photo:** stored under a new random name on every upload, so browsers do not show an old cached photo; the file type is checked
  from its first bytes, not only from its name (max 2 MB).

The [Database Schema](https://github.com/Octopus2sgarden/swe573project/wiki/Database-Schema) wiki page will be updated with V10–V14 before the final milestone.

## 5. Test Coverage

**Automated:** 88 JUnit 5 + Mockito unit tests on the service layer (63 at the MVP), run by GitHub Actions on every pull request and push to `main`.

| Test class | Tests | New in this period |
|---|---|---|
| CraftServiceTest | 24 | +3: parts saved in order with materials, colors and size; a color term used as material is rejected; size without unit is rejected |
| ReportServiceTest | 8 | new: own craft cannot be reported, one open report per user and craft, "other" needs a note, dismiss / remove craft / suspend author, who gets notified, a closed report cannot be decided again |
| StoryServiceTest | 6 | new: add (creator marked), length checks, creator's stories listed first, only the author edits (not even admins), admin delete is soft, no stories for a removed craft |
| ProfileServiceTest | 6 | +3: upload replaces the old photo with a new URL, a non-image is rejected before saving, delete removes the file |
| FollowServiceTest | 3 | new: following twice saves once, cannot follow yourself, a new craft notifies every follower |
| ActivityLogServiceTest | 2 | new: an action is saved; a database error while logging does not break the user's action |
| Other classes (unchanged) | 39 | Ontology 7, CraftImage 6, Favorite 5, Admin 5, Login 4, Comment 4, Registration 3, Health 2, CurrentUserConverter 2, AdminUser 1 |

**Not tested automatically, and why:**
- **Controllers and security rules** (no MockMvc tests). The service layer holds the rules (owner checks, admin-only actions), so it was tested first.
- **Database queries against real PostGIS** (would need Testcontainers): the search specifications and the new statistics queries are only checked manually.
- **`NotificationService`, `ActivityStatsService`, `RequestLoggingFilter`**: covered only indirectly or by hand (admin Activity tab, server logs).
- **Frontend** (plain JavaScript, no test framework): checked by hand in the browser after each change.

I planned integration tests (MockMvc/Testcontainers) for this period in the MVP report. They were not written: the instructor's feedback items came first.
**Manual checks** of the new features on the local Docker setup: add a craft with two parts; write a creator story and a second story as another user;
report a craft → admin removes it → the author sees the notification; follow a user → their new craft appears on the home page and in the bell;
upload and delete a profile photo; admin Activity tab shows the actions.

## 6. Deployment Status

- **URL:** https://13-63-28-61.sslip.io – AWS EC2 t3.small (eu-north-1, Ubuntu 24.04), Elastic IP.
- **Dockerized:** yes – `db` (PostgreSQL + PostGIS), `backend` (Spring Boot), `frontend` (Nginx), `caddy` (HTTPS with Let's Encrypt).
- **Deployed version:** `main` with migrations V1–V14 applied on the server database (checked on 5 Dec).
- **Known issues:** the server is stopped when not in use to save credit (started before testing; the first request after start is slow);
  the backend build needs swap on 2 GB RAM; no automatic database backups; no monitoring or alerts; the `.env` with secrets is not in Git
  and is sent to the instructor separately by email.

## 7. Reflection – What the Build Taught Me That the Plan Did Not Anticipate

- **Real crafts are made of parts.** My requirements described a craft as one object with one size, one set of materials and colors.
  The instructor pointed out at the demo that, for example, a shadow-puppet figure or a carpet has parts with their own sizes and materials.
  Talking to the "customer" with a working system showed a gap that reading the requirements did not.
- **Features pull other features in.** Reports were planned alone, but a report that removes a craft is useless if the author never learns why,
  so notifications had to come earlier than planned. My dependency list in the plan was too optimistic.
- **Changing the database of a running system needs care.** Each new feature was a Flyway migration that had to run on the server database
  with real demo data. When I had to undo a feature locally (craft follow → user follow), I had to roll back a migration by hand.
- **Small UI details cost time.** A Leaflet map created inside a hidden tab shows grey tiles until it is told its size; this only showed up in the browser.
- **Clear wording of decisions matters.** I asked for "60" (an issue number) but meant following users (#59); a whole feature was built for the wrong issue
  and had to be replaced. Now I check the issue title before work starts.
- **Commit rhythm:** I planned smaller daily pull requests. They were smaller and one feature each, but most were merged on 5 Dec,
  because I work during the week and develop mostly in the evenings and at weekends.

## 8. Plan to the Final Milestone (8 Dec 2026)

| Day | Work |
|---|---|
| Sun 6 Dec | Bug fixing and code freeze (#49); update demo data (parts, stories, follows); deployment guide `docs/DEPLOYMENT.md` and README "Quick start for reviewers", migration list V1–V14, logs and backup (`pg_dump`) section; close #17 |
| Mon 7 Dec | Final report (#50) with screenshots from the live site; wiki updates (SRS changelog for parts/stories/notifications, Database Schema V10–V14, Traceability Matrix); presentation and demo script (#51) |
| Tue 8 Dec | Final presentation and demo on the deployed system; afterwards shut down the server (#66) |

If time allows: a few MockMvc tests for the security rules (admin-only endpoints, guests cannot post). Otherwise integration tests stay in future work.

## 9. AI Usage Summary (2–5 Dec)

I used Claude (Anthropic) in the same way as in the MVP sprint. Claude wrote the first version of the code for #98–#104 and explained
each design choice (for example the partial unique index, the circular dependency, `REQUIRES_NEW` for logging). I made the decisions
(part materials/colors from the ontology, where the creator writes the story, the three admin report actions, in-app instead of email
notifications, follow users instead of crafts, no "X followed you" notification, dropping search logging), reviewed every diff,
built and ran it with Docker, ran the CI tests, applied the migrations on the server and tested in the browser.

One AI-related mistake in this period: Claude implemented "follow crafts" from my short message "60" while I meant following users.
I noticed it in review, we rolled it back (including the local database migration) and rebuilt it as user follow. Lesson: confirm the requirement,
not only the issue number, before code is written. GitHub Copilot was not used. Details: [AI_USAGE.md](https://github.com/Octopus2sgarden/swe573project/blob/main/AI_USAGE.md).
