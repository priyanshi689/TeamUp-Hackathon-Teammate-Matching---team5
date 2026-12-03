# TeamUp — Hackathon Teammate Matching

**TeamUp** is a full-stack Spring Boot platform that matches hackathon participants with complementary skills and availability inside each hackathon event. Participants can swipe using **touch, mouse, or keyboard**, form **exactly one mutual match**, chat in real time over **WebSocket/STOMP**, send **atomic capacity-enforced team invitations**, transfer team captaincy, and use **block & report** safety controls.

---

## Technology Stack

- **Backend**: Java 21+, Spring Boot 3.4.5, Spring Web, Spring Data JPA, Spring WebSocket (STOMP + SockJS)
- **Authentication & Security**: Spring Security, Stateless JWT (`jjwt 0.12.6`), BCrypt password hashing, Role-Based Access Control (`PARTICIPANT`, `CAPTAIN`, `ADMIN`)
- **Database**: PostgreSQL (with `CHECK` & `UNIQUE` constraints + pessimistic locking), H2 (PostgreSQL compatibility mode for tests & optional quick local demo)
- **Frontend**: Vanilla HTML5, CSS3, ES6+ JavaScript, Touch/Pointer Swipe, Keyboard Shortcuts (`←` / `→`), SockJS + STOMP.js
- **Build Tool**: Maven Wrapper (`backend/mvnw` / `backend/mvnw.cmd`)

---

## Folder Structure

The project root contains **exclusively** four component folders and this `README.md` so each team member can independently own and push their assigned folder on their Git branch:

```text
Team Up/
├── authentication/
│   └── src/main/java/com/teamup/auth/
│       ├── AuthController.java
│       ├── AuthDtos.java
│       ├── CustomUserDetailsService.java
│       ├── JwtAuthenticationFilter.java
│       ├── JwtService.java
│       ├── Role.java
│       ├── SecurityConfig.java
│       ├── StompAuthChannelInterceptor.java
│       ├── User.java
│       ├── UserPrincipal.java
│       └── UserRepository.java
├── backend/
│   ├── .mvn/wrapper/
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/teamup/
│       │   │   ├── TeamUpApplication.java
│       │   │   ├── config/ (DataInitializer, GlobalExceptionHandler, WebSocketConfig)
│       │   │   ├── controller/ (Event, Profile, SwipeMatch, Chat, Team, Safety)
│       │   │   ├── dto/TeamUpDtos.java
│       │   │   ├── model/ (Event, Profile, Swipe, Match, Message, Team, TeamMember, Invitation, Block, Report)
│       │   │   ├── repository/
│       │   │   └── service/ (MatchingService, ChatService, TeamService, SafetyService)
│       │   └── resources/
│       │       ├── application.yml
│       │       └── application-h2.yml
│       └── test/
│           ├── java/com/teamup/TeamUpIntegrationTests.java
│           └── resources/application.yml
├── database/
│   ├── README.md
│   ├── schema.sql
│   └── seed.sql
├── frontend/
│   ├── css/styles.css
│   ├── index.html
│   └── js/app.js
└── README.md
```

---

## Database Configuration (PostgreSQL)

1. Create the PostgreSQL database:
   ```sql
   CREATE DATABASE teamup;
   ```
2. (Optional) Apply schema and seed scripts manually:
   ```bash
   psql -U postgres -d teamup -f database/schema.sql
   psql -U postgres -d teamup -f database/seed.sql
   ```
   *(Spring Boot also auto-creates/updates tables via JPA and seeds demo accounts on first startup when `teamup.seed.enabled=true`.)*
3. Configure credentials via environment variables (defaults are `localhost:5432/teamup`, user `postgres`, password `postgres`):
   - `DB_URL`
   - `DB_USER`
   - `DB_PASSWORD`
   - `JWT_SECRET`

---

## Installation & Execution Commands

All commands are run from `backend/` using the included Maven Wrapper (no global Maven install required):

### Run Tests
```powershell
cd backend
.\mvnw.cmd test
```

### Run with PostgreSQL (Default Profile)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

### Run with In-Memory H2 (Quick Local Demo without PostgreSQL)
```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
```

Then open **http://localhost:8080** in your browser.

### Demo Accounts (Password: `Password123!`)
- `akshita@teamup.dev` — `CAPTAIN`
- `aditya@teamup.dev` — `PARTICIPANT`
- `dev@teamup.dev` — `PARTICIPANT`
- `admin@teamup.dev` — `ADMIN`

---

## API & WebSocket Reference

### Authentication (`authentication/`)
- `POST /api/auth/register` — Register a `PARTICIPANT` or `CAPTAIN`
- `POST /api/auth/login` — Authenticate and receive JWT
- `GET /api/auth/me` — Current user details

### Events, Profiles & Candidate Ranking
- `GET /api/events` — List hackathons
- `POST /api/events` — Create hackathon (`ADMIN`)
- `GET /api/events/{id}/profiles/me` & `PUT /api/events/{id}/profiles/me` — Manage event profile
- `GET /api/events/{id}/candidates` — Ranked candidates with compatibility score & explanation

### Swipes, Matches & Real-Time Chat
- `POST /api/swipes` — Record `LIKE` or `PASS`; mutual likes atomically create **one** canonical `Match`
- `GET /api/matches` — List user's matches
- `GET /api/matches/{id}/messages` & `POST /api/matches/{id}/messages` — Chat history & REST send
- **STOMP WebSocket**: Connect to `/ws` with `Authorization: Bearer <token>`, send to `/app/matches/{id}/chat`, subscribe to `/topic/matches/{id}/chat`

### Teams, Invitations & Captain Transfer
- `GET /api/events/{id}/teams` & `POST /api/teams` — List / create teams
- `POST /api/teams/{id}/invitations` — Invite a teammate (Captain only)
- `GET /api/invitations/me` — View incoming invitations
- `POST /api/invitations/{id}/accept` — Accept invitation (uses `PESSIMISTIC_WRITE` row lock on `teams` to prevent overfill)
- `POST /api/invitations/{id}/decline` — Decline invitation
- `POST /api/teams/{id}/transfer-captain` — Transfer captaincy to another team member

### Safety Controls
- `POST /api/safety/block` & `DELETE /api/safety/block/{userId}` — Block/unblock users
- `POST /api/safety/report` — Report a user
- `GET /api/admin/reports` & `PATCH /api/admin/reports/{id}` — Admin report moderation

---

## Team Collaboration & Git Workflow

| Member | Role | Assigned Component | Git Branch |
| :--- | :--- | :--- | :--- |
| **Priyanshi** | Team Leader | Repository setup, `main` branch management, integration & `backend/` | `feature/backend` & `main` |
| **Akshita** | Team Member | `authentication/` (Spring Security, JWT, RBAC, STOMP Auth) | `feature/authentication` |
| **Aditya** | Team Member | `frontend/` (Swipe UI, WebSocket Chat, Teams, Responsive CSS) | `feature/frontend` |
| **Dev** | Team Member | `database/` (PostgreSQL schema, unique constraints, seed data) | `feature/database` |

### Branch & Merge Workflow
1. **Priyanshi** creates the GitHub repository, pushes the initial `main` branch, and adds Akshita, Aditya, and Dev as collaborators.
2. Each member clones the repo, creates their branch (`git checkout -b feature/<component>`), copies/develops their assigned folder, and pushes:
   ```bash
   git add <assigned-folder>/
   git commit -m "Implement <component> module"
   git push origin feature/<component>
   ```
3. **Priyanshi** reviews and merges each branch into `main` and runs `cd backend && .\mvnw.cmd test` to verify full integration.
