# Travel Journal — Agent Context

## Why this file exists

This file records the product direction, implemented scope, important constraints, and current work state so another coding agent can continue without reconstructing the full conversation. Treat it as project context, not as a substitute for reading the code. When details conflict, inspect current migrations and implementation; keep this file aligned with the code after significant changes.

**Working directory:** `D:\projects\travel-journal`  
**Product:** Travel Journal — Personal & Group Travel Planner  
**Current direction:** Vietnam-only trip and destination planning, with personal and group trips.

## Product goal

Help people plan a trip together and keep its practical details and memories in one place. The core journey is:

1. Create a personal or group trip with destination, dates, budget, and currency.
2. Invite people to a group trip and coordinate membership and roles.
3. Add itinerary days, activities, and places; view them on a map.
4. Record trip expenses and split them between members.
5. Save dated journal entries and photos.
6. Search content the signed-in user is allowed to see.
7. Discover places in Vietnam, save favorites, and add selected places to a trip.
8. Review personal annual travel summaries and trip dashboards.

The product is a modular monolith. PostgreSQL is the authoritative store. REST handles most CRUD and media operations; GraphQL serves aggregated read views; Elasticsearch serves content and destination search.

### MVP exclusions

Do not add ticket or hotel booking, online payments, public social feeds, AI/RAG, realtime chat, native mobile apps, offline mode, PDF export, or external calendar/weather integrations without an explicit scope change. Email delivery/verification and password recovery are also unfinished.

## User roles and privacy

- **Owner:** owns the trip, manages members and invitations, can archive/delete the trip, and can assign roles.
- **Admin:** can manage members/invitations and help maintain trip content, but cannot delete the trip or transfer ownership.
- **Member:** can view trip content, plan activities, and contribute expenses/journal content within the implemented author/ownership rules.
- A user must be an active trip member to access private trip data. UUIDs are identifiers, not permissions.
- Journal entries may be trip-visible or author-only. Media access must respect trip membership and journal visibility.
- Search must apply authorization on the server; client-supplied `tripId` is not an authorization grant.

## Implemented product areas

### Accounts and trips

- Registration/login, BCrypt password hashes, stateless JWT auth, profile read/update.
- Personal and group trips, trip list/detail/edit/delete, duplicate, archive, and status updates.
- Group membership, Owner/Admin/Member roles, invite/accept/decline/expire/reinvite flow, leave/remove member behavior, and group activity feed/audit events.
- Trip date range and budget/currency constraints are enforced in the backend.

### Itinerary and maps

- Itinerary days and activities, activity add/edit/delete/move, ordering, time-conflict indicators, and location references.
- Trip-specific saved locations (`Location`) are separate from the discoverable destination catalog (`Destination`).
- The interactive map uses Leaflet with OpenStreetMap tiles.
- Place selection from the map and saved place coordinates are bounded to Vietnam. Current approximate mainland bounding box is latitude `8.18–23.39`, longitude `102.14–109.47`; it is a rectangular envelope, not a precise national boundary, and may not cover every offshore island.
- Forward/reverse place suggestions use Photon with Vietnam bounds/country filtering. This is not Google Maps geocoding.
- Destination cards have an **Mở Google Maps** link: coordinates open the map at the selected point; places without coordinates open a name/address search. The app does not scrape Google Maps.

### Expenses and memories

- Expenses support equal, custom-amount, and percentage splits; summaries group totals by category/member and compute suggested settlements.
- Split rounding must remain deterministic and total shares must equal the expense amount. Percentages are constrained to a valid total.
- Journal entries are dated, can be trip-visible or author-only, and support uploaded photos/gallery operations.
- Media files are stored locally under `backend/uploads`; database rows store metadata, not file bytes. Upload size is limited to 10 MB and supported image MIME types are validated.

### Destination discovery and Vietnam-only policy

- Destination catalog fields include name, description, editorial review, recommended menu, address, city, country, category, nullable coordinates, tags, image URL, and source.
- Search supports fuzzy text, autocomplete, category/city/country/tag filters, facets, stable pagination, map bounding-box filtering, and distance filtering.
- Favorites are per user. Catalog entries can be added to a trip as trip-specific saved locations when coordinates are available.
- App discovery/search and GraphQL destination search are restricted to `Việt Nam`. The backend also rejects destination search centers and saved-location coordinates outside the configured Vietnam bounding envelope.
- Some older sample data/trips (for example Tokyo) may remain stored. Do not delete them automatically; they are legacy/demo data. The discovery UI is Vietnam-only.
- Existing destination records may still have missing coordinates. UI should clearly indicate when a place has no coordinates, keep it discoverable, open Google Maps search, and disable adding it to the trip map until coordinates are supplied.

