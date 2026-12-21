# Travel Journal

Travel Journal is a personal and group trip planner. Implemented so far: the application foundation, PostgreSQL, registration/login, JWT authentication, profile management, trip management, group invitations, and member permissions.

## Requirements

- Java 21
- Maven 3.9+
- Node.js 20+
- Docker Desktop with Docker Compose

## Run locally

1. Start PostgreSQL and Elasticsearch: `docker compose up -d postgres elasticsearch`
2. Start the API from `backend`: `mvn spring-boot:run`
3. Start the web app from `frontend`: `npm install` then `npm run dev`
4. Open `http://localhost:5173` (API: `http://localhost:8080`).

The local database defaults are intentionally for development only. Set `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and a strong `JWT_SECRET` before using a shared environment. The default token lifetime is two hours.

## Build and error responses

- Run backend checks with `mvn verify` from `backend`.
- Run frontend checks with `npm ci` and `npm run build` from `frontend`.
- GitHub Actions runs both checks on pushes to `main`/`master` and on pull requests.
- API errors use `{ code, message, details, requestId, timestamp }`. Validation failures include field-level `details`; `X-Request-Id` is returned on responses and can be supplied by a caller using letters, numbers, and hyphens (up to 64 characters).

## Phase 1 API

- `POST /api/v1/auth/register` — `{ "email", "password", "displayName" }`
- `POST /api/v1/auth/login` — `{ "email", "password" }`
- `GET /api/v1/users/me` — requires `Authorization: Bearer <token>`
- `PATCH /api/v1/users/me` — `{ "displayName", "country", "bio" }`, authenticated
- `GET/POST /api/v1/trips` — list accessible trips / create personal or group trip
- `GET/PUT/DELETE /api/v1/trips/{tripId}` — trip detail / update / owner delete
- `POST /api/v1/trips/{tripId}/duplicate` — duplicate trip details, locations, itinerary days, and activities (new trip starts with its owner only)
- `GET /api/v1/trips/{tripId}/activity-feed?limit=30` — recent group activity; the server caps the result at 100 and checks trip membership
- `GET /api/v1/trips/{tripId}/members` — list active members
- `POST /api/v1/trips/{tripId}/invitations` — create a 7-day invitation link (Owner/Admin)
- `POST /api/v1/invitations/{token}/accept` and `/decline` — accept or decline when signed in with the invited email
- `DELETE /api/v1/trips/{tripId}/members/{userId}` — remove member (Owner/Admin)
- `PATCH /api/v1/trips/{tripId}/members/{userId}/role` — set Admin/Member role (Owner)
- `POST /api/v1/trips/{tripId}/leave` — leave trip (non-owner)
- `POST /api/v1/trips/{tripId}/archive` — archive trip (Owner)
- `GET /api/v1/trips/{tripId}/itinerary` — list days and activities in the itinerary
- `POST /api/v1/trips/{tripId}/itinerary/days` — add a day inside trip date range
- `DELETE /api/v1/itinerary/days/{dayId}` — remove a day and its activities
- `POST /api/v1/itinerary/days/{dayId}/activities` — add an activity
- `PUT/DELETE /api/v1/activities/{activityId}` — edit/move or delete an activity
- `GET /api/v1/trips/{tripId}/locations?q=...` — list/search saved trip places
- `POST /api/v1/trips/{tripId}/locations` — save a place with coordinates
- `GET /api/v1/destinations?q=...&city=...&country=...&category=...` — discover catalog destinations
- `GET /api/v1/destinations/{destinationId}` — destination detail
- `GET /api/v1/destinations/favorites` and `POST/DELETE /api/v1/destinations/{destinationId}/favorite` — manage personal favorites
- `POST /api/v1/trips/{tripId}/destinations/{destinationId}` — add a catalog destination to a trip's saved locations
- `GET/POST /api/v1/trips/{tripId}/expenses` — list/add an expense
- `PUT/DELETE /api/v1/expenses/{expenseId}` — edit/remove an expense
- `GET /api/v1/trips/{tripId}/expenses/summary` — budget and category/member totals
- `GET /api/v1/trips/{tripId}/expenses/settlement` — suggested reimbursements
- `GET/POST /api/v1/trips/{tripId}/journal` — list/write a journal entry
- `GET/PUT/DELETE /api/v1/journal/{entryId}` — read/edit/remove an entry
- `POST /api/v1/trips/{tripId}/media` — upload an image (JPEG, PNG, WebP, GIF; max 10 MB)
- `GET /api/v1/media/{mediaId}/content` — authenticated image access
- `POST /api/v1/journal/{entryId}/media/{mediaId}` — attach an uploaded image
- `DELETE /api/v1/journal/{entryId}/media/{mediaId}` — detach a photo
- `DELETE /api/v1/media/{mediaId}` — delete an uploaded photo (uploader or manager)
- `GET /api/v1/search?q=...&tripId=...&types=trip,location,activity,journal&page=0&size=10&sort=relevance` — search accessible trip content with Elasticsearch. `tripId` is optional; results are always limited to trips the signed-in user can access.
- `POST /api/v1/search/rebuild` — rebuild versioned Elasticsearch aliases from PostgreSQL.
- `POST /api/v1/search/outbox/retry-failed` — requeue outbox events that reached the retry limit.
- `GET /api/v1/discovery/destinations/search?q=...&category=...&city=...&country=...&tag=...&latitude=...&longitude=...&radiusKm=...&north=...&south=...&east=...&west=...&page=0&size=12` — Elasticsearch destination discovery with fuzzy text, facets, geo-distance/bounding-box filters, and stable pagination.
- `GET /api/v1/discovery/destinations/suggest?q=...` — destination autocomplete suggestions.
- `POST /graphql` — GraphQL endpoint; query `tripDashboard(tripId: ID!)` for trip members, itinerary, expense summary, and recent journal entries. Requires the same bearer token as the REST API.

Passwords are hashed with BCrypt. The API is stateless and validates signed JWTs. Flyway owns schema creation; Hibernate checks the schema instead of mutating it. CORS defaults to the local Vite origin.

## Current scope

The web app supports trip creation, trip lists, trip detail, member lists, copied invitation links, group activity feed, itinerary days and activities, conflict warnings, an OpenStreetMap view, destination discovery with favorites, split expenses and settlement, dated journal entries with photos, search, and a GraphQL trip dashboard. Expenses support equal, custom, and percentage splits. Journal visibility can be trip-wide or author-only. Images are stored locally under `backend/uploads` and served only after membership and journal visibility checks. The destination catalog is seeded with curated Vietnamese and Japanese places; it is independent of the trip-specific saved locations. PostgreSQL is authoritative for search content; versioned Elasticsearch indices are accessed through aliases, and the transactional outbox retries indexing updates. External address geocoding is not connected yet. Invitation email delivery, email verification, refresh-token flow, password reset delivery, avatar upload, transfer of ownership, and external geocoding remain future work.
