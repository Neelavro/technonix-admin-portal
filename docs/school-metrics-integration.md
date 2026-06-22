# School Metrics Integration

How the **platform admin** pulls live metrics from each school's `academic_service`.

> **TL;DR:** Each school's backend exposes one endpoint. The platform admin server polls it nightly (and on-demand). Authentication is a shared secret per school. Failures are recorded, not silenced.

---

## Architecture

```
┌─────────────────────────────────────┐
│        platform_admin_service        │
│  (your central server, port 8085)   │
│                                      │
│  ┌────────────────────────────────┐ │
│  │ SchoolMetricsPollerService     │ │
│  │ - @Scheduled cron 02:00 daily  │ │
│  │ - Manual triggers via API      │ │
│  └────────────────────────────────┘ │
│           │  HTTPS GET                │
└───────────┼──────────────────────────┘
            │  X-Platform-Secret: …
            │
            ▼
┌─────────────────────────────────────┐
│  School A — academic_service         │
│  port 8084                          │
│                                      │
│  GET /api/platform/metrics           │
│  └─ PlatformMetricsService           │
│     ├─ enrollment counts             │
│     ├─ activity counters             │
│     ├─ JVM + system memory           │
│     ├─ DB size                       │
│     └─ 24h request stats             │
└─────────────────────────────────────┘
                  ⋮ (same for every school)
```

Snapshots are persisted in `platform_admin.school_metric_snapshots` — one row per pull, success OR failure. The Flutter platform admin UI reads from there.

---

## The school endpoint (academic_service)

`GET /api/platform/metrics`

**Auth:** header `X-Platform-Secret: <secret>`. Constant-time string compare. No JWT required (this endpoint is `permitAll` in Spring Security; the secret check happens in the controller).

**Excluded from internal counters** — the platform admin polling itself doesn't show up in `requestsLast24h`.

**Caching:** the school caches its own response for 60 seconds in Caffeine, so repeated polls within a minute return the same snapshot.

**Response shape:**

```json
{
  "snapshotAt": "2026-06-22T14:32:11",
  "enrollment": {
    "activeNow": 1847,
    "inactiveNow": 23,
    "newThisMonth": 0,
    "droppedThisMonth": 0
  },
  "activity": {
    "marksEnteredThisMonth": 4521,
    "invoicesGeneratedThisMonth": 1847,
    "paymentsProcessedThisMonth": 1600,
    "attendanceRecordsThisMonth": 38000,
    "lastInvoiceGeneratedAt": "2026-06-22T08:15:00",
    "lastPaymentAt": "2026-06-22T13:42:18"
  },
  "infrastructure": {
    "uptimeSeconds": 4567890,
    "jvmHeapUsedMb": 380,
    "jvmHeapMaxMb": 1024,
    "systemRamUsedMb": 1850,
    "systemRamTotalMb": 4096,
    "dbSizeMb": 142,
    "tableCount": 87
  },
  "traffic": {
    "requestsLast24h": 18500,
    "errorRate4xxLast24h": 0.012,
    "errorRate5xxLast24h": 0.0003,
    "peakHour": "14:00",
    "peakRequestsPerMinute": 142,
    "avgResponseTimeMs": 68.4
  }
}
```

**Cost:** ~150–300ms for the whole pull on a 2000-student school. Cheap, even on a $24 Droplet.

**`newThisMonth` and `droppedThisMonth` are always 0 in v1** — `enrollment` has no `createdAt` column. The platform admin gets these by diffing daily snapshots (yesterday's `activeNow` vs today's). Adding the column later is a one-line migration.

**`systemRamUsedMb` / `systemRamTotalMb` may be `null`** on non-Linux JVMs without `com.sun.management.OperatingSystemMXBean`. The frontend handles this — shows "N/A".

---

## Setting up a new school

For each school you want to track:

### 1. Generate a secret

