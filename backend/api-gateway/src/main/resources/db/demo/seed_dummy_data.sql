USE salesync;

SET @demo_password_hash = '$2a$10$1qBeAwQDYEJF65zYldRV0eimNoNKXyphSh9t/VJLe3jg7.Rm5uVw6';

-- Branches
INSERT INTO branches (code, name, address, phone, manager_name)
VALUES
    ('HQ', 'Head Office', 'Colombo 03, Sri Lanka', '+94-11-2000000', 'System Administrator'),
    ('B01', 'Borella Branch', 'Borella, Colombo', '+94-11-2111111', 'Nadeesha Perera'),
    ('B02', 'Kandy Branch', 'Kandy City Center', '+94-81-2222222', 'Tharindu Silva')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    address = VALUES(address),
    phone = VALUES(phone),
    manager_name = VALUES(manager_name);

SET @branch_hq = (SELECT id FROM branches WHERE code = 'HQ');
SET @branch_b01 = (SELECT id FROM branches WHERE code = 'B01');
SET @branch_b02 = (SELECT id FROM branches WHERE code = 'B02');

-- Users
INSERT INTO users (branch_id, username, password_hash, full_name, email, is_active)
SELECT @branch_hq, 'manager.hq', @demo_password_hash, 'Ayesha Fernando', 'manager.hq@salesync.local', TRUE
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'manager.hq');

INSERT INTO users (branch_id, username, password_hash, full_name, email, is_active)
SELECT @branch_b01, 'cashier.borella', @demo_password_hash, 'Kasun Jayasinghe', 'cashier.borella@salesync.local', TRUE
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'cashier.borella');

INSERT INTO users (branch_id, username, password_hash, full_name, email, is_active)
SELECT @branch_b01, 'inventory.borella', @demo_password_hash, 'Madhavi Peris', 'inventory.borella@salesync.local', TRUE
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'inventory.borella');

INSERT INTO users (branch_id, username, password_hash, full_name, email, is_active)
SELECT @branch_b02, 'manager.kandy', @demo_password_hash, 'Tharindu Silva', 'manager.kandy@salesync.local', TRUE
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'manager.kandy');

INSERT INTO users (branch_id, username, password_hash, full_name, email, is_active)
SELECT @branch_b02, 'cashier.kandy', @demo_password_hash, 'Sashini Abeywickrama', 'cashier.kandy@salesync.local', TRUE
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'cashier.kandy');

SET @user_admin = (SELECT id FROM users WHERE username = 'admin');
SET @user_manager_hq = (SELECT id FROM users WHERE username = 'manager.hq');
SET @user_cashier_b01 = (SELECT id FROM users WHERE username = 'cashier.borella');
SET @user_inventory_b01 = (SELECT id FROM users WHERE username = 'inventory.borella');
SET @user_manager_b02 = (SELECT id FROM users WHERE username = 'manager.kandy');
SET @user_cashier_b02 = (SELECT id FROM users WHERE username = 'cashier.kandy');

INSERT INTO user_roles (user_id, role_id)
SELECT @user_manager_hq, id FROM roles WHERE name = 'BRANCH_MANAGER'
AND NOT EXISTS (
    SELECT 1 FROM user_roles WHERE user_id = @user_manager_hq AND role_id = roles.id
);

INSERT INTO user_roles (user_id, role_id)
SELECT @user_cashier_b01, id FROM roles WHERE name = 'CASHIER'
AND NOT EXISTS (
    SELECT 1 FROM user_roles WHERE user_id = @user_cashier_b01 AND role_id = roles.id
);

INSERT INTO user_roles (user_id, role_id)
SELECT @user_inventory_b01, id FROM roles WHERE name = 'INVENTORY_STAFF'
AND NOT EXISTS (
    SELECT 1 FROM user_roles WHERE user_id = @user_inventory_b01 AND role_id = roles.id
);

INSERT INTO user_roles (user_id, role_id)
SELECT @user_manager_b02, id FROM roles WHERE name = 'BRANCH_MANAGER'
AND NOT EXISTS (
    SELECT 1 FROM user_roles WHERE user_id = @user_manager_b02 AND role_id = roles.id
);

