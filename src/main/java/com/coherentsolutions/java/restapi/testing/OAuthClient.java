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
        this.baseUrl = baseUrl;
        this.clientId = envOrThrow("OAUTH_CLIENT_ID");
        this.clientSecret = envOrThrow("OAUTH_CLIENT_SECRET");
        this.httpClient = HttpClients.createDefault();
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
                String json = response.getEntity() == null ? ""
                        : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);

                int statusCode =
                        response.getStatusLine().getStatusCode();

                if (statusCode != 200) {
                    throw new RuntimeException(
                            "Token request failed. Status: "
                                    + statusCode
                                    + ", response: "
                                    + json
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

        } catch (Exception e) {
                throw new IllegalStateException("Token request failed", e);
            }
        }
    }