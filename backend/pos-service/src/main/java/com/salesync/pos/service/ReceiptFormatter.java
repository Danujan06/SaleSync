package com.salesync.pos.service;

import com.salesync.pos.domain.SaleTransaction;
import com.salesync.pos.domain.TransactionItem;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Builds the plain-text SMS receipt message for a completed sale transaction.
 *
 * The message is intentionally compact — SMS messages over 160 characters are
 * split into multiple segments by carriers, incurring extra costs. We keep the
 * header short and omit zero-value discount lines to stay within budget.
 */
public final class ReceiptFormatter {

    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
                    .withZone(ZoneId.of("Asia/Colombo"));

    private ReceiptFormatter() {
    }

    public static String format(SaleTransaction tx) {
        StringBuilder sb = new StringBuilder();

        // ── Header ──────────────────────────────────────────────────────────
        sb.append("SaleSync Receipt\n");
        sb.append("Branch: ").append(tx.getBranch().getName()).append("\n");
        sb.append("Ref: ").append(tx.getReferenceNumber()).append("\n");
        sb.append("Date: ").append(DISPLAY_FORMAT.format(tx.getCreatedAt())).append("\n");

        // ── Line items ───────────────────────────────────────────────────────
        sb.append("\nItems:\n");
        for (TransactionItem item : tx.getItems()) {
            sb.append(String.format("  %s x%d = %.2f%n",
                    item.getProduct().getName(),
                    item.getQuantity(),
                    item.getLineTotal()));
        }

        // ── Totals ───────────────────────────────────────────────────────────
        sb.append("\n");
        sb.append(String.format("Subtotal: %.2f%n", tx.getSubtotal()));
        if (tx.getDiscount() != null && tx.getDiscount().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format("Discount: -%.2f%n", tx.getDiscount()));
        }
        sb.append(String.format("Tax:      %.2f%n", tx.getTax()));
        sb.append(String.format("Total:    %.2f%n", tx.getTotal()));

        // ── Payment ──────────────────────────────────────────────────────────
        sb.append("\nPaid by: ").append(tx.getPaymentMethod().name()).append("\n");
        sb.append("\nThank you for your purchase!");

        return sb.toString();
    }
}
