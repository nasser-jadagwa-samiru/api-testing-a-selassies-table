package com.selassies.table.apitests.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import com.fasterxml.jackson.databind.ObjectMapper;

// Reads the JSON files under testdata/, so that no test holds its own values.
public final class TestFiles {

    private static final String FOLDER = "/testdata/";
    private static final ObjectMapper JSON = new ObjectMapper();

    private TestFiles() {
    }

    public static <T> T read(String name, Class<T> type) {
        try (InputStream file = TestFiles.class.getResourceAsStream(FOLDER + name)) {
            if (file == null) {
                throw new IllegalStateException(FOLDER + name + " is not on the classpath");
            }
            return JSON.readValue(file, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + FOLDER + name, e);
        }
    }
}
