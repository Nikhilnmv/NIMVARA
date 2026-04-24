# Nimvara V2 Migration Strategy

## Approach: Replace MVP with V2 Baseline
Because Nimvara is currently in a local-dev phase targeting a semester showcase, we chose a **Clean Schema Rewrite Strategy** over additive path migrations for Day 3. 

### Why This Approach Was Chosen
An unbroken chain of additive migrations against the Day 1 architecture would result in:
- Legacy table renaming (e.g., `study_boards` to `workspace_modules`).
- Leaving behind unmaintainable code/flyway-chains.
- Orphan constraints that could plague future local development.

Instead, replacing the MVP Flyway script with a clean foundation avoids patch fatigue and allows the schema to perfectly represent the `v2-domain-model.md`.

### Known Compromises Carried Forward
- **Seed Data Adjustment**: The built-in Seed data loader `SeedDataLoader.java` must seed fully complete representations under the new schema (mocking Course progression and Focus contexts directly).
- **Points Balance Delay**: Some minor controller endpoints querying `users.points_balance` will need refactors to query `points_ledger` downstream on Day 4. `points_balance` remains strictly for transitional stability but shouldn't be relied upon.

### Reset Requirements
Any developer pulling this Day 3 work *must* drop their entire `nimvara` database using their PostgreSQL client and restart:
```sql
DROP DATABASE nimvara;
CREATE DATABASE nimvara;
```
