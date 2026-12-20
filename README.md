# Travel Journal

Travel Journal is a personal and group trip planner. The current implementation is Phase 1: application foundation, PostgreSQL, registration/login, JWT authentication, and profile management.

## Requirements

- Java 21
- Maven 3.9+
- Node.js 20+
- Docker Desktop with Docker Compose

## Run locally

1. Start PostgreSQL: `docker compose up -d postgres`
2. Start the API from `backend`: `mvn spring-boot:run`
3. Start the web app from `frontend`: `npm install` then `npm run dev`
4. Open `http://localhost:5173` (API: `http://localhost:8080`).

The local database defaults are intentionally for development only. Set `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and a strong `JWT_SECRET` before using a shared environment. The default token lifetime is two hours.

## Phase 1 API

- `POST /api/v1/auth/register` — `{ "email", "password", "displayName" }`
- `POST /api/v1/auth/login` — `{ "email", "password" }`
- `GET /api/v1/users/me` — requires `Authorization: Bearer <token>`
- `PATCH /api/v1/users/me` — `{ "displayName", "country", "bio" }`, authenticated

Passwords are hashed with BCrypt. The API is stateless and validates signed JWTs. Flyway owns schema creation; Hibernate checks the schema instead of mutating it. CORS defaults to the local Vite origin.

## Current scope

The dashboard and profile shell are available. Trip creation is shown as a Phase 2 entry point and is not active yet. Email verification, refresh-token flow, password reset delivery, avatar upload, and role/resource-level trip authorization remain future work.
