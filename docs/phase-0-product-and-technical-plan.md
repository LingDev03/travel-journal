# Travel Journal — Phase 0: Phạm vi và thiết kế nền tảng

**Trạng thái:** Bản chốt để bắt đầu Phase 1  
**Phạm vi:** MVP cá nhân và nhóm, gồm tìm kiếm Elasticsearch và dashboard GraphQL.

## 1. Mục tiêu MVP

Người dùng có thể tạo tài khoản, tạo chuyến đi cá nhân hoặc nhóm, mời thành viên, cùng lập lịch trình, ghi và chia chi phí, lưu nhật ký cùng ảnh, tìm kiếm dữ liệu chuyến đi và xem dashboard tổng hợp. Ứng dụng chạy được bằng Docker Compose.

### Bao gồm

- Đăng ký, đăng nhập, hồ sơ cơ bản và kiểm soát truy cập theo chuyến đi.
- CRUD chuyến đi, thành viên và lời mời.
- Lịch trình theo ngày, hoạt động, địa điểm, timeline và bản đồ Leaflet/OpenStreetMap.
- Chi phí với chia đều, số tiền tùy chỉnh, tỷ lệ phần trăm và tổng kết thanh toán.
- Nhật ký theo ngày, ảnh và gallery cơ bản.
- Tìm kiếm Elasticsearch cho chuyến đi, địa điểm, hoạt động và nhật ký; có lọc, sắp xếp và phân trang.
- GraphQL query dashboard chuyến đi.
- Kiểm thử các quy tắc nghiệp vụ và phân quyền trọng yếu; tài liệu cài đặt.

### Chưa nằm trong MVP

Đặt vé/phòng, thanh toán trực tuyến, mạng xã hội công khai, trợ lý AI, ứng dụng mobile native, realtime/WebSocket, export PDF, offline, tích hợp lịch/thời tiết và thông báo nâng cao. In-app/email notification cơ bản có thể bổ sung sau khi luồng chính ổn định.

## 2. Vai trò và quyền

| Tác vụ | Owner | Admin | Member |
|---|---:|---:|---:|
| Xem chuyến đi và nội dung | Có | Có | Có |
| Sửa thông tin chuyến đi | Có | Có | Chỉ phần được cho phép; MVP mặc định không sửa metadata chuyến đi |
| Quản lý thành viên/lời mời | Có | Có | Không |
| Tạo/sửa/xóa hoạt động lịch trình | Có | Có | Có |
| Tạo/sửa/xóa khoản chi | Có | Có | Có; chỉ sửa/xóa khoản do mình tạo |
| Tạo/sửa/xóa nhật ký và ảnh | Có | Có | Có; chỉ sửa/xóa nội dung do mình tạo |
| Xóa chuyến đi | Có | Không | Không |
| Chuyển quyền Owner | Có | Không | Không |

Quy tắc truy cập áp dụng ở backend cho mọi REST/GraphQL resolver và tệp media. UUID khó đoán không được xem là cơ chế phân quyền. Guest chỉ truy cập trang đăng nhập/đăng ký; MVP không có nội dung công khai.

## 3. Luồng người dùng trọng yếu

1. Đăng ký/đăng nhập → vào danh sách chuyến đi.
2. Tạo chuyến đi → chọn Personal/Group, ngày, điểm đến, tiền tệ và ngân sách.
3. Với Group Trip: Owner mời bằng email; người được mời đăng nhập/đăng ký rồi chấp nhận.
4. Mở chuyến đi → thêm ngày, hoạt động và địa điểm; xem timeline/bản đồ.
5. Thành viên ghi khoản chi, chọn người trả và cách chia; xem số dư/thanh toán đề xuất.
6. Ghi nhật ký theo ngày, thêm ảnh và xem gallery.
7. Tìm kiếm dữ liệu có quyền truy cập; dashboard tổng hợp chuyến đi.

## 4. Mô hình dữ liệu ban đầu

PostgreSQL là nguồn dữ liệu nghiệp vụ chính. Các bảng dùng UUID, `created_at`/`updated_at` phù hợp, khóa ngoại và constraint; thời gian lưu UTC, ngày đi lưu kiểu `DATE`, tiền lưu decimal với currency rõ ràng.

