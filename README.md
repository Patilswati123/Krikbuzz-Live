# Krikbuzz Live — Real-Time Cricket Match Centre with AI

A full-stack real-time cricket match centre built for **India AI Open Round 2**, combining **Spring Boot 3 (Java 17)**, **MySQL**, **Spring WebSocket**, **JWT Security**, **Google Gemini AI**, and **React + Vite + Bootstrap**.

---

## Features

- **Always-Live Demo Match (`demo`)** with automatic ball simulation every 3 seconds (`MatchSimulatorService`, single-instance guarded via `AtomicBoolean`).
- **Real-Time WebSocket Delivery (`/ws?matchId={id}&since={seq}`)** with strict ascending `seq`, concurrent replay + live buffering, deduplication, and zero missed deliveries on reconnect.
- **JWT Authentication & RBAC** (`FAN` and `ADMIN` roles) with BCrypt password hashing and server-side role verification (`POST /api/matches/{id}/simulate` returns `403` to `FAN` users, `401` to unauthenticated requests).
- **Accurate Cricket Scoring Engine**: Tracks runs, wickets, extras (`WIDE`, `NO_BALL`, `BYE`, `LEG_BYE`), legal-ball overs calculation, run rate, striker/non-striker rotation, bowler economy, and recent six balls.
- **Over Predictions & Leaderboard**: Users predict `0-5`, `6-10`, or `11+` runs per over. Enforces one prediction per user per over (DB unique constraint), locks once the over starts, and auto-scores when the over completes (`10` pts exact, `3` pts adjacent, `0` pts other).
- **AI-Moderated Fan Chat**: Real-time WebSocket chat stored in MySQL with sliding-window rate limiting (`5` messages / `10` seconds → HTTP `429`) and Gemini AI moderation (blocked messages → HTTP `422`, audited without broadcasting).
- **Asynchronous Gemini AI Commentary**: Generates one short commentary sentence per delivery off the critical broadcast path using only actual ball facts.
- **Grounded "Ask the Match" AI**: Retrieves verified stats from MySQL (score, wickets, overs, run rate, batsmen, bowlers, recent six balls) and uses Gemini to answer without hallucinating; refuses to guess unavailable facts.

---

## Technology Stack

- **Frontend**: React.js, Vite, JavaScript (JSX), Bootstrap 5, custom CSS, Axios
- **Backend**: Java 17, Spring Boot 3.2.5, Spring Web, Spring Data JPA, Hibernate, Spring Security, JWT (`jjwt`), Spring WebSocket, Maven
- **Database**: MySQL 8
- **AI**: Google Gemini API (configured via environment variable `GEMINI_API_KEY`)
- **Deployment**: Docker + Render + GitHub

---

## Project Structure

```text
Krikbuzz-Live/
├── backend/
│   ├── src/main/java/com/krikbuzz/
│   │   ├── ai/          # GeminiClient, CommentaryService, ModerationService, AskMatchService
│   │   ├── config/      # SecurityConfig, WebSocketConfig, AsyncConfig, AppConfig, DataInitializer
│   │   ├── controller/  # REST API controllers
│   │   ├── dto/         # Request & response Java records
│   │   ├── entity/      # User, Match, Innings, Ball, Prediction, ChatMessage + enums
│   │   ├── exception/   # GlobalExceptionHandler & custom HTTP exceptions
│   │   ├── repository/  # Spring Data JPA repositories
│   │   ├── security/    # JwtService, JwtAuthenticationFilter, CustomUserDetails(Service)
│   │   ├── service/     # Auth, Match, Scoreboard, Prediction, Leaderboard, Chat, RateLimiter
│   │   ├── simulator/   # MatchSimulatorService, BallPersistenceService
│   │   └── websocket/   # MatchWebSocketHandler, SessionManager, HandshakeInterceptor, Publisher
│   ├── src/main/resources/application.properties
│   ├── src/test/java/com/krikbuzz/
│   ├── .env.example
│   ├── Dockerfile
│   └── pom.xml
├── frontend/
│   ├── src/
│   │   ├── api/         # Axios client & WebSocket URL helper
│   │   ├── components/  # Navbar, BallBadge
│   │   ├── context/     # AuthContext, LiveMatchContext (auto-reconnecting WS)
│   │   ├── pages/       # Home, Login, Signup, MatchDashboard, Predictions, Leaderboard, FanChat, AskMatch
│   │   ├── App.jsx
│   │   ├── index.css
│   │   └── main.jsx
│   ├── .env.example
│   ├── package.json
│   └── vite.config.js
├── ARCHITECTURE.md
├── README.md
└── render.yaml
```

