CREATE TABLE users (
    id SERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL
);

CREATE TABLE trips (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    distance_km DOUBLE PRECISION NOT NULL CHECK (distance_km > 0),
    consumption DOUBLE PRECISION NOT NULL CHECK (consumption > 0),
    fuel_price DOUBLE PRECISION NOT NULL CHECK (fuel_price > 0),
    passengers INTEGER NOT NULL CHECK (passengers >= 1),
    total_cost DOUBLE PRECISION NOT NULL CHECK (total_cost >= 0),
    created_at BIGINT NOT NULL
);

CREATE TABLE receipts (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    station VARCHAR(255) NOT NULL DEFAULT '',
    liters DOUBLE PRECISION NOT NULL CHECK (liters > 0),
    price_per_liter DOUBLE PRECISION NOT NULL CHECK (price_per_liter > 0),
    odometer DOUBLE PRECISION NOT NULL CHECK (odometer >= 0),
    total_cost DOUBLE PRECISION NOT NULL CHECK (total_cost >= 0),
    created_at BIGINT NOT NULL
);

CREATE INDEX ix_trips_user_id ON trips(user_id);
CREATE INDEX ix_receipts_user_id ON receipts(user_id);
