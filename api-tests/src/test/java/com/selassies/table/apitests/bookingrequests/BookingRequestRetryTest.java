package com.selassies.table.apitests.bookingrequests;

import static com.selassies.table.apitests.bookingrequests.BookingRequestsApi.BOOKING_SCHEMA;
import static com.selassies.table.apitests.support.ApiSpecs.created;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithCode;
import static com.selassies.table.apitests.support.Location.LOCATION_HEADER;
import static com.selassies.table.apitests.support.RetryKeys.REPLAYED_HEADER;
import static com.selassies.table.apitests.support.RetryKeys.newKey;
import static com.selassies.table.apitests.support.RetryKeys.newKeyOfLength;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_BAD_REQUEST;
import static org.apache.http.HttpStatus.SC_OK;
import static org.apache.http.HttpStatus.SC_UNPROCESSABLE_ENTITY;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.selassies.table.apitests.reservations.Booking;
import com.selassies.table.apitests.reservations.ReservationsApi;
import com.selassies.table.apitests.support.BadKey;
import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.tables.Table;
import com.selassies.table.apitests.tables.TablesApi;
import io.qameta.allure.Description;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Booking requests: sending the same request twice")
class BookingRequestRetryTest {

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final BookingRequestsApi bookingRequests = new BookingRequestsApi();
    private final Table table = TestFiles.read("tables/valid-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final Booking laterBooking = Booking.read("later-booking.json");
    private final HouseRules rules =
            TestFiles.read("bookingrequests/house-rules.json", HouseRules.class);

    static BadKey[] badKeys() {
        return TestFiles.read("bad-keys.json", BadKey[].class);
    }

    @Test
    @DisplayName("B-03: Sending the same booking twice makes only one")
    @Description("A diner's app loses the connection and sends the same request again. The second "
            + "reply must show the original booking, and it must be the only one for the table.")
    void retryMakesOnlyOneBooking() {
        int tableId = tables.add(table);
        String key = newKey();
        Response first = bookingRequests.add(booking.requestFor(tableId), key);
        int id = first.path("id");
        int reservationId = first.path("reservationId");

        bookingRequests.post(booking.requestFor(tableId), key).then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .header(REPLAYED_HEADER, "true")
                .header(LOCATION_HEADER, first.header(LOCATION_HEADER))
                .body(matchesJsonSchemaInClasspath(BOOKING_SCHEMA))
                .body("id", equalTo(id))
                .body("reservationId", equalTo(reservationId))
                .body("status", equalTo("CONFIRMED"))
                .body("$", booking.shownOn(tableId));

        assertEquals(List.of(reservationId), reservations.idsForTable(tableId),
                "The original booking must be the only one for the table");
    }

    @Test
    @DisplayName("B-05: A booking is refused with no key")
    @Description("Without a key a retry could not be recognised, so this address insists on one. "
            + "Nothing must be saved.")
    void refusesMissingKey() {
        int tableId = tables.add(table);

        bookingRequests.post(booking.requestFor(tableId)).then()
                .spec(errorWithCode(SC_BAD_REQUEST, "IDEMPOTENCY_KEY_MISSING"));

        assertEquals(List.of(), reservations.idsForTable(tableId), "Nothing must be saved");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badKeys")
    @DisplayName("B-05: A booking is refused with")
    @Description("The reply must say what is wrong with the key, and nothing must be saved.")
    void refusesBadKey(BadKey bad) {
        int tableId = tables.add(table);

        bookingRequests.post(booking.requestFor(tableId), bad.key()).then()
                .spec(errorWithCode(SC_BAD_REQUEST, bad.code()));

        assertEquals(List.of(), reservations.idsForTable(tableId), "Nothing must be saved");
    }

    @Test
    @DisplayName("B-06: A booking is accepted with the longest key allowed")
    @Description("A key of exactly the longest length must be accepted.")
    void acceptsLongestKey() {
        int tableId = tables.add(table);
        String longestKey = newKeyOfLength(rules.longestKey());

        bookingRequests.post(booking.requestFor(tableId), longestKey).then()
                .spec(created(BOOKING_SCHEMA))
                .body("$", booking.shownOn(tableId));
    }

    @Test
    @DisplayName("B-07: A key cannot be used again for a different booking")
    @Description("Sends a used key with a different time. It must be refused, and the first "
            + "booking must stay as it was and be the only one for the table.")
    void refusesKeyUsedForAnotherBooking() {
        int tableId = tables.add(table);
        String key = newKey();
        Response first = bookingRequests.add(booking.requestFor(tableId), key);
        int id = first.path("id");
        int reservationId = first.path("reservationId");
        Map<String, Object> before = bookingRequests.fetch(id);

        bookingRequests.post(laterBooking.requestFor(tableId), key).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "IDEMPOTENCY_KEY_REUSED"));

        assertEquals(before, bookingRequests.fetch(id), "The first booking must stay as it was");
        assertEquals(List.of(reservationId), reservations.idsForTable(tableId),
                "The first booking must be the only one for the table");
    }

    @Test
    @DisplayName("B-18: A late retry does not bring back a cancelled booking")
    @Description("Makes a booking, cancels it, then sends the first request again. The reply must "
            + "show the original booking as cancelled, and the table must stay free.")
    void lateRetryDoesNotReviveCancelled() {
        int tableId = tables.add(table);
        String key = newKey();
        Response first = bookingRequests.add(booking.requestFor(tableId), key);
        int id = first.path("id");
        reservations.cancel(first.path("reservationId"));

        bookingRequests.post(booking.requestFor(tableId), key).then()
                .statusCode(SC_OK)
                .header(REPLAYED_HEADER, "true")
                .body("id", equalTo(id))
                .body("status", equalTo("CANCELLED"));

        assertEquals(List.of(), reservations.idsForTable(tableId), "The table must stay free");
    }
}
