package com.selassies.table.apitests.support;

import java.util.HashMap;
import java.util.Map;

// One value to try in one field of a request that is otherwise valid. No value means the field
// is left out.
public record FieldValue(String scenario, String field, Object value) {

    public Map<String, Object> applyTo(Map<String, Object> validRequest) {
        Map<String, Object> request = new HashMap<>(validRequest);
        if (value == null) {
            request.remove(field);
        } else {
            request.put(field, value);
        }
        return request;
    }

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
