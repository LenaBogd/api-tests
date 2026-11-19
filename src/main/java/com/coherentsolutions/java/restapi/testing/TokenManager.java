package com.coherentsolutions.java.restapi.testing;

import java.io.IOException;
import java.time.Instant;
import java.util.Objects;

public final class TokenManager {
    private static final long EXPIRY_MARGIN_SECONDS = 30;

    private final OAuthClient oauthClient;
    private CachedToken readToken;
    private CachedToken writeToken;
    private static TokenManager instance;
    private final String baseUrl;

    private record CachedToken(String value, Instant validUntil) {
        boolean isValid() {
            return Instant.now().isBefore(validUntil);
        }
    }

    private TokenManager(String baseUrl) {
        this.baseUrl = Objects.requireNonNull(baseUrl)
                .replaceAll("/+$", "");
        this.oauthClient = new OAuthClient(this.baseUrl);
    }

    public static synchronized TokenManager getInstance(String baseUrl) {
        String normalized = Objects.requireNonNull(baseUrl)
                .replaceAll("/+$", "");

        if (instance == null) {
            instance = new TokenManager(normalized);

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    instance.closeHttpClient();
                } catch (IOException e) {
                    System.err.println(
                            "Failed to close OAuth HTTP client: "
                                    + e.getMessage()
                    );
                }
            }, "token-manager-shutdown"));
        } else if (!instance.baseUrl.equals(normalized)) {
            throw new IllegalArgumentException(
                    "TokenManager is already configured for "
                            + instance.baseUrl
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
        TokenResponse response = oauthClient.requestToken(scope);
        Long expiresIn = response.getExpiresIn();

        long cacheSeconds = expiresIn == null
                ? 0
                : Math.max(0, expiresIn - EXPIRY_MARGIN_SECONDS);

        return new CachedToken(
                response.getAccessToken(),
                Instant.now().plusSeconds(cacheSeconds)
        );
    }

    public synchronized void clearTokens() {
        readToken = null;
        writeToken = null;
    }

    private void closeHttpClient() throws IOException {
        oauthClient.close();
    }
}