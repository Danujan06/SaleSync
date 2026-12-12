-- V9: Add POS_SMS_RECEIPT feature flag
-- Disabled by default — requires Twilio credentials to be configured before enabling.

INSERT INTO feature_flags (flag_key, description, enabled)
VALUES ('POS_SMS_RECEIPT',
        'Send an SMS receipt to the customer''s phone number when a sale is completed',
        FALSE)
ON DUPLICATE KEY UPDATE description = VALUES(description);
