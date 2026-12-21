# Travel Journal — Roadmap theo đặc tả v2

**Cơ sở:** Product & Technical Specification v2 do người dùng cung cấp  
**Kiến trúc đích:** Modular Monolith, PostgreSQL là nguồn dữ liệu chuẩn  
**Trạng thái:** Phase 0–7 đã triển khai; Phase 8 là bước tiếp theo.

## Hướng sản phẩm

Travel Journal tập trung vào bốn luồng liền nhau: lập kế hoạch cá nhân/nhóm, phối hợp chuyến đi, khám phá địa điểm, và lưu nhật ký/hình ảnh. Elasticsearch là Search Service cho tìm kiếm; GraphQL là API cho truy vấn tổng hợp và quan hệ phức tạp. REST tiếp tục phục vụ CRUD và upload. PostgreSQL giữ dữ liệu nghiệp vụ gốc.

Không đưa đặt vé/phòng, thanh toán trực tuyến, AI/RAG, realtime chat hoặc ứng dụng native vào roadmap MVP.

## Hiện trạng làm mốc

- **Đã có:** React/TypeScript + Vite; Spring Boot/Java 21; PostgreSQL/Flyway; đăng ký/đăng nhập JWT; chuyến đi cá nhân/nhóm; thành viên/lời mời; lịch trình, hoạt động, bản đồ Leaflet; chi phí/chia tiền; nhật ký/ảnh; tìm kiếm nội dung Elasticsearch; GraphQL dashboard chuyến đi và tổng quan năm.
- **Đang ở mức MVP, cần hoàn thiện:** kiểm thử tự động và CI, chuẩn lỗi/API, vòng đời lời mời và phân quyền theo từng hành động, đồng bộ index bền vững, kiểm soát quyền tìm kiếm, cấu trúc GraphQL/DataLoader/pagination, trải nghiệm responsive.
- **Chưa có đúng nghĩa trong đặc tả v2:** kho `Destination` độc lập với địa điểm đã lưu vào một chuyến; Elasticsearch geo/facet/autocomplete/fuzzy đầy đủ và Transactional Outbox; activity feed; GraphQL DataLoader, pagination và giới hạn query.
- **Lưu ý stack:** Apollo Client, TanStack Query, Tailwind, React Hook Form, Zod, Zustand và Recharts là lựa chọn trong đặc tả. Chỉ chuyển đổi khi phase tương ứng có lợi ích rõ; không thay thư viện đồng loạt chỉ để khớp danh sách công nghệ.

## Các phase

### Phase 0 — Chốt hướng v2 và baseline

**Trạng thái: Hoàn tất.** Dùng tài liệu v2 làm nguồn yêu cầu; xác định modular monolith, ranh giới REST/GraphQL/Search, scope MVP và quyền riêng tư.

**Đầu ra:** roadmap này và danh sách hiện trạng để tránh làm lại các luồng đã chạy.

### Phase 1 — Nền tảng và độ tin cậy

**Mục tiêu:** làm cho các module hiện có có thể mở rộng an toàn.

**Tiến độ:** đã triển khai contract lỗi/request ID, test nền và workflow CI. Test PostgreSQL Testcontainers có trong build; lần chạy local hiện bị skip do Docker API trên Windows không được Testcontainers nhận diện, CI Linux sẽ chạy bước này.

- Rà soát cấu trúc module backend (`auth`, `user`, `trip`, `itinerary`, `expense`, `journal`, `search`, `graphql`, `infrastructure`).
- Chuẩn hóa lỗi API, validation, logging và cấu hình môi trường; giữ secret ngoài repo.
- Thêm test nền cho service, repository, REST security và migration; CI chạy build và test.
- Chốt các quy ước: UTC/timezone hiển thị, tiền tệ và làm tròn, phân trang, quyền truy cập.

**Hoàn tất khi:** build/test chạy tự động; lỗi đầu vào và lỗi quyền có contract ổn định; không có thay đổi dữ liệu production ngoài migration.

### Phase 2 — Trip và cộng tác nhóm

**Trạng thái: Đã triển khai.** Thêm activity feed có membership check và actor names, invitation expire/reinvite handling, invitation accept/decline events, trip duplication, tự cập nhật trạng thái theo ngày, cùng audit events cho trip, itinerary, expense, journal và media. Bản dựng frontend và backend verify đã qua; một Testcontainers repository test bị skip cục bộ vì Docker API không được nhận diện trên Windows.

**Mục tiêu:** hoàn chỉnh luồng nhiều thành viên theo permission matrix v2.

- Kiểm tra Owner/Admin/Member ở mọi endpoint; member chỉ sửa/xóa nội dung do mình tạo khi phù hợp.
- Hoàn thiện accept/decline/expire invitation, leave trip, đổi role, archive và xử lý trạng thái chuyến đi.
- Thêm activity log/feed: actor, action, entity, timestamp, metadata.
- Chốt các thiếu hụt quản lý chuyến như duplicate và cập nhật trạng thái theo ngày.