---

## Environment Variables

### Backend (`backend/.env.example`)
| Variable | Description | Default |
|---|---|---|
| `PORT` | Server port | `8081` |
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/krikbuzz_live?...` |
| `DB_USERNAME` | MySQL username | `root` |
| `DB_PASSWORD` | MySQL password | *(empty — set in env)* |
| `JWT_SECRET` | Random secret (>= 32 bytes) for HMAC-SHA256 JWT signing | Ephemeral random key on boot if unset (warned) |
| `JWT_EXPIRATION_MS` | JWT lifetime in ms | `86400000` (24h) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed origins | `http://localhost:5173,http://127.0.0.1:5173` |
| `SIMULATOR_ENABLED` | Enables `@Scheduled` simulator | `true` |
| `SIMULATOR_AUTO_START` | Auto-start loop on server startup | `true` |
| `SIMULATOR_INTERVAL_MS` | Delay between deliveries (ms) | `3000` |
| `DEMO_MATCH_ID` | ID of always-live demo match | `demo` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Optional seeded `ADMIN` account (never hardcoded) | *(empty)* |
| `GEMINI_API_KEY` | Google Gemini API key | *(empty — grounded fallback active)* |
| `GEMINI_MODEL` | Gemini model name | `gemini-1.5-flash` |
| `CHAT_MAX_MESSAGES` / `CHAT_WINDOW_SECONDS` | Chat rate limit | `5` / `10` |

### Frontend (`frontend/.env.example`)
| Variable | Description |
|---|---|
| `VITE_API_BASE_URL` | Deployed backend HTTPS URL (blank in local dev to use Vite proxy) |
| `VITE_WS_BASE_URL` | Deployed backend WSS URL (blank in local dev to use Vite proxy) |

---

## Local Setup & Installation

### 1. Database Setup (MySQL)
Ensure MySQL 8 is running and create the database:
```sql
CREATE DATABASE IF NOT EXISTS krikbuzz_live;
```
Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically creates all tables, unique constraints, and indexes on startup.

### 2. Run Backend
```bash
cd Krikbuzz-Live/backend
# Set env vars (PowerShell example):
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:JWT_SECRET="replace_with_a_strong_32_char_plus_secret_key"
$env:GEMINI_API_KEY="your_gemini_api_key"
mvn spring-boot:run
```

### 3. Run Frontend
```bash
cd Krikbuzz-Live/frontend
npm install
npm run dev
```
Open `http://localhost:5173`. Vite proxies `/api` and `/ws` to the backend (update `frontend/vite.config.js` target to `http://localhost:8081` to match `application.properties` before running the frontend).

---

## API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/health` | Public | Health check (`{"status":"ok"}`) |
| `POST` | `/api/auth/signup` | Public | Register a `FAN` user, returns `{ token, user }` |
| `POST` | `/api/auth/login` | Public | Authenticate user, returns `{ token, user }` |
| `GET` | `/api/auth/me` | JWT | Current authenticated user profile |
| `GET` | `/api/matches` | Public | List matches with live scoreboard, batsmen, bowler, recent 6 balls & commentary |
| `GET` | `/api/matches/{id}` | Public | Full live scoreboard for match `{id}` |
| `GET` | `/api/matches/{id}/balls?since={seq}` | Public | Deliveries with `seq > since` (`{ balls: [], lastSeq }`) |
| `POST` | `/api/matches/{id}/predictions` | JWT | Submit over run bucket (`0-5`, `6-10`, `11+`) |
| `GET` | `/api/matches/{id}/predictions/me` | JWT | Authenticated user's predictions for match `{id}` |
| `GET` | `/api/matches/{id}/leaderboard` | Public | Live ranked leaderboard from MySQL |
| `GET` | `/api/matches/{id}/chat?limit=50` | Public | Recent allowed chat messages |
| `POST` | `/api/matches/{id}/chat` | JWT | Post message (rate limit `429`, moderation `422`) |
| `POST` | `/api/matches/{id}/ask` | Public | Ask the Match AI grounded in MySQL stats |
| `POST` | `/api/matches/{id}/simulate` | `ADMIN` | Start/stop/step/reset simulator (`403` for `FAN`) |
| `WS` | `/ws?matchId={id}&since={seq}` | Public | Real-time ball, commentary, and chat stream with replay |

