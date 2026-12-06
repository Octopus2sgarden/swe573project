# Indigenous Crafts Platform – SWE 573 Project

An informative web application where users document Indigenous and traditional crafts: their stories, materials, production techniques, colors and dimensions, and the places where they originate or can be seen. Users can explore crafts on a map, search and compare them, and interact with other contributors.

This repository is developed for the SWE 573 course at Boğaziçi University by **Seda Güneş** (MSc Software Engineering; BSc Mathematics, Boğaziçi University).

- 📖 [Wiki](https://github.com/Octopus2sgarden/swe573project/wiki): requirements, user stories, use cases, technology stack, roadmap
- ✅ [Issues](https://github.com/Octopus2sgarden/swe573project/issues) and [Project Board](https://github.com/users/Octopus2sgarden/projects/3)

## Quick Start for Reviewers

| What | Where |
|---|---|
| Live demo | https://13-63-28-61.sslip.io (the server is started on request – please tell me before testing) |
| API documentation | https://13-63-28-61.sslip.io/api/swagger-ui.html |
| Test user | `theresa_b74@example.com` / `DemoPass123` (all demo users have this password) |
| Test admin | `admin.test@example.com` / `AdminTest123` |
| Run it yourself | `cp .env.example .env`, set `JWT_SECRET`, `docker compose up --build`, open http://localhost:8000 ([details](#running-locally)) |
| Deployment, logs, backups | [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) |
| Reports | [reports/](reports/) |

## Technology Stack

| Part | Technology |
|---|---|
| Backend | Java 25, Spring Boot 4.1, Maven |
| Database | PostgreSQL 17 with PostGIS, Flyway migrations |
| Frontend | Static HTML, Alpine.js, Pico CSS (from a CDN, no Node.js), served by Nginx |
| Infrastructure | Docker Compose; Caddy (HTTPS) and AWS EC2 for the demo |
| API docs | springdoc-openapi (Swagger UI) |

The reasons for these choices are on the [Technology Stack](https://github.com/Octopus2sgarden/swe573project/wiki/Technology-Stack) wiki page.

## Project Structure

```
swe573project/
├── backend/                 # Spring Boot REST API
│   ├── src/main/java/...    # application code
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/migration/    # Flyway SQL migrations (V1__..., V2__...)
│   ├── src/test/java/...    # tests
│   └── Dockerfile
├── frontend/                # static pages served by Nginx
│   ├── index.html
│   ├── pages/               # other pages
│   ├── js/                  # config.js (API URL), api.js, layout.js
│   ├── css/
│   ├── nginx.conf           # serves pages and forwards /api to the backend
│   └── Dockerfile
├── scripts/                 # demo data (seed_demo.py)
├── reports/                 # milestone reports
├── docker-compose.yml       # db + backend + frontend
├── docker-compose.prod.yml  # server: adds Caddy (HTTPS), no public ports for the rest
├── Caddyfile
├── AI_USAGE.md              # how AI tools were used
└── .env.example             # environment variables
```

## System Requirements

| | Local development | Server (demo deployment) |
|---|---|---|
| Software | Docker Desktop (Docker Engine 24+ with Compose v2), Git | Ubuntu 24.04, Docker Engine + Compose plugin, Git |
| Hardware | 4 GB RAM free for Docker, ~3 GB disk | 2 GB RAM + 2 GB swap (AWS t3.small), 20 GB disk |
| Ports | 8000 (frontend), 8080 (backend), 5432 (database) | 80 and 443 open to the internet |
| Optional | Python 3.10+ for the demo data script | – |

Java and Maven are **not** needed: the backend is compiled inside its Docker image.

## Environment Variables

`docker compose` reads them from a `.env` file in the project root (`.env` is in `.gitignore`, never commit it).

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `JWT_SECRET` | **yes** | – | Key for signing login tokens, Base64, at least 32 bytes. Generate: `openssl rand -base64 32` |
| `DB_NAME` | no | `crafts` | Database name |
| `DB_USER` | no | `crafts` | Database user |
| `DB_PASSWORD` | no (change on a server) | `crafts` | Database password |
| `DB_PORT` | no | `5432` | Database port on your computer (local only) |
| `BACKEND_PORT` | no | `8080` | Backend port on your computer (local only) |
| `FRONTEND_PORT` | no | `8000` | Frontend port on your computer (local only) |
| `DOMAIN` | server only | – | Host name Caddy gets the HTTPS certificate for, e.g. `13-63-28-61.sslip.io` |

Set by the compose files, not in `.env`: `COOKIE_SECURE` (`true` in `docker-compose.prod.yml`), `STORAGE_DIR` (`/data/uploads`).

## Running Locally

```bash
git clone https://github.com/Octopus2sgarden/swe573project.git
cd swe573project

# 1. Create your environment file and set JWT_SECRET (required)
cp .env.example .env
sed -i.bak "s|^JWT_SECRET=.*|JWT_SECRET=$(openssl rand -base64 32)|" .env && rm .env.bak

# 2. Build and start the database, backend and frontend
docker compose up --build
```

**Windows:** use Docker Desktop with WSL 2 and run the commands in a WSL (Ubuntu) terminal or Git Bash. If `openssl` or `sed` is not available,
generate the secret in PowerShell with `[Convert]::ToBase64String((1..32 | % {Get-Random -Max 256}))` and paste it after `JWT_SECRET=` in `.env` by hand.

The first build downloads dependencies and takes a few minutes. Flyway creates the tables and the ontology terms on the first start. Then open:

| What | URL |
|---|---|
| Frontend | http://localhost:8000 |
| API documentation (Swagger UI) | http://localhost:8000/api/swagger-ui.html |
| OpenAPI JSON | http://localhost:8000/api/v3/api-docs |
| Backend health check | http://localhost:8080/health |
| Health check through the frontend | http://localhost:8000/api/health |

`/health` returns `200` with `{"status":"UP","database":"UP"}` when the backend is connected to the database, and `503` when it is not. The home page shows the same status.

Useful commands:

```bash
docker compose down        # stop everything
docker compose down -v     # stop and delete the database data
docker compose logs -f backend   # backend log; each line shows the request id, e.g. ERROR [3f9a1c2e]
```

### Demo data (optional)

The database starts with the ontology terms but no crafts. To add 15 demo users and 42 crafts with photos and places (see [scripts/README.md](scripts/README.md)):

```bash
pip3 install -r scripts/requirements.txt
python3 scripts/seed_demo.py                                # local: http://localhost:8000
```

All demo users have the password `DemoPass123`; the script prints their emails.

**Admin user:** register a user on the site, then give it the admin role in the database:

```bash
docker compose exec db psql -U crafts -d crafts -c "UPDATE app_user SET role='ADMIN' WHERE email='you@example.com';"
```

Log out and in again (the role is checked on every request, the page menu updates after login).

## Deploying to a Server

The full guide (AWS setup, updates, logs, backup and restore, troubleshooting) is [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md). Short version:

The demo runs on an AWS EC2 instance (Ubuntu 24.04, t3.small) at https://13-63-28-61.sslip.io. Any Linux server with a public IP works the same way.

```bash
# On the server: install Docker and Git
sudo apt update && sudo apt install -y git ca-certificates curl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER      # log out and in again

# Small servers (2 GB RAM): add swap, the Maven build needs it
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile

git clone https://github.com/Octopus2sgarden/swe573project.git
cd swe573project
cp .env.example .env && chmod 600 .env
# Edit .env: set JWT_SECRET (openssl rand -base64 32), a strong DB_PASSWORD,
# and DOMAIN=<public-ip-with-dashes>.sslip.io (sslip.io resolves this name to your IP, no DNS setup needed)

docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

Open ports 80 and 443 in the firewall (AWS security group). Caddy gets the HTTPS certificate automatically on the first request. The database, backend and Nginx get no public ports.

Update after new commits:

```bash
git pull
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
docker compose logs backend --tail 60 | grep -iE "migrat|started|error"
```

Demo data from your own computer: `python3 scripts/seed_demo.py --base https://<domain>`.

## Running the Tests

The unit tests (JUnit 5 + Mockito) run on GitHub Actions for every pull request and every push to `main` (`.github/workflows/ci.yml`); the results are on the [Actions](https://github.com/Octopus2sgarden/swe573project/actions) page. To run them locally, see the next section (`mvn test`, needs Java 25 and Maven).

### Running the backend without Docker

Requires Java 25 and Maven, and a running database (for example `docker compose up db`):

```bash
cd backend
mvn spring-boot:run        # starts on http://localhost:8080
mvn test                   # runs the tests
```

## Database Migrations

The schema is managed by Flyway. Add a new file to `backend/src/main/resources/db/migration` named `V<number>__<description>.sql` (for example `V2__create_users.sql`). It runs automatically when the backend starts. Never edit a migration that has already been applied; add a new one instead.

| Version | Creates |
|---|---|
| V1 | PostGIS extension |
| V2 | users (`app_user`), email verification tokens |
| V3 | crafts and the ontology (terms, term links, steps, dimensions) |
| V4 | seed ontology terms (categories, materials, techniques, colors, regions …) |
| V5 | `created_by` on ontology terms (users add terms) |
| V6 | media: craft photos, video links and sources |
| V7 | locations (PostGIS points) and craft–location links with a role |
| V8 | search: `unaccent` extension ("cini" finds "çini") |
| V9 | community: comments and favorites |
| V10 | craft parts with size, materials and colors |
| V11 | craft stories |
| V12 | reports and notifications |
| V13 | following users |
| V14 | activity log |
| V15 | reports about users and comments |
