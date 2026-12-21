ALTER TABLE users ADD COLUMN pearl_balance INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN equipped_avatar VARCHAR(40) NOT NULL DEFAULT 'letter';
ALTER TABLE users ADD COLUMN equipped_theme VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE users ADD COLUMN equipped_badge VARCHAR(40);
ALTER TABLE users ADD COLUMN equipped_frame VARCHAR(40);
ALTER TABLE users ADD CONSTRAINT users_pearl_balance_nonnegative CHECK (pearl_balance >= 0);

CREATE TABLE destination_reviews (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    destination_id UUID NOT NULL REFERENCES destinations(id) ON DELETE CASCADE,
    content VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT destination_reviews_user_destination_unique UNIQUE (user_id, destination_id),
    CONSTRAINT destination_reviews_content_length CHECK (char_length(btrim(content)) >= 20)
);

CREATE TABLE destination_review_media (
    id UUID PRIMARY KEY,
    review_id UUID NOT NULL REFERENCES destination_reviews(id) ON DELETE CASCADE,
    uploaded_by UUID NOT NULL REFERENCES users(id),
    storage_key VARCHAR(255) NOT NULL UNIQUE,
    file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT destination_review_media_size_positive CHECK (file_size > 0)
);
CREATE INDEX destination_review_media_review_idx ON destination_review_media(review_id);

CREATE TABLE destination_checkins (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    destination_id UUID NOT NULL REFERENCES destinations(id) ON DELETE CASCADE,
    review_id UUID NOT NULL REFERENCES destination_reviews(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, destination_id)
);

CREATE TABLE pearl_ledger (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    amount INTEGER NOT NULL,
    reason VARCHAR(20) NOT NULL,
    ref_id VARCHAR(80) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pearl_ledger_amount_nonzero CHECK (amount <> 0),
    CONSTRAINT pearl_ledger_reason_check CHECK (reason IN ('CHECKIN', 'PURCHASE'))
);
CREATE INDEX pearl_ledger_user_created_idx ON pearl_ledger(user_id, created_at DESC);

CREATE TABLE reward_items (
    id VARCHAR(40) PRIMARY KEY,
    kind VARCHAR(20) NOT NULL,
    name VARCHAR(80) NOT NULL,
    cost INTEGER NOT NULL,
    unlock_checkins INTEGER,
    asset_key VARCHAR(40) NOT NULL,
    CONSTRAINT reward_items_kind_check CHECK (kind IN ('AVATAR', 'THEME', 'BADGE', 'FRAME')),
    CONSTRAINT reward_items_cost_nonnegative CHECK (cost >= 0)
);

CREATE TABLE user_rewards (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    item_id VARCHAR(40) NOT NULL REFERENCES reward_items(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, item_id)
);

INSERT INTO reward_items (id, kind, name, cost, unlock_checkins, asset_key) VALUES
('letter', 'AVATAR', 'Chữ cái', 0, NULL, 'letter'),
('default', 'THEME', 'Xanh lá', 0, NULL, 'default'),
('compass', 'AVATAR', 'La bàn', 0, 3, 'compass'),
('boat', 'AVATAR', 'Thuyền', 0, 10, 'boat'),
('lantern', 'AVATAR', 'Đèn lồng', 0, 25, 'lantern'),
('pearl-avatar', 'AVATAR', 'Ngọc trai', 5, NULL, 'pearl'),
('lotus', 'AVATAR', 'Hoa sen', 8, NULL, 'lotus'),
('sunset', 'THEME', 'Hoàng hôn', 10, NULL, 'sunset'),
('night', 'THEME', 'Đêm', 12, NULL, 'night'),
('explorer', 'BADGE', 'Nhà khám phá', 6, NULL, 'explorer'),
('foodie', 'BADGE', 'Ẩm thực', 8, NULL, 'foodie'),
('gold', 'FRAME', 'Khung vàng', 7, NULL, 'gold'),
('pearl-frame', 'FRAME', 'Khung ngọc', 9, NULL, 'pearl');
