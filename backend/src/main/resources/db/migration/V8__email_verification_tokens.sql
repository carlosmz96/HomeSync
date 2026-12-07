
-- HomeSync - V8: tokens de verificación de correo

CREATE TABLE email_verification_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,

    CONSTRAINT uq_email_verification_token_hash
        UNIQUE (token_hash),

    CONSTRAINT ck_email_verification_token_expiry
        CHECK (expires_at > created_at),

    CONSTRAINT ck_email_verification_token_consumed
        CHECK (consumed_at IS NULL OR consumed_at >= created_at)
);

CREATE INDEX ix_email_verification_tokens_user
    ON email_verification_tokens(user_id);

CREATE INDEX ix_email_verification_tokens_pending
    ON email_verification_tokens(expires_at)
    WHERE consumed_at IS NULL;
