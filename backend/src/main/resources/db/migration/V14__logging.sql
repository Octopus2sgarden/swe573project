-- Activity logging (#64; NFR-5.1, FR-8.2). Design: wiki Database-Schema.
-- search_log (FR-6.6, FR-8.4) is left for future work (Seda, 5 Dec 2026).
-- Append-only: rows are written and read for statistics, never changed.

CREATE TABLE activity_log (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- SET NULL: the statistics stay when a user is deleted, only the name is gone.
    user_id      BIGINT      REFERENCES app_user (id) ON DELETE SET NULL,
    action       VARCHAR(30) NOT NULL,     -- LOGIN, CRAFT_CREATED, COMMENT_ADDED, ...
    target_type  VARCHAR(20),              -- CRAFT, USER, ... (what the action was about)
    target_id    BIGINT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- The admin dashboard always asks "since when?"
CREATE INDEX activity_log_created_idx ON activity_log (created_at);
