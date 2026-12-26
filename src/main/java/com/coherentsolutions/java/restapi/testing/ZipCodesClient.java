package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.RestAssured;
import io.restassured.response.Response;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

public final class ZipCodesClient implements AutoCloseable {
    private final String baseUrl;
    private final TokenManager tokenManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ZipCodesClient(String baseUrl) {
        this.baseUrl = Objects.requireNonNull(baseUrl, "baseUrl")
                .strip().replaceAll("/+$", "");
        this.tokenManager = TokenManager.getInstance(this.baseUrl);
    }

    public List<String> getAvailableZipCodes() throws IOException {
        Response response = RestAssured.given()
                .baseUri(baseUrl)
                .auth().oauth2(tokenManager.getReadToken())
                .accept("application/json")
                .when().get("/zip-codes");
        int status = response.statusCode();
        String body = response.asString();

        // Bug N1: the older API returned 201; the dedicated test still requires 200.
        if (status != 200 && status != 201) {
            throw new IOException("GET /zip-codes returned " + status + ": " + body);
        }
        if (body.isBlank()) {
            throw new IOException(
                    "GET /zip-codes returned HTTP " + status
                            + " with an empty body; expected a JSON array");
        }
        List<String> zipCodes;
        try {
            zipCodes = objectMapper.readValue(body, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            throw new IOException(
                    "GET /zip-codes returned HTTP " + status
                            + " with a body that is not a ZIP-code array", e);
        }
        if (zipCodes == null) {
            throw new IOException(
                    "GET /zip-codes returned HTTP " + status
                            + " with JSON null; expected a JSON array");
        }
        return zipCodes;
    }

    @Override
    public void close() throws IOException {
        // REST Assured manages its own HTTP connections.
    }
}
