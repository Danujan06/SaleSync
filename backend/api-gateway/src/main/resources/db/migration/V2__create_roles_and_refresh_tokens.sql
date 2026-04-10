CREATE TABLE roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    CONSTRAINT fk_user_roles_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role
        FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE refresh_tokens (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

INSERT INTO roles (name)
VALUES
    ('SUPER_ADMIN'),
    ('BRANCH_MANAGER'),
    ('CASHIER'),
    ('INVENTORY_STAFF'),
    ('VIEWER')
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO branches (code, name, address, phone)
VALUES ('HQ', 'Head Office', 'Default branch created during Phase 2', '+94-000000000')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    address = VALUES(address),
    phone = VALUES(phone);

INSERT INTO users (branch_id, username, password_hash, full_name, email, is_active)
SELECT b.id,
       'admin',
       '$2a$10$1qBeAwQDYEJF65zYldRV0eimNoNKXyphSh9t/VJLe3jg7.Rm5uVw6',
       'System Administrator',
       'admin@salesync.local',
       TRUE
FROM branches b
WHERE b.code = 'HQ'
  AND NOT EXISTS (
      SELECT 1 FROM users WHERE username = 'admin'
  );

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN roles r ON r.name = 'SUPER_ADMIN'
WHERE u.username = 'admin'
  AND NOT EXISTS (
      SELECT 1
      FROM user_roles ur
      WHERE ur.user_id = u.id
        AND ur.role_id = r.id
  );
