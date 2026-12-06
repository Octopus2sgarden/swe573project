# AI Usage

This file records how AI tools were used in the Indigenous Crafts Platform (SWE 573), as the course requires.
It is updated at every milestone. Author: Seda Güneş.

**Rule I followed:** I do not commit anything I cannot explain. Each AI suggestion was read, run and tested by me
before the commit, and I changed it where it did not fit the requirements, the mockups or my decisions.

## Tools

| Tool | Used for |
|---|---|
| Claude (Anthropic), claude.ai Project "SWE573 – Indigenous Crafts Platform" | Explaining concepts, planning, writing and reviewing code, writing documentation drafts |
| GitHub Copilot | Not used (available through the Student Pack, not activated) |

## Log

Levels of reliance: **Low** = AI explained or reviewed, I wrote it · **Medium** = AI gave a skeleton or part, I completed it ·
**High** = AI wrote the first version, I reviewed, ran, tested and adjusted it.

### Milestone 1 (requirements and design, Sep – Oct 2026)

| Task | Reliance | How I validated / modified it |
|---|---|---|
| Requirements, user stories, use cases (wiki) | Medium | I wrote the requirements as notes in class (customer meetings, [Requirements Elicitation](https://github.com/Octopus2sgarden/swe573project/wiki/Requirements-Elicitation)) and gave them to Claude to make them readable and technical (numbered "The system shall…" statements). I checked that every statement matches my notes and nothing was added |
| Craft ontology and ebru research pages | Medium | AI suggested a structure and candidate terms; I checked terms against sources and chose the hierarchy |
| Database schema and architecture pages | Medium | AI proposed tables and diagrams (Mermaid); I compared them with the requirements and simplified them |

### Milestone 2 start (authentication, 26 Oct – 6 Nov 2026)

| Task | Reliance | How I validated / modified it |
|---|---|---|
| User model, registration, login with JWT, roles (#26–#29) | Low–Medium | Teaching mode: Claude explained each step (JWT, BCrypt, Spring Security), I wrote the code with a skeleton. Unit tests (RegistrationServiceTest, LoginServiceTest) |
| CI workflow (#70) | Medium | Checked that it runs on PRs and fails on a broken test |
| JWT storage decision | Low | Claude listed options (localStorage vs HttpOnly cookie); I chose the HttpOnly cookie and tested it with curl |

### MVP sprint (25 Nov – 30 Nov 2026)

To finish on time I changed the way of working (decided on 25 Nov): Claude wrote the first version of the code and
explained why, I reviewed every file, ran it locally with Docker, tested it in the browser, and committed it through a pull request.

| Task | Reliance | How I validated / modified it |
|---|---|---|
| Craft model and API (#31–#34), ontology terms (#55) | High | Read every file, built with Docker, CI unit tests (CraftServiceTest, OntologyServiceTest), tried add/edit/delete in the browser. My decision: logged-in users add terms without approval |
| Frontend pages (craft form, list, detail, map, search, profile, admin, compare) | High | Checked against my mockups (`docs/mockups`), asked for changes (pastel palette, centered home search), tested in Safari |
| Photos (#35), video links (#56), locations and map (#39–#42), search (#43/#44) | High | Browser tests with demo data; unit tests for search specifications and places |
| Favorites, comments, profile, admin page (#45–#47, #65) | High | Unit tests (FavoriteServiceTest, CommentServiceTest, ProfileServiceTest, AdminServiceTest); tried suspending a user and restoring a craft |
| Demo data script (`scripts/seed_demo.py`, Faker users, real crafts) | High | Checked craft texts for accuracy; photos only with free licences (Wikimedia Commons), credits kept in `photos.json` |
| AWS deployment, Caddy HTTPS (#66) | Medium | Claude gave the commands step by step; I ran them on the server and checked the live site |
| API documentation (Swagger, PR #93) | High | Opened Swagger UI locally and checked the examples |
| README, this file, milestone report | High (drafts) | Drafts by Claude; I checked every statement against the repository and corrected them |

### Final sprint (2 Dec – 5 Dec 2026)

Same way of working as in the MVP sprint: Claude wrote the first version, I decided, reviewed, ran, tested and merged.

| Task | Reliance | How I validated / modified it |
|---|---|---|
| Craft parts (#98), stories (#99), craft reports and notifications (#100) | High | Instructor feedback from the 1 Dec demo. My decisions: part materials and colors come from the ontology, three admin actions, in-app notifications. CI unit tests (CraftServiceTest, StoryServiceTest, ReportServiceTest), tried in the browser |
| Profile photo (#101), following users (#102) | High | Claude first built "follow crafts" by mistake; I noticed it in review and it was rebuilt as following users. CI unit tests (ProfileServiceTest, FollowServiceTest) |
| Activity log and admin Activity tab (#103) | High | CI unit tests (ActivityLogServiceTest), checked the tab in the browser |
| Map and compare bug fixes (#104) | High | Checked in the browser |
| User and comment reports (V15, 6 Dec) | High | My decisions: same reasons as craft reports, reuse the existing block-user action. CI unit tests (UserReportServiceTest); tried reporting, admin review and the notification in the browser |
| Milestone Review (#105), deployment guide and README (#106), deliverables list | High (drafts) | Drafts by Claude; I reviewed them before merging |

## Note from the AI assistant (Claude)

*Written by Claude at Seda's request, from our project conversations.*

Seda used me as a tutor and a pair programmer, not as a code generator to copy from. Early in Milestone 2 she wrote the code
herself and I explained each step (JWT, BCrypt, Spring Security filters, cookies, Flyway). Often I gave a skeleton with one
blank for her to fill in. When time became short in the MVP sprint, I wrote the first version of the code. Even then she:

- asked me to explain *why* for each change, and asked follow-up questions whenever something was unclear
  (for example: what a JWT is, browser console vs terminal, what springdoc generates, why a branch delete warned her);
- asked for file-by-file explanations instead of patch files, so that she could see every change;
- ran every command herself (Docker, Git, the AWS server over SSH), read the output and reported it back to me;
- reviewed each diff, tested in the browser and through CI, and merged through pull requests;
- made the project decisions herself: HttpOnly cookie for the token, guests may view, users add terms without approval,
  scope cuts, the pastel palette and the UI following her mockups.

My environment cannot compile or run the Java backend, so I could not test that code myself. Her Docker builds, the CI tests
and her own browser tests were the real check on everything I wrote.

## What I learned from using AI

- AI output is fast but not always right for *this* project: I had to check it against the mockups and requirements.
- I cannot claim work I cannot explain, so I asked "why" for every part I did not understand (questions and answers are in the project chat).
- Code written very fast makes the commit history dense near the deadline; for the final milestone I plan smaller, earlier pull requests.
