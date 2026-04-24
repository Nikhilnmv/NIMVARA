# Nimvara Backend (apps/backend)

Spring Boot monolith for the core Nimvara platform.

## Defaults

- Java 21 (via `scripts/mvn-java21.sh`)
- Profile: `local`
- Database: PostgreSQL (`localhost:5433/nimvara`)
- Migrations: Flyway

## Run from backend folder

```bash
cd apps/backend
./scripts/mvn-java21.sh spring-boot:run
```

## Run from workspace root

```bash
./run.sh
```

## Health checks

```bash
curl -s http://localhost:8080/actuator/health
curl -I -s http://localhost:8080/login
```

## Notes

- PostgreSQL compose is centralized at `infra/docker/postgres.local.yml`.
- Runtime files are ignored via `apps/backend/.gitignore`.
- Legacy `dev` (H2) profile remains fallback-only.
