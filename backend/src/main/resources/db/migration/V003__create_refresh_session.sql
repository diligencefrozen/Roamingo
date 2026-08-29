CREATE TABLE refresh_session (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_refresh_session_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_refresh_session_token_hash_sha256
        CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT fk_refresh_session_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_refresh_session_expires_after_creation CHECK (expires_at > created_at),
    CONSTRAINT ck_refresh_session_revoked_after_creation
        CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);
