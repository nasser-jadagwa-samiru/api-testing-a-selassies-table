package com.selassies.table.apitests.support;

import io.restassured.http.Method;

public record RecordAction(String scenario, Method method) {

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
