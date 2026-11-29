# Milestone 2 (MVP) Report – Indigenous Crafts Platform

**Course:** SWE 573, Boğaziçi University · **Student:** Seda Güneş · **Date:** 30 November 2026 · **Release:** `0.2.0-beta` (tag `milestone-2`)

## 1. Links

| What | Link |
|---|---|
| Repository | https://github.com/Octopus2sgarden/swe573project |
| Deployment | https://13-63-28-61.sslip.io |
| API documentation (Swagger UI) | https://13-63-28-61.sslip.io/api/swagger-ui.html (OpenAPI JSON: `/api/v3/api-docs`) |
| Pre-release | https://github.com/Octopus2sgarden/swe573project/releases/tag/milestone-2 |
| Demo video (2 min) | https://drive.google.com/file/d/1PF0RfkfeWUNwkBMqv2QxxoFBSnpJoRgc/view?usp=share_link |
| Wiki (requirements, design) | https://github.com/Octopus2sgarden/swe573project/wiki |
| AI usage | [AI_USAGE.md](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/AI_USAGE.md) |
| Installation | [README.md](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/README.md) |

**Test credentials (deployed system):**

| Role | Email | Password |
|---|---|---|
| Registered user (demo data) | `theresa_b74@example.com` | `DemoPass123` |
| Administrator (test account) | `admin.test@example.com` | `AdminTest123` |

You can also register a new account on the site. The server runs on AWS EC2 and is started on request; please tell me before testing so that it is running.

## 2. Project Status

**What works (deployed):** registration and login (JWT in an HttpOnly cookie), guests can browse; adding, editing and deleting crafts with
story, production steps, dimensions, ontology terms (category, material, technique, tool, color, region, period), photos, video links and places;
hierarchical ontology where logged-in users can add terms; search with text and term filters (narrower terms included, accent-insensitive);
map of all crafts; craft comparison; favorites and comments; user profiles; admin page (statistics, roles, suspending users, restoring removed crafts,
deleting comments); Swagger UI. The site has 15 demo users and 42 real crafts with free-licence photos.

**What does not work yet:** email verification, Google login, change history, search/activity logging, profile pictures, content reports.

**Changed since Milestone 1:** guests may now view crafts (FR-1.6); users add ontology terms without admin approval; deployment moved from Azure to AWS (student credit);
following users/crafts and notifications moved to future work. Details in sections 4 and 5.

## 3. Requirement Status

