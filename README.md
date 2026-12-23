# Travel Journal

## Yêu cầu

- Java 21
- Maven 3.9+
- Node.js 20+
- Docker Desktop với Docker Compose

## Chạy local

Chạy các lệnh từ thư mục gốc của project, trừ khi ghi chú khác.

1. Bật PostgreSQL và Elasticsearch:

```powershell
docker compose up -d postgres elasticsearch
```

2. Chạy API (cổng 8080), từ thư mục `backend`:

```powershell
mvn spring-boot:run
```

3. Chạy giao diện web (cổng 5173), từ thư mục `frontend`:

```powershell
npm install
npm run dev
```

4. Mở [http://localhost:5173](http://localhost:5173). API ở [http://localhost:8080](http://localhost:8080).

Lần chạy đầu, Flyway tạo schema. Catalog lúc đó chỉ có dữ liệu seed. Để có catalog đầy đủ, user, chuyến đi và ảnh review, restore dump ở bước dưới.

## Restore dữ liệu

Làm sau khi backend đã chạy ít nhất một lần (schema đã có), rồi dừng backend.

```powershell
docker cp data\travel-journal-data.dump travel-journal-postgres:/tmp/travel-journal-data.dump
docker exec travel-journal-postgres psql -U travel -d travel_journal -c "TRUNCATE users, trips, destinations, reward_items CASCADE;"
docker exec travel-journal-postgres pg_restore -U travel -d travel_journal --data-only --disable-triggers --no-owner /tmp/travel-journal-data.dump
New-Item -ItemType Directory -Force backend\uploads | Out-Null
Copy-Item data\uploads\* backend\uploads\ -Force
```

Chạy lại backend để Elasticsearch rebuild từ PostgreSQL. Không import lại CSV nếu đã restore dump này.

## Dừng

Dừng frontend và backend bằng `Ctrl+C`. Dừng database và search:

```powershell
docker compose stop postgres elasticsearch
```

## Cấu hình

Mặc định local: PostgreSQL `travel` / `travel`, database `travel_journal`. Có thể ghi đè bằng `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `JWT_SECRET`, `ELASTICSEARCH_URL`, `CORS_ORIGIN`, và `MEDIA_DIRECTORY`.
