# Krikbuzz Live — Architecture Documentation

## 1. High-Level Architecture Diagram

```mermaid
flowchart LR
    Client["React + Vite Frontend\n(Bootstrap + Axios + WS)"]
    Sec["Spring Security\n+ JWT Filter"]
    Ctrl["REST Controllers\n/api/**"]
    WS["Spring WebSocket\n/ws?matchId&since"]
    Svc["Service Layer\nScoreboard / Prediction / Chat / Auth"]
    Sim["MatchSimulatorService\n(@Scheduled 3s, AtomicBoolean)"]
    BPS["BallPersistenceService\n(@Transactional)"]
    AI["Gemini AI Layer\nCommentary (@Async) / Moderation / Ask"]
    DB[("MySQL 8\nJPA / Hibernate")]
    Gemini["Google Gemini API"]

    Client -- "HTTPS REST + Bearer JWT" --> Sec --> Ctrl --> Svc --> DB
    Client -- "WSS /ws?matchId=demo&since=seq" --> WS
    Sim --> BPS --> DB
    BPS --> WS
    BPS -. "after commit (@Async)" .-> AI
    AI --> Gemini
    AI --> DB
    AI -- "commentary event" --> WS
    Svc -- "chat event" --> WS
```

---

## 2. Database Design (MySQL)

```mermaid
erDiagram
    USERS ||--o{ PREDICTIONS : submits
    USERS ||--o{ CHAT_MESSAGES : sends
    MATCHES ||--o{ INNINGS : contains
    MATCHES ||--o{ BALLS : records
    MATCHES ||--o{ PREDICTIONS : hosts
    MATCHES ||--o{ CHAT_MESSAGES : hosts
    INNINGS ||--o{ BALLS : groups

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar name
        varchar user_role
        datetime created_at
    }
    MATCHES {
        varchar id PK
        varchar title
        varchar team_a
        varchar team_b
        varchar venue
        varchar status
        int total_overs
        int current_innings
        int last_seq
    }
    INNINGS {
        bigint id PK
        varchar match_id FK
        int innings_number
        varchar batting_team
        varchar bowling_team
        int runs
        int wickets
        int legal_balls
        boolean is_completed
    }
    BALLS {
        bigint id PK
        varchar match_id FK
        bigint innings_id FK
        int seq
        int innings_number
        int over_number
        int ball_in_over
        varchar batsman
        varchar non_striker
        varchar bowler
        int runs_off_bat
        int extra_runs
        int total_runs
        varchar extra_type
        boolean is_legal_ball
        boolean is_wicket
        text commentary
    }
    PREDICTIONS {
        bigint id PK
        bigint user_id FK
        varchar match_id FK
        int innings_number
        int over_number
        varchar bucket
        int actual_runs
        varchar actual_bucket
        int points
        boolean is_correct
        boolean is_scored
    }
    CHAT_MESSAGES {
        bigint id PK
        varchar match_id FK
        bigint user_id FK
        varchar sender_name
        varchar message_text
        boolean is_blocked
        varchar moderation_reason
        datetime created_at
    }
```

Key constraints & indexes:
- `users`: unique constraint `uk_users_email` on `(email)`.
- `innings`: unique constraint `uk_innings_match_number` on `(match_id, innings_number)`.
- `balls`: unique constraint `uk_balls_match_seq` on `(match_id, seq)` + index `idx_balls_match_innings_over`.
- `predictions`: unique constraint `uk_prediction_user_match_innings_over` on `(user_id, match_id, innings_number, over_number)`.
- `chat_messages`: index `idx_chat_match_created` on `(match_id, created_at)`.

---

## 3. REST API Request Flow

