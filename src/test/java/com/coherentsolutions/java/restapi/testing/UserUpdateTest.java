package com.coherentsolutions.java.restapi.testing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.*;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.assertAll;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import io.qameta.allure.Issue;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserUpdateTest {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");

    @Test
    //Scenario 1: Successful User Update
    void shouldUpdateUser() throws IOException {
        String name = "task50-" + UUID.randomUUID();
        UserPayload initial = new UserPayload(
                20, name, UserPayload.Sex.FEMALE, null
        );
        UserPayload newValues = new UserPayload(
                30, name, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            runWithCleanup(client, name, () -> {
                UsersClient.HttpResult created = client.createUser(initial);
                assertEquals(201, created.statusCode(), created.body());

                List<UserPayload> originalUsers = findUsersByName(client, name);

                assertEquals(
                        1, originalUsers.size(),
                        "Expected exactly one original user: " + name
                );

                UserPayload persisted = originalUsers.get(0);
                UsersClient.HttpResult updated = updateUserWithReport(client,
                        new UpdateUserRequest(persisted, newValues)
                );
                assertEquals(200, updated.statusCode(), updated.body());

                List<UserPayload> matchingUsers = findUsersByName(client, name);
                assertEquals(
                        List.of(newValues),
                        matchingUsers,
                        "User was not updated as requested"
                );
            });
        }
    }

    private String findUnavailableZipCode(ZipCodesClient zipClient)
            throws IOException {
        Set<String> available =
                new HashSet<>(zipClient.getAvailableZipCodes());

        return IntStream.range(0, 100_000)
                .mapToObj(number -> String.format(Locale.ROOT, "%05d", number))
                .filter(zip -> !available.contains(zip))
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("No unavailable ZIP code found"));
    }

    private List<UserPayload> findUsersByName(
            UsersClient client, String name
    ) throws IOException {
        UsersClient.HttpResult response = client.getUsers();
        assertEquals(200, response.statusCode(), response.body());

        return client.parseUsers(response).stream()
                .filter(user -> name.equals(user.name()))
                .toList();
    }

    @Test
    @Issue("N5")
    //Scenario 2: User Update with Incorrect Zip Code
    void shouldNotUpdateUserWithUnavailableZipCode() throws IOException {
        String name = "task50-zip-" + UUID.randomUUID();
        UserPayload initial = new UserPayload(
                20, name, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String unavailableZip = findUnavailableZipCode(zipClient);

            runWithCleanup(client, name, () -> {
                UsersClient.HttpResult created = client.createUser(initial);

                assertEquals(201, created.statusCode(), created.body());

                List<UserPayload> originalUsers = findUsersByName(client, name);
                assertEquals(
                        1, originalUsers.size(),
                        "Expected exactly one original user: " + name
                );

                UserPayload persisted = originalUsers.get(0);
                UserPayload newValues = new UserPayload(
                        30, name, UserPayload.Sex.MALE, unavailableZip
                );

                UsersClient.HttpResult updated = updateUserWithReport(
                        client,
                        new UpdateUserRequest(persisted, newValues)
                );

                assertAll(
                        () -> assertEquals(424, updated.statusCode(), updated.body()),
                        () -> {
                            List<UserPayload> matchingUsers = findUsersByName(client, name);
                            assertEquals(
                                    List.of(persisted),
                                    matchingUsers,
                                    "Rejected update changed or removed user " + name
                                            + " (unavailable ZIP: " + unavailableZip + ")"
                            );
                        }
                );
            });
        }
    }

    @Test
    @Issue("N6")
    //Scenario 3: User Update with Missing Required Fields
    void shouldNotUpdateUserWhenRequiredFieldIsMissing() throws IOException {
        String name = "task50-missing-" + UUID.randomUUID();
        UserPayload initial = new UserPayload(
                20, name, UserPayload.Sex.FEMALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            runWithCleanup(client, name, () -> {
                UsersClient.HttpResult created = client.createUser(initial);
                assertEquals(201, created.statusCode(), created.body());

                List<UserPayload> originalUsers = findUsersByName(client, name);

                assertEquals(
                        1, originalUsers.size(),
                        "Expected exactly one original user: " + name
                );

                UserPayload persisted = originalUsers.get(0);

                // UserPayload uses @JsonInclude(NON_NULL), so sex is omitted from the JSON.
                UserPayload newValues = new UserPayload(30, name, null, null);
                UsersClient.HttpResult updated = updateUserWithReport(
                        client,
                        new UpdateUserRequest(persisted, newValues)
                );

                assertAll(
                        () -> assertEquals(409, updated.statusCode(), updated.body()),
                        () -> {
                            List<UserPayload> matchingUsers = findUsersByName(client, name);
                            assertEquals(
                                    List.of(persisted),
                                    matchingUsers,
                                    "Rejected update changed or removed user " + name
                                            + " after a request without sex"
                            );
                        }
                );
            });
        }
    }

    @FunctionalInterface
    private interface TestAction {
        void run() throws IOException;
    }

    private void runWithCleanup(
            UsersClient client, String name, TestAction test
    ) throws IOException {
        Throwable originalFailure = null;

        try {
            test.run();
        } catch (IOException | RuntimeException | Error failure) {
            originalFailure = failure;
            throw failure;
        } finally {
            try {
                cleanupUsers(client, name);
            } catch (IOException | RuntimeException | Error cleanupFailure) {
                if (originalFailure == null) {
                    throw cleanupFailure;
                }
                originalFailure.addSuppressed(cleanupFailure);
            }
        }
    }

    private void cleanupUsers(UsersClient client, String name) throws IOException {
        UsersClient.HttpResult response = client.getUsers();
        assertEquals(200, response.statusCode(), response.body());

        List<Executable> deletions = new ArrayList<>();
        for (UserPayload user : client.parseUsers(response)) {
            if (name.equals(user.name())) {
                deletions.add(() -> {
                    UsersClient.HttpResult deleted = client.deleteUser(user);
                    assertEquals(204, deleted.statusCode(), deleted.body());
                });
            }
        }
        assertAll("Cleanup for " + name, deletions);
    }

    @Step("PUT /users: update user")
    private UsersClient.HttpResult updateUserWithReport(
            UsersClient client, UpdateUserRequest request
    ) throws IOException {
        Allure.addAttachment(
                "PUT /users - request",
                "application/json",
                new ObjectMapper()
                        .writerWithDefaultPrettyPrinter()
                        .writeValueAsString(request),
                ".json"
        );

        UsersClient.HttpResult response = client.updateUser(request);

        Allure.addAttachment(
                "PUT /users - response",
                "text/plain",
                "HTTP " + response.statusCode() + "\n" + response.body(),
                ".txt"
        );

        return response;
    }
}