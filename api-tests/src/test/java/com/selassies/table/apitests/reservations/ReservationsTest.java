package com.selassies.table.apitests.reservations;

import static com.selassies.table.apitests.reservations.ReservationsApi.HISTORY;
import static com.selassies.table.apitests.reservations.ReservationsApi.RESERVATION;
import static com.selassies.table.apitests.reservations.ReservationsApi.RESERVATIONS;
import static com.selassies.table.apitests.reservations.ReservationsApi.RESERVATION_SCHEMA;
import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.created;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithCode;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithoutCode;
import static com.selassies.table.apitests.support.ApiSpecs.invalidField;
import static com.selassies.table.apitests.support.ApiSpecs.unreadableRequest;
import static com.selassies.table.apitests.support.Location.follow;
import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.withArgs;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_NOT_FOUND;
import static org.apache.http.HttpStatus.SC_NO_CONTENT;
import static org.apache.http.HttpStatus.SC_OK;
import static org.apache.http.HttpStatus.SC_UNPROCESSABLE_ENTITY;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.selassies.table.apitests.support.BadIds;
import com.selassies.table.apitests.support.FieldValue;
import com.selassies.table.apitests.support.RecordAction;
import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.support.UnreadableBody;
import com.selassies.table.apitests.tables.Table;
import com.selassies.table.apitests.tables.TablesApi;
import io.qameta.allure.Description;
import io.restassured.http.ContentType;
import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Reservations")
class ReservationsTest {

    private static final String HISTORY_SCHEMA = "schemas/reservation-history.json";

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final Table table = TestFiles.read("tables/valid-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final Booking changedBooking = Booking.read("changed-booking.json");
    private final BadIds badIds = TestFiles.read("bad-ids.json", BadIds.class);

    static FieldValue[] invalidFields() {
        return TestFiles.read("reservations/invalid-fields.json", FieldValue[].class);
    }

    static FieldValue[] fieldsAtLimits() {
        return TestFiles.read("reservations/fields-at-limits.json", FieldValue[].class);
    }

    static FieldValue[] badDateFilters() {
        return TestFiles.read("reservations/bad-date-filters.json", FieldValue[].class);
    }

    static UnreadableBody[] unreadableBodies() {
        return TestFiles.read("unreadable-bodies.json", UnreadableBody[].class);
    }

    static RecordAction[] actions() {
        return TestFiles.read("actions-on-one-record.json", RecordAction[].class);
    }

    @Test
    @DisplayName("R-01: A new reservation is saved and can be looked up")
    @Description("Makes a reservation and checks the reply. Then follows the address in the reply "
            + "to check that the reservation was really saved.")
    void addsReservation() {
        int tableId = tables.add(table);

        Response created = reservations.post(booking.requestFor(tableId));

        created.then()
                .spec(created(RESERVATION_SCHEMA))
                .body("$", booking.shownOn(tableId));

        int id = created.path("id");
        follow(created).then()
                .statusCode(SC_OK)
                .body("id", equalTo(id))
                .body("$", booking.shownOn(tableId));
    }

    @Test
    @DisplayName("R-02: One reservation can be looked up")
    @Description("Makes a reservation, then checks that looking it up shows the right details.")
    void fetchesReservation() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);

