package com.selassies.table.apitests.tables;

import java.util.Map;

// The table is a map, not a Table, so that a field can be left out completely.
record InvalidTable(String scenario, Map<String, Object> table, String badField) {

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