INSERT INTO user_roles (user_id, role_id)
SELECT @user_cashier_b02, id FROM roles WHERE name = 'CASHIER'
AND NOT EXISTS (
    SELECT 1 FROM user_roles WHERE user_id = @user_cashier_b02 AND role_id = roles.id
);

-- Categories
INSERT INTO categories (name, description)
VALUES
    ('Beverages', 'Soft drinks, juices, and bottled water'),
    ('Snacks', 'Biscuits, chips, and confectionery'),
    ('Household', 'Cleaning and household essentials'),
    ('Personal Care', 'Daily hygiene and self-care products')
ON DUPLICATE KEY UPDATE
    description = VALUES(description);

SET @cat_beverages = (SELECT id FROM categories WHERE name = 'Beverages');
SET @cat_snacks = (SELECT id FROM categories WHERE name = 'Snacks');
SET @cat_household = (SELECT id FROM categories WHERE name = 'Household');
SET @cat_personal = (SELECT id FROM categories WHERE name = 'Personal Care');

-- Suppliers
INSERT INTO suppliers (name, phone, email, address)
SELECT 'Ceylon Beverage Distributors', '+94-11-4561000', 'sales@ceylonbev.test', 'Nugegoda, Sri Lanka'
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE name = 'Ceylon Beverage Distributors');

INSERT INTO suppliers (name, phone, email, address)
SELECT 'Lanka Grocery Wholesale', '+94-11-4562000', 'orders@lankagrocery.test', 'Peliyagoda, Sri Lanka'
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE name = 'Lanka Grocery Wholesale');

INSERT INTO suppliers (name, phone, email, address)
SELECT 'Metro Care Supplies', '+94-11-4563000', 'support@metrocare.test', 'Maharagama, Sri Lanka'
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE name = 'Metro Care Supplies');

SET @supplier_bev = (SELECT id FROM suppliers WHERE name = 'Ceylon Beverage Distributors');
SET @supplier_gro = (SELECT id FROM suppliers WHERE name = 'Lanka Grocery Wholesale');
SET @supplier_care = (SELECT id FROM suppliers WHERE name = 'Metro Care Supplies');

-- Products
INSERT INTO products (category_id, name, sku, barcode, unit, selling_price, cost_price, description, image_url, is_active)
VALUES
    (@cat_beverages, 'Citrus Sparkle 500ml', 'SKU-BEV-001', '890100000001', 'bottle', 220.00, 150.00, 'Sparkling citrus drink', NULL, TRUE),
    (@cat_beverages, 'Pure Spring Water 1L', 'SKU-BEV-002', '890100000002', 'bottle', 120.00, 70.00, 'Packaged drinking water', NULL, TRUE),
    (@cat_snacks, 'Chilli Cassava Chips', 'SKU-SNK-001', '890100000003', 'pack', 180.00, 110.00, 'Spicy cassava chips', NULL, TRUE),
    (@cat_snacks, 'Butter Cookies', 'SKU-SNK-002', '890100000004', 'pack', 350.00, 240.00, 'Family pack butter cookies', NULL, TRUE),
    (@cat_household, 'FreshHome Dish Wash 500ml', 'SKU-HOU-001', '890100000005', 'bottle', 460.00, 310.00, 'Dishwashing liquid', NULL, TRUE),
    (@cat_household, 'CleanSweep Floor Cleaner 1L', 'SKU-HOU-002', '890100000006', 'bottle', 540.00, 390.00, 'Lemon floor cleaner', NULL, TRUE),
    (@cat_personal, 'Silky Hand Wash 250ml', 'SKU-CARE-001', '890100000007', 'bottle', 290.00, 185.00, 'Moisturising hand wash', NULL, TRUE),
    (@cat_personal, 'Mint Fresh Toothpaste 120g', 'SKU-CARE-002', '890100000008', 'tube', 260.00, 170.00, 'Fluoride toothpaste', NULL, TRUE)
