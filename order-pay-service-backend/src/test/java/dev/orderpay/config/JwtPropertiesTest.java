package dev.orderpay.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtPropertiesTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "only-thirty-one-bytes-long-here"})
    void rejectsMissingOrShortSecret(String secret) {
        assertThatThrownBy(() -> new JwtProperties(secret, "issuer", Duration.ofMinutes(5)))
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void toStringHidesSecret() {
        String secret = "x".repeat(32);
        assertThat(new JwtProperties(secret, "issuer", Duration.ofMinutes(5)).toString())
                .doesNotContain(secret);
    }
}
