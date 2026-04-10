ALTER TABLE branches
    ADD COLUMN manager_name VARCHAR(120) NULL AFTER phone;

CREATE TABLE branch_settings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    branch_id BIGINT NOT NULL,
    setting_key VARCHAR(64) NOT NULL,
    setting_value TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_branch_settings_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT uk_branch_settings_branch_key UNIQUE (branch_id, setting_key)
);

CREATE INDEX idx_branch_settings_branch_id ON branch_settings (branch_id);
