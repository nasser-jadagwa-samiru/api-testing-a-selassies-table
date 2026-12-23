package com.selassies.table.apitests.reservations;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_NO_CONTENT;
import static org.apache.http.HttpStatus.SC_OK;

import java.util.List;
import java.util.Map;

import io.restassured.http.ContentType;

// Steps that set up a test or look at what is stored. A failure here stops the test at once.
public final class ReservationsApi {

    public static final String RESERVATIONS = "/api/reservations";
    public static final String RESERVATION = RESERVATIONS + "/{id}";
    public static final String HISTORY = RESERVATION + "/history";

    public int add(int tableId, Booking booking) {
        return given().spec(api()).contentType(ContentType.JSON).body(booking.requestFor(tableId))
                .when().post(RESERVATIONS)
                .then().statusCode(SC_CREATED)
                .extract().path("id");
    }

    public Map<String, Object> fetch(int id) {
        return given().spec(api())
                .when().get(RESERVATION, id)
                .then().statusCode(SC_OK)
                .extract().path("$");
    }

    public List<Integer> ids() {
        return given().spec(api())
                .when().get(RESERVATIONS)
                .then().statusCode(SC_OK)
                .extract().path("id");
    }

    // Counts what is really stored, whatever the replies said.
    public List<Integer> idsForTable(int tableId) {
        return given().spec(api())
                .when().get(RESERVATIONS)
                .then().statusCode(SC_OK)
                .extract().path("findAll { it.tableId == %s }.id", String.valueOf(tableId));
    }

    public void change(int id, int tableId, Booking booking) {
        given().spec(api()).contentType(ContentType.JSON).body(booking.requestFor(tableId))
                .when().put(RESERVATION, id)
                .then().statusCode(SC_OK);
    }

    public void cancel(int id) {
        given().spec(api())
                .when().delete(RESERVATION, id)
                .then().statusCode(SC_NO_CONTENT);
    }
}
