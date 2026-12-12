
-- HomeSync - V10: persistencia de refresh tokens

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL,
    family_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    replaced_by_token_id UUID,

    CONSTRAINT uq_refresh_tokens_hash
        UNIQUE (token_hash),

    CONSTRAINT fk_refresh_tokens_replaced_by
        FOREIGN KEY (replaced_by_token_id)
        REFERENCES refresh_tokens(id)
        ON DELETE SET NULL,

    CONSTRAINT ck_refresh_tokens_expiry
        CHECK (expires_at > created_at),

    CONSTRAINT ck_refresh_tokens_revoked
        CHECK (revoked_at IS NULL OR revoked_at >= created_at),

    CONSTRAINT ck_refresh_tokens_not_self_replaced
        CHECK (replaced_by_token_id IS NULL OR replaced_by_token_id <> id)
);

CREATE INDEX ix_refresh_tokens_user
    ON refresh_tokens(user_id);

CREATE INDEX ix_refresh_tokens_family
    ON refresh_tokens(family_id);

CREATE INDEX ix_refresh_tokens_active
    ON refresh_tokens(expires_at)
    WHERE revoked_at IS NULL;
