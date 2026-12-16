package com.coherentsolutions.java.restapi.testing;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import io.qameta.allure.Issue;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserDeletionTest {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");

    @Step("DELETE /users: delete user")
    private UsersClient.HttpResult deleteUserWithReport(
            UsersClient client, UserPayload user
    ) throws IOException {
        String requestBody = new ObjectMapper()
                .writerWithDefaultPrettyPrinter()
                .writeValueAsString(user);
        Allure.addAttachment(
                "DELETE /users - request", "application/json", requestBody, ".json"
        );

        UsersClient.HttpResult response = client.deleteUser(user);
        Allure.addAttachment(
                "DELETE /users - response",
                "text/plain",
                "HTTP " + response.statusCode() + "\n" + response.body(),
                ".txt"
        );
        return response;
    }

    private String findAvailableZip(
            UsersClient client,
            ZipCodesClient zipClient
    ) throws IOException {
        List<String> available = zipClient.getAvailableZipCodes();

        UsersClient.HttpResult response = client.getUsers();
        assertEquals(200, response.statusCode(), response.body());

        List<String> assigned = client.parseUsers(response).stream()
                .map(UserPayload::zipCode)
                .filter(Objects::nonNull)
                .toList();

        return available.stream()
                .filter(zip -> Collections.frequency(available, zip) == 1)
                .filter(zip -> !assigned.contains(zip))
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("No unused available ZIP code found"));
    }

    @Test
    //Scenario 1: Successful User Deletion
    void shouldDeleteUserAndReturnZipCode() throws IOException {
        String name = "task60-full-" + UUID.randomUUID();

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String zipCode = findAvailableZip(client, zipClient);
            UserPayload fixture = new UserPayload(
                    25, name, UserPayload.Sex.FEMALE, zipCode
            );

            try {
                UsersClient.HttpResult created = client.createUser(fixture);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> matching = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, matching.size(), "Created user not found: " + name);

                UserPayload persisted = matching.get(0);
                assertEquals(zipCode, persisted.zipCode(), "User ZIP differs");

                assertFalse(
                        zipClient.getAvailableZipCodes().contains(zipCode),
                        "ZIP remained available after user creation: " + zipCode
                );

                UsersClient.HttpResult deleted = deleteUserWithReport(client,persisted);

                assertAll(
                        () -> assertEquals(204, deleted.statusCode(), deleted.body()),
                        () -> {
                            UsersClient.HttpResult after = client.getUsers();
                            assertEquals(200, after.statusCode(), after.body());
                            assertFalse(
                                    client.parseUsers(after).stream()
                                            .anyMatch(user -> name.equals(user.name())),
                                    "Deleted user still exists: " + name
                            );
                        },
                        () -> assertEquals(
                                1,
                                Collections.frequency(
                                        zipClient.getAvailableZipCodes(), zipCode
                                ),
                                "ZIP was not returned exactly once: " + zipCode
                        )
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult cleanup = client.deleteUser(user);
                        assertEquals(204, cleanup.statusCode(), cleanup.body());
                    }
                }
            }
        }
    }

    @Test
    @Issue("N7")
    //Scenario 2: Successful User Deletion with Required Fields Only
    void shouldDeleteUserWithRequiredFieldsOnly() throws IOException {
        String name = "task60-required-" + UUID.randomUUID();

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String zipCode = findAvailableZip(client, zipClient);
            UserPayload fixture = new UserPayload(
                    35, name, UserPayload.Sex.MALE, zipCode
            );

            try {
                UsersClient.HttpResult created = client.createUser(fixture);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> matching = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, matching.size(), "Created user not found: " + name);
                assertEquals(zipCode, matching.get(0).zipCode());

                assertFalse(
                        zipClient.getAvailableZipCodes().contains(zipCode),
                        "ZIP remained available after creation: " + zipCode
                );

                //JSON DELETE has only required fields:name and sex.
                UserPayload requiredOnly = new UserPayload(
                        null, name, UserPayload.Sex.MALE, null
                );
                UsersClient.HttpResult deleted = deleteUserWithReport(client,requiredOnly);

                assertAll(
                        () -> assertEquals(204, deleted.statusCode(), deleted.body()),
                        () -> {
                            UsersClient.HttpResult after = client.getUsers();
                            assertEquals(200, after.statusCode(), after.body());
                            assertFalse(
                                    client.parseUsers(after).stream()
                                            .anyMatch(user -> name.equals(user.name())),
                                    "Deleted user still exists: " + name
                            );
                        },
                        () -> assertEquals(
                                1,
                                Collections.frequency(
                                        zipClient.getAvailableZipCodes(), zipCode
                                ),
                                "ZIP was not returned exactly once: " + zipCode
                        )
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult cleanup = client.deleteUser(user);
                        assertEquals(204, cleanup.statusCode(), cleanup.body());
                    }
                }
            }
        }
    }

    @Test
    //Scenario 3: User Deletion with Missing Required Field - sex
    void shouldNotDeleteUserWhenSexIsMissing() throws IOException {
        String name = "task60-missing-" + UUID.randomUUID();

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String zipCode = findAvailableZip(client, zipClient);
            UserPayload fixture = new UserPayload(
                    25, name, UserPayload.Sex.FEMALE, zipCode
            );

            try {
                UsersClient.HttpResult created = client.createUser(fixture);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> originalUsers = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, originalUsers.size(), "Created user not found: " + name);

                UserPayload persisted = originalUsers.get(0);
                assertFalse(
                        zipClient.getAvailableZipCodes().contains(zipCode),
                        "ZIP remained available after creation: " + zipCode
                );

                //JSON DELETE has only name.
                UserPayload missingSex = new UserPayload(null, name, null, null);
                UsersClient.HttpResult deleted = deleteUserWithReport(client,missingSex);

                assertAll(
                        () -> assertEquals(409, deleted.statusCode(), deleted.body()),
                        () -> {
                            UsersClient.HttpResult after = client.getUsers();
                            assertEquals(200, after.statusCode(), after.body());

                            List<UserPayload> matching =
                                    client.parseUsers(after).stream()
                                            .filter(user -> name.equals(user.name()))
                                            .toList();

                            assertEquals(
                                    List.of(persisted),
                                    matching,
                                    "Rejected DELETE changed the user"
                            );
                        },
                        () -> assertEquals(
                                0,
                                Collections.frequency(
                                        zipClient.getAvailableZipCodes(), zipCode
                                ),
                                "Rejected DELETE returned the assigned ZIP"
                        )
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult cleanup = client.deleteUser(user);
                        assertEquals(204, cleanup.statusCode(), cleanup.body());
                    }
                }
            }
        }
    }

    @Test
        //Scenario 3: User Deletion with Missing Required Field - name
    void shouldNotDeleteUserWhenNameIsMissing() throws IOException {
        String name = "task60-missing-name-" + UUID.randomUUID();

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String zipCode = findAvailableZip(client, zipClient);
            UserPayload fixture = new UserPayload(
                    25, name, UserPayload.Sex.FEMALE, zipCode
            );

            try {
                UsersClient.HttpResult created = client.createUser(fixture);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> originalUsers = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, originalUsers.size(), "Created user not found: " + name);

                UserPayload persisted = originalUsers.get(0);
                assertFalse(
                        zipClient.getAvailableZipCodes().contains(zipCode),
                        "ZIP remained available after creation: " + zipCode
                );

                // JSON DELETE has only sex; name is omitted.
                UserPayload missingName = new UserPayload(
                        null, null, persisted.sex(), null
                );
                UsersClient.HttpResult deleted = deleteUserWithReport(client,missingName);

                assertAll(
                        () -> assertEquals(409, deleted.statusCode(), deleted.body()),
                        () -> {
                            UsersClient.HttpResult after = client.getUsers();
                            assertEquals(200, after.statusCode(), after.body());

                            List<UserPayload> matching =
                                    client.parseUsers(after).stream()
                                            .filter(user -> name.equals(user.name()))
                                            .toList();

                            assertEquals(
                                    List.of(persisted),
                                    matching,
                                    "Rejected DELETE changed the user"
                            );
                        },
                        () -> assertEquals(
                                0,
                                Collections.frequency(
                                        zipClient.getAvailableZipCodes(), zipCode
                                ),
                                "Rejected DELETE returned the assigned ZIP"
                        )
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult cleanup = client.deleteUser(user);
                        assertEquals(204, cleanup.statusCode(), cleanup.body());
                    }
                }
            }
        }
    }
}