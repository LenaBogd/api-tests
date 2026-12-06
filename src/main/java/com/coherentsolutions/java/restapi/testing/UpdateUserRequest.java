package com.coherentsolutions.java.restapi.testing;

/**
 * Request body for updating a user.
 *
 * @param userToChange the user to update
 * @param userNewValues the requested values
 */
public record UpdateUserRequest(
        UserPayload userToChange,
        UserPayload userNewValues
) {
}