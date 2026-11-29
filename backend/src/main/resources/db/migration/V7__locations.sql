-- Places on the map (#39). See wiki "Database-Schema" (planned there as V8; audit #57 moves to V8).
--
-- A location is a real place (a workshop, a museum, a market). craft_location links it to a
-- craft with a role: where the craft is practiced, can be seen, bought or learned, or exhibited.
-- Regions (Anatolia, ...) are something else: vocabulary terms in craft_term.

CREATE TABLE location (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(120)     NOT NULL,
    country     VARCHAR(80),
    region      VARCHAR(80),
    -- The app reads and writes plain numbers; PostGIS keeps the point in sync below.
    latitude    DOUBLE PRECISION NOT NULL,
    longitude   DOUBLE PRECISION NOT NULL,
    -- geography = coordinates on the earth (distances in metres, e.g. "crafts near me").
    -- GENERATED: computed by the database from latitude/longitude, so it can never disagree with them.
    point       geography(Point, 4326)
                GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography) STORED,
    created_by  BIGINT           REFERENCES app_user (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ      NOT NULL DEFAULT now(),

    CONSTRAINT location_latitude_check  CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT location_longitude_check CHECK (longitude BETWEEN -180 AND 180)
);

-- GiST = the index type for shapes and points; it makes map and distance queries fast (NFR-1.3).
CREATE INDEX location_point_idx ON location USING GIST (point);

CREATE TABLE craft_location (
    craft_id     BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    location_id  BIGINT       NOT NULL REFERENCES location (id) ON DELETE CASCADE,
    role         VARCHAR(10)  NOT NULL,
    note         VARCHAR(200),
    added_by     BIGINT       REFERENCES app_user (id) ON DELETE SET NULL,

    -- The same place can have several roles for one craft (a workshop where you can watch AND buy).
    PRIMARY KEY (craft_id, location_id, role),
    CONSTRAINT craft_location_role_check CHECK (role IN ('PRACTICED', 'SEEN', 'BOUGHT', 'LEARNED', 'EXHIBITED'))
);

-- The map asks "which crafts are at this place?".
CREATE INDEX craft_location_location_idx ON craft_location (location_id);