| Thực thể | Trường chính và ràng buộc |
|---|---|
| `users` | `id`, `email` unique (chuẩn hóa lowercase), `password_hash`, `display_name`, `avatar_media_id?`, `bio`, timestamps |
| `trips` | `id`, `owner_id`, `name`, `description`, `destination`, `start_date`, `end_date`, `trip_type`, `visibility`, `status`, `budget?`, `currency`, `cover_media_id?`; `end_date >= start_date` |
| `trip_members` | `id`, `trip_id`, `user_id`, `role`, `status`, `joined_at`; unique `(trip_id,user_id)` |
| `trip_invitations` | `id`, `trip_id`, `email`, `token_hash`, `role`, `status`, `expires_at`, `invited_by`; tối đa một lời mời active cho email/chuyến đi |
| `itinerary_days` | `id`, `trip_id`, `date`, `title?`, `description?`, `sort_order`; unique `(trip_id,date)` |
| `locations` | `id`, `name`, `address`, `latitude`, `longitude`, `category`, `external_place_id?` |
| `activities` | `id`, `itinerary_day_id`, `location_id?`, `title`, `description`, `start_time?`, `end_time?`, `category`, `estimated_cost?`, `created_by`, `sort_order`; nếu có thời gian thì end > start |
| `expenses` | `id`, `trip_id`, `title`, `amount`, `currency`, `category`, `paid_by`, `expense_date`, `description?`, `split_type`, `created_by`; amount > 0 |
| `expense_shares` | `id`, `expense_id`, `user_id`, `owed_amount`, `percentage?`; tổng owed bằng amount; phần trăm bằng 100 khi dùng percentage |
| `journal_entries` | `id`, `trip_id`, `author_id`, `title`, `content`, `entry_date`, `visibility`, timestamps |
| `media` | `id`, `trip_id`, `uploaded_by`, `storage_key`, `file_name`, `mime_type`, `file_size`, `created_at`; không lưu file nhị phân trong DB |
| `journal_media` | `journal_entry_id`, `media_id`, `sort_order` |

Một hoạt động phải thuộc ngày trong khoảng ngày chuyến đi. Tổng chi phí chỉ cộng khoản cùng currency; MVP yêu cầu mỗi trip dùng một currency và expense currency phải khớp trip currency. Quy tắc làm tròn split lưu đến đơn vị nhỏ nhất của currency; phần dư được phân bổ xác định để tổng luôn khớp.

## 5. API contract sơ bộ

REST dùng prefix `/api/v1`, JSON, UUID, phân trang `page`/`size` và lỗi thống nhất `{code,message,details?,requestId}`. Auth và CRUD/upload dùng REST; GraphQL chỉ phục vụ truy vấn tổng hợp dashboard.

| Nhóm | Endpoint chính |
|---|---|
| Auth | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/forgot-password` |
| Profile | `GET /users/me`, `PATCH /users/me` |
| Trips | `GET/POST /trips`, `GET/PUT/DELETE /trips/{tripId}`, `POST /trips/{tripId}/archive`, `POST /trips/{tripId}/duplicate` (duplicate có thể để sau MVP nếu tiến độ cần cắt) |
| Members | `GET /trips/{tripId}/members`, `POST /trips/{tripId}/invitations`, `POST /invitations/{token}/accept`, `POST /invitations/{token}/decline`, `DELETE /trips/{tripId}/members/{userId}` |
| Itinerary | `GET /trips/{tripId}/itinerary`, `POST /trips/{tripId}/itinerary/days`, `POST /itinerary/days/{dayId}/activities`, `PUT/DELETE /activities/{activityId}`, `PATCH /activities/{activityId}/order` |
| Locations | `GET /locations/search?q=...`, `POST /trips/{tripId}/locations`, `GET /trips/{tripId}/locations` |
| Expenses | `GET/POST /trips/{tripId}/expenses`, `PUT/DELETE /expenses/{expenseId}`, `GET /trips/{tripId}/expenses/summary`, `GET /trips/{tripId}/expenses/settlement` |
| Journal/media | `GET/POST /trips/{tripId}/journal`, `GET/PUT/DELETE /journal/{entryId}`, `POST /trips/{tripId}/media`, `DELETE /media/{mediaId}` |
| Search | `GET /search?q=...&types=...&tripId=...&page=...&size=...` |

### GraphQL dashboard

Endpoint: `POST /graphql`. Schema chỉ read-only ở MVP:

```graphql
type Query {
  tripDashboard(tripId: ID!): TripDashboard!
}

