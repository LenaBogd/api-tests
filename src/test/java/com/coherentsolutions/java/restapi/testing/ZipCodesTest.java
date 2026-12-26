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
import java.util.stream.IntStream;
import java.util.Collections;
import java.util.UUID;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import org.apache.http.client.config.RequestConfig;
import io.qameta.allure.Issue;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;

public class ZipCodesTest {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");
    private static final String ZIP_CODES_ENDPOINT = "/zip-codes";
    private static final String ZIP_CODES_EXPAND_ENDPOINT = "/zip-codes/expand";
    private UserPayload usedZipTestUser;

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
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(5_000)
                .setConnectionRequestTimeout(5_000)
                .setSocketTimeout(10_000)
                .build();

        httpClient = HttpClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .build();
        objectMapper = new ObjectMapper();
    }

    @AfterEach
    void tearDown() throws IOException {
        try {
            if (usedZipTestUser != null) {
                try (UsersClient usersClient = new UsersClient(BASE_URL)) {
                    UsersClient.HttpResult users = usersClient.getUsers();
                    assertEquals(200, users.statusCode(), users.body());

                    boolean exists = usersClient.parseUsers(users).stream()
                            .anyMatch(user ->
                                    usedZipTestUser.name().equals(user.name())
                                            && usedZipTestUser.sex() == user.sex());

                    if (exists) {
                        UsersClient.HttpResult deleted =
                                usersClient.deleteUser(usedZipTestUser);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                        UsersClient.HttpResult afterDeletion = usersClient.getUsers();
                        assertEquals(200, afterDeletion.statusCode(), afterDeletion.body());

                        assertFalse(
                                usersClient.parseUsers(afterDeletion).stream()
                                        .anyMatch(user ->
                                                usedZipTestUser.name().equals(user.name())
                                                        && usedZipTestUser.sex() == user.sex()),
                                "Test user remains after DELETE: " + usedZipTestUser.name()
                        );
                    }
                }
            }
        } finally {
            if (httpClient != null) {
                httpClient.close();
            }
        }
    }

    private String findUnusedZipCode(List<String> availableZipCodes)
            throws IOException {
        Set<String> reserved = new HashSet<>(availableZipCodes);

        try (UsersClient usersClient = new UsersClient(BASE_URL)) {
            UsersClient.HttpResult users = usersClient.getUsers();
            assertEquals(200, users.statusCode(), users.body());

            for (UserPayload user : usersClient.parseUsers(users)) {
                if (user.zipCode() != null) {
                    reserved.add(user.zipCode());
                }
            }
        }

        return IntStream.range(0, 100_000)
                .mapToObj(number -> String.format("%05d", number))
                .filter(zip -> !reserved.contains(zip))
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("No unused ZIP code found"));
    }

    @Step("GET /zip-codes: retrieve available ZIP codes")
    private ZipCodesResult getAvailableZipCodes()
            throws IOException {

        String readToken = TokenManager.getInstance(BASE_URL).getReadToken();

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
            Allure.addAttachment(
                    "GET /zip-codes - response",
                    "text/plain",
                    "HTTP " + actualStatusCode + "\n" + responseBody,
                    ".txt"
            );
// GET /zip-codes currently returns 201 (see Bugs.md, Bug N1).
// Allow state checks to continue; the dedicated GET test still requires 200.
            if (actualStatusCode != HttpStatus.SC_OK
                    && actualStatusCode != HttpStatus.SC_CREATED) {
                throw new IOException(
                        "GET /zip-codes returned " + actualStatusCode
                                + ". Response: " + responseBody
                );
            }

            if (responseBody.isBlank()) {
                throw new IOException(
                        "GET /zip-codes returned an empty body; expected a JSON array"
                );
            }

            List<String> zipCodes = objectMapper.readValue(
                    responseBody,
                    new TypeReference<List<String>>() {}
            );

            if (zipCodes == null) {
                throw new IOException(
                        "GET /zip-codes returned JSON null; expected a JSON array"
                );
            }

            return new ZipCodesResult(
                    actualStatusCode,
                    zipCodes,
                    responseBody
            );
        }
    }

    @Step("POST /zip-codes/expand: add ZIP codes")
    private PostResult postNewZipCodes(List<String> newZipCodes)
            throws IOException {
        String requestBody = objectMapper.writeValueAsString(newZipCodes);

        Allure.addAttachment(
                "POST /zip-codes/expand - request",
                "application/json",
                requestBody,
                ".json"
        );

        String writeToken = TokenManager.getInstance(BASE_URL).getWriteToken();

        HttpPost request = new HttpPost(BASE_URL + ZIP_CODES_EXPAND_ENDPOINT);
        request.setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + writeToken);
        request.setHeader(HttpHeaders.ACCEPT, "application/json");
        request.setEntity(
                new StringEntity(requestBody, ContentType.APPLICATION_JSON)
        );

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            String body = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(
                    response.getEntity(),
                    StandardCharsets.UTF_8
            );

            int statusCode = response.getStatusLine().getStatusCode();

            Allure.addAttachment(
                    "POST /zip-codes/expand - response",
                    "text/plain",
                    "HTTP " + statusCode + "\n" + body,
                    ".txt"
            );

            return new PostResult(statusCode, body);
        }
    }

    @Test
    @Issue("N1")
    //Scenario #1
    void authorizedUserShouldGetAvailableZipCodes() throws IOException {
        ZipCodesResult result = getAvailableZipCodes();

        assertEquals(
                HttpStatus.SC_OK,
                result.statusCode(),
                "GET /zip-codes should return 200. Actual: "
                        + result.statusCode()
                        + "; body: " + result.rawBody()
        );
    }

    @Test
    void userWithoutTokenShouldNotGetAvailableZipCodes() throws IOException {
        assertGetZipCodesWithoutTokenRejected();
    }

    @Test
    //Scenario #2
    void authorizedUserShouldAddNewZipCodes() throws IOException {
        List<String> before = getAvailableZipCodes().zipCodes();
        String newZip = findUnusedZipCode(before);

        PostResult post = postNewZipCodes(List.of(newZip));

        List<String> expected = new ArrayList<>(before);
        expected.add(newZip);

        assertAll(
                () -> assertEquals(
                        HttpStatus.SC_CREATED,
                        post.statusCode(),
                        post.rawBody()
                ),
                () -> {
                    List<String> after = getAvailableZipCodes().zipCodes();
                    assertEquals(
                            expected.stream().sorted().toList(),
                            after.stream().sorted().toList(),
                            "POST body: " + List.of(newZip)
                                    + "; GET before: " + before
                                    + "; GET after: " + after
                    );
                }
        );
    }

    @Test
    @Issue("N2")
    //Scenario #3
    void duplicatedZipCodesInRequestShouldBeAddedOnlyOnce() throws IOException {
        List<String> before = getAvailableZipCodes().zipCodes();
        String newZip = findUnusedZipCode(before);
        List<String> requestBody = List.of(newZip, newZip, newZip);

        PostResult post = postNewZipCodes(requestBody);

        List<String> expected = new ArrayList<>(before);
        expected.add(newZip);

        assertAll(
                () -> assertEquals(201, post.statusCode(), post.rawBody()),
                () -> {
                    List<String> after = getAvailableZipCodes().zipCodes();
                    assertEquals(
                            expected.stream().sorted().toList(),
                            after.stream().sorted().toList(),
                            "POST body: " + requestBody
                                    + "; GET before: " + before
                                    + "; GET after: " + after
                    );
                }
        );
    }

    @Test
    @Issue("N3")
   //Scenario #4
    void usedZipCodeShouldNotBeAddedToAvailableCodes() throws IOException {
        List<String> availableBefore = getAvailableZipCodes().zipCodes();
        assertFalse(availableBefore.isEmpty(), "No available ZIP codes");

        try (UsersClient usersClient = new UsersClient(BASE_URL)) {
            UsersClient.HttpResult users = usersClient.getUsers();
            assertEquals(200, users.statusCode(), users.body());

            Set<String> assigned = new HashSet<>();
            for (UserPayload user : usersClient.parseUsers(users)) {
                if (user.zipCode() != null) {
                    assigned.add(user.zipCode());
                }
            }

            String usedZip = availableBefore.stream()
                    .filter(zip ->
                            Collections.frequency(availableBefore, zip) == 1)
                    .filter(zip -> !assigned.contains(zip))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "No unassigned ZIP code available for this test"));

            usedZipTestUser = new UserPayload(
                    25,
                    "qa-" + UUID.randomUUID(),
                    UserPayload.Sex.FEMALE,
                    usedZip
            );

            UsersClient.HttpResult created =
                    createZipTestUser(usersClient, usedZipTestUser);
            assertEquals(201, created.statusCode(), created.body());

            List<String> afterCreation = getAvailableZipCodes().zipCodes();
            assertFalse(
                    afterCreation.contains(usedZip),
                    "Precondition failed: ZIP code remained available"
            );

            String newZip = findUnusedZipCode(afterCreation);
            List<String> expected = new ArrayList<>(afterCreation);
            expected.add(newZip);

            PostResult expanded = postNewZipCodes(List.of(newZip, usedZip));

            assertAll(
                    () -> assertEquals(201, expanded.statusCode(), expanded.rawBody()),
                    () -> {
                        List<String> afterExpand = getAvailableZipCodes().zipCodes();
                        assertEquals(
                                expected.stream().sorted().toList(),
                                afterExpand.stream().sorted().toList(),
                                "POST body: " + List.of(newZip, usedZip)
                                        + "; GET before: " + afterCreation
                                        + "; GET after: " + afterExpand
                        );
                    }
            );
        }
    }

    @Test
    void userWithoutTokenShouldNotExpandZipCodes() throws IOException {
        List<String> before = getAvailableZipCodes().zipCodes();
        String newZip = findUnusedZipCode(before);

        PostResult unauthorized = postZipCodesWithoutToken(List.of(newZip));
        int statusCode = unauthorized.statusCode();
        String responseBody = unauthorized.rawBody();

        assertAll(
                () -> assertEquals(
                        HttpStatus.SC_UNAUTHORIZED,
                        statusCode,
                        "Unauthorized POST response: " + responseBody
                ),
                () -> {
                    List<String> after = getAvailableZipCodes().zipCodes();
                    assertEquals(
                            before.stream().sorted().toList(),
                            after.stream().sorted().toList(),
                            "Unauthorized POST changed available ZIP codes"
                    );
                }
        );
    }

    @Step("POST /users: assign ZIP to test user")
    private UsersClient.HttpResult createZipTestUser(
            UsersClient usersClient, UserPayload user
    ) throws IOException {
        Allure.addAttachment(
                "POST /users - request",
                "application/json",
                objectMapper.writeValueAsString(user),
                ".json"
        );

        UsersClient.HttpResult response = usersClient.createUser(user);

        Allure.addAttachment(
                "POST /users - response",
                "text/plain",
                "HTTP " + response.statusCode() + "\n" + response.body(),
                ".txt"
        );

        return response;
    }

    @Step("POST /zip-codes/expand: send request without token")
    private PostResult postZipCodesWithoutToken(List<String> zipCodes)
            throws IOException {
        String requestBody = objectMapper.writeValueAsString(zipCodes);

        Allure.addAttachment(
                "POST /zip-codes/expand - request without token",
                "application/json",
                requestBody,
                ".json"
        );

        HttpPost request = new HttpPost(BASE_URL + ZIP_CODES_EXPAND_ENDPOINT);
        request.setHeader(HttpHeaders.ACCEPT, ContentType.APPLICATION_JSON.getMimeType());
        request.setEntity(new StringEntity(requestBody, ContentType.APPLICATION_JSON));

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            int statusCode = response.getStatusLine().getStatusCode();
            String body = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);

            Allure.addAttachment(
                    "POST /zip-codes/expand - response without token",
                    "text/plain",
                    "HTTP " + statusCode + "\n" + body,
                    ".txt"
            );

            return new PostResult(statusCode, body);
        }
    }

    @Step("GET /zip-codes: verify request without token is rejected")
    private void assertGetZipCodesWithoutTokenRejected() throws IOException {
        HttpGet request = new HttpGet(BASE_URL + ZIP_CODES_ENDPOINT);

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            int statusCode = response.getStatusLine().getStatusCode();
            String body = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(
                    response.getEntity(),
                    StandardCharsets.UTF_8
            );

            Allure.addAttachment(
                    "GET /zip-codes - response without token",
                    "text/plain",
                    "HTTP " + statusCode + "\n" + body,
                    ".txt"
            );

            assertEquals(
                    HttpStatus.SC_UNAUTHORIZED,
                    statusCode,
                    "Request without token should return 401. Response: " + body
            );
        }
    }
}
