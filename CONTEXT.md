# Travel Journal — Agent Context

## Why this file exists

This file records the product direction, implemented scope, important constraints, and current work state so another coding agent can continue without reconstructing the full conversation. Treat it as project context, not as a substitute for reading the code. When details conflict, inspect current migrations and implementation; keep this file aligned with the code after significant changes.

**Working directory:** project root (`.`)  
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
7. Discover places in Vietnam without signing in, optionally filter near the current location, then save favorites or add selected places to a trip after login.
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
- Destination catalog search, suggestions, destination reviews, and destination review photos are public. Favorites, adding a catalog place to a trip, and all trip/journal/media data still require authentication.

## Implemented product areas

### Accounts and trips

- Registration/login, BCrypt password hashes, stateless JWT auth, profile read/update. Profiles store an optional phone number. The trip member list shows a call icon for other members who have a phone number; a user does not get a call button for their own number. Profiles also store equipped avatar, theme, badge, and frame.
- Personal and group trips, trip list/detail/edit/delete, duplicate, archive, and status updates.
- Group membership, Owner/Admin/Member roles, invite/accept/decline/expire/reinvite flow, leave/remove member behavior, and group activity feed/audit events.
- Managers can add a group-trip member who does not have an account. That person is stored as a placeholder user with a display name and phone number, can be included in expense splits, and cannot log in. Placeholder emails are internal and are not shown in the member list.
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

- Destination catalog fields include name, description, editorial review, recommended menu, address, city, ward, country, category, nullable coordinates, tags, image URL, and source. Destination `description` is Markdown; the discovery detail panel renders that Markdown for the user.
- Search supports fuzzy text, autocomplete, category/city/ward/country/tag filters, facets, stable pagination, map bounding-box filtering, and distance filtering. Ward comes from the stored address (`Phường`, `Xã`, or `Thị trấn`) and the ward list is available after a city is selected. When the category is `FOOD`, discovery also filters by dish using readable catalog tags and recommended-menu text. After a place is selected, the around-place radius uses a 0–500 km range slider.
- Unauthenticated visitors can open discovery on `/` and browse Vietnam places, including food, without an account. `GET /api/v1/discovery/destinations/search`, `GET /api/v1/discovery/destinations/suggest`, `GET /api/v1/discovery/destinations/{destinationId}/reviews?page=&size=` (default size 5), and `GET /api/v1/discovery/destination-review-media/{mediaId}/content` are public. If a valid JWT is present, results still include that user's favorite flags.
- **Gần tôi** uses the browser Geolocation API and sends the current coordinates plus a 25/100/250 km radius to destination search. The city filter is filled from the nearest catalog place. The app does not store the visitor's location. If permission is denied or the point is outside Vietnam, discovery falls back to the full catalog and city/category filters. Turning **Gần tôi** off clears a city that was filled this way.
- Discovery uses a full-area map. Search, filters, and heading actions share one compact overlay packed to the left. Choosing a search suggestion or a result card selects that place and moves the map to its coordinates when they exist. The selected place marker uses a distinct color. Search suggestions stay above the result list. The floating result list stays compact; full place details, favorite, and add-to-trip appear only after the user selects a list item or map marker. On a narrow map, the filter panel, result list, and place detail collapse into buttons; the visitor opens one panel at a time and can collapse it again. Choosing a place opens the detail panel as a bottom sheet covering half the map. The detail panel shows the first 3 tags and reveals the rest only after the visitor expands them. Category filter labels are Vietnamese (`Văn hóa`, `Thiên nhiên`, `Tham quan`, `Ẩm thực`, `Mua sắm`); stored keys stay `CULTURE`/`NATURE`/`SIGHTSEEING`/`FOOD`/`SHOPPING`. After a category is selected, the other categories stay available so the visitor can switch directly.
- Favorites are per user. Catalog entries can be added to a trip as trip-specific saved locations when coordinates are available. Guests who try to favorite or add a place are sent to login.
- App discovery/search and GraphQL destination search are restricted to `Việt Nam`. The backend also rejects destination search centers and saved-location coordinates outside the configured Vietnam bounding envelope. GraphQL remains authenticated.
- Some older sample data/trips (for example Tokyo) may remain stored. Do not delete them automatically; they are legacy/demo data. The discovery UI is Vietnam-only.
- Existing destination records may still have missing coordinates. UI should clearly indicate when a place has no coordinates, keep it discoverable, open Google Maps search, and disable adding it to the trip map until coordinates are supplied.
- A signed-in user completes a catalog place only by submitting a review of at least 20 characters plus at least one photo. The review form uses a styled photo picker with a short preview of the chosen images. The server then records one check-in and awards 1 pearl. Re-submitting the same place does not award more pearls. Guests who try to review are sent to login. Destination reviews and their photos are public: guests and signed-in users can read every review on a place, including the author's display name. Email and phone are not shown. The public review list is paginated at 5 reviews per page, newest first.
- The Thành tựu page shows pearl balance, completed places, milestone avatars at 3/10/25 places, a shop for avatar/theme/badge/frame items, and equip controls. Pearls are an in-app reward only; they are not money and are not refunded.

