package com.salesync.apigateway.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.Role;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** Plain unit test: no Spring context, no database. */
class JwtServiceTest {

    private static final String SECRET = "dGVzdC1vbmx5LXNlY3JldC1rZXktZm9yLXNhbGVzeW5jLWF1dG9tYXRlZC10ZXN0cw==";

    private static AuthUser user(String username) {
        Branch branch = new Branch();
        ReflectionTestUtils.setField(branch, "id", 7L);
        Role role = new Role();
        ReflectionTestUtils.setField(role, "name", RoleName.CASHIER);
        AppUser user = new AppUser();
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setUsername(username);
        user.setPasswordHash("x");
        user.setActive(true);
        user.setBranch(branch);
        user.getRoles().add(role);
        return new AuthUser(user);
    }

    @Test
    void rejectsShortSecrets() {
        assertThatThrownBy(() -> new JwtService("too-short", 60_000)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void issuedTokenIsValidForItsUser() {
        JwtService jwt = new JwtService(SECRET, 60_000);
        String token = jwt.generateAccessToken(user("alice"));
        assertThat(jwt.extractUsername(token)).isEqualTo("alice");
        assertThat(jwt.isTokenValid(token, user("alice"))).isTrue();
        assertThat(jwt.isTokenValid(token, user("bob"))).isFalse();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String foreign = new JwtService("YW5vdGhlci1zZWNyZXQta2V5LXRoYXQtaXMtbG9uZy1lbm91Z2gtMTIzNDU2", 60_000)
                .generateAccessToken(user("alice"));
        assertThatThrownBy(() -> new JwtService(SECRET, 60_000).extractUsername(foreign))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = new JwtService(SECRET, -1_000).generateAccessToken(user("alice"));
        assertThatThrownBy(() -> new JwtService(SECRET, 60_000).extractUsername(token))
                .isInstanceOf(RuntimeException.class);
    }
}
