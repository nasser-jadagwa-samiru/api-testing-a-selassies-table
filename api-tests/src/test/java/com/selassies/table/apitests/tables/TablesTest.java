package com.selassies.table.apitests.tables;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.created;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithCode;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithoutCode;
import static com.selassies.table.apitests.support.ApiSpecs.invalidField;
import static com.selassies.table.apitests.support.ApiSpecs.unreadableRequest;
import static com.selassies.table.apitests.support.Location.follow;
import static com.selassies.table.apitests.tables.TablesApi.TABLE;
import static com.selassies.table.apitests.tables.TablesApi.TABLES;
import static com.selassies.table.apitests.tables.TablesApi.TABLE_SCHEMA;
import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.withArgs;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_CONFLICT;
import static org.apache.http.HttpStatus.SC_NOT_FOUND;
import static org.apache.http.HttpStatus.SC_NO_CONTENT;
import static org.apache.http.HttpStatus.SC_OK;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.selassies.table.apitests.reservations.Booking;
import com.selassies.table.apitests.reservations.ReservationsApi;
import com.selassies.table.apitests.support.BadIds;
import com.selassies.table.apitests.support.RecordAction;
import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.support.UnreadableBody;
import io.qameta.allure.Description;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Tables")
class TablesTest {

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final Table validTable = TestFiles.read("tables/valid-table.json", Table.class);
    private final Table changedTable = TestFiles.read("tables/changed-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final BadIds badIds = TestFiles.read("bad-ids.json", BadIds.class);

    static TableAtLimit[] tablesAtLimits() {
        return TestFiles.read("tables/tables-at-limits.json", TableAtLimit[].class);
    }

    static InvalidTable[] invalidTables() {
        return TestFiles.read("tables/invalid-tables.json", InvalidTable[].class);
    }

    static UnreadableBody[] unreadableBodies() {
        return TestFiles.read("unreadable-bodies.json", UnreadableBody[].class);
    }

    static RecordAction[] actions() {
        return TestFiles.read("actions-on-one-record.json", RecordAction[].class);
    }

    @Test
    @DisplayName("T-01: The list of tables includes a table that was just added")
    @Description("Adds a table, then checks that the list shows it with the right details.")
    void listsTables() {
        int id = tables.add(validTable);

        given().spec(api())
                .when().get(TABLES)
                .then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .rootPath("find { it.id == %d }", withArgs(id))
                .body("label", equalTo(validTable.label()))
                .body("seats", equalTo(validTable.seats()))
                .body("area", equalTo(validTable.area()));
    }

    @Test
    @DisplayName("T-02: A new table is saved and can be looked up")
    @Description("Adds a table and checks the reply. Then follows the address in the reply to "
            + "check that the table was really saved.")
    void addsTable() {
        Response created = tables.post(validTable);

        created.then()
                .spec(created(TABLE_SCHEMA))
                .spec(detailsOf(validTable));

        int id = created.path("id");
        follow(created).then()
                .statusCode(SC_OK)
                .body("id", equalTo(id))
                .spec(detailsOf(validTable));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tablesAtLimits")
    @DisplayName("T-03: A table is accepted with")
    @Description("The smallest and largest values the restaurant allows must still be accepted, "
            + "and must not be changed.")
    void addsTableAtLimit(TableAtLimit atLimit) {
        tables.post(atLimit.table()).then()
                .spec(created(TABLE_SCHEMA))
                .spec(detailsOf(atLimit.table()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTables")
    @DisplayName("T-04: A table is refused with")
    @Description("The reply must say which detail is wrong, and the table must not be saved.")
    void refusesInvalidTable(InvalidTable invalid) {
        List<Integer> idsBefore = tables.ids();

        tables.post(invalid.table()).then()
                .spec(invalidField(invalid.badField()));

        assertEquals(idsBefore, tables.ids(), "The refused table must not be saved");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    @DisplayName("T-05: A request is refused when it contains")
    @Description("A request that makes no sense gets a clear refusal, and nothing is saved.")
    void refusesUnreadableBody(UnreadableBody unreadable) {
        List<Integer> idsBefore = tables.ids();

        tables.post(unreadable.body()).then()
                .spec(unreadableRequest());

        assertEquals(idsBefore, tables.ids(), "The refused request must not save a table");
    }

    @Test
    @DisplayName("T-06: One table can be looked up")
    @Description("Adds a table, then checks that looking it up shows the right details.")
    void fetchesTable() {
        int id = tables.add(validTable);

        tables.get(id).then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(TABLE_SCHEMA))
                .body("id", equalTo(id))
                .spec(detailsOf(validTable));
    }

    @Test
    @DisplayName("T-07: A table can be changed, and the change is saved")
    @Description("Changes every detail of a table and checks the reply. Then looks the table up "
            + "again to check that the change was really saved.")
    void changesTable() {
        int id = tables.add(validTable);

        tables.put(id, changedTable).then()
                .statusCode(SC_OK)
                .contentType(ContentType.JSON)
                .body(matchesJsonSchemaInClasspath(TABLE_SCHEMA))
                .body("id", equalTo(id))
                .spec(detailsOf(changedTable));

        tables.get(id).then()
                .statusCode(SC_OK)
                .spec(detailsOf(changedTable));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTables")
    @DisplayName("T-08: A change to a table is refused with")
    @Description("The reply must say which detail is wrong, and the table must stay as it was.")
    void refusesInvalidChange(InvalidTable invalid) {
        int id = tables.add(validTable);
        Map<String, Object> before = tables.fetch(id);

        tables.put(id, invalid.table()).then()
                .spec(invalidField(invalid.badField()));

        assertEquals(before, tables.fetch(id), "The table must stay as it was");
    }

    @Test
    @DisplayName("T-09: A table with no bookings can be removed")
    @Description("Removes a table, then checks that it can no longer be found.")
    void removesTable() {
        int id = tables.add(validTable);

        tables.delete(id).then()
                .statusCode(SC_NO_CONTENT)
                .body(emptyString());

        tables.get(id).then().statusCode(SC_NOT_FOUND);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actions")
    @DisplayName("T-10: A table that does not exist is reported as not found when")
    @Description("Nobody can look up, change or remove a table that the restaurant does not have.")
    void reportsUnknownTable(RecordAction action) {
        send(action.method(), badIds.unknown()).then()
                // Checked first, because a wrong success has no body for the next line to read.
                .statusCode(SC_NOT_FOUND)
                .spec(errorWithoutCode(SC_NOT_FOUND));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actions")
    @DisplayName("T-11: A table id that is not a number is refused when")
    @Description("The reply must say that the id is what is wrong.")
    void refusesIdThatIsNotNumber(RecordAction action) {
        send(action.method(), badIds.notANumber()).then()
                .spec(invalidField("id"));
    }

    @Test
    @DisplayName("T-12: A table with an upcoming booking cannot be removed")
    @Description("A guest is expecting this table. The removal must be refused, and both the "
            + "table and the booking must stay as they were.")
    void refusesToRemoveBookedTable() {
        int id = tables.add(validTable);
        int bookingId = reservations.add(id, booking);
        Map<String, Object> tableBefore = tables.fetch(id);
        Map<String, Object> bookingBefore = reservations.fetch(bookingId);

        tables.delete(id).then()
                // Checked first, because a wrong success has no body for the next line to read.
                .statusCode(SC_CONFLICT)
                .spec(errorWithCode(SC_CONFLICT, "TABLE_HAS_BOOKINGS"));

        assertEquals(tableBefore, tables.fetch(id), "The table must stay as it was");
        assertEquals(bookingBefore, reservations.fetch(bookingId),
                "The booking must stay as it was");
    }

    @Test
    @DisplayName("T-13: A table cannot be made too small for a party that has booked it")
    @Description("Tries to leave one seat too few for an upcoming booking. The change must be "
            + "refused, and the table must stay as it was.")
    void refusesFewerSeatsThanBookedParty() {
        int id = tables.add(validTable);
        reservations.add(id, booking);
        Map<String, Object> before = tables.fetch(id);

        tables.put(id, validTable.withSeats(booking.partySize() - 1)).then()
                .spec(errorWithCode(SC_CONFLICT, "SEATS_BELOW_BOOKED_PARTY"));

        assertEquals(before, tables.fetch(id), "The table must stay as it was");
    }

    @Test
    @DisplayName("T-14: A table can be made just big enough for the party that has booked it")
    @Description("Leaves exactly enough seats for an upcoming booking. The change must be saved.")
    void allowsExactlyEnoughSeats() {
        int id = tables.add(validTable);
        reservations.add(id, booking);
        Table justBigEnough = validTable.withSeats(booking.partySize());

        tables.put(id, justBigEnough).then()
                .statusCode(SC_OK)
                .spec(detailsOf(justBigEnough));

        tables.get(id).then()
                .statusCode(SC_OK)
                .spec(detailsOf(justBigEnough));
    }

    @Test
    @DisplayName("T-15: A table can be removed once its booking is cancelled")
    @Description("A cancelled booking must not hold on to a table for ever.")
    void removesTableAfterBookingIsCancelled() {
        int id = tables.add(validTable);
        int bookingId = reservations.add(id, booking);
        reservations.cancel(bookingId);

        tables.delete(id).then().statusCode(SC_NO_CONTENT);

        tables.get(id).then().statusCode(SC_NOT_FOUND);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    @DisplayName("T-16: A change to a table is refused when it contains")
    @Description("A change that makes no sense gets a clear refusal, and the table must stay as "
            + "it was.")
    void refusesUnreadableChange(UnreadableBody unreadable) {
        int id = tables.add(validTable);
        Map<String, Object> before = tables.fetch(id);

        tables.put(id, unreadable.body()).then()
                .spec(unreadableRequest());

        assertEquals(before, tables.fetch(id), "The table must stay as it was");
    }

    @Test
    @DisplayName("T-17: A table can be removed once its only booking is in the past")
    @Description("The party has been and gone, so the booking must not hold on to the table.")
    void removesTableAfterBookingHasPassed() {
        int id = tables.add(validTable);
        reservations.add(id, Booking.read("past-booking.json"));

        tables.delete(id).then().statusCode(SC_NO_CONTENT);

        tables.get(id).then().statusCode(SC_NOT_FOUND);
    }

    private Response send(Method method, Object id) {
        RequestSpecification request = given().spec(api());
        // Only a change needs a body. It is valid, so the id is the only thing wrong.
        if (method == Method.PUT) {
            request.contentType(ContentType.JSON).body(validTable);
        }
        return request.when().request(method, TABLE, id);
    }

    private static ResponseSpecification detailsOf(Table table) {
        return new ResponseSpecBuilder()
                .expectBody("label", equalTo(table.label()))
                .expectBody("seats", equalTo(table.seats()))
                .expectBody("area", equalTo(table.area()))
                .build();
    }
}
