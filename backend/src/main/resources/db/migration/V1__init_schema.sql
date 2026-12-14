CREATE TABLE users(
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    provider VARCHAR(20) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    tier VARCHAR(20) NOT NULL DEFAULT 'FREE',
    daily_quota_used INT NOT NULL DEFAULT 0,
    quota_reset_date DATE NOT NULL DEFAULT (CURRENT_DATE),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY(id),
    CONSTRAINT uk_users_email UNIQUE(email)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ai_jobs(
    id CHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    raw_content MEDIUMTEXT NOT NULL,
    job_type VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
    progress TINYINT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    processing_time_ms BIGINT NULL,
    error_message TEXT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    CONSTRAINT fk_users
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE,
    CONSTRAINT chk_ai_jobs_progress CHECK (progress BETWEEN 0 AND 100),
    INDEX idx_ai_jobs_user_created (user_id, created_at DESC),
    INDEX idx_ai_jobs_status(status),

    PRIMARY KEY(id)
)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE job_reports(
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_id CHAR(36) NOT NULL,
    score TINYINT NOT NULL DEFAULT 0,
    summary TEXT NOT NULL,
    extracted_json JSON NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_reports_job_id UNIQUE(job_id),

    CONSTRAINT chk_job_reports_score CHECK (score BETWEEN 0 AND 100),
    CONSTRAINT fk_ai_jobs
        FOREIGN KEY (job_id) REFERENCES ai_jobs (id)
        ON DELETE CASCADE,
    PRIMARY KEY(id)
)ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;