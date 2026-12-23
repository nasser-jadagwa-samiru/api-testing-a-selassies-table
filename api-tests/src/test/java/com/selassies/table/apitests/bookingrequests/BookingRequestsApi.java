package com.selassies.table.apitests.bookingrequests;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.created;
import static com.selassies.table.apitests.support.RetryKeys.KEY_HEADER;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_OK;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.Map;

public final class BookingRequestsApi {

    public static final String BOOKING_REQUESTS = "/api/booking-requests";
    public static final String BOOKING_REQUEST = BOOKING_REQUESTS + "/{id}";
    public static final String BOOKING_SCHEMA = "schemas/booking-request.json";

    // These set up a test or look at what is stored. A failure stops the test at once.

    public Response add(Map<String, Object> request, String key) {
        Response created = post(request, key);
        created.then().spec(created(BOOKING_SCHEMA));
        return created;
    }

    public Map<String, Object> fetch(int id) {
        return given().spec(api())
                .when().get(BOOKING_REQUEST, id)
                .then().statusCode(SC_OK)
                .extract().path("$");
    }

    // Named after HTTP verbs, these send a request and check nothing, so a test can expect a
    // success or a refusal.

    public Response post(Object body) {
        return given().spec(api()).contentType(ContentType.JSON).body(body)
                .when().post(BOOKING_REQUESTS);
    }

    public Response post(Object body, String key) {
        return given().spec(api()).contentType(ContentType.JSON).header(KEY_HEADER, key)
                .body(body)
                .when().post(BOOKING_REQUESTS);
    }
}
