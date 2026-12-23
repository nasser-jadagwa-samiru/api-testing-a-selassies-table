package com.selassies.table.apitests.reservations;

import static com.selassies.table.apitests.reservations.ReservationsApi.RESERVATION;
import static com.selassies.table.apitests.reservations.ReservationsApi.RESERVATIONS;
import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.tableTaken;
import static com.selassies.table.apitests.support.RetryKeys.KEY_HEADER;
import static com.selassies.table.apitests.support.RetryKeys.newKey;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_OK;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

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

@DisplayName("Reservations: one table, one party at a time")
class ReservationClashTest {

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final Table table = TestFiles.read("tables/valid-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final Booking otherDiner = Booking.read("other-diner-same-time.json");
    private final Booking laterBooking = Booking.read("later-booking.json");

    static OtherStart[] overlappingStarts() {
        return TestFiles.read("reservations/overlapping-starts.json", OtherStart[].class);
    }

    static OtherStart[] backToBackStarts() {
        return TestFiles.read("reservations/back-to-back-starts.json", OtherStart[].class);
    }

    @Test
    @DisplayName("R-14: A table that is already taken cannot be reserved by another diner")
    @Description("Two diners ask for the same table at the same time. The second must be refused "
            + "and offered alternatives. The first reservation must not change, and must be the "
            + "only one for the table.")
    void refusesTakenTable() {
        int tableId = tables.add(table);
        int firstId = add(tableId, booking).then()
                .statusCode(SC_CREATED)
                .extract().path("id");
        Map<String, Object> firstBefore = reservations.fetch(firstId);

        add(tableId, otherDiner).then()
                .statusCode(SC_CREATED)
                .body("alternatives.sameTable", not(empty()))
                .body("alternatives.sameTime.tableId", not(hasItem(tableId)));

        assertEquals(firstBefore, reservations.fetch(firstId),
                "The first reservation must stay as it was");
        assertEquals(List.of(firstId), reservations.idsForTable(tableId),
                "The first reservation must be the only one for the table");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("overlappingStarts")
    @DisplayName("R-15: A reservation is refused when it starts")
    @Description("A party keeps its table for two hours. One minute of overlap is too much.")
    void refusesOverlap(OtherStart other) {
        int tableId = tables.add(table);
        int firstId = reservations.add(tableId, booking);

        add(tableId, otherDiner.startingLater(other.minutesLater())).then()
                .spec(tableTaken());

        assertEquals(List.of(firstId), reservations.idsForTable(tableId),
                "The first reservation must be the only one for the table");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("backToBackStarts")
    @DisplayName("R-16: A reservation is accepted when it starts")
    @Description("One party may sit down the moment another party's two hours end.")
    void acceptsBackToBack(OtherStart other) {
        int tableId = tables.add(table);
        reservations.add(tableId, booking);
        Booking backToBack = otherDiner.startingLater(other.minutesLater());

        add(tableId, backToBack).then()
                .statusCode(SC_CREATED)
                .body("$", backToBack.shownOn(tableId));
    }

    @Test
    @DisplayName("R-17: A reservation cannot be moved onto a time that is taken")
    @Description("Two parties have the same table at different times. Moving the second onto the "
            + "first must be refused, and the second must stay where it was.")
    void refusesMoveOntoTakenTime() {
        int tableId = tables.add(table);
        reservations.add(tableId, booking);
        int movedId = reservations.add(tableId, laterBooking);
        Map<String, Object> before = reservations.fetch(movedId);

        given().spec(api()).contentType(ContentType.JSON).body(otherDiner.requestFor(tableId))
                .when().put(RESERVATION, movedId)
                .then()
                .spec(tableTaken());

        assertEquals(before, reservations.fetch(movedId), "The reservation must stay as it was");
    }

    @Test
    @DisplayName("R-18: A table is free again once its reservation is cancelled")
    @Description("Cancels a reservation, then gives the same table and time to another diner.")
    void acceptsTableFreedByCancel() {
        int tableId = tables.add(table);
        reservations.cancel(reservations.add(tableId, booking));

        add(tableId, otherDiner).then()
                .statusCode(SC_CREATED)
                .body("$", otherDiner.shownOn(tableId));
    }

    @Test
    @DisplayName("R-27: A reservation does not clash with itself")
    @Description("One guest drops out, and the table and time stay the same. The change must be "
            + "saved, not refused because the diner's own reservation holds the table.")
    void acceptsChangeInPlace() {
        int tableId = tables.add(table);
        int id = reservations.add(tableId, booking);
        Booking smallerParty = booking.withPartySize(booking.partySize() - 1);

        given().spec(api()).contentType(ContentType.JSON).body(smallerParty.requestFor(tableId))
                .when().put(RESERVATION, id)
                .then()
                .statusCode(SC_OK)
                .body("$", smallerParty.shownOn(tableId));

        given().spec(api())
                .when().get(RESERVATION, id)
                .then()
                .statusCode(SC_OK)
                .body("$", smallerParty.shownOn(tableId));
    }

    // Every request has its own key, so the API cannot mistake one diner for another's retry.
    private Response add(int tableId, Booking wanted) {
        return given().spec(api()).contentType(ContentType.JSON).header(KEY_HEADER, newKey())
                .body(wanted.requestFor(tableId))
                .when().post(RESERVATIONS);
    }
}
