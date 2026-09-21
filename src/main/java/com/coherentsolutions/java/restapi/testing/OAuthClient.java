package com.coherentsolutions.java.restapi.testing;
import org.apache.http.HttpResponse;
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

import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.auth.BasicScheme;

public class OAuthClient {
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private static volatile OAuthClient instance;

    private static final String USERNAME = "0oa157tvtugfFXEhU4x7";
    private static final String PASSWORD = "X7eBCXqlFC7x-mjxG5H91IRv_Bqe1oq7ZwXNA8aq";
    private final String baseUrl;

    public enum Scope {
        READ("read"), WRITE("write");
        private final String value;
	    Scope(String value) { this.value = value; }
	    public String value() { return value; }
	    }

    public OAuthClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClients.createDefault();
        this.objectMapper = new ObjectMapper();
    }

    public static OAuthClient getInstance(String baseUrl) {
        if (instance == null) {
            synchronized (OAuthClient.class) {
                if (instance == null) {instance = new OAuthClient(baseUrl);}
            }
        }
        return instance;
    }

    public String generateToken(Scope scope) {
        try {
            HttpPost post = new HttpPost(baseUrl + "/oauth/token");

            UsernamePasswordCredentials credentials =
                    new UsernamePasswordCredentials(USERNAME, PASSWORD);

            post.setHeader(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded");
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
                            "client_credentials"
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
                String json = EntityUtils.toString(
                        response.getEntity(),
                        StandardCharsets.UTF_8
                );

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

                return tokenResponse.getAccessToken();

            }
        } catch (Exception e) {
                throw new IllegalStateException("Token request failed", e);
            }
        }
    }