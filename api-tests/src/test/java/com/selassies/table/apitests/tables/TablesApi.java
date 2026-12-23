package com.selassies.table.apitests.tables;

import static com.selassies.table.apitests.support.ApiSpecs.api;
import static io.restassured.RestAssured.given;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.apache.http.HttpStatus.SC_OK;

import java.util.List;
import java.util.Map;

import io.restassured.http.ContentType;

// Steps that set up a test or look at what is stored. A failure here stops the test at once.
public final class TablesApi {

    public static final String TABLES = "/api/tables";
    public static final String TABLE = TABLES + "/{id}";

    public int add(Table table) {
        return given().spec(api()).contentType(ContentType.JSON).body(table)
                .when().post(TABLES)
                .then().statusCode(SC_CREATED)
                .extract().path("id");
    }

    public Map<String, Object> fetch(int id) {
        return given().spec(api())
                .when().get(TABLE, id)
                .then().statusCode(SC_OK)
                .extract().path("$");
    }

    public List<Integer> ids() {
        return given().spec(api())
                .when().get(TABLES)
                .then().statusCode(SC_OK)
                .extract().path("id");
    }
}
