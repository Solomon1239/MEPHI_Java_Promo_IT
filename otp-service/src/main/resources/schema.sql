-- Схема БД (PostgreSQL)

-- Пользователи
CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL PRIMARY KEY,
    login         VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN', 'USER')),
    created_at    TIMESTAMP    NOT NULL DEFAULT now()
);

-- Частичный уникальный индекс: ADMIN в системе может быть только один.
CREATE UNIQUE INDEX IF NOT EXISTS uq_single_admin
    ON users (role) WHERE role = 'ADMIN';

-- Настройки OTP
CREATE TABLE IF NOT EXISTS otp_config (
    id          INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    code_length INT NOT NULL CHECK (code_length BETWEEN 4 AND 10),
    ttl_seconds INT NOT NULL CHECK (ttl_seconds > 0),
    updated_at  TIMESTAMP NOT NULL DEFAULT now()
);

INSERT INTO otp_config (id, code_length, ttl_seconds)
VALUES (1, 6, 300)
ON CONFLICT (id) DO NOTHING;

CREATE TABLE IF NOT EXISTS otp_codes (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    operation_id VARCHAR(100),
    code         VARCHAR(10)  NOT NULL,
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'EXPIRED', 'USED')),
    channel      VARCHAR(20),
    created_at   TIMESTAMP    NOT NULL DEFAULT now(),
    expires_at   TIMESTAMP    NOT NULL,
    used_at      TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_otp_codes_user      ON otp_codes (user_id);
CREATE INDEX IF NOT EXISTS idx_otp_codes_status    ON otp_codes (status);
CREATE INDEX IF NOT EXISTS idx_otp_codes_operation ON otp_codes (operation_id);
