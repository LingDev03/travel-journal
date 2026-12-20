CREATE TABLE itinerary_days (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    title VARCHAR(120),
    description VARCHAR(1000),
    sort_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT itinerary_days_trip_date_unique UNIQUE (trip_id, date)
);
CREATE INDEX itinerary_days_trip_order_idx ON itinerary_days(trip_id, date, sort_order);

CREATE TABLE locations (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    address VARCHAR(400),
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    category VARCHAR(40) NOT NULL DEFAULT 'OTHER',
    created_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT locations_latitude_range CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT locations_longitude_range CHECK (longitude BETWEEN -180 AND 180)
);
CREATE INDEX locations_trip_name_idx ON locations(trip_id, name);

CREATE TABLE activities (
    id UUID PRIMARY KEY,
    itinerary_day_id UUID NOT NULL REFERENCES itinerary_days(id) ON DELETE CASCADE,
    location_id UUID REFERENCES locations(id) ON DELETE SET NULL,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(2000),
    start_time TIME,
    end_time TIME,
    category VARCHAR(40) NOT NULL DEFAULT 'OTHER',
    estimated_cost NUMERIC(14,2),
    notes VARCHAR(1000),
    created_by UUID NOT NULL REFERENCES users(id),
    sort_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT activities_time_order CHECK (start_time IS NULL OR end_time IS NULL OR end_time > start_time),
    CONSTRAINT activities_cost_nonnegative CHECK (estimated_cost IS NULL OR estimated_cost >= 0)
);
CREATE INDEX activities_day_order_idx ON activities(itinerary_day_id, sort_order, start_time);
