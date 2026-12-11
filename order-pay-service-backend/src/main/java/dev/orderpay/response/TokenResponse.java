package dev.orderpay.response;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
