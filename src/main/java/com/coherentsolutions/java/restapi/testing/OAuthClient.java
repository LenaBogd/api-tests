package com.coherentsolutions.java.restapi.testing;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;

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

    private static final String USERNAME = "0oa157tvtugfFXEhU4x7";
    private static final String PASSWORD = "X7eBCXqlFC7x-mjxG5H91IRv_Bqe1oq7ZwXNA8aq";

    public OAuthClient() {
        CredentialsProvider credentialsProvider =
                new BasicCredentialsProvider();

        credentialsProvider.setCredentials(
                AuthScope.ANY,
                new UsernamePasswordCredentials(
                        USERNAME,
                        PASSWORD
                )
        );

        this.httpClient =
                HttpClients.custom()
                        .setDefaultCredentialsProvider(credentialsProvider)
                        .build();
        this.objectMapper = new ObjectMapper();
    }

    public String generateToken(String scope) {
        try {
            HttpPost post =
                    new HttpPost("http://localhost:49000/oauth/token");

            UsernamePasswordCredentials credentials =
                    new UsernamePasswordCredentials(USERNAME, PASSWORD);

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
                            scope
                    )
            );

            post.setEntity(
                    new UrlEncodedFormEntity(
                            params,
                            StandardCharsets.UTF_8
                    )
            );

            HttpResponse response =
                    httpClient.execute(post);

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

        } catch (Exception e) {
            throw new RuntimeException(
                    "Cannot get token response",
                    e
            );
        }
    }
}
