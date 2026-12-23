package com.selassies.table.apitests.bookingrequests;

import static com.selassies.table.apitests.bookingrequests.BookingRequestsApi.BOOKING_REQUEST;
import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithCode;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithoutCode;
import static com.selassies.table.apitests.support.RetryKeys.newKey;
import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_BAD_REQUEST;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_NOT_FOUND;
import static org.apache.http.HttpStatus.SC_OK;
import static org.apache.http.HttpStatus.SC_UNPROCESSABLE_ENTITY;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import com.selassies.table.apitests.reservations.Booking;
import com.selassies.table.apitests.reservations.ReservationsApi;
import com.selassies.table.apitests.support.BadIds;
import com.selassies.table.apitests.support.FieldValue;
import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.support.UnreadableBody;
import com.selassies.table.apitests.tables.Table;
import com.selassies.table.apitests.tables.TablesApi;
import io.qameta.allure.Description;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Booking requests")
class BookingRequestsTest {

    private static final String BOOKING_REQUEST_SCHEMA = "schemas/booking-request.json";

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final BookingRequestsApi bookingRequests = new BookingRequestsApi();
    private final Table table = TestFiles.read("tables/valid-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final BadIds badIds = TestFiles.read("bad-ids.json", BadIds.class);
    private final HouseRules rules =
            TestFiles.read("bookingrequests/house-rules.json", HouseRules.class);

    static FieldValue[] firstAndLastStarts() {
        return TestFiles.read("bookingrequests/first-and-last-starts.json", FieldValue[].class);
    }

    static FieldValue[] startsOutsideOpeningHours() {
        return TestFiles.read("bookingrequests/starts-outside-opening-hours.json",
                FieldValue[].class);
    }

    static FieldValue[] fieldsAtLimits() {
        return TestFiles.read("reservations/fields-at-limits.json", FieldValue[].class);
    }

    static FieldValue[] invalidFields() {
        return TestFiles.read("reservations/invalid-fields.json", FieldValue[].class);
    }

    static UnreadableBody[] unreadableBodies() {
        return TestFiles.read("unreadable-bodies.json", UnreadableBody[].class);
    }

    @Test
    @DisplayName("B-01: A booking request reserves the table")
    @Description("Asks for a table and checks the reply. Then follows the address in the reply, "
            + "and checks that the reservation it made was really saved.")
    void reservesTable() {
        int tableId = tables.add(table);

        Response created = bookingRequests.send(booking.requestFor(tableId), newKey());

        created.then()
                .statusCode(SC_CREATED)
                .contentType(ContentType.JSON)
                .header("Location", notNullValue())
                .body(matchesJsonSchemaInClasspath(BOOKING_REQUEST_SCHEMA))
                .body("status", equalTo("CONFIRMED"))
                .body("endsAt", equalTo(
                        booking.startingLater(rules.sittingMinutes()).timeWithSeconds()))
                .body("$", booking.shownOn(tableId));

        int id = created.path("id");
        given().spec(api())
                .when().get(created.header("Location"))
                .then()
                .statusCode(SC_OK)
                .body("id", equalTo(id))
                .body("$", booking.shownOn(tableId));

        int reservationId = created.path("reservationId");
        assertThat(reservations.fetch(reservationId), booking.shownOn(tableId));
    }

    @Test
    @DisplayName("B-02: One booking request can be looked up")
    @Description("Makes a booking request, then checks that looking it up shows the right details.")
    void fetchesBookingRequest() {
        int tableId = tables.add(table);
        Response created = bookingRequests.add(tableId, booking, newKey());
        int id = created.path("id");
        int reservationId = created.path("reservationId");

        given().spec(api())
                .when().get(BOOKING_REQUEST, id)
                .then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(BOOKING_REQUEST_SCHEMA))
                .body("id", equalTo(id))
                .body("reservationId", equalTo(reservationId))
                .body("status", equalTo("CONFIRMED"))
                .body("$", booking.shownOn(tableId));
    }

