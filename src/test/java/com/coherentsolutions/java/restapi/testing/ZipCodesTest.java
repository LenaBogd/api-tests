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

public class ZipCodesTest {
    private static final String BASE_URL = "http://localhost:49000";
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
        httpClient = HttpClients.createDefault();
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

    private PostResult postNewZipCodes(List<String> newZipCodes)
            throws IOException {
        String writeToken =
                TokenManager.getInstance(BASE_URL).getWriteToken();

        HttpPost request =
                new HttpPost(BASE_URL + ZIP_CODES_EXPAND_ENDPOINT);
        request.setHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + writeToken
        );
        request.setHeader(HttpHeaders.ACCEPT, "application/json");
        request.setEntity(new StringEntity(
                objectMapper.writeValueAsString(newZipCodes),
                ContentType.APPLICATION_JSON
        ));

        try (CloseableHttpResponse response = httpClient.execute(request)) {
            String body = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(
                    response.getEntity(),
                    StandardCharsets.UTF_8
            );

            return new PostResult(
                    response.getStatusLine().getStatusCode(),
                    body
            );
        }
    }

    @Test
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
    void userWithoutTokenShouldNotGetAvailableZipCodes()
            throws IOException {

        HttpGet request =
                new HttpGet(BASE_URL + ZipCodesTest.ZIP_CODES_ENDPOINT);

        try (CloseableHttpResponse response =
                     httpClient.execute(request)) {

            int actualStatusCode =
                    response.getStatusLine().getStatusCode();

            String responseBody = response.getEntity() == null
                    ? ""
                    : EntityUtils.toString(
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
    void authorizedUserShouldAddNewZipCodes() throws IOException {
        List<String> before = getAvailableZipCodes().zipCodes();
        String newZip = findUnusedZipCode(before);

        PostResult post = postNewZipCodes(List.of(newZip));
        List<String> after = getAvailableZipCodes().zipCodes();

        long beforeCount = before.stream()
                .filter(newZip::equals)
                .count();
        long afterCount = after.stream()
                .filter(newZip::equals)
                .count();

        assertAll(
                () -> assertEquals(
                        HttpStatus.SC_CREATED,
                        post.statusCode(),
                        post.rawBody()
                ),
                () -> assertEquals(
                        beforeCount + 1,
                        afterCount,
                        "POST body: " + List.of(newZip)
                                + "; GET before: " + before
                                + "; GET after: " + after
                )
        );
    }

    @Test
    //Scenario #3
    void duplicatedZipCodesInRequestShouldBeAddedOnlyOnce() throws IOException {
        List<String> before = getAvailableZipCodes().zipCodes();
        String newZip = findUnusedZipCode(before);

        PostResult post = postNewZipCodes(
                List.of(newZip, newZip, newZip)
        );

        List<String> after = getAvailableZipCodes().zipCodes();

        long beforeCount = before.stream().filter(newZip::equals).count();
        long afterCount = after.stream().filter(newZip::equals).count();

        assertAll(
                () -> assertEquals(201, post.statusCode(), post.rawBody()),
                () -> assertEquals(
                        beforeCount + 1,
                        afterCount,
                        "POST body: " + List.of(newZip, newZip, newZip)
                                + "; GET before: " + before
                                + "; GET after: " + after
                )
        );
    }

    @Test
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
                    usersClient.createUser(usedZipTestUser);
            assertEquals(201, created.statusCode(), created.body());

            List<String> afterCreation = getAvailableZipCodes().zipCodes();
            assertFalse(
                    afterCreation.contains(usedZip),
                    "Precondition failed: ZIP code remained available"
            );

            String newZip = findUnusedZipCode(afterCreation);
            PostResult expanded =
                    postNewZipCodes(List.of(newZip, usedZip));

            List<String> afterExpand = getAvailableZipCodes().zipCodes();
            long newZipCount = afterExpand.stream()
                    .filter(newZip::equals)
                    .count();

            assertAll(
                    () -> assertEquals(
                            201, expanded.statusCode(), expanded.rawBody()),
                    () -> assertFalse(
                            afterExpand.contains(usedZip),
                            "Assigned ZIP code was added back: " + usedZip),
                    () -> assertEquals(
                            1, newZipCount,
                            "New ZIP code should be added once: " + newZip)
            );
        }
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