ON DUPLICATE KEY UPDATE
    category_id = VALUES(category_id),
    name = VALUES(name),
    barcode = VALUES(barcode),
    unit = VALUES(unit),
    selling_price = VALUES(selling_price),
    cost_price = VALUES(cost_price),
    description = VALUES(description),
    image_url = VALUES(image_url),
    is_active = VALUES(is_active);

SET @product_bev_1 = (SELECT id FROM products WHERE sku = 'SKU-BEV-001');
SET @product_bev_2 = (SELECT id FROM products WHERE sku = 'SKU-BEV-002');
SET @product_snk_1 = (SELECT id FROM products WHERE sku = 'SKU-SNK-001');
SET @product_snk_2 = (SELECT id FROM products WHERE sku = 'SKU-SNK-002');
SET @product_hou_1 = (SELECT id FROM products WHERE sku = 'SKU-HOU-001');
SET @product_hou_2 = (SELECT id FROM products WHERE sku = 'SKU-HOU-002');
SET @product_care_1 = (SELECT id FROM products WHERE sku = 'SKU-CARE-001');
SET @product_care_2 = (SELECT id FROM products WHERE sku = 'SKU-CARE-002');

-- Product stock
INSERT INTO product_stock (product_id, branch_id, quantity, reorder_level, last_updated)
VALUES
    (@product_bev_1, @branch_hq, 150, 40, '2026-04-10 09:00:00'),
    (@product_bev_2, @branch_hq, 220, 60, '2026-04-10 09:00:00'),
    (@product_snk_1, @branch_hq, 95, 25, '2026-04-10 09:00:00'),
    (@product_snk_2, @branch_hq, 80, 20, '2026-04-10 09:00:00'),
    (@product_hou_1, @branch_hq, 60, 15, '2026-04-10 09:00:00'),
    (@product_hou_2, @branch_hq, 48, 12, '2026-04-10 09:00:00'),
    (@product_care_1, @branch_hq, 75, 20, '2026-04-10 09:00:00'),
    (@product_care_2, @branch_hq, 88, 24, '2026-04-10 09:00:00'),
    (@product_bev_1, @branch_b01, 64, 20, '2026-04-10 09:00:00'),
    (@product_bev_2, @branch_b01, 72, 18, '2026-04-10 09:00:00'),
    (@product_snk_1, @branch_b01, 52, 15, '2026-04-10 09:00:00'),
    (@product_snk_2, @branch_b01, 35, 12, '2026-04-10 09:00:00'),
    (@product_hou_1, @branch_b01, 24, 8, '2026-04-10 09:00:00'),
    (@product_care_1, @branch_b01, 29, 10, '2026-04-10 09:00:00'),
    (@product_bev_1, @branch_b02, 58, 18, '2026-04-10 09:00:00'),
    (@product_bev_2, @branch_b02, 66, 18, '2026-04-10 09:00:00'),
    (@product_snk_1, @branch_b02, 40, 14, '2026-04-10 09:00:00'),
    (@product_hou_2, @branch_b02, 21, 6, '2026-04-10 09:00:00'),
    (@product_care_2, @branch_b02, 33, 10, '2026-04-10 09:00:00')
ON DUPLICATE KEY UPDATE
    quantity = VALUES(quantity),
    reorder_level = VALUES(reorder_level),
    last_updated = VALUES(last_updated);

-- Stock movements
INSERT INTO stock_movements (
    product_id, branch_id, movement_type, quantity, reference_id, reference_type, reason,
    quantity_before, quantity_after, created_by, created_at
)
SELECT @product_bev_1, @branch_b01, 'ADJUSTMENT', 24, NULL, 'MANUAL_ADJUSTMENT', 'Opening stock load',
       40, 64, @user_inventory_b01, '2026-04-09 08:30:00'
WHERE NOT EXISTS (
    SELECT 1 FROM stock_movements
    WHERE product_id = @product_bev_1
      AND branch_id = @branch_b01
      AND created_at = '2026-04-09 08:30:00'
);

