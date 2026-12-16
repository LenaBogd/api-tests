package com.coherentsolutions.java.restapi.testing;

import java.io.IOException;
import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.function.Executable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import io.qameta.allure.Issue;

import static org.junit.jupiter.api.Assertions.assertAll;

import static org.junit.jupiter.api.Assertions.assertTrue;

class UserUploadTest {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");

    @Step("GET /users: retrieve current users")
    private List<UserPayload> getUsers(UsersClient client) throws IOException {
        UsersClient.HttpResult response = client.getUsers();
        assertEquals(200, response.statusCode(), response.body());
        return client.parseUsers(response);
    }

    private Path saveBackup(List<UserPayload> users) throws IOException {
        Path backup = Files.createTempFile("task70-users-before-", ".json");
        new ObjectMapper()
                .writerWithDefaultPrettyPrinter()
                .writeValue(backup.toFile(), users);
        return backup;
    }

    private Map<UserPayload, Long> userCounts(List<UserPayload> users) {
        return users.stream().collect(Collectors.groupingBy(
                Function.identity(),
                Collectors.counting()
        ));
    }

    private void restoreIfChanged(
            UsersClient client, List<UserPayload> original, Path backup
    ) throws IOException {
        List<UserPayload> current = getUsers(client);
        if (userCounts(original).equals(userCounts(current))) {
            return;
        }

        if (original.isEmpty()) {
            List<Executable> deletions = new ArrayList<>();
            for (UserPayload user : current) {
                deletions.add(() -> {
                    UsersClient.HttpResult deleted = client.deleteUser(user);
                    assertEquals(204, deleted.statusCode(), deleted.body());
                });
            }
            assertAll("Restore empty user list; backup: " + backup, deletions);
        } else {
            UsersClient.HttpResult restored = client.uploadUsers(original);
            assertEquals(
                    201, restored.statusCode(),
                    "Could not restore users. Backup: " + backup
                            + "; response: " + restored.body()
            );
        }

        assertEquals(
                userCounts(original),
                userCounts(getUsers(client)),
                "Users were not restored. Backup: " + backup
        );
    }

