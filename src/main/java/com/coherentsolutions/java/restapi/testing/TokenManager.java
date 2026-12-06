package com.coherentsolutions.java.restapi.testing;

import java.io.IOException;
import java.time.Instant;
import java.util.Objects;

/**
 * Caches read and write OAuth tokens for one configured base URL.
 * The OAuth client is registered for cleanup at JVM shutdown.
 */
public final class TokenManager {
    private static final long EXPIRY_MARGIN_SECONDS = 30;

    private final OAuthClient oauthClient;
    private CachedToken readToken;
    private CachedToken writeToken;
    private static TokenManager instance;
    private final String baseUrl;

    // validUntil is the local cache reuse deadline, not the token's actual expiry.
    private record CachedToken(String value, Instant validUntil) {
        boolean isValid() {
            return Instant.now().isBefore(validUntil);
        }
        @Override
        public String toString() {
            return "CachedToken[value=***, validUntil="
                    + validUntil + "]";
        }
    }

    private TokenManager(String baseUrl) {
        this.baseUrl = baseUrl;
        this.oauthClient = new OAuthClient(this.baseUrl);
    }

    public static synchronized TokenManager getInstance(String baseUrl) {
        String normalized = Objects.requireNonNull(baseUrl, "baseUrl")
                .strip()
                .replaceAll("/+$", "");

        if (normalized.isBlank()) {
            throw new IllegalArgumentException("baseUrl must not be blank");
        }

        if (instance == null) {
            TokenManager created = new TokenManager(normalized);

            try {
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        created.closeHttpClient();
                    } catch (IOException e) {
                        System.err.println(
                                "Failed to close OAuth HTTP client: " + e.getMessage()
                        );
                    }
                }, "token-manager-shutdown"));
            } catch (RuntimeException | Error e) {
                try {
                    created.closeHttpClient();
                } catch (IOException closeFailure) {
                    e.addSuppressed(closeFailure);
                }
                throw e;
            }

            instance = created;
        } else if (!instance.baseUrl.equals(normalized)) {
            throw new IllegalArgumentException(
                    "TokenManager is already configured for " + instance.baseUrl
            );
        }

        return instance;
    }

    public synchronized String getReadToken() {
        if (readToken == null || !readToken.isValid()) {
            readToken = requestToken(OAuthClient.Scope.READ);
        }
        return readToken.value();
    }

    public synchronized String getWriteToken() {
        if (writeToken == null || !writeToken.isValid()) {
            writeToken = requestToken(OAuthClient.Scope.WRITE);
        }
        return writeToken.value();
    }

    private CachedToken requestToken(OAuthClient.Scope scope) {
        Instant requestedAt = Instant.now();
        TokenResponse response = oauthClient.requestToken(scope);
        Long expiresIn = response.getExpiresIn();

        if (expiresIn == null) {
            return new CachedToken(response.getAccessToken(), requestedAt);
        }

        if (expiresIn <= 0) {
            throw new IllegalStateException("OAuth token lifetime must be positive");
        }

        long cacheSeconds = expiresIn > EXPIRY_MARGIN_SECONDS
                ? expiresIn - EXPIRY_MARGIN_SECONDS
                : 0;

        final Instant validUntil;
        try {
            validUntil = requestedAt.plusSeconds(cacheSeconds);
        } catch (java.time.DateTimeException | ArithmeticException e) {
            throw new IllegalStateException(
                    "OAuth token lifetime is outside the supported range", e
            );
        }

        return new CachedToken(response.getAccessToken(), validUntil);
    }

    /**
     * Clears local token caches without revoking tokens or changing the base URL.
     */
    public synchronized void clearTokens() {
        readToken = null;
        writeToken = null;
    }

    private void closeHttpClient() throws IOException {
        oauthClient.close();
    }
}