### Annual overview and GraphQL

- GraphQL endpoint: `POST /graphql` (same bearer JWT as REST).
- `tripDashboard(tripId)` returns trip summary, members, itinerary/activity data, expense summary, and recent journal metadata. Membership is checked before private trip data is returned.
- `personalOverview(year, offset, limit)` returns annual counts, travel days, destination counts, and paginated trips. Limit is capped at 100.
- `destinationSearch(...)` returns destination results and facets through the search service.
- GraphQL query depth/complexity limits and batched reads are implemented to reduce abuse and N+1 access.
- The overview UI should show actual personal annual travel stats and places/trips, not a source-debug line or an error when GraphQL is unavailable.

## Architecture and tools

- **Frontend:** React + TypeScript + Vite; React Router; Leaflet / React-Leaflet. Start with `npm run dev` in `frontend` (default `http://localhost:5173`). Build with `npm run build`.
- **Backend:** Java 21, Spring Boot 3.4.x, Maven. REST controllers are under `backend/src/main/java/com/traveljournal`; GraphQL schema is `backend/src/main/resources/graphql/schema.graphqls`.
- **Database:** PostgreSQL 16; Flyway migrations under `backend/src/main/resources/db/migration`. Hibernate validates the migration-owned schema.
- **Search:** Elasticsearch 8.17.x, with versioned physical indices accessed through aliases. `SearchIndexService` rebuilds indices from PostgreSQL on startup and supports an authenticated rebuild endpoint.
- **Local services:** `docker-compose.yml` starts PostgreSQL and Elasticsearch. Defaults are for local development only; do not use them in shared/production environments.
- **CI:** `.github/workflows/ci.yml` builds/checks backend and frontend on pushes and pull requests.

### Data model (high level)

`users`; `trips`; `trip_members`; `trip_invitations`; `itinerary_days`; `locations`; `activities`; `expenses`; `expense_shares`; `journal_entries`; `media`; `journal_media`; `destinations`; `destination_favorites`; `trip_activity_logs`; and `search_outbox`.

PostgreSQL is the source of truth. Search documents should omit passwords, invitation tokens, and unnecessary private fields. The outbox makes trip/location/activity/journal indexing updates durable and retryable. **Current caveat:** `SearchIndexService.process()` does not handle `destination` outbox events. After direct destination-coordinate imports, rebuild the Elasticsearch indices from PostgreSQL; do not enqueue destination events unless the handler is implemented.

### Key API routes