**Hoàn tất khi:** kiểm thử chứng minh user ngoài chuyến không đọc/sửa được; quyền Owner/Admin/Member khớp matrix; feed nêu được ai đã thay đổi gì. Cần bổ sung coverage chuyên biệt cho permission matrix và chạy Testcontainers trên CI trước khi xem là đạt đầy đủ Definition of Done.

### Phase 3 — Lịch trình, chi phí và kỷ niệm

**Trạng thái: Đã triển khai.** Giữ nguyên ID/creator khi chuyển hoạt động sang ngày khác; chặn sort order âm; tách logic chia tiền để kiểm tra tổng và phân bổ phần dư ổn định; giới hạn phần trăm mỗi người trong 0–100. Quy tắc ngày hoạt động/chi phí/nhật ký trong ngày chuyến, thời gian giao nhau, quyền nhật ký riêng tư và kiểm soát đọc media đã có từ trước và được giữ nguyên. Frontend build và 4 test mới đều qua. Full verify lần này bị treo ở test JWT sau lỗi Windows attach pipe của Java agent; cần chạy lại full suite trong CI hoặc môi trường Java ổn định.

**Mục tiêu:** củng cố các luồng cốt lõi đang có thành trải nghiệm nhất quán.

- Kiểm tra ngày hoạt động luôn nằm trong khoảng ngày chuyến; reorder/move hoạt động có quy tắc rõ.
- Hoàn thiện conflict warning và timeline/map trên màn hình hẹp.
- Kiểm thử chia đều/custom/percentage, xử lý phần dư và ràng buộc currency cùng trip.
- Rà soát nhật ký, quyền riêng tư, upload/đọc/xóa media và gallery.

**Hoàn tất khi:** nghiệp vụ quan trọng có test; tổng chia khớp chi phí; tệp riêng tư không truy cập được ngoài quyền chuyến/nhật ký. Cần bổ sung integration test riêng cho permission/media privacy và hoàn tất full suite trên CI.

### Phase 4 — Destination Discovery và dữ liệu địa điểm

**Trạng thái: Đã triển khai.** Thêm migration V7 và catalog seed 16 địa điểm Việt Nam/Nhật Bản; entity/repository/API tìm theo từ khóa, city/country/category, chi tiết, yêu thích cá nhân, và thêm destination vào `Location` thuộc trip. Giao diện Khám phá có bộ lọc, yêu thích, bản đồ và chọn chuyến để thêm địa điểm. Frontend build và backend package đều qua; chưa chạy migration trên database vì PostgreSQL cục bộ tại `localhost:5432` hiện không chạy.

**Mục tiêu:** tách khái niệm địa điểm du lịch có thể khám phá khỏi `Location` thuộc chuyến đi.

- Thiết kế entity `Destination`: tên, mô tả, địa chỉ, quốc gia/thành phố, danh mục, tọa độ, tags, ảnh và nguồn dữ liệu.
- Chốt nguồn dữ liệu seed/đóng góp và adapter geocoding; không tự gán rating/giá nếu nguồn không cung cấp.
- Cung cấp tìm kiếm cơ bản, chi tiết, lưu địa điểm yêu thích, thêm vào chuyến và xem bản đồ.
- Giữ liên kết `Activity -> Location` của chuyến hiện tại tương thích hoặc migration có kế hoạch.

**Hoàn tất khi:** catalog địa điểm hoạt động độc lập; người dùng có thể chọn địa điểm tìm thấy để lưu vào chuyến mà không nhập lại tọa độ.

### Phase 5 — Elasticsearch indexing và đồng bộ tin cậy

**Trạng thái: Đã triển khai.** Thêm outbox PostgreSQL V8, worker có lock transaction, retry exponential backoff, failed event tracking và thao tác requeue; các mutation trip/location/activity/journal ghi outbox trong transaction. Tạo concrete index generation `v2-000001` cùng aliases, explicit mappings cho nội dung chuyến và catalog, bootstrap/rebuild từ PostgreSQL. Backend package và test outbox chạy qua. Chưa xác nhận migration/worker end-to-end vì Docker Desktop pipe bị từ chối và PostgreSQL cục bộ không chạy.

**Mục tiêu:** nâng Search Service lên đúng kiến trúc v2.

- Versioned index và aliases cho `destinations`, `trips`, `activities`, `journal_entries`; explicit mappings/analyzer.
- PostgreSQL vẫn là nguồn chuẩn; ghi Outbox Event trong cùng transaction với cập nhật nghiệp vụ.
- Worker idempotent, retry, failed event tracking; lệnh/job rebuild index từ PostgreSQL.
- Tài liệu index tối thiểu hóa dữ liệu cá nhân và mang field đủ cho lọc quyền.

