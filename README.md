# Travel Journal

Travel Journal is a personal and group travel planner focused on trips in Vietnam. People can plan an itinerary together, split expenses, keep a dated journal with photos, and discover places without signing in.

Guests can browse the public destination catalog, including food places. Favorites, trips, journals, and private media require an account.

## Features

- Register, sign in, and manage a profile
- Create personal or group trips with dates, budget, and currency
- Invite members, assign Owner / Admin / Member roles, and add guests who do not have an account
- Build itinerary days and activities, then view saved places on a map
- Record expenses with equal, custom, or percentage splits and suggested settlements
- Write trip-visible or author-only journal entries and attach photos
- Search trip content the signed-in user is allowed to see
- Discover Vietnam places on a map, filter by city, category, and nearby location, then save favorites or add a place to a trip after login
- Review a catalog place with photos to earn pearls, then unlock or buy in-app avatar, theme, badge, and frame items
- Review an annual personal overview and a trip dashboard

Out of scope for the current product: ticket or hotel booking, online payments, public social feeds, AI, realtime chat, native mobile apps, and offline mode.

## Architecture

The app is a modular monolith.

| Layer | Stack | Role |
| --- | --- | --- |
| Web UI | React, TypeScript, Vite, Leaflet | SPA on port 5173 in development |
| API | Java 21, Spring Boot 3.4, Maven | REST under `/api/v1`, GraphQL at `/graphql` |
| Database | PostgreSQL 16 | Source of truth; schema owned by Flyway |
| Search | Elasticsearch 8.17 | Destination and trip-content search |
| Media | Local files | Journal and review photos under `MEDIA_DIRECTORY` |

PostgreSQL stores application data. Elasticsearch is rebuilt from PostgreSQL when the API starts. GraphQL serves aggregated read views such as the trip dashboard and annual overview. Most create/update operations use REST.

The frontend calls `VITE_API_URL` (default `http://localhost:8080/api/v1`). GraphQL requests strip the `/api/v1` suffix and call `/graphql` on the same API origin, so a deployed API URL must end with `/api/v1`.

## Requirements

- Java 21
- Maven 3.9+
- Node.js 20+
- Docker Desktop with Docker Compose

## Local development

Run commands from the project root unless noted otherwise.

1. Start PostgreSQL and Elasticsearch:

```powershell
docker compose up -d postgres elasticsearch
```

2. Start the API on port 8080, from `backend`:

```powershell
mvn spring-boot:run
```

3. Start the web UI on port 5173, from `frontend`:

```powershell
npm install
npm run dev
```