        reservations.get(id).then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(RESERVATION_SCHEMA))
                .body("id", equalTo(id))
                .body("$", booking.shownOn(tableId));
    }

    @Test
    @DisplayName("R-03: The full list shows reservations for every date")
    @Description("Makes reservations on two dates, then checks that the list shows both.")
    void listsReservations() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        int otherDayId = reservations.add(tableId, changedBooking);

        given().spec(api())
                .when().get(RESERVATIONS)
                .then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body("find { it.id == %d }", withArgs(id), booking.shownOn(tableId))
                .body("find { it.id == %d }", withArgs(otherDayId),
                        changedBooking.shownOn(tableId));
    }

    @Test
    @DisplayName("R-03: The list for one date leaves out every other date")
    @Description("Makes reservations on two dates and asks for the first date only. The first "
            + "reservation must be listed, and the second must not.")
    void listsReservationsForOneDate() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        int otherDayId = reservations.add(tableId, changedBooking);

        given().spec(api()).queryParam("date", booking.date())
                .when().get(RESERVATIONS)
                .then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body("id", hasItem(id))
                .body("id", not(hasItem(otherDayId)))
                .body("date", everyItem(equalTo(booking.date())));
    }

    @Test
    @DisplayName("R-04: A reservation can be changed, and the change is saved")
    @Description("Changes every detail, including the table, and checks the reply. Then looks the "
            + "reservation up again to check that the change was really saved.")
    void changesReservation() {
        int id = reservations.add(tables.add(table), booking);
        int newTableId = tables.add(table);

        reservations.put(id, changedBooking.requestFor(newTableId)).then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(RESERVATION_SCHEMA))
                .body("id", equalTo(id))
                .body("$", changedBooking.shownOn(newTableId));

        reservations.get(id).then()
                .statusCode(SC_OK)
                .body("$", changedBooking.shownOn(newTableId));
    }

    @Test
    @DisplayName("R-05: A reservation can be cancelled")
    @Description("Cancels a reservation, then checks that it can no longer be found or listed.")
    void cancelsReservation() {
        int id = reservations.add(tables.add(table), booking);

        reservations.delete(id).then()
                .statusCode(SC_NO_CONTENT)
                .body(emptyString());

        reservations.get(id).then().statusCode(SC_NOT_FOUND);
        assertFalse(reservations.ids().contains(id), "The list must not show it any more");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidFields")
    @DisplayName("R-06: A reservation is refused with")
    @Description("The reply must say which detail is wrong, and nothing must be saved.")
    void refusesInvalidReservation(FieldValue invalid) {
        int tableId = tables.add(table);
        List<Integer> idsBefore = reservations.ids();

        reservations.post(invalid.applyTo(booking.requestFor(tableId))).then()
                .spec(invalidField(invalid.field()));

        assertEquals(idsBefore, reservations.ids(), "The refused reservation must not be saved");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidFields")
    @DisplayName("R-06: A change to a reservation is refused with")
    @Description("The reply must say which detail is wrong, and the reservation must stay as it "
            + "was.")
    void refusesInvalidChange(FieldValue invalid) {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        Map<String, Object> before = reservations.fetch(id);

        reservations.put(id, invalid.applyTo(changedBooking.requestFor(tableId))).then()
                .spec(invalidField(invalid.field()));

        assertEquals(before, reservations.fetch(id), "The reservation must stay as it was");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fieldsAtLimits")
    @DisplayName("R-07: A reservation is accepted with")
    @Description("The smallest and largest values allowed must be accepted, and not changed.")
    void addsReservationAtLimit(FieldValue atLimit) {
        int tableId = tables.add(table);

        reservations.post(atLimit.applyTo(booking.requestFor(tableId))).then()
                .spec(created(RESERVATION_SCHEMA))
                .body(atLimit.field(), equalTo(atLimit.value()));
    }

    @Test
    @DisplayName("R-07: A reservation is accepted with a party that fills the table")
    @Description("A party with exactly as many guests as the table has seats must be accepted.")
    void addsPartyThatFillsTable() {
        int tableId = tables.add(table);
        Booking fullTable = booking.withPartySize(table.seats());

        reservations.post(fullTable.requestFor(tableId)).then()
                .spec(created(RESERVATION_SCHEMA))
                .body("$", fullTable.shownOn(tableId));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    @DisplayName("R-08: A request is refused when it contains")
    @Description("A request that makes no sense gets a clear refusal, and nothing is saved.")
    void refusesUnreadableBody(UnreadableBody unreadable) {
        List<Integer> idsBefore = reservations.ids();

        reservations.post(unreadable.body()).then()
                .spec(unreadableRequest());

        assertEquals(idsBefore, reservations.ids(), "The refused request must not be saved");
    }

    @Test
    @DisplayName("R-09: A reservation for a table that does not exist is refused")
    @Description("The table must be reported as not found, and nothing must be saved.")
    void refusesUnknownTable() {
        List<Integer> idsBefore = reservations.ids();

        reservations.post(booking.requestFor(badIds.unknown())).then()
                .spec(errorWithoutCode(SC_NOT_FOUND));

        assertEquals(idsBefore, reservations.ids(), "The refused reservation must not be saved");
    }

    @Test
    @DisplayName("R-09: A reservation cannot be moved to a table that does not exist")
    @Description("The table must be reported as not found, and the reservation must stay as it "
            + "was.")
    void refusesChangeToUnknownTable() {
        int id = reservations.add(tables.add(table), booking);
        Map<String, Object> before = reservations.fetch(id);

        reservations.put(id, changedBooking.requestFor(badIds.unknown())).then()
                .spec(errorWithoutCode(SC_NOT_FOUND));

        assertEquals(before, reservations.fetch(id), "The reservation must stay as it was");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actions")
    @DisplayName("R-10: A reservation that does not exist is reported as not found when")
    @Description("Nobody can look up, change or cancel a reservation that was never made.")
    void reportsUnknownReservation(RecordAction action) {
        send(action.method(), badIds.unknown()).then()
                // Checked first, because a wrong success has no body for the next line to read.
                .statusCode(SC_NOT_FOUND)
                .spec(errorWithoutCode(SC_NOT_FOUND));
    }

    @Test
    @DisplayName("R-10: A reservation that does not exist has no history")
    @Description("It must be reported as not found, not shown as an empty history.")
    void reportsUnknownHistory() {
        given().spec(api())
                .when().get(HISTORY, badIds.unknown())
                .then()
                .spec(errorWithoutCode(SC_NOT_FOUND));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actions")
    @DisplayName("R-11: A reservation id that is not a number is refused when")
    @Description("The reply must say that the id is what is wrong.")
    void refusesIdThatIsNotNumber(RecordAction action) {
        send(action.method(), badIds.notANumber()).then()
                .spec(invalidField("id"));
    }

    @Test
    @DisplayName("R-11: A reservation id that is not a number is refused when reading its history")
    @Description("The reply must say that the id is what is wrong.")
    void refusesHistoryIdThatIsNotNumber() {
        given().spec(api())
                .when().get(HISTORY, badIds.notANumber())
                .then()
                .spec(invalidField("id"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badDateFilters")
    @DisplayName("R-12: The list for one date is refused with")
    @Description("The reply must say that the date is what is wrong.")
    void refusesBadDateFilter(FieldValue bad) {
        given().spec(api()).queryParam(bad.field(), bad.value())
                .when().get(RESERVATIONS)
                .then()
                .spec(invalidField(bad.field()));
    }

    @Test
    @DisplayName("R-13: A party with one guest too many for the table is refused")
    @Description("The reply must say that the party is too large, and nothing must be saved.")
    void refusesPartyTooLarge() {
        int tableId = tables.add(table);
        List<Integer> idsBefore = reservations.ids();

        reservations.post(booking.withPartySize(table.seats() + 1).requestFor(tableId)).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "PARTY_TOO_LARGE"));

        assertEquals(idsBefore, reservations.ids(), "The refused reservation must not be saved");
    }

    @Test
    @DisplayName("R-13: A reservation cannot grow to one guest too many for the table")
    @Description("The reply must say that the party is too large, and the reservation must stay "
            + "as it was.")
    void refusesChangeToPartyTooLarge() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        Map<String, Object> before = reservations.fetch(id);

        reservations.put(id, booking.withPartySize(table.seats() + 1).requestFor(tableId)).then()
                .spec(errorWithCode(SC_UNPROCESSABLE_ENTITY, "PARTY_TOO_LARGE"));

        assertEquals(before, reservations.fetch(id), "The reservation must stay as it was");
    }

    @Test
    @DisplayName("R-19: A reservation cannot be cancelled twice")
    @Description("Once cancelled, a reservation is reported as not found.")
    void refusesSecondCancel() {
        int id = reservations.add(tables.add(table), booking);
        reservations.cancel(id);

        reservations.delete(id).then()
                // Checked first, because a wrong success has no body for the next line to read.
                .statusCode(SC_NOT_FOUND)
                .spec(errorWithoutCode(SC_NOT_FOUND));
    }

    @Test
    @DisplayName("R-25: A reservation for a date that has passed is accepted")
    @Description("Plain reservations have no rule against past dates. Booking requests do.")
    void addsReservationInPast() {
        int tableId = tables.add(table);
        Booking past = Booking.read("past-booking.json");

        reservations.post(past.requestFor(tableId)).then()
                .spec(created(RESERVATION_SCHEMA))
                .body("$", past.shownOn(tableId));
    }

    @Test
    @DisplayName("R-26: The history of a reservation survives its cancellation")
    @Description("Makes, changes and cancels a reservation. The history must show all three steps "
            + "in order, with the details before and after each one.")
    void keepsHistoryAfterCancel() {
        int tableId = tables.add(table);
        int newTableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        reservations.change(id, changedBooking.requestFor(newTableId));
        reservations.cancel(id);

        given().spec(api())
                .when().get(HISTORY, id)
                .then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(HISTORY_SCHEMA))
                .body("action", contains("CREATED", "UPDATED", "CANCELLED"))
                .body("after.status", contains("CONFIRMED", "CONFIRMED", "CANCELLED"))
                .body("[0].before", nullValue())
                .body("[0].after", booking.shownOn(tableId))
                .body("[1].before", booking.shownOn(tableId))
                .body("[1].after", changedBooking.shownOn(newTableId))
                .body("[2].before", changedBooking.shownOn(newTableId))
                .body("[2].after", changedBooking.shownOn(newTableId));
    }

    @Test
    @DisplayName("R-28: A cancelled reservation cannot be changed")
    @Description("Cancels a reservation, then tries to change it. It must be reported as not "
            + "found, and the change must not bring the reservation back.")
    void refusesChangeAfterCancel() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        reservations.cancel(id);

        reservations.put(id, changedBooking.requestFor(tableId)).then()
                .spec(errorWithoutCode(SC_NOT_FOUND));

        assertEquals(List.of(), reservations.idsForTable(tableId), "The table must stay free");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    @DisplayName("R-29: A change to a reservation is refused when it contains")
    @Description("A change that makes no sense gets a clear refusal, and the reservation must "
            + "stay as it was.")
    void refusesUnreadableChange(UnreadableBody unreadable) {
        int id = reservations.add(tables.add(table), booking);
        Map<String, Object> before = reservations.fetch(id);

        reservations.put(id, unreadable.body()).then()
                .spec(unreadableRequest());

        assertEquals(before, reservations.fetch(id), "The reservation must stay as it was");
    }

    private Response send(Method method, Object id) {
        RequestSpecification request = given().spec(api());
        // Only a change needs a body. It is valid, so the id is the only thing wrong.
        if (method == Method.PUT) {
            request.contentType(ContentType.JSON).body(booking.requestFor(tables.add(table)));
        }
        return request.when().request(method, RESERVATION, id);
    }
}
