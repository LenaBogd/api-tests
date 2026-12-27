package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.RestAssured;
import io.restassured.response.Response;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.util.Objects;

public class OAuthClient implements Closeable {
    private static final String TOKEN_PATH = "/oauth/token";
    private final String baseUrl;
    private final String clientId;
    private final String clientSecret;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public enum Scope {
        READ("read"), WRITE("write");

        private final String value;

        Scope(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }
    }

    public OAuthClient(String baseUrl) {
        String normalized = Objects.requireNonNull(baseUrl, "baseUrl")
                .strip().replaceAll("/+$", "");
        URI uri = URI.create(normalized);
        String scheme = uri.getScheme();
        if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "baseUrl must be an HTTP(S) URL with a host "
                            + "and without credentials, query, or fragment");
        }
        this.baseUrl = normalized;
        this.clientId = envOrThrow("OAUTH_CLIENT_ID");
        this.clientSecret = envOrThrow("OAUTH_CLIENT_SECRET");
    }

    private static String envOrThrow(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing environment variable: " + key);
        }
        return value;
    }

    public TokenResponse requestToken(Scope scope) {
        Objects.requireNonNull(scope, "scope must not be null");
        try {
            Response response = RestAssured.given()
                    .baseUri(baseUrl)
                    .auth().preemptive().basic(clientId, clientSecret)
                    .contentType("application/x-www-form-urlencoded")
                    .formParam("grant_type", "client_credentials")
                    .formParam("scope", scope.value())
                    .when().post(TOKEN_PATH);

            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "OAuth token request failed with HTTP " + response.statusCode());
            }
            String json = response.asString();
            if (json.isBlank()) {
                throw new IllegalStateException(
                        "OAuth token endpoint returned HTTP 200 with an empty body");
            }
            TokenResponse tokenResponse = objectMapper.readValue(json, TokenResponse.class);
            if (tokenResponse == null || !tokenResponse.hasAccessToken()) {
                throw new IllegalStateException(
                        "OAuth response does not contain a valid access_token");
            }
            return tokenResponse;
        } catch (IOException e) {
            throw new IllegalStateException(
                    "OAuth token response processing failed for scope " + scope.value(), e);
        }
    }

    @Override
    public void close() throws IOException {
        // REST Assured manages its own HTTP connections.
    }
}
