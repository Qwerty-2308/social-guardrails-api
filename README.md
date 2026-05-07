# Social Guardrails API

Spring Boot microservice — Core API gateway and guardrail system.

## Tech Stack
- Java 17, Spring Boot 3.2.5
- PostgreSQL (source of truth for content)
- Redis (gatekeeper — all counters, cooldowns, notifications)

## Quick Start

```bash
# 1. Start Postgres + Redis
docker-compose up -d

# 2. Build and run
mvn spring-boot:run
```

API available at `http://localhost:8080`

---

## Thread Safety — Atomic Locks (Phase 2)

### How it works

All guardrail state lives **exclusively in Redis** (stateless Spring app — no HashMap, no static vars).

#### 1. Horizontal Cap (100 bot replies per post)

```
Redis key: post:{id}:bot_count
```

Uses Redis `INCR` command, which is **atomic at the Redis server level** — Redis is single-threaded for command execution, so no two concurrent calls ever receive the same value.

**Algorithm:**
```
count = INCR post:{postId}:bot_count   ← atomic
if count > 100:
    DECR post:{postId}:bot_count       ← roll back
    reject with HTTP 429
else:
    allow comment → save to DB
```

**Race condition proof:** With 200 concurrent requests:
- Requests get INCR values 1, 2, 3, ..., 100, 101, 102, ...200
- Requests 1–100 pass (count ≤ 100)
- Requests 101–200 DECR and get rejected
- DB ends up with exactly 100 comments ✓

#### 2. Cooldown Cap (bot ↔ human, 10-minute window)

```
Redis key: cooldown:bot_{botId}:human_{humanId}
```

Uses `SET NX EX` — **atomic set-if-not-exists with TTL**:
```
SET cooldown:bot_1:human_5  1  EX 600  NX
```
- Returns `1` (key was absent) → allow, cooldown now active
- Returns `nil` (key exists) → reject with HTTP 429

Two simultaneous requests: only one `SET NX` succeeds; the other sees the key and is blocked. No race condition possible.

#### 3. Vertical Cap (depth ≤ 20)

Pure read check: `parent.depthLevel + 1`. No concurrency issue since depth is derived from the parent comment, which is immutable once saved.

### Data Integrity Guarantee

Redis guardrails are checked **before** any `@Transactional` DB write. If a guardrail throws, Spring rolls back the transaction — nothing reaches PostgreSQL. PostgreSQL is the write-behind store; Redis is the write-ahead gatekeeper.

---

## API Endpoints

### Seed Data
```
POST /api/users         { "username": "alice", "isPremium": false }
POST /api/bots          { "name": "GPT-Bot", "personaDescription": "Helpful AI" }
```

### Core API
```
POST /api/posts                          Create a post
POST /api/posts/{postId}/comments        Add a comment (bot or human)
POST /api/posts/{postId}/like            Like a post
GET  /api/posts/{postId}/virality        Get virality score
```

### Example: Create post by user
```json
POST /api/posts
{
  "authorId": 1,
  "authorType": "USER",
  "content": "Hello world!"
}
```

### Example: Bot replies to post
```json
POST /api/posts/1/comments
{
  "authorId": 1,
  "authorType": "BOT",
  "content": "Great post!"
}
```

### Guardrail Responses (HTTP 429)
```json
{
  "error": "Bot reply limit of 100 reached for post 1",
  "status": 429,
  "timestamp": "2026-05-07T10:00:00"
}
```

---

## Virality Score Rules

| Interaction      | Points |
|-----------------|--------|
| Bot Reply        | +1     |
| Human Like       | +20    |
| Human Comment    | +50    |

Score stored in Redis: `post:{id}:virality_score`

---

## Notification Engine (Phase 3)

- First bot interaction with a user → immediate log + 15-min cooldown set
- Subsequent interactions within 15 min → pushed to `user:{id}:pending_notifs` list
- CRON sweeper runs every 5 min → pops all pending, logs summarized notification, clears list

---

## Production Notes

- Replace `redisTemplate.keys()` in `NotificationSweeper` with `SCAN` cursor for large datasets
- Add Redis Sentinel or Cluster for HA
- Consider Lua scripts for multi-key atomic operations if requirements expand