INSERT INTO stock_movements (
    product_id, branch_id, movement_type, quantity, reference_id, reference_type, reason,
    quantity_before, quantity_after, created_by, created_at
)
SELECT @product_hou_2, @branch_b02, 'ADJUSTMENT', 21, NULL, 'MANUAL_ADJUSTMENT', 'Initial branch allocation',
       0, 21, @user_manager_b02, '2026-04-09 09:15:00'
WHERE NOT EXISTS (
    SELECT 1 FROM stock_movements
    WHERE product_id = @product_hou_2
      AND branch_id = @branch_b02
      AND created_at = '2026-04-09 09:15:00'
);

-- Purchase orders
INSERT INTO purchase_orders (supplier_id, branch_id, status, total_amount, created_by, created_at)
SELECT @supplier_gro, @branch_b01, 'RECEIVED', 13200.00, @user_inventory_b01, '2026-04-08 10:00:00'
WHERE NOT EXISTS (
    SELECT 1 FROM purchase_orders
    WHERE supplier_id = @supplier_gro
      AND branch_id = @branch_b01
      AND created_at = '2026-04-08 10:00:00'
);

INSERT INTO purchase_orders (supplier_id, branch_id, status, total_amount, created_by, created_at)
SELECT @supplier_care, @branch_b02, 'PENDING', 8450.00, @user_manager_b02, '2026-04-10 11:20:00'
WHERE NOT EXISTS (
    SELECT 1 FROM purchase_orders
    WHERE supplier_id = @supplier_care
      AND branch_id = @branch_b02
      AND created_at = '2026-04-10 11:20:00'
);

SET @po_received = (
    SELECT id FROM purchase_orders
    WHERE supplier_id = @supplier_gro
      AND branch_id = @branch_b01
      AND created_at = '2026-04-08 10:00:00'
    LIMIT 1
);

SET @po_pending = (
    SELECT id FROM purchase_orders
    WHERE supplier_id = @supplier_care
      AND branch_id = @branch_b02
      AND created_at = '2026-04-10 11:20:00'
    LIMIT 1
);

INSERT INTO purchase_order_items (purchase_order_id, product_id, quantity, unit_cost)
SELECT @po_received, @product_snk_1, 60, 110.00
WHERE @po_received IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM purchase_order_items
      WHERE purchase_order_id = @po_received AND product_id = @product_snk_1
  );

INSERT INTO purchase_order_items (purchase_order_id, product_id, quantity, unit_cost)
SELECT @po_received, @product_snk_2, 30, 220.00
WHERE @po_received IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM purchase_order_items
      WHERE purchase_order_id = @po_received AND product_id = @product_snk_2
  );

INSERT INTO purchase_order_items (purchase_order_id, product_id, quantity, unit_cost)
SELECT @po_pending, @product_care_1, 25, 185.00
WHERE @po_pending IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM purchase_order_items
      WHERE purchase_order_id = @po_pending AND product_id = @product_care_1
  );

INSERT INTO purchase_order_items (purchase_order_id, product_id, quantity, unit_cost)
SELECT @po_pending, @product_care_2, 15, 255.00
WHERE @po_pending IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM purchase_order_items
      WHERE purchase_order_id = @po_pending AND product_id = @product_care_2
  );

-- Transfers
INSERT INTO stock_transfers (from_branch_id, to_branch_id, status, created_by, approved_by, created_at, approved_at)
SELECT @branch_hq, @branch_b02, 'APPROVED', @user_manager_hq, @user_admin, '2026-04-09 13:00:00', '2026-04-09 14:00:00'
WHERE NOT EXISTS (
    SELECT 1 FROM stock_transfers
    WHERE from_branch_id = @branch_hq
      AND to_branch_id = @branch_b02
      AND created_at = '2026-04-09 13:00:00'
);

SET @transfer_approved = (
    SELECT id FROM stock_transfers
    WHERE from_branch_id = @branch_hq
      AND to_branch_id = @branch_b02
      AND created_at = '2026-04-09 13:00:00'
    LIMIT 1
);

