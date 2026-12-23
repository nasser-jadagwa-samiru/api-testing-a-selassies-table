package com.selassies.table.apitests.tables;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static com.selassies.table.apitests.support.ApiSpecs.created;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_OK;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.List;
import java.util.Map;

public final class TablesApi {

    public static final String TABLES = "/api/tables";
    public static final String TABLE = TABLES + "/{id}";
    public static final String TABLE_SCHEMA = "schemas/table.json";

    // These set up a test or look at what is stored. A failure stops the test at once.

    public int add(Table table) {
        return post(table).then().spec(created(TABLE_SCHEMA))
                .extract().path("id");
    }

    public Map<String, Object> fetch(int id) {
        return get(id).then().statusCode(SC_OK)
                .extract().path("$");
    }

    public List<Integer> ids() {
        return given().spec(api())
                .when().get(TABLES)
                .then().statusCode(SC_OK)
                .extract().path("id");
    }

    // Named after HTTP verbs, these send a request and check nothing, so a test can expect a
    // success or a refusal.

    public Response post(Object body) {
        return given().spec(api()).contentType(ContentType.JSON).body(body)
                .when().post(TABLES);
    }

    public Response get(int id) {
        return given().spec(api())
                .when().get(TABLE, id);
    }

    public Response put(int id, Object body) {
        return given().spec(api()).contentType(ContentType.JSON).body(body)
                .when().put(TABLE, id);
    }

    public Response delete(int id) {
        return given().spec(api())
                .when().delete(TABLE, id);
    }
}
