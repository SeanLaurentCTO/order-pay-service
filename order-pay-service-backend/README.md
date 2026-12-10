# Order Payment Service

Order and payment backend built with Java 21, Spring Boot 3.5, MySQL 8.4 and Stripe Checkout (test mode).

Work in progress. Available now: registration, login with JWT, OpenAPI documentation.

## Run locally

Requires Java 21 and Docker.

1. Copy `.env.example` to `.env` and fill in the empty values.
2. `docker compose up -d`
3. `./mvnw spring-boot:run` (Windows: `.\mvnw.cmd spring-boot:run`)
4. Open <http://localhost:8080/swagger-ui.html>

## Test

- `./mvnw test`: unit tests, no Docker needed
- `./mvnw verify`: also runs integration tests against a real MySQL (Testcontainers)
