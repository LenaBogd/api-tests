package com.coherentsolutions.java.restapi.testing;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import java.util.UUID;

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
            try {
                UsersClient.HttpResult firstCreated = client.createUser(first);
                assertEquals(201, firstCreated.statusCode(), firstCreated.body());

                UsersClient.HttpResult secondCreated = client.createUser(second);
                assertEquals(201, secondCreated.statusCode(), secondCreated.body());

                UsersClient.HttpResult response = client.getUsers();
                assertEquals(200, response.statusCode(), response.body());

                List<UserPayload> users = client.parseUsers(response);
                assertTrue(users.contains(first), "First user is missing");
                assertTrue(users.contains(second), "Second user is missing");
            } finally {
                UsersClient.HttpResult response = client.getUsers();
                assertEquals(200, response.statusCode(), response.body());

                for (UserPayload user : client.parseUsers(response)) {
                    if (user.name().equals(first.name())
                            || user.name().equals(second.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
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
            try {
                UsersClient.HttpResult firstCreated = client.createUser(younger);
                assertEquals(201, firstCreated.statusCode(), firstCreated.body());

                UsersClient.HttpResult secondCreated = client.createUser(older);
                assertEquals(201, secondCreated.statusCode(), secondCreated.body());

                UsersClient.HttpResult boundaryCreated = client.createUser(boundary);
                assertEquals(201, boundaryCreated.statusCode(), boundaryCreated.body());

                UsersClient.HttpResult response = client.getUsers(30, null, null);
                assertEquals(200, response.statusCode(), response.body());

                List<UserPayload> users = client.parseUsers(response);
                assertFalse(
                        users.stream().anyMatch(user -> boundary.name().equals(user.name())),
                        "User aged exactly 30 should not be returned"
                );
                assertTrue(users.contains(older), "User aged 40 is missing");
                assertFalse(
                        users.stream().anyMatch(user -> younger.name().equals(user.name())),
                        "User aged 20 should not be returned"
                );
                assertTrue(
                        users.stream().allMatch(user ->
                                user.age() != null && user.age() > 30),
                        "Response contains a user aged 30 or younger"
                );
            } finally {
                UsersClient.HttpResult response = client.getUsers();
                assertEquals(200, response.statusCode(), response.body());

                for (UserPayload user : client.parseUsers(response)) {
                    if (user.name().equals(younger.name())
                            || user.name().equals(older.name())
                            || user.name().equals(boundary.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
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
            try {
                for (UserPayload user : List.of(younger, boundary, older)) {
                    UsersClient.HttpResult created = client.createUser(user);
                    assertEquals(201, created.statusCode(), created.body());
                }

                UsersClient.HttpResult response = client.getUsers(null, 30, null);
                assertEquals(200, response.statusCode(), response.body());

                List<UserPayload> users = client.parseUsers(response);
                assertTrue(users.contains(younger), "User aged 20 is missing");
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
            } finally {
                UsersClient.HttpResult response = client.getUsers();
                assertEquals(200, response.statusCode(), response.body());

                for (UserPayload user : client.parseUsers(response)) {
                    if (user.name().equals(younger.name())
                            || user.name().equals(boundary.name())
                            || user.name().equals(older.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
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
            try {
                for (UserPayload user : List.of(female, male)) {
                    UsersClient.HttpResult created = client.createUser(user);
                    assertEquals(201, created.statusCode(), created.body());
                }
                for (UserPayload.Sex requestedSex :
                        List.of(UserPayload.Sex.FEMALE, UserPayload.Sex.MALE)) {

                    UserPayload expected =
                            requestedSex == UserPayload.Sex.FEMALE ? female : male;
                    UserPayload excluded =
                            requestedSex == UserPayload.Sex.FEMALE ? male : female;

                    UsersClient.HttpResult response =
                            client.getUsers(null, null, requestedSex);
                    assertEquals(200, response.statusCode(), response.body());

                    List<UserPayload> users = client.parseUsers(response);
                    assertTrue(
                            users.contains(expected),
                            "Missing " + requestedSex + " user: " + expected.name()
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
                }
            } finally {
                UsersClient.HttpResult response = client.getUsers();
                assertEquals(200, response.statusCode(), response.body());

                for (UserPayload user : client.parseUsers(response)) {
                    if (female.name().equals(user.name())
                            || male.name().equals(user.name())) {
                        UsersClient.HttpResult deleted = client.deleteUser(user);
                        assertEquals(204, deleted.statusCode(), deleted.body());
                    }
                }
            }
        }
    }
}
