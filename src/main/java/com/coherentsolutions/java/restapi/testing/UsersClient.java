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
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.utils.URIBuilder;
import java.net.URISyntaxException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class UsersClient implements AutoCloseable {
    private final String baseUrl;
    private final CloseableHttpClient httpClient;
    private final TokenManager tokenManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public UsersClient(String baseUrl) {
        this.baseUrl = Objects.requireNonNull(baseUrl, "baseUrl")
                .strip()
                .replaceAll("/+$", "");
        this.tokenManager = TokenManager.getInstance(this.baseUrl);
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(5_000)
                .setConnectionRequestTimeout(5_000)
                .setSocketTimeout(10_000)
                .build();

        this.httpClient = HttpClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .build();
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
        return getUsers(null, null, null);
    }

    public HttpResult getUsers(
            Integer olderThan,
            Integer youngerThan,
            UserPayload.Sex sex
    ) throws IOException {
        try {
            URIBuilder uri = new URIBuilder(baseUrl + "/users");

            if (olderThan != null) {
                uri.addParameter("olderThan", olderThan.toString());
            }
            if (youngerThan != null) {
                uri.addParameter("youngerThan", youngerThan.toString());
            }
            if (sex != null) {
                uri.addParameter("sex", sex.name());
            }

            HttpGet request = new HttpGet(uri.build());
            request.setHeader(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + tokenManager.getReadToken()
            );
            request.setHeader(HttpHeaders.ACCEPT, "application/json");

            return execute(request);
        } catch (URISyntaxException e) {
            throw new IOException("Could not build GET /users URL", e);
        }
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
        } catch (IOException e) {
            throw new IOException(
                    request.getMethod() + " " + request.getURI() + " failed",
                    e
            );
        }
    }

    public List<UserPayload> parseUsers(HttpResult response) throws IOException {
        Objects.requireNonNull(response, "response");

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Cannot parse users: expected HTTP 200, got "
                            + response.statusCode()
            );
        }

        String body = response.body();
        if (body == null || body.isBlank()) {
            throw new IOException(
                    "Cannot parse users: expected a JSON array, but body was empty"
            );
        }

        List<UserPayload> users = objectMapper.readValue(
                body,
                new TypeReference<List<UserPayload>>() {}
        );

        if (users == null) {
            throw new IOException(
                    "Cannot parse users: expected a JSON array, but received null"
            );
        }

        return users;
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