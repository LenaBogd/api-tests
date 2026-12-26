package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;

public final class UsersClient implements AutoCloseable {
    private final String baseUrl;
    private final TokenManager tokenManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public UsersClient(String baseUrl) {
        this.baseUrl = validateBaseUrl(baseUrl);
        this.tokenManager = TokenManager.getInstance(this.baseUrl);
    }

    private static String validateBaseUrl(String value) {
        String normalized = Objects.requireNonNull(value, "baseUrl").strip();
        final URI uri;
        try {
            uri = new URI(normalized);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid baseUrl", e);
        }
        boolean supportedScheme = "http".equalsIgnoreCase(uri.getScheme())
                || "https".equalsIgnoreCase(uri.getScheme());
        if (!supportedScheme || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "baseUrl must be an HTTP(S) URL with a host "
                            + "and without credentials, query, or fragment");
        }
        return normalized.replaceAll("/+$", "");
    }

    private RequestSpecification authorized(String token) {
        return RestAssured.given()
                .baseUri(baseUrl)
                .accept("application/json")
                .auth().oauth2(token);
    }

    private static HttpResult result(Response response) {
        return new HttpResult(response.statusCode(), response.asString());
    }

    public record HttpResult(int statusCode, String body) {}

    public HttpResult createUser(UserPayload user) throws IOException {
        Objects.requireNonNull(user, "user");
        return result(authorized(tokenManager.getWriteToken())
                .contentType("application/json")
                .body(objectMapper.writeValueAsString(user))
                .when().post("/users"));
    }

    public HttpResult getUsers() throws IOException {
        return getUsers(null, null, null);
    }

    public HttpResult getUsers(
            Integer olderThan, Integer youngerThan, UserPayload.Sex sex
    ) throws IOException {
        RequestSpecification request = authorized(tokenManager.getReadToken());
        if (olderThan != null) {
            request.queryParam("olderThan", olderThan);
        }
        if (youngerThan != null) {
            request.queryParam("youngerThan", youngerThan);
        }
        if (sex != null) {
            request.queryParam("sex", sex.name());
        }
        return result(request.when().get("/users"));
    }

    public List<UserPayload> parseUsers(HttpResult response) throws IOException {
        Objects.requireNonNull(response, "response");
        if (response.statusCode() != 200) {
            throw new IOException(
                    "Cannot parse users: expected HTTP 200, got " + response.statusCode());
        }
        String body = response.body();
        if (body == null || body.isBlank()) {
            throw new IOException(
                    "Cannot parse users: expected a JSON array, but body was empty");
        }
        List<UserPayload> users = objectMapper.readValue(
                body, new TypeReference<List<UserPayload>>() {});
        if (users == null) {
            throw new IOException(
                    "Cannot parse users: expected a JSON array, but received null");
        }
        return users;
    }

    public HttpResult deleteUser(UserPayload user) throws IOException {
        Objects.requireNonNull(user, "user");
        return result(authorized(tokenManager.getWriteToken())
                .contentType("application/json")
                .body(objectMapper.writeValueAsString(user))
                .when().delete("/users"));
    }

    public HttpResult updateUser(UpdateUserRequest update) throws IOException {
        Objects.requireNonNull(update, "update");
        return result(authorized(tokenManager.getWriteToken())
                .contentType("application/json")
                .body(objectMapper.writeValueAsString(update))
                .when().put("/users"));
    }

    public HttpResult uploadUsers(List<UserPayload> users) throws IOException {
        Objects.requireNonNull(users, "users");
        byte[] json = objectMapper.writeValueAsBytes(users);
        return result(authorized(tokenManager.getWriteToken())
                .multiPart("file", "users.json", json, "application/json")
                .when().post("/users/upload"));
    }

    @Override
    public void close() throws IOException {
        // REST Assured manages its own HTTP connections.
    }
}
