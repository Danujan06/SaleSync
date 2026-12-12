package com.salesync.apigateway.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.salesync.apigateway.support.IntegrationTestBase;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AuthSecurityApiTest extends IntegrationTestBase {

    @Test
    @DisplayName("health endpoint is public")
    void healthIsPublic() throws Exception {
        JsonNode body = expect(200, getJson("/health", null));
        assertThat(body.get("status").asText()).isEqualTo("ok");
    }

    @Test
    @DisplayName("seeded admin can log in and read /auth/me")
    void adminLoginAndMe() throws Exception {
        Session admin = admin();
        assertThat(admin.accessToken()).isNotBlank();
        assertThat(admin.refreshToken()).isNotBlank();

        JsonNode me = expect(200, getJson("/auth/me", admin.accessToken()));
        assertThat(me.get("username").asText()).isEqualTo("admin");
        assertThat(me.get("roles").toString()).contains("SUPER_ADMIN");
    }

    @Test
    @DisplayName("wrong password is rejected and does not issue tokens")
    void wrongPasswordRejected() throws Exception {
        Response response = postJson("/auth/login", null, Map.of("username", "admin", "password", "nope-nope"));
        assertThat(response.status()).isIn(400, 401);
        assertThat(response.body().has("accessToken")).isFalse();
    }

    @Test
    @DisplayName("refresh rotates the refresh token and the old one stops working")
    void refreshRotatesToken() throws Exception {
        Session admin = admin();
        JsonNode rotated = expect(200, postJson("/auth/refresh", null, Map.of("refreshToken", admin.refreshToken())));
        assertThat(rotated.get("refreshToken").asText()).isNotEqualTo(admin.refreshToken());

        Response reuse = postJson("/auth/refresh", null, Map.of("refreshToken", admin.refreshToken()));
        assertThat(reuse.status()).isEqualTo(400);
    }

    @Test
    @DisplayName("logout revokes the refresh token")
    void logoutRevokesRefreshToken() throws Exception {
        Session admin = admin();
        expect(200, postJson("/auth/logout", admin.accessToken(), Map.of("refreshToken", admin.refreshToken())));
        assertThat(postJson("/auth/refresh", null, Map.of("refreshToken", admin.refreshToken())).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("a cashier cannot use the user administration API")
    void cashierCannotManageUsers() throws Exception {
        Session cashier = createUserAndLogin(admin(), hqBranchId(), "CASHIER");
        assertThat(getJson("/admin/users", cashier.accessToken()).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("a branch manager cannot create a SUPER_ADMIN")
    void branchManagerCannotEscalateToSuperAdmin() throws Exception {
        Session manager = createUserAndLogin(admin(), hqBranchId(), "BRANCH_MANAGER");
        Response response = postJson("/admin/users", manager.accessToken(), Map.of(
                "branchId", hqBranchId(),
                "username", unique("evil"),
                "fullName", "Escalation Attempt",
                "password", DEFAULT_PASSWORD,
                "active", true,
                "roles", Set.of("SUPER_ADMIN")));
        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    @DisplayName("a branch manager cannot create users in another branch")
    void branchManagerCannotCreateUsersElsewhere() throws Exception {
        Session admin = admin();
        long otherBranch = createBranch(admin);
        Session manager = createUserAndLogin(admin, hqBranchId(), "BRANCH_MANAGER");
        Response response = postJson("/admin/users", manager.accessToken(), Map.of(
                "branchId", otherBranch,
                "username", unique("cross"),
                "fullName", "Cross Branch",
                "password", DEFAULT_PASSWORD,
                "active", true,
                "roles", Set.of("CASHIER")));
        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    @DisplayName("deactivated users are refused login")
    void deactivatedUserCannotLogin() throws Exception {
        Session admin = admin();
        Session cashier = createUserAndLogin(admin, hqBranchId(), "CASHIER");
        String username = expect(200, getJson("/auth/me", cashier.accessToken())).get("username").asText();
        expect(200, deleteJson("/admin/users/" + cashier.userId(), admin.accessToken()));

        Response response = postJson("/auth/login", null, Map.of("username", username, "password", DEFAULT_PASSWORD));
        assertThat(response.status()).isIn(400, 401);
    }

    // ------------------------------------------------- regression tests for fixed defects (see TESTING.md)

    @Test
    @DisplayName("a deactivated user cannot keep minting tokens with their refresh token")
    void deactivatedUserCannotRefresh() throws Exception {
        Session admin = admin();
        Session cashier = createUserAndLogin(admin, hqBranchId(), "CASHIER");
        expect(200, deleteJson("/admin/users/" + cashier.userId(), admin.accessToken()));

        Response response = postJson("/auth/refresh", null, Map.of("refreshToken", cashier.refreshToken()));
        assertThat(response.status()).as("refresh after deactivation").isIn(400, 401);
    }

    @Test
    @DisplayName("a deactivated user's still-unexpired access token is rejected")
    void deactivatedUserAccessTokenRejected() throws Exception {
        Session admin = admin();
        Session cashier = createUserAndLogin(admin, hqBranchId(), "CASHIER");
        expect(200, deleteJson("/admin/users/" + cashier.userId(), admin.accessToken()));

        assertThat(getJson("/pos/transactions", cashier.accessToken()).status()).isIn(401, 403);
    }

    @Test
    @DisplayName("requests without a token get 401 so the frontend can refresh / redirect")
    void missingTokenIs401() throws Exception {
        assertThat(getJson("/auth/me", null).status()).isEqualTo(401);
    }

    @Test
    @DisplayName("an invalid or expired token gets 401 (frontend only refreshes on 401)")
    void invalidTokenIs401() throws Exception {
        assertThat(getJson("/auth/me", "not-a-real-jwt").status()).isEqualTo(401);
    }
}
