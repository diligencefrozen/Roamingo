CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(320) NOT NULL,
    password_hash TEXT NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email)),
    CONSTRAINT ck_users_password_hash_not_blank CHECK (password_hash ~ '[^[:space:]]'),
    CONSTRAINT ck_users_display_name_not_blank CHECK (display_name ~ '[^[:space:]]'),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'))
);
