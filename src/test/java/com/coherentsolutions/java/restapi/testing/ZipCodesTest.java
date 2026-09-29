package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpStatus;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

public class ZipCodesTest {
    private static final String BASE_URL = "http://localhost:49000";
    private static final String ZIP_CODES_ENDPOINT = "/zip-codes";
    private static final String ZIP_CODES_EXPAND_ENDPOINT = "/zip-codes/expand";
    private static final List<String> USED_ZIP_CODES  = List.of("23456");

    private CloseableHttpClient httpClient;
    private ObjectMapper objectMapper;

    private record ZipCodesResult(
            int statusCode,
            List<String> zipCodes,
            String rawBody
    ) {
    }

    private record PostResult(
            int statusCode,
            String rawBody
    ) {
    }

    @BeforeEach
    void setUp() {
        httpClient = HttpClients.createDefault();
        objectMapper = new ObjectMapper();
    }

    @AfterEach
    void tearDown() throws IOException {
        httpClient.close();
    }

    private ZipCodesResult getAvailableZipCodes()
            throws IOException {

        try (TokenManager tokenManager = new TokenManager(BASE_URL)) {
            String readToken = tokenManager.getReadToken();

        HttpGet request =
                new HttpGet(BASE_URL + ZIP_CODES_ENDPOINT);

        request.setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + readToken
        );

        request.setHeader(
                HttpHeaders.ACCEPT,
                ContentType.APPLICATION_JSON.getMimeType()
        );

        try (CloseableHttpResponse response =
                     httpClient.execute(request)) {
            int actualStatusCode =
                    response.getStatusLine().getStatusCode();

            String responseBody = "";
            if (response.getEntity() != null) {
                responseBody =
                        EntityUtils.toString(
                                response.getEntity(),
                                StandardCharsets.UTF_8
                        );
            }

            List<String> zipCodes = List.of();
            if (!responseBody.isEmpty()) {
                zipCodes = objectMapper.readValue(
                        responseBody,
                        new TypeReference<List<String>>() {
                        }
                );
            }

            return new ZipCodesResult(
                    actualStatusCode,
                    zipCodes,
                    responseBody
            );
        }
        }
    }

    private PostResult postNewZipCodes(List<String> newZipCodes)
            throws IOException {

        try (TokenManager tokenManager = new TokenManager(BASE_URL)) {
            String writeToken = tokenManager.getWriteToken();

            HttpPost request =
                    new HttpPost(BASE_URL + ZIP_CODES_EXPAND_ENDPOINT);

            request.setHeader(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + writeToken
            );

            request.setHeader(
                    HttpHeaders.ACCEPT,
                    "application/json"
            );

            String jsonBody =
                    objectMapper.writeValueAsString(newZipCodes);

            StringEntity requestBody =
                    new StringEntity(
                            jsonBody,
                            ContentType.APPLICATION_JSON
                    );

            request.setEntity(requestBody);

            try (CloseableHttpResponse response =
                         httpClient.execute(request)) {
                String responseBody = "";
                if (response.getEntity() != null) {
                    responseBody =
                            EntityUtils.toString(
                                    response.getEntity(),
                                    StandardCharsets.UTF_8
                            );
                }

                return new PostResult(
                        response.getStatusLine().getStatusCode(),
                        responseBody
                );
            }
        }
    }

    private String generateRandomZipCode() {
        int zipCode = ThreadLocalRandom.current()
                .nextInt(0, 100_000);

        return String.format("%05d", zipCode);
    }

    private String generateUniqueZipCode(List<String> existingZipCodes) {
        String zipCode;

        do {
            zipCode = generateRandomZipCode();
        } while (existingZipCodes.contains(zipCode));

        return zipCode;
    }

    private List<String> generateNewUniqueZipCodes(int numberZipCodes)
            throws IOException {
        List<String> newZipCodes = new ArrayList<>();
        List<String> existing = getAvailableZipCodes().zipCodes();
        Set<String> used = new HashSet<>(existing);

        while (newZipCodes.size() < numberZipCodes) {
            String candidate = generateRandomZipCode();
            if (used.add(candidate)) { // add() returns false if already present
                newZipCodes.add(candidate);
            }
        }
        return newZipCodes;
    }

    @Test
    //Scenario #1
    void authorizedUserShouldGetAvailableZipCodes()
            throws IOException{
        ZipCodesResult result = getAvailableZipCodes();
        List<String> actualZipCodes = result.zipCodes();

        assertAll(
        () -> assertEquals(
                HttpStatus.SC_OK,
                result.statusCode(),
                "GET /zip-codes should return 200 OK. Actual status code: "
                        +  result.statusCode()+ ". Response body: " + result.rawBody()
        ),
        () -> assertFalse(
                actualZipCodes.isEmpty(),
                "The list of available zip codes is empty."
        )
        );
        }

    @Test
    void userWithoutTokenShouldNotGetAvailableZipCodes()
            throws IOException {

        HttpGet request =
                new HttpGet(BASE_URL + ZipCodesTest.ZIP_CODES_ENDPOINT);

        try (CloseableHttpResponse response =
                     httpClient.execute(request)) {

            int actualStatusCode =
                    response.getStatusLine().getStatusCode();

            String responseBody =
                    EntityUtils.toString(
                            response.getEntity(),
                            StandardCharsets.UTF_8
                    );

            assertEquals(
                    HttpStatus.SC_UNAUTHORIZED,
                    actualStatusCode,
                    "Request without token should return 401. Response: "
                            + responseBody
            );
        }
    }

    @Test
    //Scenario #2
    void authorizedUserShouldAddNewZipCodes()
            throws IOException {
            List<String> newZipCodes = generateNewUniqueZipCodes(1);
            PostResult postResponse =  postNewZipCodes(newZipCodes);
            int actualStatusCode = postResponse.statusCode();

            assertAll(
                    () -> assertEquals(
                        HttpStatus.SC_CREATED,
                        actualStatusCode,
                    "Response code should be 201. Actual response code: "
                            + actualStatusCode + ". Response body: " + postResponse.rawBody()
                    ),

                    //Verify that new zip codes are added
                    () -> assertTrue(
                        getAvailableZipCodes().zipCodes().containsAll(newZipCodes),
                    "New zip codes are not added to the available zip codes list"
                    )
                    );
    }

    @Test
    //Scenario #3
    void duplicatedZipCodesShouldNotBeAdded()
            throws IOException {
        List<String> before = getAvailableZipCodes().zipCodes();
        assertFalse(before.isEmpty(), "Precondition failed: no available zip codes returned.");

        String existingZip = before.get(0);

        // Send duplicates of an available zip code
        List<String> requestBody = List.of(existingZip);

        PostResult postResponse = postNewZipCodes(requestBody);
        int postStatus = postResponse.statusCode();
        assertEquals(HttpStatus.SC_CREATED, postStatus, "POST should return 201 for expand request. " +
                "Respone: " + postResponse.rawBody());

        List<String> after = getAvailableZipCodes().zipCodes();

        long beforeCount = before.stream().filter(existingZip::equals).count();
        long afterCount  = after.stream().filter(existingZip::equals).count();

        // If the zip already existed, count should not increase at all
        assertEquals(beforeCount, afterCount, "Existing zip code should not be duplicated in available list.");
    }

    @Test
    @Disabled("Scenario 4 requires a way to create/identify already used zip codes; not available in this task setup.")
    //Scenario #4
    //full implementation requires user management from the next task
    void duplicatedUsedZipCodesShouldNotBeAdded()
            throws IOException {
        List<String> newZipCodesWithAlreadyUsed = generateNewUniqueZipCodes(1);
        newZipCodesWithAlreadyUsed.addAll(USED_ZIP_CODES );
        PostResult postResponse = postNewZipCodes(newZipCodesWithAlreadyUsed);
        int actualStatusCode = postResponse.statusCode();

        assertEquals(
                HttpStatus.SC_CREATED,
                actualStatusCode,
                "Response code should be 201. Actual response code: "
                        + actualStatusCode + ". Response body: " + postResponse.rawBody()
        );
        //Verify that used zip codes are not added
        ZipCodesResult result = getAvailableZipCodes();
        assertFalse(result.zipCodes().containsAll(USED_ZIP_CODES ),
                "Used zip codes are added to the available zip codes list: " +
                        USED_ZIP_CODES
        );

        //Verify that not used zip codes are added
        List<String> nonUsedNewCodes = newZipCodesWithAlreadyUsed.stream()
                        .filter(code -> !USED_ZIP_CODES .contains(code))
                        .toList();

        assertTrue(getAvailableZipCodes().zipCodes().containsAll(nonUsedNewCodes),
                "Not used zip codes are not added to the available zip codes list"
        );
    }

    @Test
    void userWithoutTokenShouldNotExpandZipCodes() throws IOException {
        HttpPost request = new HttpPost(BASE_URL + ZIP_CODES_EXPAND_ENDPOINT);
        request.setHeader(HttpHeaders.ACCEPT, ContentType.APPLICATION_JSON.getMimeType());

        StringEntity body = new StringEntity("[\"11111\"]", ContentType.APPLICATION_JSON);
        request.setEntity(body);

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            assertEquals(HttpStatus.SC_UNAUTHORIZED,
                    response.getStatusLine().getStatusCode(),
                    "POST /zip-codes/expand without token should return 401");
        }
    }
}
