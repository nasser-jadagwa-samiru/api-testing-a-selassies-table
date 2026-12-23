package com.selassies.table.apitests.tables;

record TableAtLimit(String scenario, Table table) {

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
