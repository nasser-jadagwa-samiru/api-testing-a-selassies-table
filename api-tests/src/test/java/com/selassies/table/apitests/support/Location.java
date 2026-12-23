package com.selassies.table.apitests.support;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static io.restassured.RestAssured.given;

import io.restassured.response.Response;

// The address that a reply to a create gives for the new record.
public final class Location {

    public static final String LOCATION_HEADER = "Location";

    private Location() {
    }

    public static Response follow(Response created) {
        return given().spec(api())
                .when().get(created.header(LOCATION_HEADER));
    }
}