Status: **Completed** = documented, tested and deployed · **Partial** = deployed but missing a part or an automated test · **Not started** · **Dropped**.
Code and test links point to the `milestone-2` tag; UT-n are the user tests in section 7. Full matrix: [Traceability Matrix](https://github.com/Octopus2sgarden/swe573project/wiki/Traceability-Matrix).

### Functional requirements

| ID | Requirement | Status | Code | Test | Deployed |
|---|---|---|---|---|---|
| FR-1.1 | Register | Completed | [RegistrationService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/auth/RegistrationService.java) | [RegistrationServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/auth/RegistrationServiceTest.java) | [register](https://13-63-28-61.sslip.io/pages/register.html) |
| FR-1.2 | Email verification | Not started | #54 (undecided) | – | – |
| FR-1.3 | Login | Completed | [LoginService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/auth/LoginService.java) | [LoginServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/auth/LoginServiceTest.java), UT-1 | [login](https://13-63-28-61.sslip.io/pages/login.html) |
| FR-1.4 | Google login | Not started | #53 (undecided) | – | – |
| FR-1.5 | Logout | Partial | [AuthController](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/auth/AuthController.java) | UT-1 (no unit test) | header → Logout |
| FR-1.6 | Guests view, members contribute (changed) | Completed | [SecurityConfig](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/security/SecurityConfig.java) | UT-2 | [crafts](https://13-63-28-61.sslip.io/pages/crafts.html) |
| FR-1.7 | Roles user/admin | Completed | [CurrentUserConverter](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/security/CurrentUserConverter.java) | [CurrentUserConverterTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/security/CurrentUserConverterTest.java) | [admin](https://13-63-28-61.sslip.io/pages/admin.html) |
| FR-2.1 | Profile (picture, bio, location) | Partial (no picture, #63) | [ProfileService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/profile/ProfileService.java) | [ProfileServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/profile/ProfileServiceTest.java) | [profile](https://13-63-28-61.sslip.io/pages/profile.html) |
| FR-2.2–2.4 | Edit own / view others / contribution history | Completed | [ProfileController](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/profile/ProfileController.java) | [ProfileServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/profile/ProfileServiceTest.java) | [profile](https://13-63-28-61.sslip.io/pages/profile.html) |
| FR-3.1–3.10 | Add craft with story, materials, steps, dyes, colors, dimensions; no approval | Completed | [CraftService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftService.java) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java), UT-3 | [add craft](https://13-63-28-61.sslip.io/pages/add-craft.html) |
| FR-3.11 | Pictures | Completed | [CraftImageService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftImageService.java) | [CraftImageServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftImageServiceTest.java) | craft page |
| FR-3.12 | Video links | Completed | [CraftVideo](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftVideo.java) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java) | craft page |
| FR-3.13 | Field guidance | Partial | [add-craft.html](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/frontend/pages/add-craft.html) | UT-3 | add craft |
| FR-3.14–3.15 | Owner edits / owner or admin deletes (soft) | Completed | [CraftService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftService.java) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java) | craft page → Edit/Delete |
| FR-3.16 | Change history | Not started | #57 | – | – |
| FR-3.17 | Craft detail page | Completed | [craft.html](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/frontend/pages/craft.html) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java) | [any craft](https://13-63-28-61.sslip.io/pages/crafts.html) |
| FR-4.1–4.3 | Hierarchical ontology, select/add terms | Completed | [OntologyService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/ontology/OntologyService.java) | [OntologyServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/ontology/OntologyServiceTest.java) | add craft |
| FR-4.4 | Wikidata link | Partial (column only) | [OntologyTerm](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/ontology/OntologyTerm.java) | – | – |
| FR-5.1–5.3 | Craft locations with roles | Completed | [CraftLocation](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftLocation.java) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java) | craft page |
| FR-5.4 | Choose place by search or map click | Partial | [places.js](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/frontend/js/places.js) | UT-3 (no unit test) | add craft |
| FR-5.5–5.7 | Detail map, map page, markers | Completed | [CraftController](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftController.java) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java), UT-4 | [map](https://13-63-28-61.sslip.io/pages/map.html) |
| FR-6.1–6.4 | Search, filters, combine, narrower terms | Completed | [CraftSpecifications](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftSpecifications.java) | [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java), UT-5 | [search](https://13-63-28-61.sslip.io/pages/crafts.html?q=ebru) |
| FR-6.5 | Compare crafts | Partial | [compare.html](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/frontend/pages/compare.html) | UT-6 (no unit test) | [compare](https://13-63-28-61.sslip.io/pages/compare.html) |
| FR-6.6 | Search logging | Not started | #64 | – | – |
| FR-7.1–7.2 | Like / save (favorites) | Completed | [FavoriteService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/FavoriteService.java) | [FavoriteServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/FavoriteServiceTest.java) | craft page ♥ |
| FR-7.3–7.4 | Comment, delete comment | Completed | [CommentService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/comment/CommentService.java) | [CommentServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/comment/CommentServiceTest.java) | craft page |
| FR-7.5–7.7 | Follow, notifications | Dropped (future work) | – | – | – |
| FR-7.8 | Report content | Not started | – | – | – |
| FR-8.1, 8.3 | Admin dashboard, counts | Completed | [AdminService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/admin/AdminService.java) | [AdminServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/admin/AdminServiceTest.java) | [admin](https://13-63-28-61.sslip.io/pages/admin.html) |
| FR-8.2, 8.4 | Crafts per period, search stats | Not started | needs #64 | – | – |
| FR-8.5 | Resolve reports | Not started | needs FR-7.8 | – | – |
| FR-8.6–8.8 | Admin removes/restores content, suspends users, admin-only | Completed | [AdminService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/admin/AdminService.java) | [AdminServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/admin/AdminServiceTest.java), [CurrentUserConverterTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/security/CurrentUserConverterTest.java) | [admin](https://13-63-28-61.sslip.io/pages/admin.html) |

### Non-functional requirements

| ID | Requirement | Status | Code | Test | Deployed |
|---|---|---|---|---|---|
| NFR-2.1–2.2 | Salted password hashes, expiring JWT (HttpOnly cookie) | Completed | [PasswordConfig](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/auth/PasswordConfig.java), [TokenService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/security/TokenService.java) | [LoginServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/auth/LoginServiceTest.java) | login |
| NFR-2.4–2.5 | Server-side validation; image type and 5 MB limit | Completed | [CreateCraftRequest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/dto/CreateCraftRequest.java) | [CraftImageServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftImageServiceTest.java) | add craft |
| NFR-2.6 | HTTPS | Completed | [Caddyfile](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/Caddyfile) | UT-7 | [site](https://13-63-28-61.sslip.io/) |
| NFR-2.7 | Emails hidden from others | Completed | [ProfileService](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/profile/ProfileService.java) | [ProfileServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/profile/ProfileServiceTest.java) | profile |
| NFR-4.1–4.3 | REST API with OpenAPI/Swagger | Completed | [OpenApiConfig](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/common/OpenApiConfig.java) | UT-8 | [Swagger UI](https://13-63-28-61.sslip.io/api/swagger-ui.html) |
| NFR-5.1–5.3 | Logging, DB backups | Not started | #64 | – | – |
| NFR-6.3–6.4 | Docker, cloud deployment | Completed | [docker-compose.prod.yml](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/docker-compose.prod.yml) | UT-7 | [site](https://13-63-28-61.sslip.io/) |
| NFR-6.6 | Automated tests in CI | Completed | [ci.yml](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/.github/workflows/ci.yml) | 63 unit tests | [Actions](https://github.com/Octopus2sgarden/swe573project/actions) |
| NFR-6.7 | AI use documented | Completed | [AI_USAGE.md](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/AI_USAGE.md) | – | – |
| NFR-1.x | Scalability, response times | Partial (not load-tested) | stateless API, pagination | – | – |

**Summary:** 26 completed, 7 partial, 8 not started, 1 dropped.

## 4. SRS Changelog (against Milestone 1)

The SRS is the [Requirements](https://github.com/Octopus2sgarden/swe573project/wiki/Requirements) wiki page; its own changelog section lists the same changes.

| Date | Requirement | Change | Why |
|---|---|---|---|
| 28 Nov 2026 | FR-1.6 | "login required to view" → guests can view, login required to contribute | A documentation platform is more useful if anyone can read it; answers open question 1 of M1 |
| 28 Nov 2026 | FR-4.3 | Logged-in users add ontology terms directly, no admin approval | Simpler for the MVP; every term records who added it (`created_by`, V5), admins can remove content |
| 29 Nov 2026 | FR-7.5–7.7 | Following and notifications → future work | Not needed for the core workflow; time went to search, map and admin |
| 29 Nov 2026 | NFR-6.4 | Cloud provider Azure → AWS EC2 (eu-north-1), HTTPS with Caddy and sslip.io | The AWS student membership gives USD 100 credit, which covers the demo for free; sslip.io gives a host name without buying a domain |
| 29 Nov 2026 | FR-7.1 | "Like" and "save" are one feature (favorites; the count is shown as likes) | One action is simpler for the MVP; the favorite count is shown as the number of likes |

## 5. Design Changes

Updated pages: [Database Schema](https://github.com/Octopus2sgarden/swe573project/wiki/Database-Schema) (migrations V1–V9 as implemented), [System Architecture](https://github.com/Octopus2sgarden/swe573project/wiki/System-Architecture) (deployment with Caddy on AWS).

- **Token storage:** JWT in an HttpOnly, SameSite=Strict cookie instead of localStorage, so JavaScript (and an XSS attack) cannot read it. Alternative considered: localStorage + Authorization header (simpler, but readable by scripts).
- **Role check per request:** the role and status are read from the database on every request (`CurrentUserConverter`), not only from the token, so a suspended user is blocked at once instead of after the token expires (1 h).
- **Locations:** a separate `location` table with a PostGIS geography point and a `craft_location` link with a role (practiced, seen, bought, learned, exhibited), instead of one place per craft.
- **Search:** JPA Specifications with `EXISTS` subqueries and `unaccent`, so "cini" finds "çini" and filtering by a broad term includes its narrower terms.
- **Soft delete** for crafts and comments: admins can restore them.
- **Migrations:** the planned order changed when the code was written: V7 locations, V8 search (unaccent), V9 community (comments, favorites). Audit and logging move to V10/V11.
- **HTTPS:** Caddy in front of Nginx gets a Let's Encrypt certificate automatically; only ports 80/443 are public.

## 6. API Documentation

Swagger UI is generated from the controllers by springdoc-openapi, so it always matches the code: https://13-63-28-61.sslip.io/api/swagger-ui.html.
It lists all endpoints of this release. Example requests and responses are included for **POST /api/crafts** (craft), **GET /api/crafts** (search) and
**POST /api/crafts/{id}/comments** (comment). To try protected endpoints, call `POST /api/auth/login` on the same page first; the browser then sends the cookie.

## 7. Test Plan and Results

**Unit tests:** 63 JUnit 5 + Mockito tests for the service layer, run by GitHub Actions on every pull request and every push to `main`
([ci.yml](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/.github/workflows/ci.yml), [runs](https://github.com/Octopus2sgarden/swe573project/actions)). Verbose output: [docs/test-results/unit-tests.txt](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/docs/test-results/unit-tests.txt).

| Test class | Tests | What it checks |
|---|---|---|
| CraftServiceTest | 21 | create/update/delete rules, owner checks, validation, places, videos, search specifications, map markers |
| OntologyServiceTest | 7 | term hierarchy, adding terms, duplicates |
| CraftImageServiceTest | 6 | file type, size, cover photo, owner check |
| FavoriteServiceTest | 5 | add/remove favorite, counts |
| AdminServiceTest | 5 | statistics, role change, suspend, restore |
| LoginServiceTest | 4 | correct/incorrect password, token |
| CommentServiceTest | 4 | add, delete by author or admin, others refused |
| RegistrationServiceTest | 3 | valid user, duplicate email/username |
| ProfileServiceTest | 3 | public fields only, edit own profile |
| HealthControllerTest | 2 | 200 / 503 |
| CurrentUserConverterTest | 2 | role from DB, suspended user refused |
| AdminUserServiceTest | 1 | list users |

**Not tested automatically, and why:** controllers and security configuration (no MockMvc tests yet), database queries against a real PostGIS
(would need Testcontainers), and the frontend (plain JavaScript, no test framework). These are covered by the user tests below; integration tests
are planned for the final milestone.

**User tests** (run by me on the deployed site, 30 Nov 2026, Safari on macOS):

| ID | Scenario | Expected | Result |
|---|---|---|---|
| UT-1 | Log in as the demo user, then log out | Header shows the username, then "Login" again | Pass |
| UT-2 | As a guest, open crafts and a craft page; try to add a craft | Pages open; add-craft asks for login | Pass |
| UT-3 | Add a craft with a category, a material, a step and a place chosen on the map | Craft page shows all fields and the place on its map | Pass |
| UT-4 | Open the map, click a marker | Popup links to the craft page | Pass |
| UT-5 | Search "carpet", then add a filter | Matching crafts are listed; the filter narrows the list; URL can be shared | Pass |
| UT-5b | Search "cini" (without Turkish letters) | Finds "Çini" crafts (accent-insensitive search) | Not run |
| UT-6 | Add two crafts to compare and open the comparison | Side-by-side view, shared terms highlighted | Pass |
| UT-7 | Open the site over http and https | Redirect to https, valid certificate | Pass |
| UT-8 | Open Swagger UI on the deployed site | Title, all controller groups and the examples are shown | Pass |
| UT-9 | Admin suspends a demo user, user tries to log in, admin reactivates the user | Login refused with a "suspended" message (403) | Pass |

## 8. Installation

The full, current instructions are in the [README](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/README.md): system requirements, all environment variables,
local start with `docker compose up --build`, demo data, admin user, and deployment to a server with
`docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build`.

## 9. Deployment Status

- URL: https://13-63-28-61.sslip.io (AWS EC2 t3.small, eu-north-1, Ubuntu 24.04), dockerized: `db` (PostGIS), `backend`, `frontend` (Nginx), `caddy` (HTTPS).
- Deployed version: `main` at the `milestone-2` tag.
- Known issues: the server is stopped when not in use to save credit (started before testing; first request after start is slow);
  the backend build needs swap on 2 GB RAM; no automatic database backups yet; no monitoring.

## 10. Milestone Review

**What the build taught me that the plan did not anticipate:** the ontology made the craft form and the search much more complex than the
requirements suggested (term pickers, narrower terms in filters); deployment needed more than "run Docker on a server" (memory/swap, HTTPS,
secure cookies only over HTTPS, firewall rules); and demo data with real, correctly licensed photos took real effort.

**Deferred or dropped, with justification:** email verification and Google login (#54, #53) are not needed to try the core workflow and need
external accounts; change history (#57) and logging (#64) are planned for the final milestone; following and notifications are future work.

**Plan to the final milestone (8 Dec):** integration tests (MockMvc/Testcontainers) and higher coverage; change history (#57) and logging (#64);
profile picture (#63); content reports (FR-7.8) if time allows; fix demo feedback; final report and presentation; shut down the server after the demo (#66).

**Development practice:** most code was merged between 26 and 29 November (after the exam on 17 Nov and work commitments). Every change still
went through a pull request with CI, but the history is dense; for the final milestone I will merge smaller pull requests every day.

## 11. AI Usage Summary

I used Claude (Anthropic) throughout. In Milestone 1 it helped with wording and structure of requirements and design; at the start of Milestone 2
it explained concepts while I wrote the code. In the MVP sprint (25–30 Nov) Claude wrote the first version of most code and documentation;
I reviewed every file, ran it with Docker, tested it in the browser and through CI, and changed it to fit my mockups and decisions.
GitHub Copilot was not used.

*Note from Claude (the AI assistant), at my request:* "Seda used me as a tutor as well as a pair programmer. She asked *why* at every
step, asked for file-by-file explanations instead of patches, ran every command and test herself, reviewed each diff before merging,
and made the project decisions (token storage, guest access, term approval, scope, UI). I cannot compile or run the Java backend,
so her Docker builds, CI and browser tests were the real check on my code."

Details: [AI_USAGE.md](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/AI_USAGE.md).

## 12. Individual Contributions

**Member:** Seda Güneş (individual project)

**Responsibilities:** all of it: requirements and customer communication, design, backend, frontend, tests, deployment, documentation.

**Main contributions:** requirements, user stories, use cases, ontology and design pages in the wiki; user model, registration, login, roles,
CI ([#68](https://github.com/Octopus2sgarden/swe573project/pull/68), [#69](https://github.com/Octopus2sgarden/swe573project/pull/69), [#71](https://github.com/Octopus2sgarden/swe573project/pull/71), [#72](https://github.com/Octopus2sgarden/swe573project/pull/72), [#73](https://github.com/Octopus2sgarden/swe573project/pull/73)); craft model, API and pages ([#75](https://github.com/Octopus2sgarden/swe573project/pull/75), [#77](https://github.com/Octopus2sgarden/swe573project/pull/77), [#78](https://github.com/Octopus2sgarden/swe573project/pull/78), [#80](https://github.com/Octopus2sgarden/swe573project/pull/80), [#84](https://github.com/Octopus2sgarden/swe573project/pull/84));
ontology seed ([#76](https://github.com/Octopus2sgarden/swe573project/pull/76)); photos ([#82](https://github.com/Octopus2sgarden/swe573project/pull/82)); locations and map ([#86](https://github.com/Octopus2sgarden/swe573project/pull/86)); search and new palette ([#87](https://github.com/Octopus2sgarden/swe573project/pull/87)); favorites and comments ([#88](https://github.com/Octopus2sgarden/swe573project/pull/88));
profile ([#89](https://github.com/Octopus2sgarden/swe573project/pull/89)); admin page ([#90](https://github.com/Octopus2sgarden/swe573project/pull/90)); compare ([#91](https://github.com/Octopus2sgarden/swe573project/pull/91)); featured crafts and video links ([#92](https://github.com/Octopus2sgarden/swe573project/pull/92)); Swagger ([#93](https://github.com/Octopus2sgarden/swe573project/pull/93));
demo data ([#81](https://github.com/Octopus2sgarden/swe573project/pull/81), [#83](https://github.com/Octopus2sgarden/swe573project/pull/83), [#85](https://github.com/Octopus2sgarden/swe573project/pull/85)); AWS deployment ([#79](https://github.com/Octopus2sgarden/swe573project/pull/79)).

**API contribution – search crafts (back-end):** `GET /api/crafts` combines text search with term filters; used by the crafts page and the home search bar.

```http
GET /api/crafts?q=ebru&region=REGION_ID&sort=name&page=0&size=12
```
```json
{
  "items": [{ "id": 12, "name": "Hatip ebrusu", "localName": "Hatip ebrusu",
              "excerpt": "A marbling style with small symmetrical motifs ...",
              "categories": ["Paper arts"], "author": "theresa_b74",
              "createdAt": "2026-11-28T17:42:10Z", "coverImageUrl": "/api/images/31" }],
  "page": 0, "size": 12, "totalItems": 1, "totalPages": 1
}
```
How it works: each filter is a JPA Specification with an `EXISTS` subquery on `craft_term`; a term filter is expanded to the term and all
its narrower terms; text is compared with `lower(unaccent(...))`. Code: [CraftSpecifications](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/main/java/org/indigenouscrafts/platform/craft/CraftSpecifications.java),
test: [CraftServiceTest](https://github.com/Octopus2sgarden/swe573project/blob/milestone-2/backend/src/test/java/org/indigenouscrafts/platform/craft/CraftServiceTest.java).

**Code-related significant issues:** #26–#29 authentication and roles; #31–#36 crafts, form, photos; #39–#44 map and search; #45–#47 community and profile;
#55 ontology terms; #56 videos; #62 compare; #65 admin; #66 deployment; #70 CI. Each was closed by the pull request listed above.

**Non-code-related significant issues:** requirements elicitation and SRS (wiki); craft ontology and ebru research (#52); database schema (#21) and
architecture (#20); demo script and presentation (#51); this report (#50).

**Pull requests:** 27 created and merged ([#67](https://github.com/Octopus2sgarden/swe573project/pull/67)–[#93](https://github.com/Octopus2sgarden/swe573project/pull/93)). As an individual project there is no second reviewer: I reviewed each diff myself
before merging and CI had to pass. Conflicts: no merge conflicts (one feature branch at a time, always branched from an up-to-date `main`). One process mistake: I closed #66 (shut down the cloud deployment) by mistake with a PR and reopened it; it will be closed after the final demo.

**Additional information:** decisions I took as the project owner: HttpOnly cookie for the token, guests may view, users add terms without approval,
pastel palette and centered home search, AWS instead of Azure.
