# ScholarSphere Backend — Docker Deployment Guide (macOS)

This guide covers building, configuring, deploying, monitoring, backing up, and troubleshooting the containerized **ScholarSphere** Spring Boot microservices backend.

---

## 1. Docker Architecture

All backend containers run on an isolated bridge network (`scholarsphere-network`) and communicate using Docker Compose service DNS names instead of `localhost`.

```text
Client / React Frontend (:5173)
        │
        ▼  (Only publicly exposed port: :8090)
┌───────────────────────────────────────────────────────────┐
│  api-gateway (APIGATEWAY :8090)                           │
└───────┬───────────────────────────────┬───────────────────┘
        │ Service lookup (lb://)        │ Routed traffic
        ▼                               ▼
┌───────────────────┐   ┌───────────────────────────────────┐
│  eureka-server    │◄──┤  authentication-service (:8081)   │
│  (:8761 internal) │◄──┤  content-service        (:8082)   ├──► volume: scholarsphere_content_uploads (/app/uploads)
└───────────────────┘◄──┤  access-service         (:8083)   │
                     ◄──┤  usage-service          (:8084)   │
                        └───────────────┬───────────────────┘
                                        │ JDBC (postgres:5432)
                                        ▼
                        ┌───────────────────────────────────┐
                        │  postgres (PostgreSQL 16 :5432)   │
                        │  DBs: SOA-AUTH, SOA-CONTENT,      │
                        │       SOA-ACCESS, SOA-USAGE       │
                        └───────────────┬───────────────────┘
                                        │
                                        ▼
                        volume: scholarsphere_postgres_data
```

### Key Design Decisions
- **Single Public Entry Point:** Only `api-gateway` publishes a host port (`${API_GATEWAY_PORT:-8090}`). PostgreSQL, Eureka Server, and the four domain microservices use `expose` only (reachable inside `scholarsphere-network`, blocked from external host access).
- **Multi-Stage Java 21 Builds:** Each service builds inside `maven:3.9-eclipse-temurin-21` and copies only its Spring Boot executable JAR into a minimal `eclipse-temurin:21-jre-jammy` runtime image running as a non-root user (`appuser`).
- **Health-Gated Startup:** `depends_on` uses `condition: service_healthy`:
  1. `postgres` initializes all 4 databases via `postgres-init/init-databases.sh` and passes `pg_isready`.
  2. `eureka-server` passes HTTP health checks on `/eureka/apps`.
  3. Core services (`authentication-service`, `content-service`, `access-service`, `usage-service`) start after `postgres` and `eureka-server` are healthy, and expose readiness via `/v3/api-docs`.
  4. `api-gateway` starts only after `eureka-server` and all four core microservices report healthy.

---

## 2. Folder Structure

```text
Backend/
├── AccessService/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml                  # Note: artifactId is currently contentService
│   └── src/
├── ApiGateway/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml                  # artifactId: apigateway
│   └── src/
├── AuthenticationService/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml                  # artifactId: AuthService
│   └── src/
├── ContentService/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml                  # artifactId: contentService
│   └── src/
├── EurekaServer/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml                  # artifactId: eurekaServer
│   └── src/
├── UsageService/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml                  # artifactId: usageService
│   └── src/
├── postgres-init/
│   └── init-databases.sh        # Creates SOA-AUTH, SOA-CONTENT, SOA-ACCESS, SOA-USAGE
├── .dockerignore
├── .env.example                 # Environment template (copy to .env)
├── docker-compose.yml           # Central orchestration file
├── build-all.sh                 # Build all 6 service images
├── deploy.sh                    # Start complete backend stack
├── stop.sh                      # Stop all containers safely
├── logs.sh                      # Tail service logs
└── DOCKER_DEPLOYMENT_GUIDE.md
```

---

## 3. Prerequisites

On macOS:
1. **Docker Desktop for Mac** (includes Docker Engine and Docker Compose v2).
   Verify in Terminal:
   ```bash
   docker --version
   docker compose version || docker-compose --version
   ```
2. **OpenSSL** (pre-installed on macOS) for generating a strong JWT signing secret.
3. **At least 4 GB RAM** allocated to Docker Desktop (Settings → Resources → Memory) to run PostgreSQL + 6 Spring Boot JVM containers comfortably.

> **Note:** Local Java 21 or Maven installations are **not** required on your Mac for Docker builds, because compilation happens inside the `maven:3.9-eclipse-temurin-21` builder stage.

---

## 4. How to Configure `.env`

1. Navigate to the `Backend` directory:
   ```bash
   cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
   ```