### Annual overview and GraphQL

- GraphQL endpoint: `POST /graphql` (same bearer JWT as REST).
- `tripDashboard(tripId)` returns trip summary, members, itinerary/activity data, expense summary, and recent journal metadata. Membership is checked before private trip data is returned.
- `personalOverview(year, offset, limit)` returns annual counts, travel days, destination counts, spending totals grouped by currency, and paginated trips. Limit is capped at 100. Spending sums expenses on the same year-overlapping trips already included in the overview.
- `destinationSearch(...)` returns destination results and facets through the search service.
- GraphQL query depth/complexity limits and batched reads are implemented to reduce abuse and N+1 access.
- The overview UI should show actual personal annual travel stats and places/trips, not a source-debug line or an error when GraphQL is unavailable.
- The personal overview includes a bar chart of travel days by month for the selected year. Days are counted from each trip’s date range, clipped to that year, and overlapping trips are summed the same way as the annual travel-days total.
- The personal overview also shows money spent for the selected year, both as an annual total and on each trip row. Totals stay grouped by currency and are not converted.

## Architecture and tools

- **Frontend:** React + TypeScript + Vite; React Router; Leaflet / React-Leaflet. Start with `npm run dev` in `frontend` (default `http://localhost:5173`). Build with `npm run build`.
- **Backend:** Java 21, Spring Boot 3.4.x, Maven. REST controllers are under `backend/src/main/java/com/traveljournal`; GraphQL schema is `backend/src/main/resources/graphql/schema.graphqls`.
- **Database:** PostgreSQL 16; Flyway migrations under `backend/src/main/resources/db/migration`. Hibernate validates the migration-owned schema.
- **Search:** Elasticsearch 8.17.x, with versioned physical indices accessed through aliases. `SearchIndexService` rebuilds indices from PostgreSQL on startup and supports an authenticated rebuild endpoint.
- **Local services:** `docker-compose.yml` starts PostgreSQL and Elasticsearch. Defaults are for local development only; do not use them in shared/production environments.
- **Production Compose:** `docker-compose.prod.yml` builds the API and web UI and starts PostgreSQL, Elasticsearch, backend, and nginx.

### Data model (high level)

`users`; `trips`; `trip_members`; `trip_invitations`; `itinerary_days`; `locations`; `activities`; `expenses`; `expense_shares`; `journal_entries`; `media`; `journal_media`; `destinations`; `destination_favorites`; `destination_reviews`; `destination_review_media`; `destination_checkins`; `pearl_ledger`; `reward_items`; `user_rewards`; `trip_activity_logs`; and `search_outbox`.

PostgreSQL is the source of truth. Search documents should omit passwords, invitation tokens, and unnecessary private fields. The outbox makes trip/location/activity/journal indexing updates durable and retryable. **Current caveat:** `SearchIndexService.process()` does not handle `destination` outbox events. After direct destination-coordinate imports, rebuild the Elasticsearch indices from PostgreSQL; do not enqueue destination events unless the handler is implemented.

### Key API routes

