# Notification Pipeline POC

Greenfield monorepo implementing an async notification pipeline with:

- `backend`: Spring Boot API, auth, queue publishing, fan-out, channel workers, retry, and reporting
- `frontend`: React JS admin console for login, tenant selection, job creation, list, and detail views
- `ddl`: startup schema and dev seed data used by local H2 and PostgreSQL

## Docker Compose Stack

Run the full system with Docker:

```bash
cp .env.example .env
make dev
```

Services:

- Frontend: `http://localhost:8081`
- Backend API: `http://localhost:8080`
- Backend health: `http://localhost:8080/actuator/health`
- RabbitMQ management: `http://localhost:15672`
- PostgreSQL: `localhost:5432`

The compose stack automatically:

- initializes PostgreSQL using `ddl/001_init.sql` and `ddl/002_seed_dev.sql`
- runs the backend with the `docker` Spring profile
- runs the frontend behind Nginx with `/api` proxied to the backend
- enables health checks for `postgres`, `rabbitmq`, `backend`, and `frontend`

Useful shortcuts:

- `make dev`: build and start the full stack
- `make infra`: start only PostgreSQL and RabbitMQ
- `make logs`: follow container logs
- `make down`: stop the stack

## Local Stack

1. Run the backend:

```bash
make backend
```

By default the Spring Boot app now starts with an in-memory H2 database, automatically runs `ddl/001_init.sql` and `ddl/002_seed_dev.sql`, and keeps RabbitMQ messaging disabled so teammates do not need Rabbit installed locally just to run the API.

2. Start infrastructure if you want the full stack:

```bash
make infra
```

3. Run the frontend:

```bash
cd frontend
npm install
npm run dev
```

If you want the backend to use PostgreSQL instead of the default H2 database, set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` before starting the app.

If you want local backend startup to publish and consume RabbitMQ messages, either run `make infra` and set `APP_MESSAGING_ENABLED=true`, or just use `make dev` for the full Dockerized stack.

Vite development now proxies `/api` and `/actuator` to `http://localhost:8080`, so the frontend can use same-origin requests in development.

## Default Admin Login

- Username: `admin`
- Password: `admin123`

## Notes

- Simulated provider APIs are available at `POST /provider/email/send`, `POST /provider/sms/send`, and `POST /provider/push/send`.
- Provider simulation uses 50-200 ms latency, a default 20% transient failure rate, and a 100 requests/minute rate limit per channel. All simulated outputs are logged to the database in `provider_dispatch_log`.
- Campaign APIs are available at `POST /campaigns`, `GET /campaigns`, `GET /campaigns/{id}`, and `POST /campaigns/{id}/retry-failures`.
- `POST /campaigns` expects `multipart/form-data` with a JSON part named `campaign` and a CSV file part named `file`.
- The CSV must include `userId`. Optional columns are `displayName,email,mobileNo,pushToken,pushProvider,emailOptIn,smsOptIn,pushOptIn,status`.
- Tenant scoping is enforced by `X-Tenant-Id` plus the admin's allowed tenant list from the JWT.
- Production-style container builds are available in [backend/Dockerfile](/Users/lucaskum/IdeaProjects/notification-POC/backend/Dockerfile) and [frontend/Dockerfile](/Users/lucaskum/IdeaProjects/notification-POC/frontend/Dockerfile).
- The frontend Nginx proxy configuration lives in [frontend/nginx/default.conf.template](/Users/lucaskum/IdeaProjects/notification-POC/frontend/nginx/default.conf.template).
- The GitHub Actions pipeline is defined in [.github/workflows/ci.yml](/Users/lucaskum/IdeaProjects/notification-POC/.github/workflows/ci.yml) and runs build, test, lint, Docker build, and smoke test stages.
- The backend now uses Gradle Groovy via [build.gradle](/Users/lucaskum/IdeaProjects/notification-POC/backend/build.gradle). If `gradle-wrapper.jar` is not present yet, open the backend in IntelliJ as a Gradle project or run `gradle wrapper` once on your machine.
- The committed [gradlew](/Users/lucaskum/IdeaProjects/notification-POC/backend/gradlew) uses a repo-local Gradle user home at `.gradle-local`, which avoids the broken global Gradle native cache problem I hit in this environment.

## API Examples

Create a campaign:

```bash
curl -X POST http://localhost:8080/campaigns \
  -H "Authorization: Bearer <token>" \
  -H "X-Tenant-Id: 1" \
  -F 'campaign={
    "campaignName":"CSV Campaign",
    "title":"Payment Reminder",
    "body":"Please review your account activity.",
    "scheduledAt":"2026-04-09T10:00:00Z",
    "channels":["EMAIL","SMS","PUSH"]
  };type=application/json' \
  -F "file=@/path/to/recipients.csv;type=text/csv"
```

Simulate a provider send:

```bash
curl -X POST http://localhost:8080/provider/email/send \
  -H "Authorization: Bearer <token>" \
  -H "X-Tenant-Id: 1" \
  -H "Content-Type: application/json" \
  -d '{
    "destination":"alice@example.com",
    "payload":{"subject":"Reminder","body":"Please review your account activity."}
  }'
```
