-- Postgres init script (executed once on fresh volume).
-- We avoid CREATE DATABASE smarthome because POSTGRES_DB already creates it.

-- Create databases for microservices (idempotent).

SELECT format('CREATE DATABASE %I', 'smarthome')
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'smarthoum')\gexec

SELECT format('CREATE DATABASE %I', 'device_db')
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'device_db')\gexec

SELECT format('CREATE DATABASE %I', 'telemetry_db')
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'telemetry_db')\gexec

-- Connect to monolith DB
\c smarthome;

-- Create the sensors table
CREATE TABLE IF NOT EXISTS sensors (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(50) NOT NULL,
    location VARCHAR(100) NOT NULL,
    value FLOAT DEFAULT 0,
    unit VARCHAR(20),
    status VARCHAR(20) NOT NULL DEFAULT 'inactive',
    last_updated TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Create indexes for common queries
CREATE INDEX IF NOT EXISTS idx_sensors_type ON sensors(type);
CREATE INDEX IF NOT EXISTS idx_sensors_location ON sensors(location);
CREATE INDEX IF NOT EXISTS idx_sensors_status ON sensors(status);

-- Seed a few legacy sensors for demo (idempotent).
-- We use fixed ids to align with temperature-api mapping:
--   1 -> Living Room, 3 -> Kitchen
INSERT INTO sensors (id, name, type, location, unit, status, value, last_updated, created_at)
VALUES
  (1, 'Legacy temperature sensor', 'temperature', 'Living Room', 'C', 'active', 0, NOW(), NOW()),
  (3, 'Legacy temperature sensor', 'temperature', 'Kitchen', 'C', 'active', 0, NOW(), NOW())
ON CONFLICT (id) DO UPDATE
SET name = EXCLUDED.name,
    type = EXCLUDED.type,
    location = EXCLUDED.location,
    unit = EXCLUDED.unit;

-- Keep sequence in sync when inserting explicit ids
SELECT setval('sensors_id_seq', (SELECT COALESCE(MAX(id), 1) FROM sensors));

-- Seed corresponding legacy "devices" in device-service DB (transition period).
\c device_db;

CREATE TABLE IF NOT EXISTS devices (
  id UUID PRIMARY KEY,
  house_id UUID NOT NULL,
  device_type VARCHAR(64) NOT NULL,
  serial_number VARCHAR(128) NOT NULL UNIQUE,
  name VARCHAR(256),
  location VARCHAR(128),
  protocol VARCHAR(32),
  status VARCHAR(32) NOT NULL,
  legacy_sensor_id INTEGER,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_devices_house_id ON devices(house_id);

-- Fixed house id used in docs/scenario
-- house_id = 2f0d2f65-2d03-4f5d-8e9e-7c2d3ad0b9aa
INSERT INTO devices (id, house_id, device_type, serial_number, name, location, protocol, status, legacy_sensor_id, created_at)
VALUES
  ('11111111-1111-1111-1111-111111111111', '2f0d2f65-2d03-4f5d-8e9e-7c2d3ad0b9aa', 'TEMPERATURE', 'SN-LEGACY-TEMP-0001', 'Legacy temperature sensor', 'Living Room', NULL, 'OFFLINE', 1, NOW()),
  ('33333333-3333-3333-3333-333333333333', '2f0d2f65-2d03-4f5d-8e9e-7c2d3ad0b9aa', 'TEMPERATURE', 'SN-LEGACY-TEMP-0002', 'Legacy temperature sensor', 'Kitchen', NULL, 'OFFLINE', 3, NOW())
ON CONFLICT (serial_number) DO UPDATE
SET house_id = EXCLUDED.house_id,
    device_type = EXCLUDED.device_type,
    name = EXCLUDED.name,
    location = EXCLUDED.location,
    protocol = EXCLUDED.protocol,
    status = EXCLUDED.status,
    legacy_sensor_id = EXCLUDED.legacy_sensor_id;

-- Seed legacy mapping for telemetry-service (so it can poll without calling device-service).
\c telemetry_db;

CREATE TABLE IF NOT EXISTS legacy_device_mappings (
  legacy_sensor_id INTEGER PRIMARY KEY,
  device_id UUID NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO legacy_device_mappings (legacy_sensor_id, device_id, created_at)
VALUES
  (1, '11111111-1111-1111-1111-111111111111', NOW()),
  (3, '33333333-3333-3333-3333-333333333333', NOW())
ON CONFLICT (legacy_sensor_id) DO UPDATE
SET device_id = EXCLUDED.device_id;