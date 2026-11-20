package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpHeaders;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import java.util.Objects;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.http.client.config.RequestConfig;

public final class ZipCodesClient implements AutoCloseable {
    private final String baseUrl;
    private final TokenManager tokenManager;
    private final CloseableHttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ZipCodesClient(String baseUrl) {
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

            // Bug N1: GET currently returns 201. Permit state checks to continue;
            // ZipCodesTest separately asserts the documented status 200.
            if (status != 200 && status != 201) {
                throw new IOException(
                        "GET /zip-codes returned " + status + ": " + body
                );
            }

            if (body.isBlank()) {
                throw new IOException(
                        "GET /zip-codes returned HTTP " + status
                                + " with an empty body; expected a JSON array"
                );
            }

            List<String> zipCodes;
            try {
                zipCodes = objectMapper.readValue(
                        body,
                        new TypeReference<List<String>>() {}
                );
            } catch (JsonProcessingException e) {
                throw new IOException(
                        "GET /zip-codes returned HTTP " + status
                                + " with a body that is not a ZIP-code array",
                        e
                );
            }

            if (zipCodes == null) {
                throw new IOException(
                        "GET /zip-codes returned HTTP " + status
                                + " with JSON null; expected a JSON array"
                );
            }

            return zipCodes;
        }
    }

    @Override
    public void close() throws IOException {
        httpClient.close();
    }
}
