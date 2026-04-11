package com.salesync.pos.service;

import com.salesync.auth.domain.FeatureFlagKey;
import com.salesync.auth.service.FeatureFlagService;
import com.salesync.pos.config.SmsProperties;
import com.salesync.pos.domain.Customer;
import com.salesync.pos.domain.SaleTransaction;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import jakarta.annotation.PostConstruct;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Sends an SMS receipt to a customer's phone number after a sale is completed.
 *
 * Design notes:
 * ─────────────
 * • The Twilio HTTP call runs on a separate thread (fire-and-forget) so that a
 *   slow or unavailable SMS gateway never delays the POS checkout response.
 * • The receipt message is formatted synchronously while the JPA session is
 *   still open (safe access to lazy associations), then only the plain String
 *   is handed to the async task.
 * • Failures are logged as WARN and swallowed — a failed SMS must never roll
 *   back an already-committed sale.
 * • The feature is guarded by both the "app.sms.enabled" configuration flag
 *   (Twilio credentials present) and the POS_SMS_RECEIPT feature flag
 *   (per-branch opt-in via the Flags admin page).
 */
@Service
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);

    private final SmsProperties props;
    private final FeatureFlagService featureFlagService;

    public SmsService(SmsProperties props, FeatureFlagService featureFlagService) {
        this.props = props;
        this.featureFlagService = featureFlagService;
    }

    @PostConstruct
    void init() {
        if (props.isEnabled()) {
            Twilio.init(props.getAccountSid(), props.getAuthToken());
            log.info("SMS receipts enabled — Twilio initialised (from: {})", props.getFromNumber());
        } else {
            log.info("SMS receipts disabled — set SMS_ENABLED=true and supply Twilio credentials to activate.");
        }
    }

    /**
     * Sends an SMS receipt for the completed transaction if all of the
     * following conditions are true:
     *
     * 1. The transaction has an associated customer.
     * 2. That customer has a non-blank phone number.
     * 3. The "app.sms.enabled" property is {@code true} (Twilio credentials present).
     * 4. The {@code POS_SMS_RECEIPT} feature flag is enabled for the branch.
     *
     * The Twilio API call is made asynchronously so it never blocks the HTTP
     * response returned to the cashier.
     *
     * @param transaction the saved, completed {@link SaleTransaction}
     * @param branchId    branch context used for feature-flag resolution
     */
    public void sendReceiptAsync(SaleTransaction transaction, Long branchId) {
        Customer customer = transaction.getCustomer();
        if (customer == null || !StringUtils.hasText(customer.getPhone())) {
            return;
        }

        if (!props.isEnabled()) {
            log.debug("SMS disabled — skipping receipt for {}", transaction.getReferenceNumber());
            return;
        }

        if (!featureFlagService.isEnabled(FeatureFlagKey.POS_SMS_RECEIPT.name(), branchId)) {
            log.debug("POS_SMS_RECEIPT flag off for branch {} — skipping SMS", branchId);
            return;
        }

        // Format within the current JPA session (lazy associations still accessible)
        String body = ReceiptFormatter.format(transaction);
        String toNumber = normalisePhone(customer.getPhone());
        String fromNumber = props.getFromNumber();
        String ref = transaction.getReferenceNumber();

        // Dispatch to a background thread — checkout response is never held up
        CompletableFuture.runAsync(() -> {
            try {
                Message.creator(
                        new PhoneNumber(toNumber),
                        new PhoneNumber(fromNumber),
                        body
                ).create();
                log.info("SMS receipt sent to {} for transaction {}", toNumber, ref);
            } catch (Exception ex) {
                log.error("SMS receipt failed for transaction {}: {}", ref, ex.getMessage(), ex);
            }
        });
    }

    /**
     * Normalises a phone number to E.164 format for Twilio.
     *
     * Strips spaces, dashes, and parentheses. If the number does not already
     * start with '+', one is prepended. Callers should store numbers in
     * international format (e.g. +94771234567) to ensure correct routing.
     */
    private String normalisePhone(String phone) {
        String cleaned = phone.replaceAll("[\\s\\-()]", "");
        return cleaned.startsWith("+") ? cleaned : "+" + cleaned;
    }
}