4. Open [http://localhost:5173](http://localhost:5173). The API is at [http://localhost:8080](http://localhost:8080).

On the first start, Flyway creates the schema. The catalog then contains only seed places. Restore the dump below to load the full catalog, users, trips, and review photos.

## Restore data

Do this after the backend has started at least once so the schema exists, then stop the backend.

```powershell
docker cp data\travel-journal-data.dump travel-journal-postgres:/tmp/travel-journal-data.dump
docker exec travel-journal-postgres psql -U travel -d travel_journal -c "TRUNCATE users, trips, destinations, reward_items CASCADE;"
docker exec travel-journal-postgres pg_restore -U travel -d travel_journal --data-only --disable-triggers --no-owner /tmp/travel-journal-data.dump
New-Item -ItemType Directory -Force backend\uploads | Out-Null
Copy-Item data\uploads\* backend\uploads\ -Force
```

Start the backend again so Elasticsearch rebuilds from PostgreSQL. The dump already contains the Riviu catalog, so skip the CSV import below if you restored this dump.

The dump includes password hashes. Treat it as private data.

## Import Riviu places

Use this when you want the food catalog from `riviu-places-moi.csv` without restoring the dump, or to add places that are not already in `destinations`.

The importer maps each CSV row into `destinations`:

- `category` becomes `FOOD`
- readable CSV `category` values are merged into `tags` so dish filters can use them
- `ward` is taken from `Phường` / `Xã` / `Thị trấn` in the address
- `source_url`, `slug`, `address_cu`, and `mapping` are not stored
- rows without name, address, or city are skipped
- duplicate `name` + `address` rows are skipped
- coordinates outside Vietnam are stored as empty

Do this after the backend has started at least once so the schema exists. PostgreSQL must be running.

```powershell
python tools\import_riviu_places.py --check
python tools\import_riviu_places.py
```

The default CSV path is `riviu-places-moi.csv` in the project root. The default database container is `travel-journal-postgres`. For the production Compose stack:

```powershell
python tools\import_riviu_places.py --container travel-journal-prod-postgres
```

Restart the backend after the import so Elasticsearch rebuilds from PostgreSQL. Destination changes are not picked up by the search outbox. A full catalog rebuild can take several minutes.

For the local API, stop it with `Ctrl+C`, then from `backend` run `mvn spring-boot:run` again.

```powershell
docker compose -f docker-compose.prod.yml restart backend
```

## Stop

Stop the frontend and backend with `Ctrl+C`. Stop the database and search services:

```powershell
docker compose stop postgres elasticsearch
```

## Configuration

Local defaults: PostgreSQL `travel` / `travel`, database `travel_journal`, API `http://localhost:8080`, UI `http://localhost:5173`.

| Variable | Used by | Default | Purpose |
| --- | --- | --- | --- |
| `DATABASE_URL` | API | `jdbc:postgresql://localhost:5432/travel_journal` | PostgreSQL JDBC URL |
| `DATABASE_USERNAME` | API | `travel` | Database user |
| `DATABASE_PASSWORD` | API | `travel` | Database password |
| `JWT_SECRET` | API | local development secret | HMAC key for access tokens; use a long random value |
| `ELASTICSEARCH_URL` | API | `http://localhost:9200` | Elasticsearch URL |
| `CORS_ORIGIN` | API | `http://localhost:5173` | Allowed browser origin |
| `MEDIA_DIRECTORY` | API | `./uploads` | Directory for uploaded photos |
| `SERVER_PORT` | API | `8080` | API listen port |
| `VITE_API_URL` | Web UI | `http://localhost:8080/api/v1` | API base URL, baked in at frontend build time |

Never commit real credentials. `.env` is gitignored.

## Deployment

Local `docker compose up` starts only PostgreSQL and Elasticsearch. Production needs the API, the built web UI, persistent uploads, and secrets that are not the local defaults.

### Production checklist

- Set a unique `JWT_SECRET` and database password
- Set `CORS_ORIGIN` to the public web origin, for example `https://journal.example.com`
- Persist PostgreSQL data and `MEDIA_DIRECTORY`
- Keep PostgreSQL and Elasticsearch off the public internet
- Serve the UI over HTTPS in front of the app when it is public
- Build the frontend with a `VITE_API_URL` that ends in `/api/v1`

### Manual server deploy

1. Build the API JAR, from `backend`:

```powershell
mvn --batch-mode -DskipTests package
```

The JAR is `backend/target/travel-journal-api-0.1.0.jar`.

2. Build the web UI, from `frontend`. Use the public API URL if the UI and API are on different origins. Use `/api/v1` if a reverse proxy serves both on one origin:

```powershell
$env:VITE_API_URL = "/api/v1"
npm ci
npm run build
```

Static files are written to `frontend/dist`.

3. Run PostgreSQL 16 and Elasticsearch 8.17. Point the API at them with `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and `ELASTICSEARCH_URL`.

4. Start the API with production environment variables, for example:

```powershell
$env:DATABASE_URL = "jdbc:postgresql://127.0.0.1:5432/travel_journal"
$env:DATABASE_USERNAME = "travel"
$env:DATABASE_PASSWORD = "replace-with-a-strong-password"
$env:JWT_SECRET = "replace-with-a-long-random-secret-at-least-32-chars"
$env:ELASTICSEARCH_URL = "http://127.0.0.1:9200"
$env:CORS_ORIGIN = "https://journal.example.com"
$env:MEDIA_DIRECTORY = "/var/lib/travel-journal/uploads"
java -jar backend\target\travel-journal-api-0.1.0.jar
```

Flyway applies migrations on startup. The API rebuilds Elasticsearch from PostgreSQL when it becomes ready.

5. Serve `frontend/dist` with nginx (or another static server) and proxy API traffic to the backend. [frontend/nginx.conf](frontend/nginx.conf) is the container config; on a host, change `backend:8080` to `127.0.0.1:8080`:

```nginx
server {
  listen 80;
  client_max_body_size 12m;
  root /var/www/travel-journal;
  index index.html;

  location /api/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header Authorization $http_authorization;
  }

  location /graphql {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header Authorization $http_authorization;
  }

  location / {
    try_files $uri $uri/ /index.html;
  }
}
```

6. After Flyway has created the schema, restore `data/travel-journal-data.dump` and copy `data/uploads` into `MEDIA_DIRECTORY` if you want the sample catalog and photos. Restart the API afterward so search rebuilds.

### Docker Compose deploy

[docker-compose.prod.yml](docker-compose.prod.yml) builds the API and web UI and starts PostgreSQL, Elasticsearch, the backend, and nginx. Only the web port is published. nginx serves the SPA and proxies `/api/` and `/graphql` to the backend.

1. Create a `.env` file in the project root:

```dotenv
POSTGRES_PASSWORD=replace-with-a-strong-password
JWT_SECRET=replace-with-a-long-random-secret-at-least-32-chars
CORS_ORIGIN=http://localhost
WEB_PORT=80
```

Set `CORS_ORIGIN` to the origin users open in the browser. If `WEB_PORT` is `8080`, use `http://localhost:8080` for a local smoke test.

2. Build and start the stack:

```powershell
docker compose -f docker-compose.prod.yml up -d --build
```

3. Open `http://localhost` (or `http://localhost:<WEB_PORT>`). Discovery uses the seed catalog until you restore data or import Riviu places.

4. Optional: restore the dump after the backend is healthy. Stop is not required for `pg_restore`, but restart the backend afterward so Elasticsearch rebuilds. To load only the food catalog, use [Import Riviu places](#import-riviu-places) instead.

```powershell
docker cp data\travel-journal-data.dump travel-journal-prod-postgres:/tmp/travel-journal-data.dump
docker exec travel-journal-prod-postgres psql -U travel -d travel_journal -c "TRUNCATE users, trips, destinations, reward_items CASCADE;"
docker exec travel-journal-prod-postgres pg_restore -U travel -d travel_journal --data-only --disable-triggers --no-owner /tmp/travel-journal-data.dump
docker cp data\uploads\. travel-journal-prod-backend:/app/uploads/
docker compose -f docker-compose.prod.yml restart backend
```

If you overrode `POSTGRES_USER` or `POSTGRES_DB`, use those values in the restore commands.

5. Stop the production stack:

```powershell
docker compose -f docker-compose.prod.yml down
```

Named volumes keep database, search, and upload data unless you add `-v`.
