ALTER TABLE ai_jobs
ADD COLUMN manual_retry_count INT NOT NULL DEFAULT 0,
ADD COLUMN error_type VARCHAR(20) NULL,
ADD COLUMN share_token VARCHAR(64) NULL,
ADD COLUMN shared_at TIMESTAMP NULL,
ADD CONSTRAINT uk_ai_jobs_share_token UNIQUE (share_token),
ADD INDEX idx_ai_jobs_status_created (status, created_at DESC);

UPDATE ai_jobs SET job_type = 'GENERAL_REVIEW' WHERE job_type = 'INVOICE_OCR';


