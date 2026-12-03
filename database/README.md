# Database Module (`database/`)

This folder contains the PostgreSQL schema, constraints, indexes, and seed data for **TeamUp — Hackathon Teammate Matching**.

## Files
- `schema.sql` — DDL for `users`, `events`, `profiles`, `swipes`, `matches`, `messages`, `teams`, `team_members`, `invitations`, `blocks`, and `reports`.
- `seed.sql` — Initial demo users, hackathon events, participant profiles, and a starter team.

## Key Integrity Constraints
1. **Exactly One Match per Mutual Like**:
   - `matches` enforces `CHECK (user_a_id < user_b_id)` and `UNIQUE (event_id, user_a_id, user_b_id)`.
   - Regardless of swipe order or concurrent requests, only one match row can exist for a pair in an event.
2. **One Swipe per Target per Event**:
   - `swipes` enforces `UNIQUE (event_id, swiper_id, target_id)`.
3. **One Team per Participant per Event**:
   - `team_members` enforces `UNIQUE (event_id, user_id)` and `UNIQUE (team_id, user_id)`.
4. **Atomic Team-Size Enforcement**:
   - Enforced at the transaction level using pessimistic row locking (`SELECT ... FOR UPDATE` on `teams`) before inserting into `team_members`.

## PostgreSQL Setup
```bash
psql -U postgres -c "CREATE DATABASE teamup;"
psql -U postgres -d teamup -f database/schema.sql
psql -U postgres -d teamup -f database/seed.sql
```