- Auth: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`.
- Profile: `GET/PATCH /api/v1/users/me`.
- Trips: `GET/POST /api/v1/trips`; `GET/PUT/DELETE /api/v1/trips/{tripId}`; duplicate/archive routes.
- Members/invites: `/api/v1/trips/{tripId}/members`, `/invitations`, `/api/v1/invitations/{token}/accept|decline`.
- Itinerary: `/api/v1/trips/{tripId}/itinerary`, `/api/v1/itinerary/days/{dayId}/activities`, `/api/v1/activities/{activityId}`.
- Saved places: `/api/v1/trips/{tripId}/locations`; discovery catalog under `/api/v1/destinations` and `/api/v1/discovery/destinations/{search,suggest}`.
- Expenses: `/api/v1/trips/{tripId}/expenses`, summaries, and settlement routes.
- Journal/media: `/api/v1/trips/{tripId}/journal`, `/api/v1/trips/{tripId}/media`, `/api/v1/media/{mediaId}/content`.
- Search: `GET /api/v1/search`; rebuild/retry routes under `/api/v1/search`.
- GraphQL: `POST /graphql`.

## Data sources and coordinates

- Destination data comes from curated seeds and public tourism/food sources; keep each source URL/name when importing external material.
- Do not invent customer ratings, review counts, opening hours, menu items, or exact locations. Clearly distinguish factual source data from editorial summaries.
- User-requested local food fields include recommended menu and source attribution. App database currently stores `recommended_menu` and `editorial_review`; it does not persist aggregate rating/review count as dedicated columns.
- A one-time coordinate CSV was exported and user-filled data was imported into the local PostgreSQL database: 561 records updated; 544 destinations remained without coordinates at the time. Recheck the database before relying on those counts.
- Google Maps content must not be bulk scraped or exported. If an external source requires permission, do not crawl/reuse its content without that permission; retain source links and attribution.

## Phase roadmap and status

- **Phase 0 — Product/technical baseline:** complete. Modular monolith, scope, roles, data boundaries, REST/GraphQL/Search split.
- **Phase 1 — Platform/reliability:** implemented: API error/request ID contract, validation/security foundation, tests, CI workflow, migration ownership, configuration.
- **Phase 2 — Trips/collaboration:** implemented: membership/invitations, activity feed/audit, duplicate/archive/status and group permissions.
- **Phase 3 — Itinerary/expenses/memories:** implemented: date/order/time rules, deterministic split behavior, privacy/media access.
- **Phase 4 — Destination discovery:** implemented: independent catalog, favorites, search/detail/add-to-trip and map UI.
- **Phase 5 — Search indexing:** implemented: versioned indices/aliases, PostgreSQL outbox, worker/retries/rebuild. Destination outbox support is a known gap.
- **Phase 6 — Advanced search/maps:** implemented: fuzzy search/autocomplete/facets, geo filters, pagination, Vietnam-only scope.
- **Phase 7 — GraphQL v2:** implemented: trip dashboard, annual overview and destination query, pagination, query limits/batched reads.
- **Phase 8 — Frontend integration/UX:** in progress. Recent UX additions include improved location suggestions, map selection, Vietnam-only destination handling, annual overview, local food/menu data, and Google Maps outbound links. Keep loading/error/empty states and responsive behavior coherent.
- **Phase 9 — Release candidate:** not complete. Remaining work includes reliable integration/security coverage, clean-environment startup, index rebuild/runbook, and verifying critical v2 acceptance criteria in CI.

## Known gaps and operational notes

- External email delivery, email verification, refresh-token flow, password reset delivery, avatar upload, and ownership transfer are not implemented.
- Integration tests that require PostgreSQL/Elasticsearch/Testcontainers have not all been confirmed locally; Windows Docker/Testcontainers access has caused skips/timeouts. Do not claim full end-to-end coverage without rerunning it in a working environment/CI.
- No external Google Maps API is integrated. Search and geocoding use Elasticsearch and Photon, and the map uses OSM.
- Riviu crawling was stopped before usable rows were produced. No Riviu CSV was imported. The local `scripts/` directory may contain a prototype but is ignored/untracked; do not assume it is a supported import path.
- `docs/` and `scripts/` were intentionally removed from Git tracking at the user's request. They may remain locally and are ignored. Keep durable agent context in this root `CONTEXT.md` unless the user asks otherwise.
- The project was moved to `D:\projects\travel-journal`. Frontend/backend dev processes were stopped during the move; start them from this directory. Database containers/volumes may persist independently.
- Before pushing, inspect `git status -sb` and `git branch -vv`. The local branch may be named `master` while the user intends GitHub `main`; do not force-push or rewrite a remote branch without an explicit request.

## Local startup

1. From `D:\projects\travel-journal`, start local services with `docker compose up -d postgres elasticsearch`.
2. In `backend`, run `mvn spring-boot:run` (API port 8080).
3. In `frontend`, run `npm install` if needed, then `npm run dev` (Vite port 5173).
4. Open `http://localhost:5173`.

Set `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `JWT_SECRET`, `ELASTICSEARCH_URL`, `CORS_ORIGIN`, and `MEDIA_DIRECTORY` through environment configuration when appropriate. Never add real credentials to Git.

## Agent working rules

- Respond to the user in Vietnamese unless asked otherwise.
- Keep PostgreSQL authoritative; use Flyway for schema changes and maintain API compatibility when reasonable.
- Check role/privacy rules for every endpoint/resolver and uploaded media path.
- Keep destination search/saved coordinates inside the Vietnam-only policy unless the product scope changes.
- Preserve source attribution and do not fabricate public place facts.
- When changing a feature, update this context and the relevant code/docs; run builds relevant to the changed code and state what was verified.
- Do not re-add `docs/` or `scripts/` to Git tracking unless explicitly asked.
