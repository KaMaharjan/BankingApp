package config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads configuration values from the real environment, falling back to a .env file
 * in the working directory. Real environment variables always take precedence.
 */
public final class EnvConfig {

    private static final Path ENV_FILE = Path.of(".env");
    private static Map<String, String> envFile;

    private EnvConfig() {}

    // returns the value for key, or null if it is unset or blank everywhere
    public static String get(String key) {
        String value = System.getenv(key);
        if (value != null && !value.isBlank())
            return value;
        value = loadEnvFile().get(key);
        return (value == null || value.isBlank()) ? null : value;
    }

    public static String get(String key, String defaultValue) {
        String value = get(key);
        return value != null ? value : defaultValue;
    }

    // Parses KEY=VALUE lines from .env once; a missing file yields no values
    private static synchronized Map<String, String> loadEnvFile() {
        if (envFile != null)
            return envFile;
        Map<String, String> values = new HashMap<>();
        if (Files.isRegularFile(ENV_FILE)) {
            List<String> lines;
            try {
                lines = Files.readAllLines(ENV_FILE, StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to read " + ENV_FILE.toAbsolutePath(), e);
            }
            for (String raw : lines) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#"))
                    continue;
                if (line.startsWith("export "))
                    line = line.substring("export ".length()).strip();
                int eq = line.indexOf('=');
                if (eq <= 0)
                    continue;
                String key = line.substring(0, eq).strip();
                String value = line.substring(eq + 1).strip();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'"))))
                    value = value.substring(1, value.length() - 1);
                values.put(key, value);
            }
        }
        envFile = values;
        return envFile;
    }
}
