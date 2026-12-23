package com.selassies.table.apitests.support;

import static com.selassies.table.apitests.support.Location.LOCATION_HEADER;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.apache.http.HttpStatus.SC_BAD_REQUEST;
import static org.apache.http.HttpStatus.SC_CONFLICT;
import static org.apache.http.HttpStatus.SC_CREATED;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import com.selassies.table.apitests.config.ApiConfig;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;

// What every request has in common, and what every reply of one kind has in common.
public final class ApiSpecs {

    private ApiSpecs() {
    }

    public static RequestSpecification api() {
        return new RequestSpecBuilder()
                .setBaseUri(ApiConfig.baseUrl())
                .addFilter(new AllureRestAssured())
                .build();
    }

    // Every create must say where the new record is, and show it in full.
    public static ResponseSpecification created(String schema) {
        return new ResponseSpecBuilder()
                .expectStatusCode(SC_CREATED)
                .expectContentType(ContentType.JSON)
                .expectHeader(LOCATION_HEADER, notNullValue(String.class))
                .expectBody(matchesJsonSchemaInClasspath(schema))
                .build();
    }

    // Only the refusals listed in the test plan carry a code, so any other must not.
    public static ResponseSpecification errorWithoutCode(int status) {
        return error(status)
                .expectBody("$", not(hasKey("code")))
                .build();
    }

    // The reply must blame this field and no other.
    public static ResponseSpecification invalidField(String field) {
        return error(SC_BAD_REQUEST)
                .expectBody("$", not(hasKey("code")))
                .expectBody("fields", allOf(aMapWithSize(1), hasKey(field)))
                .build();
    }

    // Nothing could be read, so there is no field to blame.
    public static ResponseSpecification unreadableRequest() {
        return error(SC_BAD_REQUEST)
                .expectBody("$", not(hasKey("code")))
                .expectBody("fields", anEmptyMap())
                .build();
    }

    public static ResponseSpecification errorWithCode(int status, String code) {
        return error(status)
                .expectBody("code", equalTo(code))
                .build();
    }

    // The only refusal that also suggests other times and tables.
    public static ResponseSpecification tableTaken() {
        return error(SC_CONFLICT)
                .expectBody("code", equalTo("TABLE_TAKEN"))
                .expectBody(matchesJsonSchemaInClasspath("schemas/table-taken-error.json"))
                .build();
    }

    private static ResponseSpecBuilder error(int status) {
        return new ResponseSpecBuilder()
                .expectStatusCode(status)
                .expectContentType(ContentType.JSON)
                .expectBody(matchesJsonSchemaInClasspath("schemas/error.json"))
                .expectBody("status", equalTo(status));
    }
}