---

## Testing

Backend unit & MockMvc tests run cleanly with Maven:
```bash
cd Krikbuzz-Live/backend
mvn test
```
**Verified test results (run on Java 18.0.2, target release 17):**
- `ApiSecurityAndFlowTest`: 6/6 passed (Health strict `{"status":"ok"}`, Signup/Login, JWT, 401/403/200 role auth on `/simulate`, `/balls`, Chat 422/429, Ask Match)
- `AskMatchServiceTest`: 1/1 passed (top scorer, score, refusal on unavailable facts)
- `AuthAndSimulatorTest`: 2/2 passed (BCrypt signup + FAN role + duplicate email 409, duplicate simulator loop guard + async commentary persistence/broadcast)
- `ChatServiceTest`: 1/1 passed (clean broadcast, blocked moderation audit without broadcast, 5/10s rate limit)
- `CoreDomainRulesTest`: 3/3 passed (prediction scoring 10/3/0, 5/10s rate limiter, moderation filter)
- `PredictionAndLeaderboardTest`: 3/3 passed (over-start locking, duplicate rejection, leaderboard ranking)
- `ScoreboardServiceTest`: 3/3 passed (legal balls, overs, run rate, extras)
- `WebSocketReplayTest`: 1/1 passed (replay-before-live with concurrent overlap deduplication)
- **Total: 20 tests run, 0 failures, 0 errors.**

> Note: Local MySQL 8.0.46 connection (`krikbuzz_live` on port `8081`) and creation of all 6 tables were verified manually by the developer. Live Gemini API calls require setting `GEMINI_API_KEY`.

---

## Deployment (Render)

A blueprint file `render.yaml` and `backend/Dockerfile` are included:
1. Provision a managed MySQL 8 database (e.g. Aiven / Railway / PlanetScale / RDS).
2. Connect this GitHub repository to Render and apply `render.yaml`.
3. Configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `GEMINI_API_KEY`, `CORS_ALLOWED_ORIGINS`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` in the backend service.
4. Configure `VITE_API_BASE_URL` and `VITE_WS_BASE_URL` in the frontend static site pointing to the deployed backend URL.

*(Not yet deployed to a live public Render URL — deploy once MySQL host and Gemini API key are configured.)*

---

## Feature Completion Status

| Req | Feature | Status |
|---|---|---|
| M1 | Auth (Signup/Login, JWT, BCrypt, FAN/ADMIN RBAC) | Complete & unit/MockMvc tested |
| M2 | Always-live `demo` match & automatic 3s simulator | Complete & scoring tested |
| M3 | Live balls API (`?since={seq}`) & legal-ball overs | Complete & tested |
| M4 | WebSocket `/ws?matchId={id}&since={seq}` replay + live sync | Complete & concurrency tested |
| M5 | Over predictions, locking, unique constraint & leaderboard | Complete & tested |
| M6 | Realtime fan chat, 5/10s rate limit (429) & moderation (422) | Complete & tested |
| M7 | Async Gemini commentary & grounded Ask the Match | Complete & tested (with safe fallback when API key absent) |
| UI | All 8 React pages (dark theme, green accents, responsive) | Complete |

---

## AI Usage Log

- **Google Gemini API (`gemini-1.5-flash`)** is integrated strictly for:
  1. Async single-line ball-by-ball commentary using only verified delivery facts.
  2. Fan chat safety moderation returning `ALLOW` or `BLOCK: <reason>`.
  3. Grounded Q&A in `AskMatchService` using real MySQL statistics and refusing unavailable queries.
- When `GEMINI_API_KEY` is not set in the environment, deterministic local fallbacks preserve strict grounding, moderation of obvious abuse/threats/spam, and concise factual commentary without throwing errors.
