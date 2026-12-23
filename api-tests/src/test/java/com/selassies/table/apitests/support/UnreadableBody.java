package com.selassies.table.apitests.support;

public record UnreadableBody(String scenario, String body) {

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
