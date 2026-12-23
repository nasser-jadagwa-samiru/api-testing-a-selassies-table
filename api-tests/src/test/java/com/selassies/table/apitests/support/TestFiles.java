package com.selassies.table.apitests.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

// Reads the JSON files under testdata/, so that no test holds its own values.
public final class TestFiles {

    private static final String FOLDER = "/testdata/";
    private static final ObjectMapper mapper = new ObjectMapper();

    private TestFiles() {
    }

    public static <T> T read(String name, Class<T> type) {
        try (InputStream file = TestFiles.class.getResourceAsStream(FOLDER + name)) {
            if (file == null) {
                throw new IllegalStateException(FOLDER + name + " is not on the classpath");
            }
            return mapper.readValue(file, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + FOLDER + name, e);
        }
    }
}