2. Copy the template file:
   ```bash
   cp .env.example .env
   ```
3. Generate a secure JWT secret (minimum 32 characters / 256 bits required by JJWT HMAC-SHA256):
   ```bash
   openssl rand -base64 32
   ```
4. Edit `.env` (`nano .env` or your editor) and replace the placeholder values:
   - `POSTGRES_USER`: PostgreSQL username (for example, `scholarsphere`)
   - `POSTGRES_PASSWORD`: Strong database password
   - `JWT_SECRET`: Paste the output from `openssl rand -base64 32`
   - Verify database names (`SOA-AUTH`, `SOA-CONTENT`, `SOA-ACCESS`, `SOA-USAGE`) and `API_GATEWAY_PORT=8090`
   - If your frontend runs on a different origin than `http://localhost:5173`, update `CORS_ALLOWED_ORIGINS`.

> **Security Note:** `.env` is ignored by `.gitignore` and `.dockerignore`. Never commit `.env` to Git.

---

## 5. How to Build All Services

From `Backend/`:

```bash
./build-all.sh
```

To force a clean rebuild without Docker cache:

```bash
./build-all.sh --no-cache
```

To build a single service image (e.g., `content-service`):

```bash
./build-all.sh content-service
```

---

## 6. How to Start the Backend

Ensure `.env` exists in `Backend/` and Docker Desktop is running, then run:

```bash
cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
./deploy.sh
```

`deploy.sh` builds any updated images, starts PostgreSQL and Eureka first, waits for health checks to pass, starts the four core microservices, and finally starts `api-gateway`.

---

## 7. How to Check Container Status

List running containers, health status (`healthy` / `starting` / `unhealthy`), and published ports:

```bash
cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
docker compose --env-file .env ps
```

Check real-time CPU and memory usage across containers:

```bash
docker stats --no-stream
```

---

## 8. How to Access Eureka

For security, **Eureka Server (`8761`) is NOT published to the host network**. Only containers inside `scholarsphere-network` can reach it directly.

### Option A: Inspect Registered Services from the Mac Terminal (Recommended)
Query Eureka's REST API from inside the container:

```bash
docker compose --env-file .env exec eureka-server curl -s http://localhost:8761/eureka/apps | grep -E '<app>|<status>|<hostName>|<ipAddr>'
```

You should see `AUTHENTICATIONSERVICE`, `CONTENT-SERVICE`, `ACCESS-SERVICE`, `USAGE-SERVICE`, and `APIGATEWAY` with status `UP`.

### Option B: Temporary Local Browser Access (Development Only)
If you need to inspect the Eureka web UI in Safari/Chrome during local debugging, create a temporary gitignored override or run an ad-hoc port-forward, or add a `docker-compose.override.yml` binding strictly to loopback (`127.0.0.1:8761:8761`):

```yaml
services:
  eureka-server:
    ports:
      - "127.0.0.1:8761:8761"
```

Remove `docker-compose.override.yml` before any shared or production deployment.

---

## 9. How to Access the API Gateway

The API Gateway is exposed at **`http://localhost:8090`** (or the custom `API_GATEWAY_PORT` in `.env`).

Test Swagger UI / OpenAPI config in your browser or Terminal:

```bash
curl -i http://localhost:8090/v3/api-docs/swagger-config
```

Open Swagger UI in your default macOS browser:

```bash
open http://localhost:8090/swagger-ui.html
```

Test public authentication registration/login routes through the Gateway:

```bash
curl -X POST http://localhost:8090/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"your_user","password":"your_password"}'
```

---

## 10. How to View Individual Service Logs

Follow logs for all services:

```bash
cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
./logs.sh
```

Follow logs for a specific service (`eureka-server`, `api-gateway`, `authentication-service`, `content-service`, `access-service`, `usage-service`, or `postgres`):

```bash
./logs.sh api-gateway
./logs.sh content-service
./logs.sh authentication-service
./logs.sh postgres
```

Press `Ctrl + C` to stop tailing logs (containers continue running).

---

## 11. How to Stop and Restart Containers

Stop all containers safely while **keeping PostgreSQL data and uploaded files intact**:

```bash
cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
./stop.sh
```

Restart a single service (for example, after editing `ContentService`):

```bash
docker compose --env-file .env up -d --build content-service
```

Restart the entire stack without rebuilding:

```bash
docker compose --env-file .env restart
```

> **Warning:** Never run `docker compose down -v` unless you intentionally want to **permanently delete** all PostgreSQL databases and uploaded content files.

---

## 12. Troubleshooting Common Docker and Spring Boot Errors

