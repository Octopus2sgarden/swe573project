-- Stories about a craft (instructor feedback, 1 Dec 2026). The person who added the craft
-- tells its story (written in the add form); other users can add their own stories too
-- (e.g. "my grandmother wove these"). Shown in a second tab next to the comments.
-- Unlike a comment, a story has an optional title, can be edited by its author, and is longer.
-- Soft delete (deleted_at), the same as comments: a later report can still point to it.

CREATE TABLE craft_story (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id    BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    author_id   BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title       VARCHAR(120),
    body        TEXT         NOT NULL CHECK (length(body) BETWEEN 1 AND 10000),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at  TIMESTAMPTZ
);
CREATE INDEX craft_story_craft_idx ON craft_story (craft_id, created_at);
