# SaleSync User Guide

SaleSync is a multi-branch retail operations platform covering point-of-sale checkout, inventory management, stock transfers, purchase orders, reporting, and system configuration. This guide is organised by role so each person on your team can jump straight to the section that applies to them.

---

## Table of Contents

1. [Getting Started — All Roles](#1-getting-started--all-roles)
2. [System Administrator (SUPER_ADMIN)](#2-system-administrator-super_admin)
3. [Branch Manager (BRANCH_MANAGER)](#3-branch-manager-branch_manager)
4. [Inventory Staff (INVENTORY_STAFF)](#4-inventory-staff-inventory_staff)
5. [Cashier (CASHIER)](#5-cashier-cashier)
6. [Viewer (VIEWER)](#6-viewer-viewer)
7. [Feature Flag Reference](#7-feature-flag-reference)
8. [Audit Event Reference](#8-audit-event-reference)
9. [Role Capabilities at a Glance](#9-role-capabilities-at-a-glance)

---

## 1. Getting Started — All Roles

### Logging In

1. Open the SaleSync URL in your browser.
2. Enter your **username** and **password** on the login screen.
3. If your credentials are incorrect you will see an error message — contact your System Administrator to reset your password.
4. After a successful login you are taken directly to the **Home** page.

### The Header Bar

The header is always visible at the top of every page.

| Element | Description |
|---|---|
| Your name | Shown top-right alongside your current branch and role(s). |
| Branch selector | Visible to System Administrators only. Use it to switch the active branch context. |
| Sign Out | Ends your session and returns you to the login screen. |

### Navigation Tabs

The navigation bar sits below the header. The tabs you can see depend on your role.

| Tab | Who sees it |
|---|---|
| Home | Everyone |
| Inventory | Everyone |
| Checkout | Everyone |
| Reports | Everyone |
| Branches | Branch Manager, System Administrator |
| Audit | Branch Manager, System Administrator |
| Flags | Branch Manager, System Administrator |

### Home Page

The Home page shows your current user details (name, branch, roles) and quick-action buttons to jump to Inventory or Checkout. It also displays a live service health indicator so you can confirm the backend is reachable.

---

## 2. System Administrator (SUPER_ADMIN)

The System Administrator has unrestricted access to every feature across every branch. Use the **Branch selector** in the header to set the active branch before performing branch-specific operations (inventory adjustments, POS, reports, settings).

---

### 2.1 Managing Branches

**Path:** Branches tab

#### Viewing branches
All registered branches are listed with their code, phone number, and manager name.

#### Creating a branch
1. Click **New Branch**.
2. Fill in: Code, Name, Manager Name, Phone, Address.
3. Click **Save**.

#### Editing a branch
1. Click the branch row you want to change.
2. Update the fields.
3. Click **Save**.

#### Configuring branch settings
Branch settings control checkout behaviour for each location.

1. Select the branch in the header dropdown.
2. Open the **Branches** tab and scroll to the **Branch Settings** section.
3. Adjust the following and click **Save Settings**:

| Setting | Effect |
|---|---|
| Tax Rate | Applied to every sale at this branch (e.g. `0.10` = 10%). |
| Receipt Header Text | Custom text printed at the top of receipts. |
| Default Payment Method | Pre-selects Cash, Card, or Credit on the checkout screen. |

---

### 2.2 Managing Inventory

**Path:** Inventory tab

Use the branch selector to switch context before making changes. All tabs apply to the currently selected branch.

#### Products

| Action | How |
|---|---|
| Search products | Type in the search box at the top of the Products tab; results filter by name, SKU, or barcode. |
| Filter by category | Select a category from the dropdown next to the search box. |
| Add a product | Click **New Product**, fill in the form (Name, SKU, Barcode, Category, Unit, Selling Price, Cost Price, Reorder Level, Initial Quantity), then click **Save**. |
| Edit a product | Click the product row, change the fields, then click **Save**. |
| Deactivate a product | Click the product row and click **Deactivate**. The product is soft-deleted and hidden from new sales but historical data is preserved. |

Low-stock products (quantity at or below the reorder level) are highlighted in red.

#### Stock

| Action | How |
|---|---|
| View stock levels | Open the **Stock** tab. Each row shows the product, current quantity, and reorder level. |
| Adjust stock | Click **Adjust Stock**, select the product, enter the quantity change (positive to add, negative to deduct), enter a reason, then click **Confirm**. |

Every adjustment is recorded in the audit log.

#### Suppliers

| Action | How |
|---|---|
| View suppliers | Open the **Suppliers** tab. |
| Add a supplier | Click **New Supplier**, fill in Name, Phone, Email, Address, then click **Save**. |

#### Transfers (requires `INVENTORY_TRANSFERS` flag)

Transfers move stock between branches.

| Action | How |
|---|---|
| View transfers | Open the **Transfers** tab. Transfers show status: PENDING or APPROVED. |
| Create a transfer | Click **New Transfer**, select the destination branch, product, and quantity, then click **Submit**. |
| Approve a transfer | Click **Approve** on any PENDING transfer. Stock is immediately deducted from the source branch and added to the destination branch. |

> You can approve transfers for any branch. Branch Managers can only approve transfers involving their own branch.

#### Purchase Orders (requires `INVENTORY_PURCHASE_ORDERS` flag)

| Action | How |
|---|---|
| View purchase orders | Open the **Purchases** tab. |
| Receive goods | Click **New Purchase Order**, select the supplier, product, quantity, and unit cost, then click **Save**. Stock is added to the active branch immediately. |

---

### 2.3 Point of Sale

**Path:** Checkout tab

First set the active branch in the header, then use checkout as normal (see the [Cashier section](#5-cashier-cashier) for step-by-step checkout instructions).

Additional privileges for System Administrators:

- **Void a transaction:** In the Recent Transactions list, find a COMPLETED transaction and click **Void**. This reverses the stock deduction and marks the transaction as VOIDED.

---

### 2.4 Reports

**Path:** Reports tab

1. Use the **branch selector** at the top of the Reports page to choose a specific branch or view all branches combined.
2. Set a **date range** and optionally filter by a specific product.
3. The page updates automatically.

| Report section | What it shows |
|---|---|
| Metric cards | Total Revenue, Revenue change %, Total Transactions, Low Stock Count. |
| Financial Summary (`REPORTS_FINANCIAL` flag) | Revenue, Estimated Cost, Gross Profit, Average Transaction Value. |
| Top Products | Top-selling products ranked by revenue, with bar charts. |
| Cashier Performance (`REPORTS_CASHIER_PERFORMANCE` flag) | Per-cashier transaction count and revenue. |
| Low Stock Watchlist | Products at or below reorder level, across all branches. |
| Branch Comparison | Side-by-side revenue for every branch. |
| Stock Movement History | Table of all stock-in / stock-out events with dates and reasons. |
| Recent Transactions | Latest sales with reference number, cashier, customer, amount, and method. |

---

### 2.5 Audit Logs

**Path:** Audit tab

The audit log is a tamper-evident record of every significant action in the system.

#### Searching logs

Use the filter panel at the top:

| Filter | Description |
|---|---|
| Branch | Filter events that involve a specific branch. |
| Event Type | Narrow to a specific category (e.g. LOGIN_FAILURE, STOCK_ADJUSTED). |
| Actor Username | Partial match on the user who performed the action. |
| From / To | Date-time range. |

Results are displayed newest-first, up to 200 rows (maximum 500 with the limit field).

#### Reading a log entry

Each entry shows:
- Coloured badge indicating event type (blue = auth, purple = user management, orange = branch, amber = inventory, green = POS, red = failure).
- Actor username and IP address.
- Entity type and name affected.
- Timestamp.
- Details JSON for complex operations (e.g. stock quantity before/after).
- Failure reason if the event was unsuccessful.

---

### 2.6 Feature Flags

**Path:** Flags tab

Feature flags let you enable or disable specific product capabilities at runtime — no deployment needed.

#### Resolution order
Branch override → Global setting → Disabled (safe default)

#### Global flags (System Administrator only)

1. Open the **Flags** tab.
2. Locate the flag you want to change.
3. Click the **Global** toggle to enable or disable it for all branches that do not have an override.

#### Branch overrides

1. Click the **Branch** toggle on a flag card to set an override for the currently active branch.
2. The override takes precedence over the global setting for that branch only.
3. Click **Reset** to remove the override and revert to the global value.

#### Viewing all overrides for a flag

Click the **▼** expand button on any flag card to see the override status for every branch. From this expanded view you can add, change, or remove overrides per branch.

| Flag | What it controls |
|---|---|
| POS Discounts | Per-item discount field at the checkout counter. |
| POS Credit Payment | Credit as a payment method option. |
| POS Customer Selection | Customer lookup and quick-add form at checkout. |
| Inventory Transfers | Transfers tab in Inventory. |
| Inventory Purchase Orders | Purchases tab in Inventory. |
| Reports Financial | Financial summary tile in Reports. |
| Reports Cashier Performance | Cashier performance section in Reports. |

---

## 3. Branch Manager (BRANCH_MANAGER)

Branch Managers have full operational control over their assigned branch. All actions are automatically scoped to your branch — you cannot access or modify other branches.

---

### 3.1 Branch Settings

**Path:** Branches tab

1. Open the **Branches** tab. You will see your branch details and the Settings form.
2. Update **Tax Rate**, **Receipt Header Text**, or **Default Payment Method** as needed.
3. Click **Save Settings**.

> You cannot create new branches or edit another branch's core details (code, name, manager). Contact your System Administrator for those changes.

---

### 3.2 Managing Inventory

**Path:** Inventory tab

You have full read and write access to inventory for your branch.

#### Products
- Search, view, add, edit, and deactivate products (same steps as System Administrator, always scoped to your branch).
- Low-stock products are highlighted — use this as a prompt to create a purchase order or transfer.

#### Stock Adjustments
- Go to the **Stock** tab, click **Adjust Stock**.
- Select the product, enter the delta (positive or negative), add a reason, then confirm.
- The reason is stored in the audit log for accountability.

#### Transfers (requires `INVENTORY_TRANSFERS` flag)
- Create outbound or inbound transfer requests to or from other branches.
- **Approve** incoming PENDING transfers for your branch.
- You cannot approve a transfer that does not involve your branch.

#### Purchase Orders (requires `INVENTORY_PURCHASE_ORDERS` flag)
- Create purchase orders to receive goods from suppliers.
- Stock is added to your branch immediately upon creation.

---

### 3.3 Point of Sale

**Path:** Checkout tab

The checkout screen defaults to your branch. See the [Cashier section](#5-cashier-cashier) for step-by-step instructions.

Additional privileges:
- **Void transactions**: Find any COMPLETED transaction in the Recent Transactions list and click **Void** to reverse it.

---

### 3.4 Reports

**Path:** Reports tab

All report data is scoped to your branch. You cannot filter by other branches. The same report sections are available as described in the System Administrator section, subject to which feature flags are active for your branch.

---

### 3.5 Audit Logs

**Path:** Audit tab

You can view audit logs scoped to your branch. The branch filter is pre-set and cannot be changed.

Use the **Event Type**, **Actor Username**, and **Date Range** filters to narrow results.

Common use cases:
- Review who made a stock adjustment and why.
- Check login history for your branch users.
- Verify transaction voids.
- Confirm transfer approvals.

---

### 3.6 Feature Flag Overrides

**Path:** Flags tab

You can set overrides for your branch without affecting other branches.

1. Find the flag you want to override.
2. Click the toggle under your branch name.
3. The override is applied immediately — the UI on the POS or Inventory page for cashiers and inventory staff at your branch will update on their next page load (flags refresh every 5 minutes).
4. To revert to the global setting, click **Reset**.

> You cannot change the global value of any flag. Only System Administrators can do that.

---

## 4. Inventory Staff (INVENTORY_STAFF)

Inventory Staff manage the day-to-day stock operations at their assigned branch. They do not have access to sales, reports, branch configuration, or system settings.

---

### 4.1 What You Can See

When you log in, the navigation bar shows: **Home**, **Inventory**, **Checkout**, **Reports**.

> Note: The Checkout and Reports tabs are visible in the nav bar, but creating sales requires the CASHIER role, and Reports access requires the BRANCH_MANAGER or VIEWER role. Focus your work on the Inventory tab.

---

### 4.2 Products

**Path:** Inventory > Products tab

#### Finding a product
- Type in the search box to filter by name, SKU, or barcode.
- Use the category dropdown to narrow results.
- Products highlighted in red are at or below their reorder level and need attention.

#### Adding a new product
1. Click **New Product**.
2. Fill in the required fields:

| Field | Notes |
|---|---|
| Name | Full product name. |
| SKU | Unique stock-keeping unit code. |
| Barcode | Optional — used for barcode scanner at checkout. |
| Category | Select existing or type to create a new category. |
| Unit | e.g. Each, kg, litre. |
| Selling Price | Price charged to customers. |
| Cost Price | Your purchase cost — used in profit reports. |
| Reorder Level | Quantity below which the item appears on the low-stock watchlist. |
| Initial Quantity | Starting stock for this branch. |

3. Click **Save**.

#### Editing a product
1. Click any product row.
2. Change the required fields.
3. Click **Save**.

> You cannot deactivate (soft-delete) a product. That action is restricted to Branch Managers and System Administrators.

---

### 4.3 Stock Adjustments

**Path:** Inventory > Stock tab

Use stock adjustments whenever the physical count differs from what the system shows (damaged goods, counting errors, receiving goods outside of a purchase order).

1. Click **Adjust Stock**.
2. Select the product.
3. Enter the quantity change:
   - Positive number = adding stock (e.g. `50` adds 50 units).
   - Negative number = removing stock (e.g. `-5` removes 5 units).
4. Enter a reason (required — this appears in the audit log).
5. Click **Confirm**.

---

### 4.4 Suppliers

**Path:** Inventory > Suppliers tab

| Action | How |
|---|---|
| View suppliers | Open the Suppliers tab. |
| Add a supplier | Click **New Supplier**, enter Name, Phone, Email, Address, then click **Save**. |

---

### 4.5 Stock Transfers (requires `INVENTORY_TRANSFERS` flag)

**Path:** Inventory > Transfers tab

You can **create** transfer requests but cannot approve them.

1. Click **New Transfer**.
2. Select the destination branch.
3. Select the product and enter the quantity.
4. Click **Submit**.

The transfer will appear with status **PENDING** until a Branch Manager or System Administrator approves it.

---

### 4.6 Purchase Orders (requires `INVENTORY_PURCHASE_ORDERS` flag)

**Path:** Inventory > Purchases tab

Record the receipt of goods from a supplier.

1. Click **New Purchase Order**.
2. Select the supplier.
3. Select the product, enter the quantity received, and enter the unit cost.
4. Click **Save**.

Stock is added to your branch immediately and a purchase order record is created for financial tracking.

---

## 5. Cashier (CASHIER)

Cashiers process sales at the checkout counter. Your work is focused entirely on the **Checkout** tab.

---

### 5.1 The Checkout Screen

The checkout screen is split into two columns:

- **Left column** — Product search, search results, and recent transactions.
- **Right column** — Current cart, payment options, and (if enabled) customer management.

---

### 5.2 Processing a Sale

#### Step 1 — Find products

- Click in the **search box** (it is auto-focused when you open the page).
- Type the product name, SKU, or scan a barcode.
- Matching products appear below the search box, showing name, SKU, barcode, in-stock quantity, and price.

#### Step 2 — Build the cart

- Click a product row to add it to the cart. Clicking again adds one more unit.
- In the cart (right column), each line shows:
  - Product name and SKU.
  - **Quantity** — edit the number directly to change how many units.
  - **Discount per unit** — only visible if the POS Discounts feature is enabled. Enter the discount amount per unit (not a percentage).
  - **Line total** — calculated automatically as `(quantity × unit price) − (quantity × discount)`.
- To remove an item, click **Remove** on its row.
- To clear the entire cart and start a new sale, click **New Sale**.

#### Step 3 — Select a customer (optional, requires `POS_CUSTOMER_SELECTION` flag)

- Use the **customer dropdown** to select a known customer.
- Select **Walk-in customer** to complete the sale without linking a customer record.
- To add a new customer on the spot, fill in the **Quick Customer** form (Name, Phone, Email) and click **Save Customer**. The new customer is automatically selected.

#### Step 4 — Choose a payment method

- Select **Cash**, **Card**, or **Credit** (Credit only if `POS_CREDIT_PAYMENT` flag is enabled) from the payment dropdown.

#### Step 5 — Review totals

| Line | Calculation |
|---|---|
| Subtotal | Sum of (quantity × unit price) for all items. |
| Discount | Sum of all per-item discounts. |
| Tax | (Subtotal − Discount) × branch tax rate. |
| **Total** | Subtotal − Discount + Tax. |

#### Step 6 — Complete the sale

- Click **Complete Sale**.
- The cart clears automatically and the transaction appears at the top of the **Recent Transactions** list.
- If stock is insufficient for any item, an error message is shown — reduce the quantity or remove the item.

---

### 5.3 Recent Transactions

The lower-left panel shows the 8 most recent transactions for your branch:

- Reference number
- Cashier name
- Customer name (or "Walk-in customer")
- Total amount
- Status (COMPLETED or VOIDED)

> Cashiers cannot void transactions. Contact your Branch Manager if a transaction needs to be reversed.

---

### 5.4 Tips for Efficient Checkout

- Keep the search box focused — scanners send the barcode as keyboard input and the product will be found and added automatically.
- Use the **New Sale** button between customers to clear the cart rather than removing items one by one.
- If a product does not appear in the search results, it may not be registered in the system. Notify your Inventory Staff or Branch Manager.
- Check the **In stock** quantity shown on each product tile before adding large quantities to avoid sale errors.

---

## 6. Viewer (VIEWER)

Viewers have read-only access to the Reports section. They cannot create, edit, or delete any data.

---

### 6.1 Reports

**Path:** Reports tab

All data is scoped to your assigned branch.

#### Applying filters

1. Set a **From** and **To** date to define the reporting period.
2. Optionally select a specific **Product** to focus stock movement data.
3. The page refreshes automatically.

#### Report sections

| Section | Description | Flag required |
|---|---|---|
| Metric cards | Revenue, Revenue change %, Transactions, Low Stock Count. | None |
| Financial Summary | Revenue, Cost, Gross Profit, Avg Transaction Value. | REPORTS_FINANCIAL |
| Top Products | Products ranked by revenue with visual bars. | None |
| Cashier Performance | Per-cashier transaction count and revenue. | REPORTS_CASHIER_PERFORMANCE |
| Low Stock Watchlist | Products at or below reorder level. | None |
| Branch Comparison | Revenue by branch (for multi-branch views). | None |
| Stock Movement History | All stock-in / stock-out events in the period. | None |
| Recent Transactions | Latest sales with reference, cashier, amount, method. | None |

> If a section does not appear, the feature flag for it may be disabled at your branch. Contact your Branch Manager.

---

## 7. Feature Flag Reference

Feature flags allow managers to enable or disable parts of the system without a software update. If a feature described in this guide is not visible, it may be controlled by a flag.

| Flag name | Controls | Who can change it |
|---|---|---|
| **POS Discounts** | Per-item discount field at checkout | System Admin (global), Branch Manager (override) |
| **POS Credit Payment** | Credit option in the payment method dropdown | System Admin (global), Branch Manager (override) |
| **POS Customer Selection** | Customer dropdown and quick-add form at checkout | System Admin (global), Branch Manager (override) |
| **Inventory Transfers** | Transfers tab in the Inventory page | System Admin (global), Branch Manager (override) |
| **Inventory Purchase Orders** | Purchases tab in the Inventory page | System Admin (global), Branch Manager (override) |
| **Reports Financial** | Financial summary tile in Reports | System Admin (global), Branch Manager (override) |
| **Reports Cashier Performance** | Cashier performance section in Reports | System Admin (global), Branch Manager (override) |

**Resolution order:** Branch override → Global setting → Feature is disabled.

---

## 8. Audit Event Reference

Every significant action in SaleSync is automatically recorded. The table below describes each event type visible in the Audit Log.

| Category | Event | Triggered by |
|---|---|---|
| **Authentication** | LOGIN_SUCCESS | Successful username/password login. |
| | LOGIN_FAILURE | Failed login attempt (wrong credentials). |
| | LOGOUT | User clicked Sign Out. |
| | TOKEN_REFRESHED | Session token was silently refreshed. |
| **User Management** | USER_CREATED | A new user account was created. |
| | USER_UPDATED | User details (name, role, branch) were changed. |
| | USER_DEACTIVATED | A user account was deactivated. |
| **Branch** | BRANCH_CREATED | A new branch was added to the system. |
| | BRANCH_UPDATED | Branch details (name, code, address) were edited. |
| | BRANCH_SETTINGS_UPDATED | Tax rate, receipt header, or default payment method changed. |
| **Inventory** | PRODUCT_CREATED | A new product was added. |
| | PRODUCT_UPDATED | Product details or pricing were edited. |
| | PRODUCT_DEACTIVATED | A product was soft-deleted. |
| | STOCK_ADJUSTED | A manual stock adjustment was made. |
| | TRANSFER_CREATED | A stock transfer request was submitted. |
| | TRANSFER_APPROVED | A stock transfer was approved and stock moved. |
| | PURCHASE_ORDER_CREATED | Goods were received from a supplier. |
| **Point of Sale** | TRANSACTION_COMPLETED | A sale was completed at checkout. |
| | TRANSACTION_VOIDED | A completed sale was reversed. |
| | RETURN_PROCESSED | A return was processed against a sale. |
| **Feature Flags** | FEATURE_FLAG_UPDATED | A global flag value was changed. |
| | FEATURE_FLAG_OVERRIDE_SET | A branch-level override was added or updated. |
| | FEATURE_FLAG_OVERRIDE_REMOVED | A branch-level override was removed. |

---

## 9. Role Capabilities at a Glance

| Capability | System Admin | Branch Manager | Inventory Staff | Cashier | Viewer |
|---|:---:|:---:|:---:|:---:|:---:|
| Log in / log out | Yes | Yes | Yes | Yes | Yes |
| View Home page | Yes | Yes | Yes | Yes | Yes |
| View product catalogue | Yes | Yes | Yes | Yes | Yes |
| Add / edit products | Yes | Yes | Yes | No | No |
| Deactivate products | Yes | Yes | No | No | No |
| Adjust stock | Yes | Yes | Yes | No | No |
| Create transfer requests | Yes | Yes | Yes | No | No |
| Approve transfers | Yes | Yes | No | No | No |
| Create purchase orders | Yes | Yes | Yes | No | No |
| Process sales (POS) | Yes | Yes | No | Yes | No |
| Void transactions | Yes | Yes | No | No | No |
| Create / link customers | Yes | Yes | No | Yes* | No |
| View reports | Yes | Yes | No | No | Yes |
| Create / edit branches | Yes | No | No | No | No |
| Update branch settings | Yes | Own branch | No | No | No |
| View audit logs | Yes | Own branch | No | No | No |
| Manage feature flags (global) | Yes | No | No | No | No |
| Set branch flag overrides | Yes | Own branch | No | No | No |
| Switch active branch | Yes | No | No | No | No |

*Requires `POS_CUSTOMER_SELECTION` feature flag to be enabled.

---

*SaleSync User Guide — generated for the current implementation.*