| Symptom / Error | Likely Cause | Fix on macOS |
| :--- | :--- | :--- |
| `POSTGRES_PASSWORD must be set in .env` | Missing `.env` file or empty variable | Run `cp .env.example .env` and fill in `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `JWT_SECRET`. |
| `FATAL: database "SOA-AUTH" does not exist` | Postgres volume existed before `init-databases.sh` ran | If this is a fresh dev setup with no important data, reset the DB volume: `./stop.sh && docker volume rm scholarsphere_postgres_data && ./deploy.sh`. Otherwise create the DB manually using `docker compose exec postgres psql -U <user> -d postgres -c 'CREATE DATABASE "SOA-AUTH";'`. |
| `WeakKeyException` on startup | `JWT_SECRET` is shorter than 32 characters (256 bits) | Generate a new secret with `openssl rand -base64 32`, update `.env`, and run `./deploy.sh`. |
| `Connection refused` to `postgres:5432` or `eureka-server:8761` | Service started before dependency was ready, or `.env` mismatch | Check `docker compose --env-file .env ps` and `./logs.sh postgres` / `./logs.sh eureka-server`. |
| `503 Service Unavailable` from API Gateway (`lb://...`) | Microservice has not finished registering with Eureka yet (takes ~15–30s) | Wait 30 seconds and re-check Eureka registrations (Section 8). |
| `Permission denied` on `/app/uploads` | Volume ownership mismatch | Rebuild `content-service` (`./build-all.sh content-service`) or inspect volume permissions; `ContentService/Dockerfile` pre-creates `/app/uploads` owned by `appuser:appgroup`. |
| CORS error from frontend on `localhost:5173` | `CORS_ALLOWED_ORIGINS` mismatch or downstream `SecurityConfig` origin mismatch | Set `CORS_ALLOWED_ORIGINS` in `.env` for the Gateway, and update `SecurityConfig.java` in the microservices if using a non-`5173` frontend origin. |
| Out of memory / `Exit code 137` | Docker Desktop RAM limit too low for 7 containers | Increase Docker Desktop memory to 4 GB+ or tune `JAVA_OPTS` in `.env` (e.g. `-Xmx384m` per service). |

---

## 13. How to Back Up and Restore PostgreSQL Data

PostgreSQL data is persisted in the named volume `scholarsphere_postgres_data`.

### Back Up All Databases (`pg_dumpall`)
Create a timestamped compressed backup in `Backend/backups/`:

```bash
cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
mkdir -p backups
set -a && source .env && set +a
docker compose --env-file .env exec -T postgres \
  pg_dumpall -U "$POSTGRES_USER" | gzip > "backups/scholarsphere_all_$(date +%Y%m%d_%H%M%S).sql.gz"
```

### Back Up a Single Database (e.g., `SOA-CONTENT`)
```bash
set -a && source .env && set +a
docker compose --env-file .env exec -T postgres \
  pg_dump -U "$POSTGRES_USER" -d "$CONTENT_DB_NAME" | gzip > "backups/soa_content_$(date +%Y%m%d_%H%M%S).sql.gz"
```

### Restore a Single Database
```bash
set -a && source .env && set +a
gunzip -c backups/soa_content_YYYYMMDD_HHMMSS.sql.gz | \
  docker compose --env-file .env exec -T postgres \
  psql -U "$POSTGRES_USER" -d "$CONTENT_DB_NAME"
```

---

## 14. How to Preserve Uploaded Files

`ContentService` stores uploaded files in the relative `uploads` directory (`Paths.get("uploads")`), which resolves to `/app/uploads` inside the container (`WORKDIR /app`). `docker-compose.yml` mounts the persistent named volume **`scholarsphere_content_uploads`** to `/app/uploads`.

### Verify Persisted Uploads
```bash
cd /Users/apple/Documents/3@year/projects/SOA-project/Backend
docker compose --env-file .env exec content-service ls -la /app/uploads
```

### Back Up Uploaded Files to Your Mac
```bash
mkdir -p backups
docker run --rm \
  -v scholarsphere_content_uploads:/source:ro \
  -v "$(pwd)/backups:/backup" \
  alpine tar czf "/backup/content_uploads_$(date +%Y%m%d_%H%M%S).tar.gz" -C /source .
```

### Restore Uploaded Files from Archive
```bash
docker run --rm \
  -v scholarsphere_content_uploads:/target \
  -v "$(pwd)/backups:/backup:ro" \
  alpine sh -c "tar xzf /backup/content_uploads_YYYYMMDD_HHMMSS.tar.gz -C /target"
```
