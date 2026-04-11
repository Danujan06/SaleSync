package com.salesync.auth.domain;

/**
 * Canonical list of every feature flag key in the system.
 * Adding a flag here + a matching row in the V8 migration is all that's needed
 * to introduce a new flag — no code changes elsewhere required.
 */
public enum FeatureFlagKey {

    POS_DISCOUNTS("Allow cashiers to apply per-item discounts at checkout"),
    POS_CREDIT_PAYMENT("Allow the credit payment method at POS checkout"),
    POS_CUSTOMER_SELECTION("Allow cashiers to link a customer record to a sale"),
    INVENTORY_TRANSFERS("Enable inter-branch stock transfer requests and approvals"),
    INVENTORY_PURCHASE_ORDERS("Enable purchase order creation and goods receiving"),
    REPORTS_FINANCIAL("Show financial summary, revenue, and margin reports"),
    REPORTS_CASHIER_PERFORMANCE("Show per-cashier sales performance breakdown in reports"),
    POS_SMS_RECEIPT("Send an SMS receipt to the customer's phone number when a sale is completed");

    private final String description;

    FeatureFlagKey(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