On your dev machine (don't reuse across schools):

```bash
openssl rand -hex 32
# → e.g. 27c1b3ea7c5b717839954cb3491a5abd582b1bddba553e3ad34afb6552f8fa64
```

### 2. Configure the school's `.env`

SSH to the school's server. Edit `academic_service/.env`:

```bash
PLATFORM_METRICS_SECRET=27c1b3ea7c5b717839954cb3491a5abd582b1bddba553e3ad34afb6552f8fa64
```

Restart `academic_service`:

```bash
docker compose restart academic-service
```

### 3. Verify it works

From your laptop (or anywhere):

```bash
curl -H "X-Platform-Secret: 27c1b3ea7c5b717839954cb3491a5abd582b1bddba553e3ad34afb6552f8fa64" \
     http://school-x.com:8084/api/platform/metrics
```

Expected: 200 + JSON blob.
Wrong secret: 401.
Missing secret config: 503.

### 4. Register the school in platform admin

In the platform admin UI:

- **Schools page** → click into the school → click **Edit**
- Set **Metrics Endpoint URL** to `http://school-x.com:8084/api/platform/metrics` (or `https://…` if behind TLS)
- Set **Metrics Secret** to the same value you put in `.env`
- Save

The secret is stored in the `schools.metrics_secret` column. **The frontend never displays it back** — the response carries a `metricsSecretSet: true` flag instead. Editing a school with a blank secret field leaves the existing one in place (so you don't accidentally wipe it).

### 5. First pull

In the school detail page → **Live Metrics** tab → click **Refresh Now**. You should see all the cards populated within 1–2 seconds.

After that, the nightly cron picks it up automatically.

---

## How polling actually runs

### Nightly batch — fully automatic

`SchoolMetricsPollerService.nightlyPollAll()` runs every day at 02:00 server time:

```java
@Scheduled(cron = "0 0 2 * * *")
public void nightlyPollAll() { … }
```

Iterates `schools` table. Skips schools with no `metricsEndpoint` or no `metricsSecret`. For each pollable school:

1. HTTPS GET its `/api/platform/metrics` with the secret header
2. Parse the JSON
3. Save a row in `school_metric_snapshots` with all flat columns + raw JSON blob
4. Update `schools.last_metric_fetch_at` + `status` + `error` for at-a-glance display

### Manual triggers — admin UI

| Endpoint | Used by |
|---|---|
| `POST /api/school-metrics/schools/{id}/refresh` | **Refresh Now** button on a single school's Live Metrics tab |
| `POST /api/school-metrics/refresh-all` | **Refresh All Metrics** button on the Schools list page |

Both return immediately after polling completes. For 50 schools, a refresh-all takes ~30–60 seconds (sequential, not parallel — keep it dumb for now).

### Failures don't disappear

A failed pull still creates a snapshot row with `fetch_status=FAILED` and the error in `fetch_error`. The school's `last_metric_fetch_status=FAILED` so it shows up in the UI as a red row on the dashboard's School Health table.

Common failure causes you'll see:
- `Connection refused` — school's `academic_service` is down
- `HTTP 401 — Bad secret` — secret mismatch between school's `.env` and your platform admin DB
- `HTTP 503 — Metrics endpoint not configured` — school never set `PLATFORM_METRICS_SECRET` in `.env`
- `Connection timed out` — school's server unreachable from yours (firewall, DNS, expired SSL)

---

## How the data is used in the platform admin UI

| Page | What it shows |
|---|---|
| **Dashboard** → School Health table | Every school, one row, sorted by most-recent fetch. Failed rows highlighted red. |
| **Schools** list | Each card shows a status pill: "Live metrics OK · 2h ago" / "Last fetch failed · 1d ago" / "Not configured" |
| **School Detail** → Live Metrics tab | Full 4-card snapshot: Enrollment, Activity, Infrastructure, Traffic. **Refresh Now** button. Error banner if last fetch failed. |
| **Analytics** page | Same 4-card snapshot but driven by a dropdown — pick any school, see latest. |

---

## Storage

### `schools` table additions

| Column | Purpose |
|---|---|
| `metrics_endpoint` | URL — `http://school-x.com:8084/api/platform/metrics` |
| `metrics_secret` | Shared secret (plain). Move to credential vault later if key rotation matters. |
| `last_metric_fetch_at` | Timestamp of most recent pull attempt |
| `last_metric_fetch_status` | `SUCCESS` / `FAILED` / NULL |
| `last_metric_fetch_error` | Truncated error message on failure |

### `school_metric_snapshots` table

One row per pull. Both typed columns (for fast queries) and `metrics_json` (LONGTEXT raw response). Use the typed columns for dashboards and trend charts; fall back to JSON if you ever need a field we didn't denormalize.

Key columns:
- `snapshot_at`, `snapshot_date` (derived)
- `active_enrollments`, `inactive_enrollments`
- `*_month` activity counters
- `*_mb` memory / DB sizes
- `requests_last_24h`, `error_rate_4xx`, etc.
- `fetch_status`, `fetch_error`, `metrics_json`

---

## Trends and history

Both the typed columns and the JSON blob are kept forever (no TTL). To draw a 30-day chart of, say, active enrollments for school 42:

```sql
SELECT snapshot_date, MAX(active_enrollments) AS active_enrollments
  FROM school_metric_snapshots
 WHERE school_id = 42
   AND fetch_status = 'SUCCESS'
   AND snapshot_at >= NOW() - INTERVAL 30 DAY
 GROUP BY snapshot_date
 ORDER BY snapshot_date;
```

For deriving `newThisMonth` from snapshot diffs:

```sql
SELECT
  (today.active_enrollments - yesterday.active_enrollments) AS net_change
FROM (
  SELECT * FROM school_metric_snapshots WHERE school_id = 42 AND fetch_status = 'SUCCESS' AND snapshot_date = CURDATE() LIMIT 1
) today
JOIN (
  SELECT * FROM school_metric_snapshots WHERE school_id = 42 AND fetch_status = 'SUCCESS' AND snapshot_date = CURDATE() - INTERVAL 1 DAY LIMIT 1
) yesterday;
```

This gives you "net enrollment change since yesterday" without needing a `createdAt` column on the school's `enrollment` table.

---

## Security notes

- **Secret rotation:** to rotate, change `PLATFORM_METRICS_SECRET` in the school's `.env`, restart `academic_service`, then update the **Metrics Secret** field in platform admin. Both must change in lockstep.
- **HTTPS:** strongly recommended in production — the secret travels as a plain header. If you're on plain HTTP, anyone sniffing the network gets the secret.
- **Network isolation:** ideally the school's `8084` is exposed only to the platform admin's IP via firewall rules. But not strictly required since the secret already prevents unauthorized access.
- **Secret storage:** stored as plain `VARCHAR(255)` in `schools.metrics_secret` for now. If you ever support multiple platform admins or key-management compliance, encrypt with the credential vault's `AesEncryptionUtil` (already built).
- **Log hygiene:** the secret is never logged. Errors are truncated to 1000 chars and only carry the HTTP status + first 200 chars of the body.

---

## Adding new metric fields later

To add a new metric (say, `attendanceTakenToday`):

1. **academic_service** → `PlatformMetricsService.buildActivity()` — query and add to the returned `Activity` DTO
2. **academic_service** → `PlatformMetricsDto.Activity` — add the field
3. **platform_admin_service** → `SchoolMetricSnapshot` entity — add the column
4. SQL migration: `ALTER TABLE school_metric_snapshots ADD COLUMN attendance_taken_today BIGINT NULL`
5. **platform_admin_service** → `SchoolMetricsPollerService.populateFlatFields` — pull the value out of the JSON
6. **frontend** → `MetricsDashboard` — add to the relevant card

Or skip step 3–5 and just read `metricsJson` on the frontend — slower for queries but zero-migration.

---

## Files reference

| Concern | Backend file | Frontend file |
|---|---|---|
| Endpoint definition | `academic_service: controller/PlatformMetricsController.java` | — |
| Metric gathering | `academic_service: service/PlatformMetricsService.java` | — |
| Request counter | `academic_service: service/RequestMetricsService.java` + `config/RequestMetricsFilter.java` | — |
| Polling | `platform_admin_service: service/SchoolMetricsPollerService.java` | — |
| Manual trigger endpoints | `platform_admin_service: controller/SchoolMetricsController.java` | — |
| School config | `platform_admin_service: entity/School.java` (metrics_* columns) | `platform_admin: modules/schools/view/schools_page.dart` (dialog) |
| Snapshot storage | `platform_admin_service: entity/SchoolMetricSnapshot.java` | — |
| Display — single school | — | `platform_admin: modules/schools/view/school_detail_page.dart` (Live Metrics tab) |
| Display — health table | — | `platform_admin: modules/dashboard/view/dashboard_page.dart` |
| Shared card layout | — | `platform_admin: modules/analytics/view/metrics_dashboard.dart` |

---

## What's deliberately not included (yet)

- **Push from school → platform** (instead of pull). Adds complexity, not needed for a 02:00 daily refresh.
- **Encrypted secret storage** in `schools.metrics_secret`. Plaintext is fine for one platform admin.
- **Parallel polling.** Refresh-all is sequential — at 50 schools × 300ms each = 15 seconds. Add a thread pool when you have 500+ schools.
- **Push to a time-series DB** (Prometheus/InfluxDB). The MySQL table is good for years of nightly snapshots; revisit when you actually hit performance issues.
- **Alerting on failures.** No email/Slack when a pull fails. Add a simple "if any school's `last_metric_fetch_status == FAILED` for 3+ days, send email" later.

When any of these become real problems, add them. Not before.
