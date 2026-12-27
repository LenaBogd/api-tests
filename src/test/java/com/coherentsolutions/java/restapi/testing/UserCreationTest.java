package com.coherentsolutions.java.restapi.testing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import io.qameta.allure.Issue;
import java.util.Collections;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserCreationTest {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");

    private UsersClient client;
    private UserPayload testUser;

    @BeforeEach
    void setUp() {
        client = new UsersClient(BASE_URL);
    }

    @AfterEach
    void tearDown() throws IOException {
        if (client == null) {
            return;
        }

        try {
            if (testUser == null) {
                return;
            }

            for (int attempt = 0; attempt < 5; attempt++) {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                var matchingUser = client.parseUsers(users).stream()
                        .filter(this::isTestUser)
                        .findFirst();

                if (matchingUser.isEmpty()) {
                    return;
                }

                UsersClient.HttpResult deleted =
                        client.deleteUser(matchingUser.get());
                assertEquals(204, deleted.statusCode(), deleted.body());
            }

            UsersClient.HttpResult remaining = client.getUsers();
            assertEquals(200, remaining.statusCode(), remaining.body());

            assertFalse(
                    client.parseUsers(remaining).stream().anyMatch(this::isTestUser),
                    "Could not remove all test users: " + testUser.name()
            );
        } finally {
            client.close();
        }
    }

    @Test
    //Scenario #2
    void createsUserWithRequiredFields() throws IOException {
        testUser = new UserPayload(
                null,
                "qa-" + UUID.randomUUID(),
                UserPayload.Sex.FEMALE,
                null
        );

        UsersClient.HttpResult created = createUserWithReport(testUser);
        assertEquals(201, created.statusCode(), created.body());

        UsersClient.HttpResult users = client.getUsers();
        assertEquals(200, users.statusCode(), users.body());
        assertTrue(
                client.parseUsers(users).stream().anyMatch(this::isTestUser),
                "Created user is missing from GET /users"
        );
    }

    private boolean isTestUser(UserPayload actual) {
        return testUser.name().equals(actual.name())
                && testUser.sex() == actual.sex();
    }

    @Test
    //Scenario #1
    void createsUserWithAllFieldsAndConsumesZipCode() throws IOException {
        try (ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {
            List<String> availableBefore = zipClient.getAvailableZipCodes();
            assertFalse(availableBefore.isEmpty(), "No available ZIP codes");

            String zipCode = availableBefore.stream()
                    .filter(zip -> zip.matches("\\d{5}"))
                    .filter(zip -> Collections.frequency(availableBefore, zip) == 1)
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("No unique available ZIP code found"));
            testUser = new UserPayload(
                    25,
                    "qa-" + UUID.randomUUID(),
                    UserPayload.Sex.MALE,
                    zipCode
            );

            UsersClient.HttpResult created = createUserWithReport(testUser);
            assertEquals(201, created.statusCode(), created.body());

            UsersClient.HttpResult users = client.getUsers();
            assertEquals(200, users.statusCode(), users.body());
            assertTrue(
                    client.parseUsers(users).contains(testUser),
                    "Created user or its fields are missing from GET /users"
            );

            List<String> availableAfter = zipClient.getAvailableZipCodes();
            assertFalse(
                    availableAfter.contains(zipCode),
                    "Assigned ZIP code is still available: " + zipCode
            );
        }
    }

    @Test
    //Scenario #3
    void doesNotCreateUserWithUnavailableZipCode() throws IOException {
        try (ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {
            Set<String> available =
                    new HashSet<>(zipClient.getAvailableZipCodes());

            String unavailableZip = IntStream.range(0, 100_000)
                    .mapToObj(number -> String.format("%05d", number))
                    .filter(zip -> !available.contains(zip))
                    .findFirst()
                    .orElseThrow(() ->
                            new AssertionError("No unavailable ZIP code found"));

            testUser = new UserPayload(
                    25,
                    "qa-" + UUID.randomUUID(),
                    UserPayload.Sex.FEMALE,
                    unavailableZip
            );

            UsersClient.HttpResult created = createUserWithReport(testUser);
            assertAll(
                    () -> assertEquals(424, created.statusCode(), created.body()),
                    () -> {
                        UsersClient.HttpResult users = client.getUsers();
                        assertEquals(200, users.statusCode(), users.body());

                        assertFalse(
                                client.parseUsers(users).stream()
                                        .anyMatch(this::isTestUser),
                                "Rejected user must not exist: " + testUser.name()
                        );
                    }
            );
        }
    }

    @Test
    @Issue("N4")
    //Scenario #4
    void doesNotCreateUserWithDuplicateNameAndSex() throws IOException {
        testUser = new UserPayload(
                null,
                "qa-" + UUID.randomUUID(),
                UserPayload.Sex.MALE,
                null
        );

        UsersClient.HttpResult firstCreation = createUserWithReport(testUser);
        assertEquals(201, firstCreation.statusCode(), firstCreation.body());
        UsersClient.HttpResult before = client.getUsers();
        assertEquals(200, before.statusCode(), before.body());

        List<UserPayload> originalUsers = client.parseUsers(before).stream()
                .filter(this::isTestUser)
                .toList();
        assertEquals(1, originalUsers.size(), "Original user was not created");

        UserPayload original = originalUsers.get(0);

        //create duplicated user
        UserPayload duplicate = new UserPayload(
                30,
                testUser.name(),
                testUser.sex(),
                null
        );

        UsersClient.HttpResult secondCreation = createUserWithReport(duplicate);
        assertAll(
                () -> assertEquals(
                        400,
                        secondCreation.statusCode(),
                        secondCreation.body()
                ),
                () -> {
                    UsersClient.HttpResult users = client.getUsers();
                    assertEquals(200, users.statusCode(), users.body());

                    List<UserPayload> matchingUsers = client.parseUsers(users).stream()
                            .filter(this::isTestUser)
                            .toList();

                    assertEquals(
                            List.of(original),
                            matchingUsers,
                            "Original user changed or a duplicate was added: "
                                    + testUser.name()
                    );
                }
        );
    }

    @Step("POST /users: create user")
    private UsersClient.HttpResult createUserWithReport(UserPayload payload)
            throws IOException {
        Allure.addAttachment(
                "POST /users - request",
                "application/json",
                new ObjectMapper()
                        .writerWithDefaultPrettyPrinter()
                        .writeValueAsString(payload),
                ".json"
        );

        UsersClient.HttpResult response = client.createUser(payload);

        Allure.addAttachment(
                "POST /users - response",
                "text/plain",
                "HTTP " + response.statusCode() + "\n" + response.body(),
                ".txt"
        );

        return response;
    }
}