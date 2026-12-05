-- Reports and in-app notifications (#48, instructor feedback 1 Dec 2026).
-- A user reports a craft; an admin reviews the report: dismiss it, remove the craft or
-- suspend the craft's author. The people involved get an in-app notification (bell in the header).

CREATE TABLE craft_report (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id     BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    reporter_id  BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    reason       VARCHAR(20)  NOT NULL,
    note         TEXT,
    status       VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- Filled in when an admin reviews the report.
    reviewed_by  BIGINT       REFERENCES app_user (id) ON DELETE SET NULL,
    reviewed_at  TIMESTAMPTZ,
    resolution   VARCHAR(20),
    admin_note   TEXT,

    CONSTRAINT craft_report_reason_check CHECK (reason IN
        ('INACCURATE', 'CULTURAL', 'INAPPROPRIATE', 'COPYRIGHT', 'SPAM', 'OTHER')),
    CONSTRAINT craft_report_status_check CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT craft_report_resolution_check CHECK (resolution IS NULL OR resolution IN
        ('DISMISSED', 'CRAFT_REMOVED', 'USER_SUSPENDED')),
    CONSTRAINT craft_report_note_length CHECK (note IS NULL OR length(note) <= 1000)
);
-- The admin list: open reports, newest first.
CREATE INDEX craft_report_status_idx ON craft_report (status, created_at DESC);
-- One open report per user and craft: pressing "Report" twice does not create two.
-- A partial index: closed reports do not count, so the same user can report again later.
CREATE UNIQUE INDEX craft_report_one_open_idx ON craft_report (craft_id, reporter_id) WHERE status = 'OPEN';

CREATE TABLE notification (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type        VARCHAR(20)  NOT NULL,
    message     TEXT         NOT NULL,
    -- Optional link target. SET NULL: a notification outlives the craft it was about.
    craft_id    BIGINT       REFERENCES craft (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    read_at     TIMESTAMPTZ,

    CONSTRAINT notification_type_check CHECK (type IN ('CRAFT_REMOVED', 'ACCOUNT_SUSPENDED', 'REPORT_REVIEWED'))
);
-- The bell asks "how many unread do I have?" on every page.
CREATE INDEX notification_user_idx ON notification (user_id, created_at DESC);
