package com.coherentsolutions.java.restapi.testing;
import java.io.Closeable;
import java.io.IOException;

public class TokenManager implements Closeable{
    private final OAuthClient oauthClient;
    private String readToken;
    private String writeToken;

    /**
     * Visible for testing: allows injecting a fake/mocked OAuthClient.
     */
    public TokenManager(String baseUrl) {
        this.oauthClient = new OAuthClient(baseUrl);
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

    @Override
    public void close() throws IOException {
        oauthClient.close();
    }
}
