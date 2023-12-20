# db-migration-safety-net

CI tool that intercepts Flyway/Liquibase migrations, runs them against a production snapshot clone spun up in Docker, profiles query plans before and after, and blocks the deploy if regressions are detected.

## What it does

You submit a migration SQL file and a `pg_dump` snapshot of your production database. The tool spins up a throwaway Postgres container pre-loaded with the snapshot, captures EXPLAIN plans for your representative queries, runs the migration, re-runs EXPLAIN, and compares. If any query introduces a seq scan where there was none before, or its cost increases by more than 50%, the run is marked BLOCKED and the reason is surfaced in the UI.

Your production database is never touched.

## Stack

- **Backend**: Java 21 + Spring Boot 3, Flyway, Docker Java SDK
- **Frontend**: React + TypeScript + Vite + Tailwind
- **Database**: PostgreSQL (run metadata + query plan results)

## Running locally

```bash
docker-compose up postgres -d

cd backend
./mvnw spring-boot:run

cd frontend
npm install && npm run dev
```

UI at http://localhost:5173, API at http://localhost:8090.

## CI integration

Call the API from your pipeline before deploying:

```bash
RESULT=$(curl -s -X POST http://safetynet:8090/api/v1/runs \
  -F "migrationScript=@migrations/V2__add_index.sql" \
  -F "pgDump=@snapshots/prod-$(date +%Y%m%d).sql" \
  -F "migrationTool=flyway" \
  -F "migrationVersion=V2__add_index" \
  -F "sourceDatabase=prod-us-east-1" \
  -F "queries=SELECT * FROM orders WHERE user_id = 1")

RUN_ID=$(echo $RESULT | jq -r '.runId')

# poll until complete
while true; do
  STATUS=$(curl -s http://safetynet:8090/api/v1/runs/$RUN_ID | jq -r '.status')
  if [ "$STATUS" = "PASSED" ]; then echo "Migration safe"; break; fi
  if [ "$STATUS" = "BLOCKED" ] || [ "$STATUS" = "FAILED" ]; then echo "Migration blocked"; exit 1; fi
  sleep 3
done
```

## Regression thresholds

- **Seq scan introduced**: always blocked
- **Cost increase > 50%**: blocked (configurable via `COST_REGRESSION_THRESHOLD` in `QueryPlanAnalyser.java`)
