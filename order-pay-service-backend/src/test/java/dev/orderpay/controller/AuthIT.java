package dev.orderpay.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.orderpay.config.JwtProperties;
import dev.orderpay.dao.UserRepository;
import dev.orderpay.entity.user.Role;
import dev.orderpay.entity.user.User;
import dev.orderpay.exception.ConflictException;
import dev.orderpay.service.AuthService;
import dev.orderpay.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class AuthIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired AuthService auth;
    @Autowired JwtEncoder encoder;
    @Autowired JwtProperties jwtProperties;

    private final String email = "user-" + UUID.randomUUID() + "@example.com";

    @Test
    void registerLoginAndReadOwnProfile() throws Exception {
        register(email.toUpperCase(), "password-1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        getWithToken("/api/users/me", login(email, "password-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        assertThat(users.findByEmail(email).orElseThrow().getPasswordHash()).startsWith("$2");
    }

    @Test
    void callerCannotChooseRole() throws Exception {
        send("/api/auth/register", Map.of("email", email, "password", "password-1", "role", "ADMIN"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        register(email, "password-1").andExpect(status().isCreated());
        register(email, "password-2").andExpect(status().isConflict());
    }

    @Test
    void concurrentRegistrationCreatesOneUser() throws Exception {
        int threads = 5;
        CountDownLatch start = new CountDownLatch(1);
        int created = 0;
        try (var pool = Executors.newFixedThreadPool(threads)) {
            List<Future<User>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return auth.register(email, "password-1", Role.USER);
                }));
            }
            start.countDown();
            for (Future<User> result : results) {
                try {
                    result.get();
                    created++;
                } catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOf(ConflictException.class);
                }
            }
        }
        assertThat(created).isEqualTo(1);
    }

    @Test
    void invalidInputListsFields() throws Exception {
        register("not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void passwordOverBcryptLimitIsRejected() throws Exception {
        register(email, "\u5bc6".repeat(30)).andExpect(status().isBadRequest());
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        register(email, "password-1").andExpect(status().isCreated());
        String wrongPassword = send("/api/auth/login", Map.of("email", email, "password", "wrong"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownEmail = send("/api/auth/login", Map.of("email", "x" + email, "password", "wrong"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(wrongPassword).isEqualTo(unknownEmail);
    }

    @Test
    void missingOrInvalidTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401));
        getWithToken("/api/users/me", "not.a.token").andExpect(status().isUnauthorized());

        Instant now = Instant.now();
        getWithToken("/api/users/me", token(jwtProperties.issuer(), now.minus(Duration.ofHours(1))))
                .andExpect(status().isUnauthorized());
        getWithToken("/api/users/me", token("someone-else", now.plus(Duration.ofHours(1))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminAreaRequiresAdminRole() throws Exception {
        register(email, "password-1").andExpect(status().isCreated());
        getWithToken("/api/admin/does-not-exist", login(email, "password-1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        // The administrator passes the security check and only then hits a missing route.
        getWithToken("/api/admin/does-not-exist", login("admin@example.com", "admin-password"))
                .andExpect(status().isNotFound());
    }

    @Test
    void openApiDocumentIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/login']").exists());
    }

    private ResultActions register(String email, String password) throws Exception {
        return send("/api/auth/register", Map.of("email", email, "password", password));
    }

    private String login(String email, String password) throws Exception {
        String body = send("/api/auth/login", Map.of("email", email, "password", password))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("accessToken").asText();
    }

    private ResultActions send(String path, Map<String, String> body) throws Exception {
        return mvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private ResultActions getWithToken(String path, String token) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + token));
    }

    private String token(String issuer, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("1")
                .issuedAt(expiresAt.minus(Duration.ofMinutes(30)))
                .expiresAt(expiresAt)
                .claim("role", "ADMIN")
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
