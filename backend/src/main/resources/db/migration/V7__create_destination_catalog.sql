CREATE TABLE destinations (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1200) NOT NULL,
    address VARCHAR(400) NOT NULL,
    city VARCHAR(120) NOT NULL,
    country VARCHAR(120) NOT NULL,
    category VARCHAR(40) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    tags TEXT NOT NULL DEFAULT '',
    image_url VARCHAR(1000),
    source VARCHAR(80) NOT NULL,
    CONSTRAINT destinations_name_address_unique UNIQUE (name, address)
);
CREATE INDEX destinations_city_country_idx ON destinations(country, city);
CREATE INDEX destinations_category_idx ON destinations(category);

CREATE TABLE destination_favorites (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    destination_id UUID NOT NULL REFERENCES destinations(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, destination_id)
);

INSERT INTO destinations (id, name, description, address, city, country, category, latitude, longitude, tags, source) VALUES
('00000000-0000-4000-8000-000000000001','Đại Nội Huế','Quần thể cung điện và thành quách của triều Nguyễn bên bờ sông Hương.','Phú Hậu, Huế','Huế','Việt Nam','CULTURE',16.4698,107.5786,'di sản, lịch sử, kiến trúc','curated-seed'),
('00000000-0000-4000-8000-000000000002','Chùa Thiên Mụ','Ngôi chùa cổ nổi bật với tháp Phước Duyên nhìn ra sông Hương.','Kim Long, Huế','Huế','Việt Nam','CULTURE',16.4538,107.5440,'chùa, di sản, sông Hương','curated-seed'),
('00000000-0000-4000-8000-000000000003','Cầu Rồng','Cây cầu biểu tượng bắc qua sông Hàn, thường có trình diễn phun lửa cuối tuần.','An Hải Tây, Đà Nẵng','Đà Nẵng','Việt Nam','SIGHTSEEING',16.0610,108.2270,'cầu, sông Hàn, biểu tượng','curated-seed'),
('00000000-0000-4000-8000-000000000004','Bán đảo Sơn Trà','Bán đảo xanh với cung đường ven biển và nhiều điểm ngắm toàn cảnh Đà Nẵng.','Sơn Trà, Đà Nẵng','Đà Nẵng','Việt Nam','NATURE',16.1238,108.2760,'biển, thiên nhiên, cung đường','curated-seed'),
('00000000-0000-4000-8000-000000000005','Phố cổ Hội An','Khu phố cổ với nhà gỗ, hội quán và đèn lồng bên sông Hoài.','Minh An, Hội An','Hội An','Việt Nam','CULTURE',15.8801,108.3380,'di sản, phố cổ, đèn lồng','curated-seed'),
('00000000-0000-4000-8000-000000000006','Hồ Hoàn Kiếm','Hồ trung tâm Hà Nội, kết nối phố đi bộ, đền Ngọc Sơn và khu phố cổ.','Hàng Trống, Hoàn Kiếm','Hà Nội','Việt Nam','SIGHTSEEING',21.0287,105.8522,'hồ, phố đi bộ, trung tâm','curated-seed'),
('00000000-0000-4000-8000-000000000007','Văn Miếu – Quốc Tử Giám','Di tích lịch sử gắn với trường đại học đầu tiên của Việt Nam.','Văn Miếu, Đống Đa','Hà Nội','Việt Nam','CULTURE',21.0278,105.8355,'lịch sử, kiến trúc, giáo dục','curated-seed'),
('00000000-0000-4000-8000-000000000008','Vịnh Hạ Long','Vùng vịnh nổi tiếng với các đảo đá vôi và hoạt động tham quan trên biển.','Hạ Long','Hạ Long','Việt Nam','NATURE',20.9101,107.1839,'vịnh, biển, di sản','curated-seed'),
('00000000-0000-4000-8000-000000000009','Chợ Bến Thành','Khu chợ lâu đời ở trung tâm Thành phố Hồ Chí Minh, có ẩm thực và hàng thủ công.','Bến Thành, Quận 1','Thành phố Hồ Chí Minh','Việt Nam','SHOPPING',10.7725,106.6980,'chợ, ẩm thực, mua sắm','curated-seed'),
('00000000-0000-4000-8000-000000000010','Nhà thờ Đức Bà Sài Gòn','Công trình kiến trúc Pháp ở khu vực trung tâm thành phố.','Công xã Paris, Quận 1','Thành phố Hồ Chí Minh','Việt Nam','CULTURE',10.7798,106.6990,'kiến trúc, lịch sử, trung tâm','curated-seed'),
('00000000-0000-4000-8000-000000000011','Hồ Xuân Hương','Hồ trung tâm Đà Lạt với đường dạo bộ, vườn hoa và quán cà phê lân cận.','Phường 1, Đà Lạt','Đà Lạt','Việt Nam','NATURE',11.9404,108.4383,'hồ, đi bộ, cà phê','curated-seed'),
('00000000-0000-4000-8000-000000000012','Ga Đà Lạt','Nhà ga cổ có kiến trúc mái nhọn đặc trưng và tuyến tàu tham quan ngắn.','Quang Trung, Đà Lạt','Đà Lạt','Việt Nam','CULTURE',11.9465,108.4580,'nhà ga, kiến trúc, lịch sử','curated-seed'),
('00000000-0000-4000-8000-000000000013','Shibuya Crossing','Giao lộ nổi tiếng giữa các tuyến phố mua sắm và giải trí ở Tokyo.','Shibuya, Tokyo','Tokyo','Nhật Bản','SIGHTSEEING',35.6595,139.7005,'giao lộ, mua sắm, thành phố','curated-seed'),
('00000000-0000-4000-8000-000000000014','Fushimi Inari Taisha','Đền Thần đạo nổi tiếng với những cổng torii đỏ chạy dọc sườn núi.','Fukakusa Yabunouchicho, Kyoto','Kyoto','Nhật Bản','CULTURE',34.9671,135.7727,'đền, torii, đi bộ','curated-seed'),
('00000000-0000-4000-8000-000000000015','Rừng tre Arashiyama','Lối đi bộ giữa rừng tre xanh ở phía tây Kyoto.','Sagaogurayama Tabuchiyamacho, Kyoto','Kyoto','Nhật Bản','NATURE',35.0170,135.6713,'tre, thiên nhiên, đi bộ','curated-seed'),
('00000000-0000-4000-8000-000000000016','Chợ Nishiki','Con phố chợ có nhiều quầy hàng thực phẩm và đặc sản Kyoto.','Nakagyo Ward, Kyoto','Kyoto','Nhật Bản','FOOD',35.0050,135.7648,'ẩm thực, chợ, đặc sản','curated-seed');
