package com.coherentsolutions.java.restapi.testing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;

import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class UserRetrievalTest {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");

    @Test
    //Scenario 1: Retrieve All Users
    void authorizedUserShouldGetUsers() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload first = new UserPayload(
                20, "task40-first-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload second = new UserPayload(
                40, "task40-second-" + id, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            runWithCleanup(client, () -> {
                UsersClient.HttpResult firstCreated = client.createUser(first);
                assertEquals(201, firstCreated.statusCode(), firstCreated.body());

                UsersClient.HttpResult secondCreated = client.createUser(second);
                assertEquals(201, secondCreated.statusCode(), secondCreated.body());

                UsersClient.HttpResult response = getUsersWithReport(client, null, null,null);
                assertEquals(200, response.statusCode(), response.body());

                List<UserPayload> users = client.parseUsers(response);
                assertEquals(
                        List.of(first),
                        users.stream()
                                .filter(user -> first.name().equals(user.name()))
                                .toList(),
                        "Expected exactly one first user: " + first.name()
                );

                assertEquals(
                        List.of(second),
                        users.stream()
                                .filter(user -> second.name().equals(user.name()))
                                .toList(),
                        "Expected exactly one second user: " + second.name()
                );
            }, first.name(), second.name());
        }
    }

    @Test
    //Scenario 2: Retrieve Users Older Than a Specified Age
    void shouldGetUsersOlderThanSpecifiedAge() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload younger = new UserPayload(
                20, "task40-younger-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload older = new UserPayload(
                40, "task40-older-" + id, UserPayload.Sex.MALE, null
        );
        UserPayload boundary = new UserPayload(
                30, "task40-boundary-" + id, UserPayload.Sex.FEMALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            runWithCleanup(client, () -> {
                UsersClient.HttpResult firstCreated = client.createUser(younger);
                assertEquals(201, firstCreated.statusCode(), firstCreated.body());

                UsersClient.HttpResult secondCreated = client.createUser(older);
                assertEquals(201, secondCreated.statusCode(), secondCreated.body());

                UsersClient.HttpResult boundaryCreated = client.createUser(boundary);
                assertEquals(201, boundaryCreated.statusCode(), boundaryCreated.body());

                UsersClient.HttpResult response = getUsersWithReport(client,30, null, null);
                assertEquals(200, response.statusCode(), response.body());

                List<UserPayload> users = client.parseUsers(response);
                assertFalse(
                        users.stream().anyMatch(user -> boundary.name().equals(user.name())),
                        "User aged exactly 30 should not be returned"
                );
                assertEquals(
                        List.of(older),
                        users.stream()
                                .filter(user -> older.name().equals(user.name()))
                                .toList(),
                        "Expected exactly one user aged 40: " + older.name()
                );
                assertFalse(
                        users.stream().anyMatch(user -> younger.name().equals(user.name())),
                        "User aged 20 should not be returned"
                );
                assertTrue(
                        users.stream().allMatch(user ->
                                user.age() != null && user.age() > 30),
                        "Response contains a user aged 30 or younger"
                );
            }, younger.name(), older.name(), boundary.name());
        }
    }

    @Test
    //Scenario 3: Retrieve Users Younger Than a Specified Age
    void shouldGetUsersYoungerThanSpecifiedAge() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload younger = new UserPayload(
                20, "task40-young-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload boundary = new UserPayload(
                30, "task40-boundary-" + id, UserPayload.Sex.MALE, null
        );
        UserPayload older = new UserPayload(
                40, "task40-old-" + id, UserPayload.Sex.FEMALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            runWithCleanup(client, () -> {
                for (UserPayload user : List.of(younger, boundary, older)) {
                    UsersClient.HttpResult created = client.createUser(user);
                    assertEquals(201, created.statusCode(), created.body());
                }

                UsersClient.HttpResult response = getUsersWithReport(client, null, 30, null);
                assertEquals(200, response.statusCode(), response.body());

                List<UserPayload> users = client.parseUsers(response);
                assertEquals(
                        List.of(younger),
                        users.stream()
                                .filter(user -> younger.name().equals(user.name()))
                                .toList(),
                        "Expected exactly one user aged 20: " + younger.name()
                );
                assertFalse(
                        users.stream().anyMatch(user ->
                                boundary.name().equals(user.name())
                                        || older.name().equals(user.name())),
                        "Users aged 30 or 40 should not be returned"
                );
                assertTrue(
                        users.stream().allMatch(user ->
                                user.age() != null && user.age() < 30),
                        "Response contains a user aged 30 or older"
                );
            }, younger.name(), older.name(), boundary.name());
        }
    }

    @Test
    //Scenario 4: Retrieve Users by Sex
    void shouldGetUsersBySex() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload female = new UserPayload(
                25, "task40-female-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload male = new UserPayload(
                25, "task40-male-" + id, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            runWithCleanup(client, () -> {
                for (UserPayload user : List.of(female, male)) {
                    UsersClient.HttpResult created = client.createUser(user);
                    assertEquals(201, created.statusCode(), created.body());
                }
                List<Executable> sexChecks = new ArrayList<>();

                for (UserPayload.Sex requestedSex :
                        List.of(UserPayload.Sex.FEMALE, UserPayload.Sex.MALE)) {
                    sexChecks.add(() -> {
                        UserPayload expected =
                                requestedSex == UserPayload.Sex.FEMALE ? female : male;
                        UserPayload excluded =
                                requestedSex == UserPayload.Sex.FEMALE ? male : female;

                        UsersClient.HttpResult response =
                                getUsersWithReport(client, null, null, requestedSex);
                        assertEquals(200, response.statusCode(), response.body());

                        List<UserPayload> users = client.parseUsers(response);
                        assertEquals(
                                List.of(expected),
                                users.stream()
                                        .filter(user -> expected.name().equals(user.name()))
                                        .toList(),
                                "Expected exactly one " + requestedSex
                                        + " user: " + expected.name()
                        );
                        assertFalse(
                                users.stream().anyMatch(user ->
                                        excluded.name().equals(user.name())),
                                "Unexpected user: " + excluded.name()
                        );
                        assertTrue(
                                users.stream().allMatch(user -> user.sex() == requestedSex),
                                "Response contains a user with a different sex"
                        );
                    });
                }

                assertAll("GET /users by sex", sexChecks);
            }, female.name(), male.name());
        }
    }

    private void cleanupUsers(UsersClient client, String... fixtureNames)
            throws IOException {
        UsersClient.HttpResult response = client.getUsers();
        assertEquals(200, response.statusCode(), response.body());

        Set<String> names = new HashSet<>(Arrays.asList(fixtureNames));
        List<Executable> deletions = new ArrayList<>();

        for (UserPayload user : client.parseUsers(response)) {
            String returnedName = user.name();
            if (returnedName != null && names.contains(returnedName)) {
                deletions.add(() -> {
                    UsersClient.HttpResult deleted = client.deleteUser(user);
                    assertEquals(204, deleted.statusCode(), deleted.body());
                });
            }
        }

        assertAll("Cleanup of test users", deletions);
    }

    @FunctionalInterface
    private interface TestAction {
        void run() throws IOException;
    }

    private void runWithCleanup(
            UsersClient client, TestAction test, String... fixtureNames
    ) throws IOException {
        Throwable originalFailure = null;

        try {
            test.run();
        } catch (IOException | RuntimeException | Error failure) {
            originalFailure = failure;
            throw failure;
        } finally {
            try {
                cleanupUsers(client, fixtureNames);
            } catch (IOException | RuntimeException | Error cleanupFailure) {
                if (originalFailure == null) {
                    throw cleanupFailure;
                }
                originalFailure.addSuppressed(cleanupFailure);
            }
        }
    }

    @Step("GET /users: retrieve users")
    private UsersClient.HttpResult getUsersWithReport(
            UsersClient client,
            Integer olderThan,
            Integer youngerThan,
            UserPayload.Sex sex
    ) throws IOException {
        Allure.addAttachment(
                "GET /users - filters",
                "text/plain",
                "olderThan=" + olderThan
                        + "\nyoungerThan=" + youngerThan
                        + "\nsex=" + sex,
                ".txt"
        );

        UsersClient.HttpResult response =
                olderThan == null && youngerThan == null && sex == null
                        ? client.getUsers()
                        : client.getUsers(olderThan, youngerThan, sex);

        Allure.addAttachment(
                "GET /users - response",
                "text/plain",
                "HTTP " + response.statusCode() + "\n" + response.body(),
                ".txt"
        );
        return response;
    }
}