**Hoàn tất khi:** tạo/sửa/xóa PostgreSQL được phản ánh qua outbox; worker có thể retry; reindex khôi phục được index; lỗi Elasticsearch không làm hỏng CRUD.

### Phase 6 — Tìm kiếm nâng cao và bản đồ khám phá

**Trạng thái: Đã triển khai.** Search nội dung dùng multi-match, title boosting, phrase-prefix và fuzzy matching, membership/privacy filter ở server cùng sort ổn định theo ID. Destination Discovery dùng Elasticsearch để tìm mờ, autocomplete, lọc category/city/country/tag, facets và geo distance/bounding box; giao diện có facets, gợi ý, phân trang và tìm trong khung bản đồ/bán kính. Backend package và frontend build qua; có test validation tọa độ. Chưa chạy Elasticsearch/PostgreSQL integration tests vì Docker Desktop không truy cập được.

**Mục tiêu:** triển khai trải nghiệm search v2 trên Destination Discovery và nội dung được cấp quyền.

- Full-text/multi-match, boosting, fuzzy, autocomplete.
- Geo distance và bounding box; category/city/country/tags facets; price/rating chỉ khi dữ liệu đáng tin cậy.
- Pagination ổn định; relevance score kết hợp khớp tên, khoảng cách và tín hiệu có dữ liệu.
- Search service áp quyền membership/privacy ở server; không tin filter `tripId` từ client làm quyền truy cập.
- Kiểm thử mapping, analyzer, geo, aggregation, pagination, retry và rebuild.

**Hoàn tất khi:** các use case search có dữ liệu mẫu, test tự động và UI filter/empty/error/loading rõ ràng.

### Phase 7 — GraphQL API v2

**Trạng thái: Đã triển khai.** Bổ sung query GraphQL cho Destination Discovery, tổng quan cá nhân có pagination offset/limit (giới hạn tối đa 100 mục), và query depth/complexity caps. Gom truy vấn user, địa điểm và media thành các batch reads trong dashboard/overview; query trip dashboard vẫn kiểm tra membership trước khi trả dữ liệu, overview chỉ lấy chuyến người dùng đang tham gia. Backend package build đã qua. Chưa chạy GraphQL/PostgreSQL/Elasticsearch integration test do phụ thuộc dịch vụ ngoài chưa được xác nhận sẵn sàng.

**Mục tiêu:** mở rộng GraphQL từ các dashboard hiện tại thành read/query layer có ranh giới rõ.

- Schema cho Trip Dashboard, Personal Travel Timeline/Overview và Destination Discovery.
- Nested resolvers dùng DataLoader/batch query để tránh N+1; danh sách lớn có pagination.
- Tất cả resolver xác thực quyền tài nguyên; thêm query depth/complexity limit.
- Nếu cần mutation GraphQL, resolver gọi chung application service với REST; không tạo nghiệp vụ trùng lặp.
- Search có thể tích hợp qua Search Service, không truy cập Elasticsearch trực tiếp từ resolver.

**Hoàn tất khi:** query/mutation chính có schema test; kiểm chứng query count/N+1; pagination và quyền riêng tư được test.

### Phase 8 — Frontend tích hợp và hoàn thiện UX

**Mục tiêu:** đưa các module search, GraphQL và cộng tác thành giao diện thống nhất.

- Discovery/search, filter, map, favorites và thêm địa điểm vào chuyến.
- Dùng GraphQL thật cho dashboard/timeline; REST cho CRUD/upload; không giữ hai bản server state cạnh nhau.
- Hoàn thiện responsive, loading/error/empty states, form validation và khả năng truy cập cơ bản.
- Đánh giá việc đưa Apollo Client/TanStack Query/Zod/React Hook Form vào theo từng nhu cầu; tránh thay toàn bộ UI cùng lúc.

**Hoàn tất khi:** các luồng cá nhân/nhóm chạy end-to-end trên desktop và mobile; thao tác giữ đúng quyền.

### Phase 9 — Release Candidate

**Mục tiêu:** chứng minh MVP chạy lại được và vận hành được.

- Unit/integration/security tests; Elasticsearch và GraphQL tests; Testcontainers nếu môi trường CI hỗ trợ.
- Docker Compose health checks, cấu hình production profile, GitHub Actions build/test.
- Logging, tài liệu API/architecture/runbook, migration và reindex guide.
- Kiểm tra các success criteria v2 và xử lý lỗi chặn phát hành.

**Hoàn tất khi:** môi trường sạch có thể khởi động theo README; CI xanh; các critical test cases của đặc tả v2 đạt.

## Thứ tự thực hiện

1. **Tiếp theo:** Phase 8 — frontend tích hợp và hoàn thiện UX.
2. Phase 9 — release candidate.

Mỗi phase được triển khai/commit riêng; trước khi bắt đầu phase tiếp theo, ghi lại deliverable, thay đổi schema/API, kiểm tra đã chạy và phần còn thiếu. Các file trong `sources/` là tài liệu đồng bộ chỉ đọc.
