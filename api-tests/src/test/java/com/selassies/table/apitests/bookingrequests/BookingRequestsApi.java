package com.selassies.table.apitests.bookingrequests;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.RetryKeys.KEY_HEADER;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_OK;

import java.util.Map;

import com.selassies.table.apitests.reservations.Booking;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

public final class BookingRequestsApi {

    public static final String BOOKING_REQUESTS = "/api/booking-requests";
    public static final String BOOKING_REQUEST = BOOKING_REQUESTS + "/{id}";

    // Checks nothing, so a test can expect a success or a refusal.
    public Response send(Object body, String key) {
        return given().spec(api()).contentType(ContentType.JSON).header(KEY_HEADER, key)
                .body(body)
                .when().post(BOOKING_REQUESTS);
    }

    // The two below set up a test or look at what is stored. A failure stops the test at once.
    public Response add(int tableId, Booking booking, String key) {
        Response created = send(booking.requestFor(tableId), key);
        created.then().statusCode(SC_CREATED);
        return created;
    }

    public Map<String, Object> fetch(int id) {
        return given().spec(api())
                .when().get(BOOKING_REQUEST, id)
                .then().statusCode(SC_OK)
                .extract().path("$");
    }
}
