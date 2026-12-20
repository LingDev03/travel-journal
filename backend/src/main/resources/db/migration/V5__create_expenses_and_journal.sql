CREATE TABLE expenses (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    category VARCHAR(40) NOT NULL,
    paid_by UUID NOT NULL REFERENCES users(id),
    expense_date DATE NOT NULL,
    description VARCHAR(1000),
    split_type VARCHAR(20) NOT NULL,
    created_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT expenses_amount_positive CHECK (amount > 0)
);
CREATE INDEX expenses_trip_date_idx ON expenses(trip_id, expense_date DESC);
CREATE TABLE expense_shares (
    id UUID PRIMARY KEY,
    expense_id UUID NOT NULL REFERENCES expenses(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    owed_amount NUMERIC(14,2) NOT NULL,
    percentage NUMERIC(7,4),
    CONSTRAINT expense_shares_user_unique UNIQUE (expense_id, user_id),
    CONSTRAINT expense_shares_amount_nonnegative CHECK (owed_amount >= 0)
);

CREATE TABLE journal_entries (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES users(id),
    title VARCHAR(160) NOT NULL,
    content TEXT NOT NULL,
    entry_date DATE NOT NULL,
    visibility VARCHAR(20) NOT NULL DEFAULT 'TRIP',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX journal_trip_date_idx ON journal_entries(trip_id, entry_date DESC);

CREATE TABLE media (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    uploaded_by UUID NOT NULL REFERENCES users(id),
    storage_key VARCHAR(255) NOT NULL UNIQUE,
    file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT media_size_positive CHECK (file_size > 0)
);
CREATE INDEX media_trip_created_idx ON media(trip_id, created_at DESC);
CREATE TABLE journal_media (
    id UUID PRIMARY KEY,
    journal_entry_id UUID NOT NULL REFERENCES journal_entries(id) ON DELETE CASCADE,
    media_id UUID NOT NULL REFERENCES media(id) ON DELETE CASCADE,
    sort_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT journal_media_unique UNIQUE (journal_entry_id, media_id)
);
