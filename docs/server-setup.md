# Platform Admin Service — Server Setup Guide

End-to-end instructions for standing up the platform owner's control-plane
service (the one that polls each school's metrics, manages billing, and
hosts the platform-admin dashboard).

This is the **single-tenant** service — one instance for the whole
platform, not one per school. Lives on its own host with its own DB.

Audience: ops / sysadmin spinning up the platform side.

---

## 1. Prerequisites

| Tool          | Version       | Why                                          |
|---------------|---------------|----------------------------------------------|
| Java JDK      | 21 (Temurin)  | Runtime — Spring Boot 4.0.5 needs 21+        |
| Maven         | 3.9+          | Only if building from source on host         |
| MySQL Server  | 8.0+          | Primary datastore                            |
| Docker Engine | 24+           | If running via `docker compose` (preferred)  |
| Docker Compose| v2 plugin     | Bundled with Docker Desktop                  |
| Git           | any           | Pulling source                               |
| openssl       | any           | Generating secrets                           |
| curl          | any           | Smoke-testing endpoints                      |

### Quick install (Ubuntu)

```bash
sudo apt update
sudo apt install -y openjdk-21-jdk maven mysql-server git curl openssl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER  # log out / back in
```

Verify:

```bash
java -version          # openjdk version "21..."
mysql --version        # 8.0+
docker --version
docker compose version
```

---

## 2. Clone the repo

```bash
git clone <platform-admin-repo-url>.git
cd platform_admin_service
```

> The platform-admin service lives in its own repo. The academic service
> is independent.

---

## 3. MySQL database & user

Log in as `root`:

```bash
sudo mysql -u root -p
```

Create the DB and the `technonix` user (the service connects as this
user). Replace `Technonix@123` with a strong password and remember to
put the same value in `.env` later.

```sql
CREATE DATABASE platform_admin
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'technonix'@'%' IDENTIFIED BY 'Technonix@123';
GRANT ALL PRIVILEGES ON platform_admin.* TO 'technonix'@'%';
FLUSH PRIVILEGES;
EXIT;
```

> Use `'%'` if the app runs in Docker, `'localhost'` if app + MySQL share
> the host.

---

## 4. Generate secrets

The platform-admin service needs the following secrets. Generate them
once, paste into `.env` (next step), and store the values in your
password manager (Google / 1Password / etc.).

### 4.1 Platform-admin DB password

```bash
openssl rand -base64 24
```

Example output:

```
N9KqZ3vR7+sLm2xPbA0eYtCdGfHiJkLm
```

> Use this same value when creating the `technonix` MySQL user (step 3).

### 4.2 JWT signing secret

Signs platform-admin login tokens. ≥ 32 chars required; the app rejects
shorter values at startup.

```bash
openssl rand -base64 48
```

Example output:

```
gv4Z9o+Wq2k0e7L8Yb1m3X5Cn6P9R0T2sUiVjWkXlAmBnCpDqErFsGtHuIvJwK
```

### 4.3 Per-school metrics secrets

**Generated later, one per school.** When you onboard a school, generate
a fresh secret for its `/api/platform/metrics` endpoint:

```bash
openssl rand -hex 32
```

Save it into:
- the **school's** `.env` as `PLATFORM_METRICS_SECRET=...`
- the **platform-admin DB**: `UPDATE schools SET metrics_secret='...' WHERE id=...`