type TripDashboard {
  trip: TripSummary!
  members: [MemberSummary!]!
  itinerary: [DaySummary!]!
  expenseSummary: ExpenseSummary!
  recentJournalEntries: [JournalSummary!]!
}
```

Resolver phải xác thực membership trước khi tải dữ liệu; phân trang/giới hạn cho danh sách; không cho phép query lồng không giới hạn. Lỗi quyền trả về mã lỗi ổn định, không làm lộ việc một trip riêng tư có tồn tại hay không.

## 6. Elasticsearch: index và đồng bộ

- Index phiên bản hóa: `trips_v1`, `locations_v1`, `activities_v1`, `journal_entries_v1`.
- Tài liệu index chứa `entityId`, `tripId`, loại, văn bản tìm kiếm, trường lọc/sort cần thiết và thời điểm cập nhật; không index password, token mời hoặc dữ liệu nhạy cảm.
- Với dữ liệu riêng tư, mỗi kết quả phải được giới hạn theo quyền user. MVP dùng quyền membership làm filter tại server, không tin `tripId` do client gửi để cấp quyền.
- PostgreSQL là nguồn chuẩn; cập nhật dữ liệu và ghi outbox event trong cùng transaction. Worker đồng bộ outbox sang Elasticsearch theo kiểu idempotent. Có lệnh/job reindex toàn bộ từ PostgreSQL để khôi phục index.
- Khi Elasticsearch tạm lỗi, CRUD vẫn hoạt động; search trả lỗi dịch vụ rõ ràng hoặc trạng thái unavailable, không trả kết quả stale không kiểm soát.
- Geocoding provider và quota chưa chốt ở Phase 0; adapter cần cho phép đổi nhà cung cấp. Bản đồ nền dùng Leaflet + OpenStreetMap.

## 7. Wireframe dạng cấu trúc

```text
Desktop shell
┌──────────────────────────────────────────────────────────────┐
│ Logo       Search trips, places, memories…      Profile      │
├──────────────┬───────────────────────────────────────────────┤
│ Trips        │ Page title                         Primary CTA │
│ Discover*    │ Filters / date range / status                  │
│ Profile      │ Trip cards or selected trip content            │
│              │                                               │
└──────────────┴───────────────────────────────────────────────┘
* Discover công khai chưa bật trong MVP.

Trip detail
┌──────────────────────────────────────────────────────────────┐
│ Cover · Trip name · dates · destination · members · actions  │
├──────────────────────────────────────────────────────────────┤
│ Overview | Itinerary | Map | Expenses | Journal | Members    │
├──────────────────────────────────────────────────────────────┤
│ Dashboard cards: budget/expenses · next activity · members   │
│ Content for active tab                                       │
└──────────────────────────────────────────────────────────────┘

Mobile: top bar + trip selector; tabs become horizontally scrollable;
cards stack vertically; map and timeline remain usable at narrow widths.
```

## 8. Definition of Ready cho Phase 1

- MVP scope, vai trò và các luồng chính đã được ghi nhận trong tài liệu này.
- Entity/constraint cốt lõi và quy ước API đã có điểm bắt đầu.
- Elasticsearch và GraphQL nằm trong MVP, với ranh giới trách nhiệm rõ.
- Các quyết định còn mở được ghi lại để xử lý khi triển khai: email/storage provider, refresh-token transport, geocoding provider, timezone hiển thị và chính sách retention.

## 9. Thứ tự triển khai được đề xuất sau Phase 0

1. Nền tảng, cấu hình môi trường, PostgreSQL migrations và quy ước API.
2. Auth, profile và authorization test.
3. Trip, membership và invitations.
4. Itinerary, locations và map.
5. Expenses và settlement.
6. Journal và media.
7. Search indexing/search API và GraphQL dashboard.
8. Hoàn thiện kiểm thử, tài liệu và phát hành MVP.

