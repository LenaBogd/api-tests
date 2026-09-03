package com.coherentsolutions.java.restapi.testing;

public class TokenManager {
    private static TokenManager instance;

    private final OAuthClient oauthClient;

    private String readToken;
    private String writeToken;

    private TokenManager() {
        this.oauthClient = new OAuthClient();
    }

    public static TokenManager getInstance() {

        if (instance == null) {
            instance = new TokenManager();
        }

        return instance;
    }

    public String getWriteToken() {

        if (writeToken == null) {
            writeToken = oauthClient.generateToken("write");
        }

        return writeToken;
    }

    public String getReadToken() {

        if (readToken == null) {
            readToken = oauthClient.generateToken("read");
        }

        return readToken;
    }
}
