package com.salesync.apigateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.salesync.apigateway.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Client mistakes must come back as 4xx, never as 500 "Unexpected error". */
class ErrorHandlingApiTest extends IntegrationTestBase {

    @Test
    @DisplayName("bean validation failures return 400 with field errors")
    void validationErrorsAre400() throws Exception {
        Response response = postJson("/inventory/categories", admin().accessToken(), "{\"name\":\"\"}");
        assertThat(response.status()).isEqualTo(400);
        assertThat(response.at("/validationErrors").toString()).contains("name");
    }

    @Test
    @DisplayName("unknown transfer id returns 404")
    void unknownEntityIs404() throws Exception {
        assertThat(putJson("/inventory/transfers/999999999/approve", admin().accessToken(), null).status())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("malformed JSON returns 400")
    void malformedJsonIs400() throws Exception {
        assertThat(postJson("/inventory/categories", admin().accessToken(), "{not json").status()).isEqualTo(400);
    }

    @Test
    @DisplayName("unknown route returns 404")
    void unknownRouteIs404() throws Exception {
        assertThat(getJson("/definitely/not/a/route", admin().accessToken()).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("non-numeric path id returns 400")
    void typeMismatchIs400() throws Exception {
        assertThat(getJson("/pos/transactions/abc", admin().accessToken()).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("wrong HTTP method returns 405")
    void wrongMethodIs405() throws Exception {
        assertThat(deleteJson("/health", null).status()).isEqualTo(405);
    }
}
