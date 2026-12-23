package com.selassies.table.apitests.support;

public record BadKey(String scenario, String key, String code) {

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