1. Client sends HTTP request via Axios with optional `Authorization: Bearer <JWT>`.
2. `JwtAuthenticationFilter` validates HMAC-SHA256 signature & expiration, loads `CustomUserDetails`, populates `SecurityContext`.
3. `SecurityConfig` enforces route-level auth (`ADMIN` required on `POST /api/matches/{id}/simulate`, authenticated required on predictions & chat posting, public on health, matches, balls, leaderboard, ask).
4. Controller validates request DTO (`@Valid`) and delegates to the Service layer.
5. Service applies business rules (over-start locking, rate limiting, moderation, legal-ball math) inside `@Transactional` boundaries.
6. `GlobalExceptionHandler` maps domain exceptions cleanly to consistent JSON errors (`400`, `401`, `403`, `404`, `409`, `422`, `429`, `500`).

---

## 4. WebSocket Flow & Reconnection Synchronization

Connecting client opens:
`ws(s)://<host>/ws?matchId={id}&since={lastSeq}`

1. `MatchWebSocketHandshakeInterceptor` extracts `matchId` and `since` (default `0`).
2. `MatchWebSocketSessionManager.registerAndReplay(...)`:
   - Registers a `ClientSessionState` in `replaying = true` mode **before** querying MySQL so no concurrent delivery can slip between query and registration.
   - Loads persisted balls with `seq > since` ordered ascending.
   - Sends replayed `"ball"` frames under `synchronized (state.sendLock)`, advancing `state.lastSentSeq`.
   - Any live ball broadcast during replay is buffered in `state.liveBallBuffer` (`TreeMap<Integer, String>`), automatically deduplicating overlapping sequence numbers.
   - Under `state.sendLock`, drains buffered live balls with `seq > state.lastSentSeq`, flushes buffered non-ball events (`chat`, `commentary`), and atomically sets `replaying = false`.
3. Subsequent live events send directly if `seq > state.lastSentSeq`.
4. The frontend (`LiveMatchContext.jsx`) keeps a `seenSeqRef` `Set` and `lastSeqRef`, automatically reconnects with exponential backoff, and passes `since={lastSeqRef.current}` on every reconnect.

---

## 5. Simulator Transaction Boundary

`MatchSimulatorService` guards execution with two `AtomicBoolean` flags:
- `running`: prevents starting duplicate simulation loops when an admin hits `POST /api/matches/{id}/simulate`.
- `tickInProgress`: ensures overlapping ticks cannot run simultaneously.

Database persistence is intentionally separated into `BallPersistenceService` (`@Transactional`) so the transaction commits **before**:
- Broadcasting the live `"ball"` frame via WebSocket.
- Firing `CommentaryService.generateCommentaryAsync(ballId)` on the `aiExecutor` thread pool.

---

## 6. AI Integration (Google Gemini)

- **Commentary (`CommentaryService`)**: `@Async("aiExecutor")`. Strictly instructed to use only exact ball fields. Updates `balls.commentary` in MySQL and broadcasts `{ "type": "commentary", "seq": ..., "commentary": ... }` without ever blocking the live ball feed.
- **Chat Moderation (`ModerationService`)**: Fast regex safety filter + Gemini classification (`ALLOW` / `BLOCK: <reason>`). Blocked messages are persisted with `is_blocked = true` for audit and return HTTP `422` without broadcasting.
- **Ask the Match (`AskMatchService`)**: Queries real MySQL match statistics (score, wickets, overs, run rate, batsmen, bowlers, recent 6 balls) and injects them into a strict zero-hallucination system prompt. If data is unavailable, clearly refuses to guess.

---

## 7. Scaling Strategy

- **Horizontal API scaling**: Stateless JWT authentication lets multiple Spring Boot instances run behind a load balancer.
- **Multi-instance WebSocket fan-out**: Add a shared pub/sub broker (e.g., Redis Pub/Sub or Kafka) for cross-instance event broadcast while keeping MySQL as the authoritative replay log.
- **Leader election for simulator**: In a multi-replica deployment, coordinate a single active simulator using a DB lease/row lock or dedicated worker replica.
- **Database performance**: Covered indexes on `(match_id, seq)` and `(match_id, innings_number, over_number)` keep replay and over-scoring queries fast.
