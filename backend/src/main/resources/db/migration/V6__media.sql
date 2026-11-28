-- Media for crafts (#35, #56). See wiki "Database-Schema".
-- Photos are files in file storage (a Docker volume); the database keeps only the file key.

CREATE TABLE craft_image (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id      BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    uploaded_by   BIGINT       REFERENCES app_user (id) ON DELETE SET NULL,
    file_key      VARCHAR(200) NOT NULL UNIQUE,
    content_type  VARCHAR(20)  NOT NULL,
    size_bytes    INT          NOT NULL,
    caption       VARCHAR(200),
    credit        VARCHAR(200),
    is_cover      BOOLEAN      NOT NULL DEFAULT false,
    sort_order    INT          NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- NFR-2.5: only image types, at most 5 MB.
    CONSTRAINT craft_image_type_check CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
    CONSTRAINT craft_image_size_check CHECK (size_bytes > 0 AND size_bytes <= 5242880)
);

-- Detail page: the photos of one craft in order.
CREATE INDEX craft_image_craft_idx ON craft_image (craft_id, sort_order);
-- A craft has at most one cover photo (a partial unique index).
CREATE UNIQUE INDEX craft_image_one_cover_idx ON craft_image (craft_id) WHERE is_cover;

-- A production step can show one of the craft's photos (planned in V3).
ALTER TABLE production_step
    ADD COLUMN image_id BIGINT REFERENCES craft_image (id) ON DELETE SET NULL;

-- Video links (#56) and sources: small lists that belong to one craft.
CREATE TABLE craft_video (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id    BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    url         VARCHAR(500) NOT NULL,
    title       VARCHAR(200),
    sort_order  INT          NOT NULL DEFAULT 0
);
CREATE INDEX craft_video_craft_idx ON craft_video (craft_id);

CREATE TABLE craft_source (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id    BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    title       VARCHAR(300) NOT NULL,
    url         VARCHAR(500),
    sort_order  INT          NOT NULL DEFAULT 0
);
CREATE INDEX craft_source_craft_idx ON craft_source (craft_id);
