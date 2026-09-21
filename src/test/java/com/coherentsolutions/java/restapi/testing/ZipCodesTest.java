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
    private static final List<String> usedZipCodes = List.of("12345");

    private CloseableHttpClient httpClient;
    private ObjectMapper objectMapper;

    private record ZipCodesResult(
            int statusCode,
            List<String> zipCodes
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

        String readToken = TokenManager
                .getInstance()
                .getReadToken();

        HttpGet request =
                new HttpGet(BASE_URL + ZIP_CODES_ENDPOINT);

        request.setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + readToken
        );

        request.setHeader(
                HttpHeaders.ACCEPT,
                "application/json"
        );

        try (CloseableHttpResponse response =
                     httpClient.execute(request)) {
            int actualStatusCode =
                    response.getStatusLine().getStatusCode();

            String responseBody =
                    EntityUtils.toString(
                            response.getEntity(),
                            StandardCharsets.UTF_8
                    );

            List<String> zipCodes = objectMapper.readValue(
                            responseBody,
                            new TypeReference<List<String>>() {
                            }
                    );
            return new ZipCodesResult(
                    actualStatusCode,
                    zipCodes
            );
        }
    }

    private int postNewZipCodes(List<String> newZipCodes)
            throws IOException {

        String writeToken = TokenManager
                .getInstance()
                .getWriteToken();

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

            return response.getStatusLine().getStatusCode();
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
        ZipCodesResult result = getAvailableZipCodes();
        List<String> availableZipCodes = result.zipCodes();

        for  (int i = 0; i < numberZipCodes; i++) {
            String newZipCode = generateUniqueZipCode(availableZipCodes);
            newZipCodes.add(newZipCode);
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
                        +  result.statusCode()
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
            int actualStatusCode =
                    postNewZipCodes(newZipCodes);

            assertAll(
                    () -> assertEquals(
                        HttpStatus.SC_CREATED,
                        actualStatusCode,
                    "Response code should be 201. Actual response code: "
                            + actualStatusCode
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
        List<String> newZipCodesWithDuplicates = generateNewUniqueZipCodes(1);
        newZipCodesWithDuplicates.add(getAvailableZipCodes().zipCodes().get(0));

        int actualStatusCode =
                postNewZipCodes(newZipCodesWithDuplicates);

        ZipCodesResult result = getAvailableZipCodes();
        Set<String> uniqueZipCodes = new HashSet<>(result.zipCodes());

        assertAll(
                () -> assertEquals(
                        HttpStatus.SC_CREATED,
                        actualStatusCode,
                "Response code should be 201. Actual response code: "
                        + actualStatusCode
                        ),
                //Verify that new zip codes are added without duplication
                () -> assertTrue(
                        result.zipCodes().containsAll(newZipCodesWithDuplicates),
                "New zip codes are not added to the available zip codes list"
                        ),
                () -> assertEquals(
                       uniqueZipCodes.size(), result.zipCodes().size(),
                        "Available zip codes contain duplicates: "+result.zipCodes()
                        )
                );
    }

    @Test
    //Scenario #4
    //full implementation requires user management from the next task
    void duplicatedUsedZipCodesShouldNotBeAdded()
            throws IOException {
        List<String> newZipCodesWithAlreadyUsed = generateNewUniqueZipCodes(1);
        newZipCodesWithAlreadyUsed.addAll(usedZipCodes);

        int actualStatusCode =
                postNewZipCodes(newZipCodesWithAlreadyUsed);

        assertEquals(
                HttpStatus.SC_CREATED,
                actualStatusCode,
                "Response code should be 201. Actual response code: "
                        + actualStatusCode
        );
        //Verify that used zip codes are not added
        ZipCodesResult result = getAvailableZipCodes();
        assertFalse(result.zipCodes().containsAll(usedZipCodes),
                "Used zip codes are added to the available zip codes list: " +
                        usedZipCodes
        );

        //Verify that not used zip codes are added
        List<String> nonUsedNewCodes = newZipCodesWithAlreadyUsed.stream()
                        .filter(code -> !usedZipCodes.contains(code))
                        .toList();

        assertTrue(getAvailableZipCodes().zipCodes().containsAll(nonUsedNewCodes),
                "Not used zip codes are not added to the available zip codes list"
        );
    }
}
