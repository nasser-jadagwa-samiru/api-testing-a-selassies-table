package com.selassies.table.apitests.reservations;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.created;
import static com.selassies.table.apitests.support.RetryKeys.KEY_HEADER;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_NO_CONTENT;
import static org.apache.http.HttpStatus.SC_OK;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.List;
import java.util.Map;

public final class ReservationsApi {

    public static final String RESERVATIONS = "/api/reservations";
    public static final String RESERVATION = RESERVATIONS + "/{id}";
    public static final String HISTORY = RESERVATION + "/history";
    public static final String RESERVATION_SCHEMA = "schemas/reservation.json";

    // These set up a test or look at what is stored. A failure stops the test at once.

    public int add(int tableId, Booking booking) {
        return post(booking.requestFor(tableId)).then().spec(created(RESERVATION_SCHEMA))
                .extract().path("id");
    }

    public Map<String, Object> fetch(int id) {
        return get(id).then().statusCode(SC_OK)
                .extract().path("$");
    }

    public List<Integer> ids() {
        return given().spec(api())
                .when().get(RESERVATIONS)
                .then().statusCode(SC_OK)
                .extract().path("id");
    }

    // Lists what is really stored for one table, whatever the replies said.
    public List<Integer> idsForTable(int tableId) {
        return given().spec(api())
                .when().get(RESERVATIONS)
                .then().statusCode(SC_OK)
                .extract().path("findAll { it.tableId == %s }.id", String.valueOf(tableId));
    }

    public void change(int id, Map<String, Object> request) {
        put(id, request).then().statusCode(SC_OK);
    }

    public void cancel(int id) {
        delete(id).then().statusCode(SC_NO_CONTENT);
    }

    // Named after HTTP verbs, these send a request and check nothing, so a test can expect a
    // success or a refusal.

    public Response post(Object body) {
        return given().spec(api()).contentType(ContentType.JSON).body(body)
                .when().post(RESERVATIONS);
    }

    public Response post(Object body, String key) {
        return given().spec(api()).contentType(ContentType.JSON).header(KEY_HEADER, key)
                .body(body)
                .when().post(RESERVATIONS);
    }

    public Response get(int id) {
        return given().spec(api())
                .when().get(RESERVATION, id);
    }

    public Response put(int id, Object body) {
        return given().spec(api()).contentType(ContentType.JSON).body(body)
                .when().put(RESERVATION, id);
    }

    public Response delete(int id) {
        return given().spec(api())
                .when().delete(RESERVATION, id);
    }
}
