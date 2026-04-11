package com.salesync.pos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Twilio SMS configuration.
 *
 * Bound from application.yml under the "app.sms" prefix:
 *
 *   app.sms.enabled        = ${SMS_ENABLED:false}
 *   app.sms.account-sid    = ${TWILIO_ACCOUNT_SID:}
 *   app.sms.auth-token     = ${TWILIO_AUTH_TOKEN:}
 *   app.sms.from-number    = ${TWILIO_FROM_NUMBER:}
 *
 * Set SMS_ENABLED=true and supply real Twilio credentials to activate SMS receipts.
 */
@ConfigurationProperties(prefix = "app.sms")
public class SmsProperties {

    private boolean enabled = false;
    private String accountSid = "";
    private String authToken = "";
    private String fromNumber = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getAccountSid() {
        return accountSid;
    }

    public void setAccountSid(String accountSid) {
        this.accountSid = accountSid;
    }

    public String getAuthToken() {
        return authToken;
    }

    public void setAuthToken(String authToken) {
        this.authToken = authToken;
    }

    public String getFromNumber() {
        return fromNumber;
    }

    public void setFromNumber(String fromNumber) {
        this.fromNumber = fromNumber;
    }
}
