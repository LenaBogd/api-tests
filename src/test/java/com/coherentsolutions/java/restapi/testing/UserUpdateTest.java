package com.coherentsolutions.java.restapi.testing;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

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
                30, name, UserPayload.Sex.FEMALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            try {
                UsersClient.HttpResult created = client.createUser(initial);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> originalUsers = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, originalUsers.size(), "Original user not found");

                UserPayload persisted = originalUsers.get(0);
                UsersClient.HttpResult updated = client.updateUser(
                        new UpdateUserRequest(persisted, newValues)
                );
                assertEquals(200, updated.statusCode(), updated.body());

                UsersClient.HttpResult after = client.getUsers();
                assertEquals(200, after.statusCode(), after.body());

                List<UserPayload> matchingUsers = client.parseUsers(after).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(
                        List.of(newValues),
                        matchingUsers,
                        "User was not updated as requested"
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
        }
    }

    private String findUnavailableZipCode(ZipCodesClient zipClient)
            throws IOException {
        Set<String> available =
                new HashSet<>(zipClient.getAvailableZipCodes());

        return IntStream.range(0, 100_000)
                .mapToObj(number -> String.format("%05d", number))
                .filter(zip -> !available.contains(zip))
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("No unavailable ZIP code found"));
    }

    @Test
    //Scenario 2: User Update with Incorrect Zip Code
    void shouldNotUpdateUserWithUnavailableZipCode() throws IOException {
        String name = "task50-zip-" + UUID.randomUUID();
        UserPayload initial = new UserPayload(
                20, name, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String unavailableZip = findUnavailableZipCode(zipClient);

            try {
                UsersClient.HttpResult created = client.createUser(initial);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> originalUsers = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, originalUsers.size(), "Original user not found");

                UserPayload persisted = originalUsers.get(0);
                UserPayload newValues = new UserPayload(
                        30, name, UserPayload.Sex.MALE, unavailableZip
                );

                UsersClient.HttpResult updated = client.updateUser(
                        new UpdateUserRequest(persisted, newValues)
                );

                assertAll(
                        () -> assertEquals(424, updated.statusCode(), updated.body()),
                        () -> {
                            UsersClient.HttpResult after = client.getUsers();
                            assertEquals(200, after.statusCode(), after.body());

                            List<UserPayload> matchingUsers =
                                    client.parseUsers(after).stream()
                                            .filter(user -> name.equals(user.name()))
                                            .toList();

                            assertEquals(
                                    List.of(persisted),
                                    matchingUsers,
                                    "Rejected update changed the original user"
                            );
                        }
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
        }
    }

    @Test
    //Scenario 3: User Update with Missing Required Fields
    void shouldNotUpdateUserWhenRequiredFieldIsMissing() throws IOException {
        String name = "task50-missing-" + UUID.randomUUID();
        UserPayload initial = new UserPayload(
                20, name, UserPayload.Sex.FEMALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            try {
                UsersClient.HttpResult created = client.createUser(initial);
                assertEquals(201, created.statusCode(), created.body());

                UsersClient.HttpResult before = client.getUsers();
                assertEquals(200, before.statusCode(), before.body());

                List<UserPayload> originalUsers = client.parseUsers(before).stream()
                        .filter(user -> name.equals(user.name()))
                        .toList();
                assertEquals(1, originalUsers.size(), "Original user not found");

                UserPayload persisted = originalUsers.get(0);

                // sex == null
                UserPayload newValues = new UserPayload(30, name, null, null);
                UsersClient.HttpResult updated = client.updateUser(
                        new UpdateUserRequest(persisted, newValues)
                );

                assertAll(
                        () -> assertEquals(409, updated.statusCode(), updated.body()),
                        () -> {
                            UsersClient.HttpResult after = client.getUsers();
                            assertEquals(200, after.statusCode(), after.body());

                            List<UserPayload> matchingUsers =
                                    client.parseUsers(after).stream()
                                            .filter(user -> name.equals(user.name()))
                                            .toList();

                            assertEquals(
                                    List.of(persisted),
                                    matchingUsers,
                                    "Rejected update changed the original user"
                            );
                        }
                );
            } finally {
                UsersClient.HttpResult users = client.getUsers();
                assertEquals(200, users.statusCode(), users.body());

                for (UserPayload user : client.parseUsers(users)) {
                    if (name.equals(user.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
        }
    }
}