INSERT INTO stock_transfer_items (transfer_id, product_id, quantity)
SELECT @transfer_approved, @product_bev_2, 12
WHERE @transfer_approved IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM stock_transfer_items
      WHERE transfer_id = @transfer_approved AND product_id = @product_bev_2
  );

INSERT INTO stock_transfer_items (transfer_id, product_id, quantity)
SELECT @transfer_approved, @product_care_2, 8
WHERE @transfer_approved IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM stock_transfer_items
      WHERE transfer_id = @transfer_approved AND product_id = @product_care_2
  );

-- Customers
INSERT INTO customers (name, phone, email, credit_balance)
SELECT 'Nimal Perera', '+94-77-1234567', 'nimal.perera@test.local', 0.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE email = 'nimal.perera@test.local');

INSERT INTO customers (name, phone, email, credit_balance)
SELECT 'Ishara Fernando', '+94-71-8884411', 'ishara.fernando@test.local', 1250.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE email = 'ishara.fernando@test.local');

INSERT INTO customers (name, phone, email, credit_balance)
SELECT 'Malsha Rodrigo', '+94-76-3344556', 'malsha.rodrigo@test.local', 0.00
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE email = 'malsha.rodrigo@test.local');

SET @customer_nimal = (SELECT id FROM customers WHERE email = 'nimal.perera@test.local');
SET @customer_ishara = (SELECT id FROM customers WHERE email = 'ishara.fernando@test.local');
SET @customer_malsha = (SELECT id FROM customers WHERE email = 'malsha.rodrigo@test.local');

-- Transactions
INSERT INTO transactions (
    branch_id, cashier_id, customer_id, reference_number, subtotal, discount, tax, total, payment_method, status, created_at
)
SELECT @branch_b01, @user_cashier_b01, @customer_nimal, 'TXN-B01-20260410-001', 620.00, 20.00, 0.00, 600.00, 'CASH', 'COMPLETED', '2026-04-10 09:12:00'
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE reference_number = 'TXN-B01-20260410-001');

INSERT INTO transactions (
    branch_id, cashier_id, customer_id, reference_number, subtotal, discount, tax, total, payment_method, status, created_at
)
SELECT @branch_b02, @user_cashier_b02, @customer_ishara, 'TXN-B02-20260410-002', 870.00, 0.00, 0.00, 870.00, 'CARD', 'COMPLETED', '2026-04-10 11:45:00'
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE reference_number = 'TXN-B02-20260410-002');

INSERT INTO transactions (
    branch_id, cashier_id, customer_id, reference_number, subtotal, discount, tax, total, payment_method, status, created_at
)
SELECT @branch_b01, @user_cashier_b01, @customer_malsha, 'TXN-B01-20260410-003', 410.00, 0.00, 0.00, 410.00, 'CREDIT', 'COMPLETED', '2026-04-10 15:05:00'
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE reference_number = 'TXN-B01-20260410-003');

SET @txn_1 = (SELECT id FROM transactions WHERE reference_number = 'TXN-B01-20260410-001');
SET @txn_2 = (SELECT id FROM transactions WHERE reference_number = 'TXN-B02-20260410-002');
SET @txn_3 = (SELECT id FROM transactions WHERE reference_number = 'TXN-B01-20260410-003');

INSERT INTO transaction_items (transaction_id, product_id, quantity, unit_price, discount, line_total, returned_quantity)
SELECT @txn_1, @product_bev_1, 2, 220.00, 20.00, 420.00, 0
WHERE @txn_1 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transaction_items
      WHERE transaction_id = @txn_1 AND product_id = @product_bev_1
  );

INSERT INTO transaction_items (transaction_id, product_id, quantity, unit_price, discount, line_total, returned_quantity)
SELECT @txn_1, @product_snk_1, 1, 180.00, 0.00, 180.00, 0
WHERE @txn_1 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transaction_items
      WHERE transaction_id = @txn_1 AND product_id = @product_snk_1
  );

