package com.coherentsolutions.java.restapi.testing;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpHeaders;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.apache.http.client.methods.HttpGet;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.client.methods.RequestBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class UsersClient implements AutoCloseable {
    private final String baseUrl;
    private final CloseableHttpClient httpClient;
    private final TokenManager tokenManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public UsersClient(String baseUrl) {
        this.baseUrl = Objects.requireNonNull(baseUrl).replaceAll("/+$", "");
        this.tokenManager = TokenManager.getInstance(this.baseUrl);
        this.httpClient = HttpClients.createDefault();
    }

    public HttpResult createUser(UserPayload user) throws IOException {
        Objects.requireNonNull(user, "user");

        HttpPost request = new HttpPost(baseUrl + "/users");
        request.setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + tokenManager.getWriteToken()
        );
        request.setHeader(HttpHeaders.ACCEPT, "application/json");
        request.setEntity(new StringEntity(
                objectMapper.writeValueAsString(user),
                ContentType.APPLICATION_JSON
        ));

        return execute(request);
    }

    public record HttpResult(int statusCode, String body) {}

    @Override
    public void close() throws IOException {
        httpClient.close();
    }

    public HttpResult getUsers() throws IOException {
        HttpGet request = new HttpGet(baseUrl + "/users");
        request.setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + tokenManager.getReadToken()
        );
        request.setHeader(HttpHeaders.ACCEPT, "application/json");

        return execute(request);
    }

    private HttpResult execute(HttpUriRequest request) throws IOException {
        try (CloseableHttpResponse response = httpClient.execute(request)) {
            String body = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(
                    response.getEntity(),
                    StandardCharsets.UTF_8
            );

            return new HttpResult(
                    response.getStatusLine().getStatusCode(),
                    body
            );
        }
    }

    public List<UserPayload> parseUsers(HttpResult response) throws IOException {
        return objectMapper.readValue(
                response.body(),
                new TypeReference<List<UserPayload>>() {}
        );
    }

    public HttpResult deleteUser(UserPayload user) throws IOException {
        Objects.requireNonNull(user, "user");

        HttpUriRequest request = RequestBuilder.delete(baseUrl + "/users")
                .setHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + tokenManager.getWriteToken()
                )
                .setHeader(HttpHeaders.ACCEPT, "application/json")
                .setEntity(new StringEntity(
                        objectMapper.writeValueAsString(user),
                        ContentType.APPLICATION_JSON
                ))
                .build();

        return execute(request);
    }
}