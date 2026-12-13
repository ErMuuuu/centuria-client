package dev.freebuff.launcher.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Central Gson access with the exact configuration used everywhere. */
public final class Json {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private Json() {
    }

    /** @return the shared mapper (pretty, no HTML escaping). */
    public static Gson gson() {
        return GSON;
    }

    /** Parses a file into a JsonElement tree. */
    public static JsonElement parseFile(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }

    /** Parses a string into a JsonElement tree. */
    public static JsonElement parse(String text) {
        return JsonParser.parseString(text);
    }

    /** Writes any object/tree as pretty UTF-8 JSON, creating parent dirs. */
    public static void writeFile(Path file, Object value) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(value, writer);
        }
    }

    /** Reads a file into the given type via the shared mapper. */
    public static <T> T readFile(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, type);
        }
    }

    /** Reads a file into the given generic type (e.g. a List&lt;T&gt; token). */
    public static <T> T readFile(Path file, Type type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, type);
        }
    }
}
