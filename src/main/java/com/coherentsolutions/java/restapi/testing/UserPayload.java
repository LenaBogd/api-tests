package com.coherentsolutions.java.restapi.testing;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserPayload(
        Integer age,
        String name,
        Sex sex,
        String zipCode
) {
    public enum Sex {
        FEMALE, MALE
    }
}