- Auth: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`.
- Profile: `GET/PATCH /api/v1/users/me`.
- Trips: `GET/POST /api/v1/trips`; `GET/PUT/DELETE /api/v1/trips/{tripId}`; duplicate/archive routes.
- Members/invites: `/api/v1/trips/{tripId}/members`, `/invitations`, `/api/v1/invitations/{token}/accept|decline`.
- Itinerary: `/api/v1/trips/{tripId}/itinerary`, `/api/v1/itinerary/days/{dayId}/activities`, `/api/v1/activities/{activityId}`.
- Saved places: `/api/v1/trips/{tripId}/locations`; authenticated catalog under `/api/v1/destinations`; public discovery reads at `GET /api/v1/discovery/destinations/search` and `GET /api/v1/discovery/destinations/suggest`.
- Rewards: `POST /api/v1/destinations/{destinationId}/reviews` (multipart review + photo), `GET /api/v1/destinations/{destinationId}/reviews/me`, `GET /api/v1/discovery/destinations/{destinationId}/reviews?page=&size=`, `GET /api/v1/discovery/destination-review-media/{mediaId}/content`, `GET /api/v1/destination-review-media/{mediaId}/content`, `GET /api/v1/rewards/me`, `POST /api/v1/rewards/shop/{itemId}/purchase`, `PATCH /api/v1/rewards/equip`.
- Expenses: `/api/v1/trips/{tripId}/expenses`, summaries, and settlement routes.
- Journal/media: `/api/v1/trips/{tripId}/journal`, `/api/v1/trips/{tripId}/media`, `/api/v1/media/{mediaId}/content`.
- Search: `GET /api/v1/search`; rebuild/retry routes under `/api/v1/search`.
- GraphQL: `POST /graphql`.

## Data sources and coordinates

- Destination data comes from curated seeds and public tourism/food sources; keep each source URL/name when importing external material.
- Do not invent customer ratings, review counts, opening hours, menu items, or exact locations. Clearly distinguish factual source data from editorial summaries.
- User-requested local food fields include recommended menu and source attribution. App database currently stores `recommended_menu` and `editorial_review`; it does not persist aggregate rating/review count as dedicated columns.
- A one-time coordinate CSV was exported and user-filled data was imported into the local PostgreSQL database: 561 records updated; 544 destinations remained without coordinates at the time. Recheck the database before relying on those counts.
- The local catalog now includes the converted Riviu/food-tour import: 157,635 places added from `riviu-places-import.csv`, plus the original 16 curated seeds. Empty descriptions were kept empty. Source URLs from the CSV are not stored because `destinations` has no source-url column. After this direct import, Elasticsearch was rebuilt from PostgreSQL.
- Supported catalog import from `riviu-places-moi.csv` is `python tools/import_riviu_places.py`. It maps rows into `destinations` as `FOOD`, skips missing city/name/address and duplicate name+address, then requires an API restart so Elasticsearch rebuilds. Do not re-import the CSV if `data/travel-journal-data.dump` was restored unless you only want missing places added.
- Portable local data lives in `data/travel-journal-data.dump` (PostgreSQL custom-format data dump of app tables, excluding Flyway history and `search_outbox`) and `data/uploads/` (review photo files). Restore after Flyway has created the schema: truncate app tables, `pg_restore --data-only --disable-triggers`, copy uploads into `backend/uploads`, then restart the backend so Elasticsearch rebuilds from PostgreSQL. The dump includes password hashes; do not treat it as a public secret-free artifact.
- Google Maps content must not be bulk scraped or exported. If an external source requires permission, do not crawl/reuse its content without that permission; retain source links and attribution.

## Phase roadmap and status

- **Phase 0 — Product/technical baseline:** complete. Modular monolith, scope, roles, data boundaries, REST/GraphQL/Search split.
- **Phase 1 — Platform/reliability:** implemented: API error/request ID contract, validation/security foundation, tests, migration ownership, configuration.
- **Phase 2 — Trips/collaboration:** implemented: membership/invitations, activity feed/audit, duplicate/archive/status and group permissions.
- **Phase 3 — Itinerary/expenses/memories:** implemented: date/order/time rules, deterministic split behavior, privacy/media access.
- **Phase 4 — Destination discovery:** implemented: independent catalog, favorites, search/detail/add-to-trip and map UI.
- **Phase 5 — Search indexing:** implemented: versioned indices/aliases, PostgreSQL outbox, worker/retries/rebuild. Destination outbox support is a known gap.
- **Phase 6 — Advanced search/maps:** implemented: fuzzy search/autocomplete/facets, geo filters, pagination, Vietnam-only scope.
- **Phase 7 — GraphQL v2:** implemented: trip dashboard, annual overview and destination query, pagination, query limits/batched reads.
- **Phase 8 — Frontend integration/UX:** in progress. Recent UX additions include improved location suggestions, map selection, Vietnam-only destination handling, annual overview, local food/menu data, Google Maps outbound links, public discovery for guests, nearby filtering from the browser location, a full-area discovery map with filters overlaid on top, place details that open only after a location is selected, Markdown rendering for destination descriptions, a monthly travel-days bar chart on the personal overview, annual spending totals on that overview, phone numbers with call links, group members who do not have an account, and destination reviews with photos that award pearls for achievements, shop items, and equipped avatar/theme/badge/frame. Keep loading/error/empty states and responsive behavior coherent.
- **Phase 9 — Release candidate:** not complete. Remaining work includes reliable integration/security coverage, clean-environment startup, index rebuild/runbook, and verifying critical v2 acceptance criteria.

## Known gaps and operational notes

- External email delivery, email verification, refresh-token flow, password reset delivery, custom avatar photo upload, and ownership transfer are not implemented. Catalog avatar icons can be unlocked or bought with pearls.
- Integration tests that require PostgreSQL/Elasticsearch/Testcontainers have not all been confirmed locally; Windows Docker/Testcontainers access has caused skips/timeouts. Do not claim full end-to-end coverage without rerunning it in a working environment.
- No external Google Maps API is integrated. Search and geocoding use Elasticsearch and Photon, and the map uses OSM.
- A converted Riviu/food-tour CSV was imported into the local PostgreSQL catalog. 482 source rows were skipped for missing city or duplicate name+address. Supported re-import is `tools/import_riviu_places.py` with `riviu-places-moi.csv`. Destination search totals currently stop at Elasticsearch's default 10,000 hit count, and `from + size` cannot page past that window.
- `docs/` and `scripts/` were intentionally removed from Git tracking at the user's request. They may remain locally and are ignored. Keep durable agent context in this root `CONTEXT.md` unless the user asks otherwise.
- Start frontend/backend from the project root. Database containers/volumes may persist independently of those processes.
- Before pushing, inspect `git status -sb` and `git branch -vv`. The local branch may be named `master` while the user intends GitHub `main`; do not force-push or rewrite a remote branch without an explicit request.

## Local startup

1. From the project root, start local services with `docker compose up -d postgres elasticsearch`.
2. In `backend`, run `mvn spring-boot:run` (API port 8080).
3. In `frontend`, run `npm install` if needed, then `npm run dev` (Vite port 5173).
4. Open `http://localhost:5173`.
5. On another machine, after step 2 has applied Flyway, restore `data/travel-journal-data.dump` into `travel_journal` and copy `data/uploads/` to `backend/uploads`. Then restart the backend. Alternatively import `riviu-places-moi.csv` with `python tools/import_riviu_places.py` and restart the backend. Do not re-import the CSV if this dump is restored unless you only want missing places added.

Set `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `JWT_SECRET`, `ELASTICSEARCH_URL`, `CORS_ORIGIN`, and `MEDIA_DIRECTORY` through environment configuration when appropriate. Never add real credentials to Git.

## Agent working rules

- Respond to the user in Vietnamese unless asked otherwise.
- Keep PostgreSQL authoritative; use Flyway for schema changes and maintain API compatibility when reasonable.
- Check role/privacy rules for every endpoint/resolver and uploaded media path.
- Keep destination search/saved coordinates inside the Vietnam-only policy unless the product scope changes.
- Keep public discovery limited to catalog search/suggest and public destination reviews; do not expose favorites, trips, journal, or journal media without authentication.
- Preserve source attribution and do not fabricate public place facts.
- When changing a feature, update this context and the relevant code/docs; run builds relevant to the changed code and state what was verified.
- Do not re-add `docs/` or `scripts/` to Git tracking unless explicitly asked.
