# Deployment Guide

How the demo system is deployed, updated, backed up and repaired. Short version of the setup: [README → Deploying to a Server](../README.md#deploying-to-a-server).

| | |
|---|---|
| Live URL | https://13-63-28-61.sslip.io |
| Swagger UI | https://13-63-28-61.sslip.io/api/swagger-ui.html |
| Health check | https://13-63-28-61.sslip.io/api/health |
| Server | AWS EC2 `t3.small` (2 vCPU, 2 GB RAM + 2 GB swap), region `eu-north-1` (Stockholm), Ubuntu 24.04, 20 GB disk |
| Address | Elastic IP `13.63.28.61` (stays the same after stop/start); host name from [sslip.io](https://sslip.io), so no domain or DNS setup is needed |

## 1. Architecture

```
Internet ──443/80──▶ caddy ──▶ frontend (Nginx) ──/api/──▶ backend (Spring Boot) ──▶ db (PostgreSQL + PostGIS)
                     HTTPS        static pages                REST API, Flyway           volume db-data
                  (Let's Encrypt)                             photos in volume uploads
```

- Four Docker containers, started by Docker Compose: `docker-compose.yml` (all environments) + `docker-compose.prod.yml` (server only).
- **Only Caddy has public ports** (80, 443). Caddy gets and renews the HTTPS certificate itself and redirects HTTP to HTTPS.
- The browser talks to one origin; Nginx forwards `/api/` to the backend, so no CORS setup is needed.
- The login cookie is `Secure` on the server (`COOKIE_SECURE=true`), so it is only sent over HTTPS.
- All containers have `restart: unless-stopped`: they start again after a crash or a server reboot.

Why AWS and sslip.io: the AWS student membership gives credit that covers the demo for free; sslip.io turns `13-63-28-61.sslip.io` into the IP `13.63.28.61`,
so Let's Encrypt can issue a certificate without buying a domain. Details: [System Architecture](https://github.com/Octopus2sgarden/swe573project/wiki/System-Architecture) wiki page.

## 2. First-time Setup

### 2.1 AWS

1. **EC2 → Launch instance:** Ubuntu Server 24.04 LTS, `t3.small`, 20 GB gp3 disk, a new key pair (`.pem` file, keep it private).
2. **Security group (firewall):**

   | Port | Source | Why |
   |---|---|---|
   | 22 (SSH) | **My IP** only | administration |
   | 80 (HTTP) | 0.0.0.0/0 | Let's Encrypt check and redirect to HTTPS |
   | 443 (HTTPS) | 0.0.0.0/0 | the site |

   Do **not** open 5432 or 8080: the database and backend are reached only inside Docker.
3. **Elastic IP:** allocate one and associate it with the instance, so the address (and the sslip.io name) does not change after a stop/start.
4. Connect: `chmod 400 crafts-key.pem && ssh -i crafts-key.pem ubuntu@13.63.28.61`

### 2.2 Server

```bash
# Docker and Git
sudo apt update && sudo apt install -y git ca-certificates curl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER          # then log out and in again

# 2 GB swap: the Maven build of the backend needs more than 2 GB RAM
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab   # keep it after reboot

# Code and secrets
git clone https://github.com/Octopus2sgarden/swe573project.git
cd swe573project
cp .env.example .env && chmod 600 .env
nano .env
```

In `.env` set (see [README → Environment Variables](../README.md#environment-variables)):

```
JWT_SECRET=<output of: openssl rand -base64 32>     # different from your local one
DB_PASSWORD=<a long random password>
DOMAIN=13-63-28-61.sslip.io
```

`.env` is in `.gitignore` and is never committed. `chmod 600` lets only the `ubuntu` user read it.

Short command used in the rest of this guide:

```bash
echo "alias dc='docker compose -f docker-compose.yml -f docker-compose.prod.yml'" >> ~/.bashrc && source ~/.bashrc
```

### 2.3 Start

```bash
dc up -d --build                      # first build: ~5–10 minutes on t3.small
dc ps                                 # all four containers "Up"
dc logs backend --tail 80 | grep -iE "migrat|started|error"
```

Flyway creates the schema and the ontology terms on the first start (migrations V1–V14, list in the [README](../README.md#database-migrations)).
Then open https://13-63-28-61.sslip.io – the first request waits a few seconds while Caddy gets the certificate.

### 2.4 Admin user and demo data

```bash
# 1. Register on the site, then on the server:
dc exec db psql -U crafts -d crafts -c "UPDATE app_user SET role='ADMIN' WHERE email='you@example.com';"
# 2. Log out and in again. Further admins can be made on the admin page (Users tab).
```

Demo data is loaded **from your own computer** through the public API (no database access needed):

```bash
pip3 install -r scripts/requirements.txt
python3 scripts/seed_demo.py --base https://13-63-28-61.sslip.io
```

## 3. Daily Operation

### Start and stop (to save credit)

The server is stopped when nobody needs it.

- **Stop:** AWS console → EC2 → Instances → *Instance state → Stop*. **Never "Terminate"** – that deletes the server and its disk.
- **Start:** *Instance state → Start*, wait 1–2 minutes. The containers start by themselves; no command is needed.
  The first page load after a start is slow (the backend is still starting).

### Update to a new version

```bash
cd ~/swe573project
git pull
dc up -d --build                       # rebuilds only what changed
dc logs backend --tail 80 | grep -iE "migrat|started|error"
```

- New migrations run automatically when the backend starts; check for `Successfully applied` in the log.
- If only files in `frontend/` changed: `dc up -d --build frontend` (faster).
- Check the deployed version: `git log --oneline -1`.

## 4. Logs

The backend writes every log line with the id of the HTTP request (also sent to the browser as the `X-Request-Id` header):

```
ERROR [3f9a1c2e] ... POST /api/crafts -> 500
```

| What | Command (on the server) |
|---|---|
| Follow the backend log | `dc logs -f backend` |
| Errors and slow requests of the last hour | `dc logs backend --since 1h \| grep -E "ERROR\|WARN"` |
| Everything of one request | `dc logs backend \| grep 3f9a1c2e` |
| Caddy (certificate, HTTP) | `dc logs caddy --tail 50` |

- `ERROR` = server error (5xx) or exception; `WARN` = request slower than 2 seconds.
- Log files are rotated: at most 3 × 10 MB per container (`docker-compose.prod.yml`), so they cannot fill the disk.
- User actions (logins, new crafts, comments, reports …) are also stored in the `activity_log` table and shown on the admin page (**Activity** tab).

Locally: Docker Desktop → container `backend` → *Logs*, or `docker compose logs -f backend`.

## 5. Backup and Restore

There is **no automatic backup** (future work). Before every update and after the demo, take a manual backup.
Two things hold data: the database (volume `db-data`) and the uploaded photos (volume `uploads`).

```bash
cd ~/swe573project && mkdir -p ~/backups

# Database
dc exec -T db pg_dump -U crafts -d crafts | gzip > ~/backups/crafts-$(date +%F).sql.gz

# Photos
docker run --rm -v swe573project_uploads:/data -v ~/backups:/backup alpine \
  tar czf /backup/uploads-$(date +%F).tgz -C /data .

ls -lh ~/backups
```

Copy the backups to your own computer (run this **on your computer**):

```bash
scp -i crafts-key.pem "ubuntu@13.63.28.61:~/backups/*" ./backups/
```

Restore (into an empty database, e.g. on a new server, before the first start of the backend):

```bash
dc up -d db
gunzip -c crafts-2026-12-08.sql.gz | dc exec -T db psql -U crafts -d crafts
docker run --rm -v swe573project_uploads:/data -v ~/backups:/backup alpine \
  tar xzf /backup/uploads-2026-12-08.tgz -C /data
dc up -d --build
```

## 6. Troubleshooting

| Problem | Cause and fix |
|---|---|
| `ssh` hangs / times out | Your IP changed, but port 22 is open only for your old IP. AWS → Security group → edit the SSH rule → *My IP*. Also check the instance is *Running*. |
| Site does not open after Start | Wait 1–2 minutes. Then `dc ps`; if a container is not `Up`: `dc up -d`. |
| `502 Bad Gateway` | The backend is still starting or crashed: `dc logs backend --tail 80`. |
| Backend build stops / server freezes during build | Not enough memory: check swap with `free -h`; add it as in 2.2. |
| HTTPS certificate error | `DOMAIN` in `.env` must match the IP (`13-63-28-61.sslip.io`), ports 80 and 443 must be open. See `dc logs caddy`. |
| Login succeeds but you are logged out at once | The cookie is `Secure`: open the site with `https://`, not `http://` or the raw IP. |
| `Migration ... failed` in the backend log | Fix the SQL in a **new** migration; never edit an applied one. If a failed migration is recorded, remove its row from `flyway_schema_history` only after checking the schema by hand. |
| Disk full | `df -h`; `docker system prune` removes old images (not volumes). |
| Grey map on a craft page | Hard-reload the page (old cached JavaScript after an update). |

## 7. Not Done (Future Work)

- **Monitoring and alerts:** only logs with request ids and the `/api/health` endpoint; no uptime checks or dashboards.
- **Automatic backups:** the manual steps in section 5 could be run by a daily `cron` job, with copies in S3.
- **CI/CD:** deployment is a manual `git pull` + rebuild; CI only runs the tests.
- **Own domain:** sslip.io is fine for a demo; a real service would use its own domain.

## 8. After the Final Demo (#66)

1. Take a backup (section 5) and copy it to your computer.
2. AWS console: *Terminate* the instance, **release the Elastic IP** (an unused Elastic IP costs money), delete the security group and the key pair if no longer needed.
3. Check *Billing* a day later.