These are rotatable — see [Rotating per-school metrics secrets](#10-rotating-per-school-metrics-secrets).

### 4.4 Mail credentials (optional)

If you want password-reset emails, you'll need SMTP credentials. For
Gmail use an **App Password**, not your real password:
https://myaccount.google.com/apppasswords

> Leave blank if not using mail. The service starts fine without it.

### 4.5 First super-admin login

Seeded by `schema.sql`:

| Username    | Password | Email                    |
|-------------|----------|--------------------------|
| `technonix` | `123456` | technonix.xyz@gmail.com  |

**Change immediately after first login.**

---

## 5. Create the `.env` file

```bash
cp .env.example .env
chmod 600 .env
nano .env
```

Fill in:

```ini
# ── Database ──────────────────────────────────────────────────────────
DB_URL=jdbc:mysql://localhost:3306/platform_admin
DB_USERNAME=technonix
DB_PASSWORD=N9KqZ3vR7+sLm2xPbA0eYtCdGfHiJkLm        # from 4.1

# ── Server ────────────────────────────────────────────────────────────
SERVER_PORT=8085

# ── JWT ───────────────────────────────────────────────────────────────
JWT_SECRET=gv4Z9o+Wq2k0e7L8Yb1m3X5Cn6P9R0T2sUiVjWkXlAmBnCpDqErFsGtHuIvJwK   # from 4.2

# ── Mail (optional — comment out if not sending) ──────────────────────
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=technonix.xyz@gmail.com
MAIL_PASSWORD=your-gmail-app-password                # from 4.4
```

> **Never commit `.env`.** Confirm it's in `.gitignore`.

---

## 6. Run the schema

The whole DB ships as one consolidated file (`schema.sql`, ~280 lines,
12 tables, seed data included).

```bash
mysql -u technonix -p platform_admin < schema.sql
```

Verify:

```bash
mysql -u technonix -p platform_admin -e "SHOW TABLES;"
```

Expect 12 tables:
- `platform_admins`, `schools`, `school_ips`, `products`, `school_products`
- `tickets`, `ticket_notes`
- `platform_audit_logs`
- `school_metric_snapshots`, `school_billing_rates`, `platform_billing_records`, `platform_billing_lines`

> Idempotent — safe to re-run.

---

## 7. Run the application

### Option A: Docker Compose (recommended)

```bash
docker compose up -d --build
docker compose logs -f platform-admin
```

The compose file reads `.env`, builds the image, and points the
container at `172.17.0.1:3306` (Docker bridge host gateway on Linux).

### Option B: Maven directly

```bash
./mvnw clean package -DskipTests
java -jar target/platform_admin-0.0.1-SNAPSHOT.jar
```

Or dev with hot reload:

```bash
./mvnw spring-boot:run
```

---

## 8. Verify

```bash
# Login as the seeded super-admin
curl -i -X POST http://localhost:8085/api/auth/login \
     -H 'Content-Type: application/json' \
     -d '{"username":"technonix","password":"123456"}'
# Expect: HTTP 200 with { "token": "...", "admin": {...} }
```

If you get HTTP 401, the seed didn't insert — re-run `schema.sql`.
If you get a connection-refused error, the service isn't up — check
`docker compose logs`.

**Change the seeded password immediately:** log into the dashboard and
use the change-password flow, or hit the API directly.

---

## 9. Onboard your first school

Generate the per-school metrics secret first:

```bash
openssl rand -hex 32
# e.g. 4f1c2a3e8b9d0e1f2a3b4c5d6e7f8091a2b3c4d5e6f7081928374659708a1b2c
```

Then either:

**Via the dashboard** — UI → Schools → Add School → fill metrics endpoint
+ secret.

**Via SQL** (faster for bulk):

```sql
INSERT INTO schools (
  name, contact_email, status, plan,
  metrics_endpoint, metrics_secret,
  created_at, updated_at
) VALUES (
  'Demo School',
  'admin@demo-school.example.com',
  'ACTIVE',
  'STANDARD',
  'https://api.demo-school.example.com/api/platform/metrics',
  '4f1c2a3e8b9d0e1f2a3b4c5d6e7f8091a2b3c4d5e6f7081928374659708a1b2c',
  NOW(), NOW()
);
```

Then put the **same secret** into the school's `.env` as
`PLATFORM_METRICS_SECRET` and restart the school's academic_service.

Test the poll manually:

```bash
curl -X POST http://localhost:8085/api/schools/<school_id>/metrics/refresh \
     -H "Authorization: Bearer <your-jwt>"
```

---

## 10. Rotating per-school metrics secrets

Safe to rotate any time — nothing is derived from the value.

```bash
NEW=$(openssl rand -hex 32)
echo $NEW
```

1. Update the **school's** `.env` → `PLATFORM_METRICS_SECRET=$NEW` and
   restart academic_service.
2. Update the **platform-admin DB**:

   ```sql
   UPDATE schools
      SET metrics_secret = '<paste $NEW>',
          updated_at     = NOW()
    WHERE id = <school_id>;
   ```

Next nightly poll uses the new secret.

---

## 11. Production checklist

Before going live:

- [ ] `JWT_SECRET` is unique to this service (not reused from any school)
- [ ] Seeded `technonix` admin password changed
- [ ] MySQL `technonix` user has password auth, restricted to needed host
- [ ] `.env` has `chmod 600` and is NOT in git
- [ ] Reverse proxy (nginx / Caddy) terminates TLS in front of port 8085
- [ ] Mail credentials work (test password-reset flow)
- [ ] Daily `mysqldump platform_admin` backup configured
- [ ] Docker restart policy = `unless-stopped` (already set in
      `docker-compose.yml`)
- [ ] Every school in `schools.metrics_endpoint` is publicly reachable HTTPS
- [ ] Every school's `metrics_secret` in DB matches their `.env`

---

## 12. Secrets cheat sheet

| Variable                  | How to generate              | Length         | Rotatable?      |
|---------------------------|------------------------------|----------------|-----------------|
| `DB_PASSWORD`             | `openssl rand -base64 24`    | 32 char        | Yes (update DB user + .env) |
| `JWT_SECRET`              | `openssl rand -base64 48`    | 64 char (≥32)  | Yes (invalidates active sessions) |
| `MAIL_PASSWORD`           | Gmail App Password           | merchant-given | Yes (re-issue from Google) |
| `schools.metrics_secret`  | `openssl rand -hex 32`       | 64 char        | Yes — see §10   |
| Admin login password      | Bcrypt'd, set via dashboard  | user-chosen    | Yes — change-password flow |

---

## 13. Troubleshooting

**`Could not resolve placeholder 'JWT_SECRET'`**
`.env` is missing or not next to the jar / `pom.xml`. Spring Boot
auto-loads `.env` from the working directory.

**`Access denied for user 'technonix'@'...'`**
MySQL user host pattern doesn't match. Re-create with `'%'` (for Docker)
or `'localhost'` (for host-only).

**Login returns 401 with seeded creds**
`platform_admins` table is empty — re-run `schema.sql`. The seed uses
`INSERT IGNORE` so it's safe.

**Nightly poll never runs / no snapshots appearing**
Check `docker compose logs` for the `SchoolMetricsPollerService` log
line. Cron fires at 02:00 server time — make sure timezone is right.
Manual trigger: `POST /api/schools/<id>/metrics/refresh`.

**Poll fails with 401 / FAILED status**
`schools.metrics_secret` ≠ school's `PLATFORM_METRICS_SECRET`. Rotate
(see §10).

**Poll fails with timeout / 503**
School's `metrics_endpoint` is unreachable, or the school's academic
service has `platform.metrics.secret` blank (returns 503 on purpose).
