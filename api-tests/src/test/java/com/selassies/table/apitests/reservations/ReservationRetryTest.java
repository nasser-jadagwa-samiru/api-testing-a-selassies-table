package com.selassies.table.apitests.reservations;

import static com.selassies.table.apitests.reservations.ReservationsApi.RESERVATIONS;
import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithCode;
import static com.selassies.table.apitests.support.ApiSpecs.tableTaken;
import static com.selassies.table.apitests.support.RetryKeys.KEY_HEADER;
import static com.selassies.table.apitests.support.RetryKeys.REPLAYED_HEADER;
import static com.selassies.table.apitests.support.RetryKeys.newKey;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_BAD_REQUEST;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_GONE;
import static org.apache.http.HttpStatus.SC_OK;
import static org.apache.http.HttpStatus.SC_UNPROCESSABLE_ENTITY;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import com.selassies.table.apitests.support.BadKey;
import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.tables.Table;
import com.selassies.table.apitests.tables.TablesApi;
import io.qameta.allure.Description;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Reservations: sending the same request twice")
class ReservationRetryTest {

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final Table table = TestFiles.read("tables/valid-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final Booking laterBooking = Booking.read("later-booking.json");

    static BadKey[] badKeys() {
        return TestFiles.read("bad-keys.json", BadKey[].class);
    }

    @Test
    @DisplayName("R-20: Sending the same reservation twice makes only one")
    @Description("A diner's app loses the connection and sends the same request again. The second "
            + "reply must show the original reservation, and it must be the only one for the "
            + "table.")
    void retryMakesOnlyOneReservation() {
        int tableId = tables.add(table);
        String key = newKey();
        Response first = add(tableId, booking, key);
        first.then().statusCode(SC_CREATED);
        int id = first.path("id");

        add(tableId, booking, key).then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .header(REPLAYED_HEADER, "true")
                .header("Location", first.header("Location"))
                .body(matchesJsonSchemaInClasspath("schemas/reservation.json"))
                .body("id", equalTo(id))
                .body("$", booking.shownOn(tableId));

        assertEquals(List.of(id), reservations.idsForTable(tableId),
                "The original reservation must be the only one for the table");
    }

    @Test
    @DisplayName("R-21: Without a key, a repeated reservation is refused, not made twice")
    @Description("Without a key the API cannot tell a retry from another diner, so it must say "
            + "that the table is taken. There must still be only one reservation.")
    void repeatWithoutKeyIsRefused() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);

        given().spec(api()).contentType(ContentType.JSON).body(booking.requestFor(tableId))
                .when().post(RESERVATIONS)
                .then()
                .spec(tableTaken());

        assertEquals(List.of(id), reservations.idsForTable(tableId),
                "The first reservation must be the only one for the table");
    }

    @Test
    @DisplayName("R-22: A key cannot be used again for a different reservation")
    @Description("Sends a used key with a different time. It must be refused, and the first "
            + "reservation must stay as it was and be the only one for the table.")
    void refusesKeyUsedForAnotherReservation() {
        int tableId = tables.add(table);
        String key = newKey();
        int id = addSuccessfully(tableId, key);
        Map<String, Object> before = reservations.fetch(id);

        add(tableId, laterBooking, key).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "IDEMPOTENCY_KEY_REUSED"));

        assertEquals(before, reservations.fetch(id), "The first reservation must stay as it was");
        assertEquals(List.of(id), reservations.idsForTable(tableId),
                "The first reservation must be the only one for the table");
    }

    @Test
    @DisplayName("R-23: A late retry does not bring back a cancelled reservation")
    @Description("Makes a reservation, cancels it, then sends the first request again. The reply "
            + "must say that it was cancelled, and the table must stay free.")
    void lateRetryDoesNotReviveCancelled() {
        int tableId = tables.add(table);
        String key = newKey();
        reservations.cancel(addSuccessfully(tableId, key));

        add(tableId, booking, key).then()
                .spec(errorWithCode(SC_GONE, "RESERVATION_CANCELLED"));

        assertEquals(List.of(), reservations.idsForTable(tableId), "The table must stay free");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badKeys")
    @DisplayName("R-24: A reservation is refused with")
    @Description("The reply must say what is wrong with the key, and nothing must be saved.")
    void refusesBadKey(BadKey bad) {
        int tableId = tables.add(table);

        add(tableId, booking, bad.key()).then()
                .spec(errorWithCode(SC_BAD_REQUEST, bad.code()));

        assertEquals(List.of(), reservations.idsForTable(tableId), "Nothing must be saved");
    }

    private int addSuccessfully(int tableId, String key) {
        return add(tableId, booking, key).then()
                .statusCode(SC_CREATED)
                .extract().path("id");
    }

    private Response add(int tableId, Booking wanted, String key) {
        return given().spec(api()).contentType(ContentType.JSON).header(KEY_HEADER, key)
                .body(wanted.requestFor(tableId))
                .when().post(RESERVATIONS);
    }
}
