package ru.mediahub;

import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;

import static org.hamcrest.Matchers.*;

public class ApiAssertions {
    public static ValidatableResponse problem(Response response, int status, String path) {
        return response.then().statusCode(status).contentType("application/problem+json")
                .body("type", not(blankOrNullString()), "title", not(blankOrNullString()),
                        "status", equalTo(status), "detail", not(blankOrNullString()), "instance", equalTo(path));
    }
}
