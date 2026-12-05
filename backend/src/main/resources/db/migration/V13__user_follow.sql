-- Following users (#59). Follow someone on their profile: when they add a new craft you get
-- an in-app notification (V12 bell), and the home page shows their latest crafts.

CREATE TABLE user_follow (
    follower_id  BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    followed_id  BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),

    PRIMARY KEY (follower_id, followed_id),        -- follow someone at most once
    CONSTRAINT user_follow_not_self CHECK (follower_id <> followed_id)
);
-- "Who follows mert?" (new craft notifications, follower count). The primary key already
-- covers "whom does seda follow?" because follower_id is its first column.
CREATE INDEX user_follow_followed_idx ON user_follow (followed_id);

-- New notification type. A CHECK constraint cannot be edited, so drop it and add it again.
ALTER TABLE notification DROP CONSTRAINT notification_type_check;
ALTER TABLE notification ADD CONSTRAINT notification_type_check CHECK (type IN
    ('CRAFT_REMOVED', 'ACCOUNT_SUSPENDED', 'REPORT_REVIEWED', 'NEW_CRAFT'));
