ALTER TABLE users
ADD COLUMN password_hash VARCHAR(255) NULL,
ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
ADD COLUMN tier_expires_at TIMESTAMP NULL,
ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0,
ADD COLUMN locked_until TIMESTAMP NULL;

CREATE TABLE token_blacklist(
    jti VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    INDEX idx_token_blacklist_expires (expires_at),
    PRIMARY KEY(jti)
)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;