    @Test
    @DisplayName("B-08: A booking for a date that has passed is refused")
    @Description("The reply must say that the time is in the past, and nothing must be saved.")
    void refusesPastDate() {
        int tableId = tables.add(table);
        Booking past = Booking.read("past-booking.json");

        bookingRequests.send(past.requestFor(tableId), newKey()).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "BOOKING_IN_PAST"));

        assertNothingBooked(tableId);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("firstAndLastStarts")
    @DisplayName("B-09: A booking is accepted")
    @Description("The first and last start times of the day must both be accepted.")
    void acceptsFirstAndLastStart(FieldValue start) {
        int tableId = tables.add(table);

        bookingRequests.send(start.applyTo(booking.requestFor(tableId)), newKey()).then()
                .statusCode(SC_CREATED)
                .body("time", startsWith(start.value().toString()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("startsOutsideOpeningHours")
    @DisplayName("B-10: A booking is refused")
    @Description("The reply must say that the restaurant is not open then, and nothing must be "
            + "saved.")
    void refusesStartOutsideOpeningHours(FieldValue start) {
        int tableId = tables.add(table);

        bookingRequests.send(start.applyTo(booking.requestFor(tableId)), newKey()).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "OUTSIDE_OPENING_HOURS"));

        assertNothingBooked(tableId);
    }

    @Test
    @DisplayName("B-11: A party with one guest too many for the table is refused")
    @Description("The reply must say that the party is too large, and nothing must be saved.")
    void refusesPartyTooLarge() {
        int tableId = tables.add(table);
        Booking tooMany = booking.withPartySize(table.seats() + 1);

        bookingRequests.send(tooMany.requestFor(tableId), newKey()).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "PARTY_TOO_LARGE"));

        assertNothingBooked(tableId);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fieldsAtLimits")
    @DisplayName("B-12: A booking is accepted with")
    @Description("The smallest and largest values allowed must be accepted, and not changed.")
    void acceptsValuesAtLimits(FieldValue atLimit) {
        int tableId = tables.add(table);

        bookingRequests.send(atLimit.applyTo(booking.requestFor(tableId)), newKey()).then()
                .statusCode(SC_CREATED)
                .body(atLimit.field(), equalTo(atLimit.value()));
    }

    @Test
    @DisplayName("B-12: A booking is accepted with a party that fills the table")
    @Description("A party with exactly as many guests as the table has seats must be accepted.")
    void acceptsPartyThatFillsTable() {
        int tableId = tables.add(table);
        Booking fullTable = booking.withPartySize(table.seats());

        bookingRequests.send(fullTable.requestFor(tableId), newKey()).then()
                .statusCode(SC_CREATED)
                .body("$", fullTable.shownOn(tableId));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidFields")
    @DisplayName("B-13: A booking is refused with")
    @Description("The reply must say which detail is wrong, and nothing must be saved.")
    void refusesInvalidBooking(FieldValue invalid) {
        int tableId = tables.add(table);
        List<Integer> idsBefore = reservations.ids();

        bookingRequests.send(invalid.applyTo(booking.requestFor(tableId)), newKey()).then()
                .spec(errorWithoutCode(SC_BAD_REQUEST))
                .body("fields", allOf(aMapWithSize(1), hasKey(invalid.field())));

        assertEquals(idsBefore, reservations.ids(), "The refused booking must not be saved");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    @DisplayName("B-14: A request is refused when it contains")
    @Description("A request that makes no sense gets a clear refusal, and nothing is saved.")
    void refusesUnreadableBody(UnreadableBody unreadable) {
        List<Integer> idsBefore = reservations.ids();

        bookingRequests.send(unreadable.body(), newKey()).then()
                .spec(errorWithoutCode(SC_BAD_REQUEST))
                .body("fields", anEmptyMap());

        assertEquals(idsBefore, reservations.ids(), "The refused request must not be saved");
    }

    @Test
    @DisplayName("B-15: A booking for a table that does not exist is refused")
    @Description("The table must be reported as not found, and nothing must be saved.")
    void refusesUnknownTable() {
        List<Integer> idsBefore = reservations.ids();

        bookingRequests.send(booking.requestFor(badIds.unknown()), newKey()).then()
                .spec(errorWithoutCode(SC_NOT_FOUND));

        assertEquals(idsBefore, reservations.ids(), "The refused booking must not be saved");
    }

    @Test
    @DisplayName("B-16: A booking request that does not exist is reported as not found")
    @Description("Nobody can look up a booking request that was never made.")
    void reportsUnknownBookingRequest() {
        given().spec(api())
                .when().get(BOOKING_REQUEST, badIds.unknown())
                .then()
                .spec(errorWithoutCode(SC_NOT_FOUND));
    }

    @Test
    @DisplayName("B-17: A booking request id that is not a number is refused")
    @Description("The reply must say that the id is what is wrong.")
    void refusesIdThatIsNotNumber() {
        given().spec(api())
                .when().get(BOOKING_REQUEST, badIds.notANumber())
                .then()
                .spec(errorWithoutCode(SC_BAD_REQUEST))
                .body("fields", allOf(aMapWithSize(1), hasKey("id")));
    }

    private void assertNothingBooked(int tableId) {
        assertEquals(List.of(), reservations.idsForTable(tableId), "Nothing must be saved");
    }
}
