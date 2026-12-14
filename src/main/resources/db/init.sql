CREATE SCHEMA IF NOT EXISTS referral_service;

SET
    search_path TO referral_service,
    public;
DO $$ BEGIN
    CREATE TYPE friendship_request_status AS ENUM ('pending', 'accepted', 'rejected', 'cancelled');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;
CREATE TABLE
    IF NOT EXISTS users (
        id UUID PRIMARY KEY,
        login VARCHAR(255) UNIQUE NOT NULL,
        referral_code VARCHAR(8) UNIQUE NOT NULL,
        invited_by UUID REFERENCES users (id),
        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
        CONSTRAINT chk_users_not_invited_by_self CHECK (
            invited_by IS NULL
            OR invited_by <> id
        )
    );

CREATE TABLE
    IF NOT EXISTS friendship (
        id UUID PRIMARY KEY,
        user_id UUID NOT NULL REFERENCES users (id),
        friend_id UUID NOT NULL REFERENCES users (id),
        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
        CONSTRAINT chk_friendship_not_self CHECK (user_id <> friend_id),
        CONSTRAINT uq_friendship_pair UNIQUE (user_id, friend_id)
    );

CREATE TABLE
    IF NOT EXISTS friendship_request (
        id UUID PRIMARY KEY,
        sender_id UUID NOT NULL REFERENCES users (id),
        receiver_id UUID NOT NULL REFERENCES users (id),
        status friendship_request_status NOT NULL,
        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
        updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
        CONSTRAINT chk_request_not_self CHECK (sender_id <> receiver_id)
    );

CREATE INDEX IF NOT EXISTS idx_users_invited_by ON users (invited_by)
WHERE
    invited_by IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_friendship_user_id ON friendship (user_id);

CREATE INDEX IF NOT EXISTS idx_friendship_friend_id ON friendship (friend_id);

CREATE INDEX IF NOT EXISTS idx_friendship_request_receiver_pending ON friendship_request (receiver_id, created_at DESC)
WHERE
    status = 'pending';

CREATE INDEX IF NOT EXISTS idx_friendship_request_sender_pending ON friendship_request (sender_id, created_at DESC)
WHERE
    status = 'pending';

CREATE UNIQUE INDEX IF NOT EXISTS idx_friendship_request_unique_pending_between ON friendship_request (
    LEAST (sender_id, receiver_id),
    GREATEST (sender_id, receiver_id)
)
WHERE
    status = 'pending';

INSERT INTO
    users (id, login, referral_code)
VALUES
    (
        '00000000-0000-0000-0000-000000000001',
        'user1',
        'DEMO0001'
    ),
    (
        '00000000-0000-0000-0000-000000000002',
        'user2',
        'DEMO0002'
    ),
    (
        '00000000-0000-0000-0000-000000000003',
        'user3',
        'DEMO0003'
    ),
    (
        '00000000-0000-0000-0000-000000000004',
        'user4',
        'DEMO0004'
    ),
    (
        '00000000-0000-0000-0000-000000000005',
        'user5',
        'DEMO0005'
    ) ON CONFLICT (id) DO NOTHING;