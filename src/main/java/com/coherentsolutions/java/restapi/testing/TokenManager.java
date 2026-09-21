package com.coherentsolutions.java.restapi.testing;

public class TokenManager {
    private final OAuthClient oauthClient;

    private String readToken;
    private String writeToken;
    private final String baseUrl = "http://localhost:49000";

    private TokenManager() {
        this.oauthClient = new OAuthClient(baseUrl);
    }

    TokenManager(OAuthClient oauthClient) {
        this.oauthClient = oauthClient;
    }

    private static class Holder {
        private static final TokenManager INSTANCE = new TokenManager();
    }

    public static TokenManager getInstance() {
        return Holder.INSTANCE;
    }

    /**
     * Token with "write" scope: use for POST/PUT/PATCH/DELETE requests.
     */
    public synchronized String getWriteToken() {
        if (writeToken == null) {
            writeToken = oauthClient.generateToken(OAuthClient.Scope.WRITE);
        }
        return writeToken;
    }

    /**
     * Token with "read" scope: use for GET requests.
     */
    public synchronized String getReadToken() {
        if (readToken == null) {
            readToken = oauthClient.generateToken(OAuthClient.Scope.READ);
        }
        return readToken;
    }

    public synchronized void clearTokens() {
        readToken = null;
        writeToken = null;
    }
}
