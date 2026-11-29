-- Community (#45, #46). Tables from the wiki "Database-Schema" (V9 community).
-- Only favorites (bookmark) and comments for now; follow, notification and report tables
-- are left out with their issues (#48, #59–#61, future work).

-- A user's favorite crafts (#46). One row per (user, craft): saving twice is impossible.
CREATE TABLE bookmark (
    user_id     BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    craft_id    BIGINT      NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, craft_id)
);
-- The craft page counts favorites per craft.
CREATE INDEX bookmark_craft_idx ON bookmark (craft_id);

-- Comments on a craft (#45). Soft delete (deleted_at): a reported comment keeps
-- something to point to, and the thread does not lose its order.
CREATE TABLE comment (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id    BIGINT      NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    author_id   BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    body        TEXT        NOT NULL CHECK (length(body) BETWEEN 1 AND 2000),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at  TIMESTAMPTZ
);
CREATE INDEX comment_craft_idx ON comment (craft_id, created_at);
