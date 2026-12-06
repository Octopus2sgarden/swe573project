-- Reporting users and comments (FR-7.8; Seda's decision, 5 Dec 2026).
-- Crafts keep their own table (craft_report, V12), so the working craft reports are not changed.
-- A report here is about a USER (from their profile) or a COMMENT (from the craft page).
-- For a comment, reported_user_id is the comment's author: "suspend" then works the same way for both.
-- Admin decisions: dismiss, remove the comment (only for comments), or suspend (block) the user.

CREATE TABLE user_report (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    target_type       VARCHAR(10)  NOT NULL,
    reported_user_id  BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    comment_id        BIGINT       REFERENCES comment (id) ON DELETE CASCADE,
    reporter_id       BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    reason            VARCHAR(20)  NOT NULL,
    note              TEXT,
    status            VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- Filled in when an admin reviews the report.
    reviewed_by       BIGINT       REFERENCES app_user (id) ON DELETE SET NULL,
    reviewed_at       TIMESTAMPTZ,
    resolution        VARCHAR(20),
    admin_note        TEXT,

    CONSTRAINT user_report_target_check CHECK (target_type IN ('USER', 'COMMENT')),
    -- A comment report must name the comment; a user report must not.
    CONSTRAINT user_report_comment_check CHECK ((target_type = 'COMMENT') = (comment_id IS NOT NULL)),
    -- Nobody reports themselves (the service checks it too; this is the last line of defence).
    CONSTRAINT user_report_not_self CHECK (reported_user_id <> reporter_id),
    -- Same reasons as craft reports (Seda, 5 Dec 2026).
    CONSTRAINT user_report_reason_check CHECK (reason IN
        ('INACCURATE', 'CULTURAL', 'INAPPROPRIATE', 'COPYRIGHT', 'SPAM', 'OTHER')),
    CONSTRAINT user_report_status_check CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT user_report_resolution_check CHECK (resolution IS NULL OR resolution IN
        ('DISMISSED', 'COMMENT_REMOVED', 'USER_SUSPENDED')),
    CONSTRAINT user_report_note_length CHECK (note IS NULL OR length(note) <= 1000)
);
-- The admin list: open reports, oldest first.
CREATE INDEX user_report_status_idx ON user_report (status, created_at DESC);
-- "Suspend" closes every open report about that person.
CREATE INDEX user_report_reported_user_idx ON user_report (reported_user_id) WHERE status = 'OPEN';
-- One open report per reporter and target (pressing "Report" twice does not create two), as in V12.
CREATE UNIQUE INDEX user_report_one_open_user_idx ON user_report (reported_user_id, reporter_id)
    WHERE status = 'OPEN' AND target_type = 'USER';
CREATE UNIQUE INDEX user_report_one_open_comment_idx ON user_report (comment_id, reporter_id)
    WHERE status = 'OPEN';

-- New notification type: the author learns that an admin removed their comment.
-- A CHECK constraint cannot be edited, so drop it and add it again (as in V13).
ALTER TABLE notification DROP CONSTRAINT notification_type_check;
ALTER TABLE notification ADD CONSTRAINT notification_type_check CHECK (type IN
    ('CRAFT_REMOVED', 'ACCOUNT_SUSPENDED', 'REPORT_REVIEWED', 'NEW_CRAFT', 'COMMENT_REMOVED'));