    private String findUnavailableZipCode(ZipCodesClient zipClient)
            throws IOException {
        Set<String> available =
                new HashSet<>(zipClient.getAvailableZipCodes());

        return IntStream.range(0, 100_000)
                .mapToObj(number ->
                        String.format(Locale.ROOT, "%05d", number))
                .filter(zip -> !available.contains(zip))
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("No unavailable ZIP code found"));
    }

    @FunctionalInterface
    private interface TestAction {
        void run() throws IOException;
    }

    private void runWithRestoration(
            UsersClient client,
            List<UserPayload> original,
            Path backup,
            TestAction test
    ) throws IOException {
        Throwable originalFailure = null;

        try {
            test.run();
        } catch (IOException | RuntimeException | Error failure) {
            originalFailure = failure;
            throw failure;
        } finally {
            try {
                restoreIfChanged(client, original, backup);
            } catch (IOException | RuntimeException | Error restoreFailure) {
                if (originalFailure == null) {
                    throw restoreFailure;
                }
                originalFailure.addSuppressed(restoreFailure);
            }
        }
    }

    @Test
    //Scenario 1: Successful User Upload
    void shouldUploadUsersAndReplaceExistingUsers() throws IOException {
        String id = UUID.randomUUID().toString();

        UserPayload existing = new UserPayload(
                20, "task70-existing-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload first = new UserPayload(
                30, "task70-first-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload second = new UserPayload(
                40, "task70-second-" + id, UserPayload.Sex.MALE, null
        );
        List<UserPayload> toUpload = List.of(first, second);

        try (UsersClient client = new UsersClient(BASE_URL)) {
            List<UserPayload> original = getUsers(client);
            Path backup = saveBackup(original);
            System.out.println("Users backup: " + backup.toAbsolutePath());

            runWithRestoration(client, original, backup, () -> {
                UsersClient.HttpResult created = client.createUser(existing);
                assertEquals(201, created.statusCode(), created.body());
                assertTrue(
                        getUsers(client).contains(existing),
                        "Existing user was not created: " + existing.name()
                );

                UsersClient.HttpResult uploaded = uploadUsersWithReport(client, toUpload);
                assertEquals(201, uploaded.statusCode(), uploaded.body());

                String body = uploaded.body();
                assertTrue(
                        body != null
                                && Pattern.compile(
                                "(?<!\\d)" + toUpload.size() + "(?!\\d)"
                        ).matcher(body).find(),
                        "Response must contain the uploaded user count "
                                + toUpload.size() + ": " + body
                );

                assertEquals(
                        userCounts(toUpload),
                        userCounts(getUsers(client)),
                        "Uploaded users did not replace the existing users"
                );
            });
        }
    }

    @Test
    //Scenario 2: User Upload with Incorrect Zip Code
    @Issue("N8")
    void shouldNotUploadUsersWithUnavailableZipCode() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload existing = new UserPayload(
                20, "task70-existing-zip-" + id, UserPayload.Sex.FEMALE, null
        );
        UserPayload valid = new UserPayload(
                30, "task70-valid-" + id, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL);
             ZipCodesClient zipClient = new ZipCodesClient(BASE_URL)) {

            String unavailableZip = findUnavailableZipCode(zipClient);
            UserPayload invalid = new UserPayload(
                    40, "task70-invalid-zip-" + id,
                    UserPayload.Sex.FEMALE, unavailableZip
            );

            List<UserPayload> original = getUsers(client);
            Path backup = saveBackup(original);
            System.out.println("Users backup: " + backup.toAbsolutePath());

            runWithRestoration(client, original, backup, () -> {
                UsersClient.HttpResult created = client.createUser(existing);
                assertEquals(201, created.statusCode(), created.body());

                List<UserPayload> beforeUpload = getUsers(client);
                assertTrue(
                        beforeUpload.contains(existing),
                        "Existing user was not created: " + existing.name()
                );

                UsersClient.HttpResult uploaded =
                        uploadUsersWithReport(client, List.of(valid, invalid));

                assertAll(
                        () -> assertEquals(
                                424, uploaded.statusCode(), uploaded.body()
                        ),
                        () -> assertEquals(
                                userCounts(beforeUpload),
                                userCounts(getUsers(client)),
                                "Rejected upload changed users; ZIP: "
                                        + unavailableZip
                        )
                );
            });
        }
    }

    @Test
    //Scenario 3: User Upload with Missing Required Field - sex
    @Issue("N9")
    void shouldNotUploadUsersWhenSexIsMissing() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload existing = new UserPayload(
                20, "task70-existing-missing-" + id,
                UserPayload.Sex.MALE, null
        );
        UserPayload valid = new UserPayload(
                30, "task70-valid-missing-" + id,
                UserPayload.Sex.FEMALE, null
        );
        UserPayload missingSex = new UserPayload(
                40, "task70-no-sex-" + id, null, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            List<UserPayload> original = getUsers(client);
            Path backup = saveBackup(original);
            System.out.println("Users backup: " + backup.toAbsolutePath());

            runWithRestoration(client, original, backup, () -> {
                UsersClient.HttpResult created = client.createUser(existing);
                assertEquals(201, created.statusCode(), created.body());

                List<UserPayload> beforeUpload = getUsers(client);
                assertTrue(
                        beforeUpload.contains(existing),
                        "Existing user was not created: " + existing.name()
                );

                UsersClient.HttpResult uploaded =
                        uploadUsersWithReport(client, List.of(valid, missingSex));

                assertAll(
                        () -> assertEquals(
                                409, uploaded.statusCode(), uploaded.body()
                        ),
                        () -> assertEquals(
                                userCounts(beforeUpload),
                                userCounts(getUsers(client)),
                                "Rejected upload changed users after missing sex"
                        )
                );
            });
        }
    }

    @Test
        //Scenario 3: User Upload with Missing Required Field - name
    @Issue("N9")
    void shouldNotUploadUsersWhenNameIsMissing() throws IOException {
        String id = UUID.randomUUID().toString();
        UserPayload existing = new UserPayload(
                20, "task70-existing-missing-" + id,
                UserPayload.Sex.MALE, null
        );
        UserPayload valid = new UserPayload(
                30, "task70-valid-missing-" + id,
                UserPayload.Sex.FEMALE, null
        );
        UserPayload missingName = new UserPayload(
                40, null, UserPayload.Sex.MALE, null
        );

        try (UsersClient client = new UsersClient(BASE_URL)) {
            List<UserPayload> original = getUsers(client);
            Path backup = saveBackup(original);
            System.out.println("Users backup: " + backup.toAbsolutePath());

            runWithRestoration(client, original, backup, () -> {
                UsersClient.HttpResult created = client.createUser(existing);
                assertEquals(201, created.statusCode(), created.body());

                List<UserPayload> beforeUpload = getUsers(client);
                assertTrue(
                        beforeUpload.contains(existing),
                        "Existing user was not created: " + existing.name()
                );

                UsersClient.HttpResult uploaded =
                        uploadUsersWithReport(client, List.of(valid, missingName));

                assertAll(
                        () -> assertEquals(
                                409, uploaded.statusCode(), uploaded.body()
                        ),
                        () -> assertEquals(
                                userCounts(beforeUpload),
                                userCounts(getUsers(client)),
                                "Rejected upload changed users after missing name"
                        )
                );
            });
        }
    }

    @Step("POST /users/upload: upload users from JSON file")
    private UsersClient.HttpResult uploadUsersWithReport(
            UsersClient client, List<UserPayload> users
    ) throws IOException {
        Allure.addAttachment(
                "POST /users/upload - users.json",
                "application/json",
                new ObjectMapper()
                        .writerWithDefaultPrettyPrinter()
                        .writeValueAsString(users),
                ".json"
        );
        UsersClient.HttpResult response = client.uploadUsers(users);

        Allure.addAttachment(
                "POST /users/upload - response",
                "text/plain",
                "HTTP " + response.statusCode() + "\n" + response.body(),
                ".txt"
        );

        return response;
    }
}