INSERT INTO transaction_items (transaction_id, product_id, quantity, unit_price, discount, line_total, returned_quantity)
SELECT @txn_2, @product_hou_2, 1, 540.00, 0.00, 540.00, 0
WHERE @txn_2 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transaction_items
      WHERE transaction_id = @txn_2 AND product_id = @product_hou_2
  );

INSERT INTO transaction_items (transaction_id, product_id, quantity, unit_price, discount, line_total, returned_quantity)
SELECT @txn_2, @product_care_2, 1, 260.00, 0.00, 260.00, 0
WHERE @txn_2 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transaction_items
      WHERE transaction_id = @txn_2 AND product_id = @product_care_2
  );

INSERT INTO transaction_items (transaction_id, product_id, quantity, unit_price, discount, line_total, returned_quantity)
SELECT @txn_3, @product_care_1, 1, 290.00, 0.00, 290.00, 0
WHERE @txn_3 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transaction_items
      WHERE transaction_id = @txn_3 AND product_id = @product_care_1
  );

INSERT INTO transaction_items (transaction_id, product_id, quantity, unit_price, discount, line_total, returned_quantity)
SELECT @txn_3, @product_bev_2, 1, 120.00, 0.00, 120.00, 0
WHERE @txn_3 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transaction_items
      WHERE transaction_id = @txn_3 AND product_id = @product_bev_2
  );

-- Branch settings
INSERT INTO branch_settings (branch_id, setting_key, setting_value)
VALUES
    (@branch_hq, 'currency', 'LKR'),
    (@branch_hq, 'receipt_footer', 'Thank you for shopping with SaleSync'),
    (@branch_b01, 'currency', 'LKR'),
    (@branch_b01, 'low_stock_threshold', '10'),
    (@branch_b02, 'currency', 'LKR'),
    (@branch_b02, 'low_stock_threshold', '8')
ON DUPLICATE KEY UPDATE
    setting_value = VALUES(setting_value),
    updated_at = CURRENT_TIMESTAMP;

-- Audit logs
INSERT INTO audit_logs (
    event_type, outcome, actor_id, actor_username, actor_branch_id, branch_id,
    entity_type, entity_id, entity_name, details, ip_address, failure_reason, created_at
)
SELECT 'USER_LOGIN', 'SUCCESS', @user_cashier_b01, 'cashier.borella', @branch_b01, @branch_b01,
       'USER', @user_cashier_b01, 'Kasun Jayasinghe', 'Cashier signed in to start morning shift', '127.0.0.1', NULL, '2026-04-10 08:00:00.000000'
WHERE NOT EXISTS (
    SELECT 1 FROM audit_logs
    WHERE event_type = 'USER_LOGIN'
      AND actor_username = 'cashier.borella'
      AND created_at = '2026-04-10 08:00:00.000000'
);

INSERT INTO audit_logs (
    event_type, outcome, actor_id, actor_username, actor_branch_id, branch_id,
    entity_type, entity_id, entity_name, details, ip_address, failure_reason, created_at
)
SELECT 'TRANSFER_APPROVED', 'SUCCESS', @user_admin, 'admin', @branch_hq, @branch_b02,
       'STOCK_TRANSFER', @transfer_approved, 'HQ to Kandy transfer', 'Approved replenishment for fast-moving SKUs', '127.0.0.1', NULL, '2026-04-09 14:00:00.000000'
WHERE @transfer_approved IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM audit_logs
      WHERE event_type = 'TRANSFER_APPROVED'
        AND entity_id = @transfer_approved
        AND created_at = '2026-04-09 14:00:00.000000'
  );

-- Feature flag overrides
INSERT INTO feature_flag_overrides (flag_key, branch_id, enabled)
VALUES
    ('REPORTS_FINANCIAL', @branch_b02, FALSE),
    ('POS_DISCOUNTS', @branch_b01, TRUE)
ON DUPLICATE KEY UPDATE
    enabled = VALUES(enabled),
    updated_at = CURRENT_TIMESTAMP;
