package dev.orderpay.auth;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
