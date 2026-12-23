package com.selassies.table.apitests.tables;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.errorWithoutCode;
import static com.selassies.table.apitests.tables.TablesApi.TABLES;
import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.withArgs;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_BAD_REQUEST;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_OK;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.support.UnreadableBody;
import io.qameta.allure.Description;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayName("Tables")
class TablesTest {

    private static final String TABLE_SCHEMA = "schemas/table.json";

    private final TablesApi tables = new TablesApi();
    private final Table validTable = TestFiles.read("tables/valid-table.json", Table.class);

    static TableAtLimit[] tablesAtLimits() {
        return TestFiles.read("tables/tables-at-limits.json", TableAtLimit[].class);
    }

    static InvalidTable[] invalidTables() {
        return TestFiles.read("tables/invalid-tables.json", InvalidTable[].class);
    }

    static UnreadableBody[] unreadableBodies() {
        return TestFiles.read("unreadable-bodies.json", UnreadableBody[].class);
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
        Response created = add(validTable);

        created.then()
                .statusCode(SC_CREATED)
                .contentType(ContentType.JSON)
                .header("Location", notNullValue())
                .body(matchesJsonSchemaInClasspath(TABLE_SCHEMA))
                .body("label", equalTo(validTable.label()))
                .body("seats", equalTo(validTable.seats()))
                .body("area", equalTo(validTable.area()));

        int id = created.path("id");
        given().spec(api())
                .when().get(created.header("Location"))
                .then()
                .statusCode(SC_OK)
                .body("id", equalTo(id))
                .body("label", equalTo(validTable.label()))
                .body("seats", equalTo(validTable.seats()))
                .body("area", equalTo(validTable.area()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tablesAtLimits")
    @DisplayName("T-03: A table is accepted with")
    @Description("The smallest and largest values the restaurant allows must still be accepted, "
            + "and must not be changed.")
    void addsTableAtLimit(TableAtLimit atLimit) {
        Table table = atLimit.table();

        add(table).then()
                .statusCode(SC_CREATED)
                .body("label", equalTo(table.label()))
                .body("seats", equalTo(table.seats()))
                .body("area", equalTo(table.area()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTables")
    @DisplayName("T-04: A table is refused with")
    @Description("The reply must say which detail is wrong, and the table must not be saved.")
    void refusesInvalidTable(InvalidTable invalid) {
        List<Integer> idsBefore = tables.ids();

        add(invalid.table()).then()
                .spec(errorWithoutCode(SC_BAD_REQUEST))
                .body("fields", allOf(aMapWithSize(1), hasKey(invalid.badField())));

        assertEquals(idsBefore, tables.ids(), "The refused table must not be saved");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableBodies")
    @DisplayName("T-05: A request is refused when it contains")
    @Description("A request that makes no sense gets a clear refusal, and nothing is saved.")
    void refusesUnreadableBody(UnreadableBody unreadable) {
        List<Integer> idsBefore = tables.ids();

        add(unreadable.body()).then()
                .spec(errorWithoutCode(SC_BAD_REQUEST))
                .body("fields", anEmptyMap());

        assertEquals(idsBefore, tables.ids(), "The refused request must not save a table");
    }

    private Response add(Object body) {
        return given().spec(api()).contentType(ContentType.JSON).body(body)
                .when().post(TABLES);
    }
}
