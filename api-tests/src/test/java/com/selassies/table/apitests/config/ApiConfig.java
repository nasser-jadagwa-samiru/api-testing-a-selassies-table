package com.selassies.table.apitests.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

// Where the API under test is. The environment variable wins, so the same suite can run against
// a local API, a container or a pipeline without a code change.
public final class ApiConfig {

    private static final String BASE_URL_VARIABLE = "API_BASE_URL";
    private static final String BASE_URL_PROPERTY = "api.base-url";
    private static final String CONFIG_FILE = "/config.properties";

    private ApiConfig() {
    }

    public static String baseUrl() {
        String override = System.getenv(BASE_URL_VARIABLE);
        // Pipelines often pass an unset variable as an empty string.
        if (override != null && !override.isBlank()) {
            return override;
        }
        return requiredProperty(BASE_URL_PROPERTY);
    }

    private static String requiredProperty(String name) {
        String value = readConfigFile().getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is not set in " + CONFIG_FILE);
        }
        return value;
    }

    private static Properties readConfigFile() {
        try (InputStream file = ApiConfig.class.getResourceAsStream(CONFIG_FILE)) {
            if (file == null) {
                throw new IllegalStateException(CONFIG_FILE + " is not on the classpath");
            }
            Properties properties = new Properties();
            properties.load(file);
            return properties;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + CONFIG_FILE, e);
        }
    }
}
