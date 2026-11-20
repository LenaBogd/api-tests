package com.coherentsolutions.java.restapi.testing;

import org.apache.http.NameValuePair;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.apache.http.HttpHeaders;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.impl.auth.BasicScheme;
import java.io.Closeable;
import java.io.IOException;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.auth.AuthenticationException;
import java.util.Objects;
import java.net.URI;

public class OAuthClient implements Closeable {
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper;

    private final String baseUrl;
    private static final String TOKEN_PATH = "/oauth/token";
    private static final String GRANT_TYPE_CLIENT_CREDENTIALS = "client_credentials";
    private static final String FORM_CONTENT_TYPE = "application/x-www-form-urlencoded";
    private final String clientId;
    private final String clientSecret;

    @Override
    public void close() throws IOException {
        httpClient.close();
    }

    public enum Scope {
        READ("read"),
        WRITE("write");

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
                .strip()
                .replaceAll("/+$", "");

        URI uri = URI.create(normalized);
        String scheme = uri.getScheme();

        if ((!"http".equalsIgnoreCase(scheme)
                && !"https".equalsIgnoreCase(scheme))
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "baseUrl must be an HTTP(S) URL with a host "
                            + "and without credentials, query, or fragment"
            );
        }

        this.baseUrl = normalized;
        this.clientId = envOrThrow("OAUTH_CLIENT_ID");
        this.clientSecret = envOrThrow("OAUTH_CLIENT_SECRET");
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(5_000)
                .setConnectionRequestTimeout(5_000)
                .setSocketTimeout(10_000)
                .build();

        this.httpClient = HttpClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    private static String envOrThrow(String key) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) {
            throw new IllegalStateException("Missing environment variable: " + key);
        }
        return v;
    }

    public TokenResponse requestToken(Scope scope) {
        Objects.requireNonNull(scope, "scope must not be null");
        try {
            HttpPost post = new HttpPost(baseUrl + TOKEN_PATH);

            UsernamePasswordCredentials credentials =
                    new UsernamePasswordCredentials(clientId, clientSecret);

            post.setHeader(HttpHeaders.CONTENT_TYPE, FORM_CONTENT_TYPE);
            post.addHeader(
                    new BasicScheme().authenticate(
                            credentials,
                            post,
                            null
                    )
            );

            List<NameValuePair> params = new ArrayList<>();

            params.add(
                    new BasicNameValuePair(
                            "grant_type",
                            GRANT_TYPE_CLIENT_CREDENTIALS
                    )
            );

            params.add(
                    new BasicNameValuePair(
                            "scope",
                            scope.value()
                    )
            );

            post.setEntity(
                    new UrlEncodedFormEntity(
                            params,
                            StandardCharsets.UTF_8
                    )
            );

            try (CloseableHttpResponse response = httpClient.execute(post)) {
                int statusCode =
                        response.getStatusLine().getStatusCode();

                if (statusCode != 200) {
                    throw new IllegalStateException(
                            "OAuth token request failed with HTTP " + statusCode
                    );
                }

                String json = response.getEntity() == null ? ""
                        : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);

                if (json.isBlank()) {
                    throw new IllegalStateException(
                            "OAuth token endpoint returned HTTP 200 with an empty body"
                    );
                }

                TokenResponse tokenResponse =
                        objectMapper.readValue(
                                json,
                                TokenResponse.class
                        );
                if (tokenResponse == null || !tokenResponse.hasAccessToken()) {
                    throw new IllegalStateException(
                            "OAuth response does not contain a valid access_token"
                    );
                }

                return tokenResponse;
            }

        } catch (AuthenticationException e) {
            throw new IllegalStateException(
                    "Could not create the OAuth Basic authentication header", e
            );
        } catch (IOException e) {
            throw new IllegalStateException(
                    "OAuth token request or response processing failed for scope "
                            + scope.value(),
                    e
            );
        }
        }
    }