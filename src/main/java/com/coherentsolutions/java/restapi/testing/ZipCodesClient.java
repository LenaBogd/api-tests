package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpHeaders;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class ZipCodesClient implements AutoCloseable {
    private final String baseUrl;
    private final TokenManager tokenManager;
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ZipCodesClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.tokenManager = TokenManager.getInstance(baseUrl);
        this.httpClient = HttpClients.createDefault();
    }

    public List<String> getAvailableZipCodes() throws IOException {
        HttpGet request = new HttpGet(baseUrl + "/zip-codes");
        request.setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + tokenManager.getReadToken()
        );
        request.setHeader(HttpHeaders.ACCEPT, "application/json");

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            String body = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(
                    response.getEntity(),
                    StandardCharsets.UTF_8
            );

            int status = response.getStatusLine().getStatusCode();
            if (status != 200 && status != 201) {
                throw new IOException(
                        "GET /zip-codes returned " + status + ": " + body
                );
            }

            return objectMapper.readValue(
                    body,
                    new TypeReference<List<String>>() {}
            );
        }
    }

    @Override
    public void close() throws IOException {
        httpClient.close();
    }
}
