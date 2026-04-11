-- Global flag definitions
CREATE TABLE feature_flags (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    flag_key    VARCHAR(80)  NOT NULL,
    description VARCHAR(255) NULL,
    enabled     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_feature_flags_key UNIQUE (flag_key)
);

-- Per-branch overrides — no FK on branch_id so flags survive branch deletion
CREATE TABLE feature_flag_overrides (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    flag_key   VARCHAR(80) NOT NULL,
    branch_id  BIGINT      NOT NULL,
    enabled    BOOLEAN     NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_feature_flag_override UNIQUE (flag_key, branch_id),
    INDEX idx_ffo_flag_key  (flag_key),
    INDEX idx_ffo_branch_id (branch_id)
);

-- -----------------------------------------------------------------------
-- Seed: all known flags enabled by default
-- -----------------------------------------------------------------------
INSERT INTO feature_flags (flag_key, description, enabled) VALUES
    ('POS_DISCOUNTS',
     'Allow cashiers to apply per-item discounts at checkout',
     TRUE),
    ('POS_CREDIT_PAYMENT',
     'Allow the credit payment method at POS checkout',
     TRUE),
    ('POS_CUSTOMER_SELECTION',
     'Allow cashiers to link a customer record to a sale',
     TRUE),
    ('INVENTORY_TRANSFERS',
     'Enable inter-branch stock transfer requests and approvals',
     TRUE),
    ('INVENTORY_PURCHASE_ORDERS',
     'Enable purchase order creation and goods receiving',
     TRUE),
    ('REPORTS_FINANCIAL',
     'Show financial summary, revenue, and margin reports',
     TRUE),
    ('REPORTS_CASHIER_PERFORMANCE',
     'Show per-cashier sales performance breakdown in reports',
     TRUE);
