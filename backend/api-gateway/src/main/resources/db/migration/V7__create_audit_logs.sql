CREATE TABLE audit_logs (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,

    -- What happened
    event_type  VARCHAR(80)  NOT NULL,
    outcome     VARCHAR(20)  NOT NULL DEFAULT 'SUCCESS',

    -- Who did it (denormalised so logs survive user/branch deletion)
    actor_id           BIGINT      NULL,
    actor_username     VARCHAR(60) NOT NULL,
    actor_branch_id    BIGINT      NULL,

    -- What was affected
    branch_id    BIGINT       NULL,
    entity_type  VARCHAR(60)  NULL,
    entity_id    BIGINT       NULL,
    entity_name  VARCHAR(255) NULL,

    -- Extra context
    details        TEXT         NULL,
    ip_address     VARCHAR(45)  NULL,
    failure_reason VARCHAR(500) NULL,

    created_at  TIMESTAMP(6) NOT NULL,

    INDEX idx_audit_logs_created_at    (created_at),
    INDEX idx_audit_logs_actor_id      (actor_id),
    INDEX idx_audit_logs_branch_id     (branch_id),
    INDEX idx_audit_logs_event_type    (event_type),
    INDEX idx_audit_logs_actor_username (actor_username)
);
