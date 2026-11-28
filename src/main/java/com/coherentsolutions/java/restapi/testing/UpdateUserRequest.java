package com.coherentsolutions.java.restapi.testing;

public record UpdateUserRequest(
        UserPayload userToChange,
        UserPayload userNewValues
) {
}