package fr.lapapeterie.worldguard.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.lapapeterie.worldguard.LaPapeterieWorldGuard;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Lecture / écriture JSON (UTF-8, écriture via fichier temporaire). */
public final class Json {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private Json() {}

    public static <T> T read(Path file, Type type) {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, type);
        } catch (Exception e) {
            LaPapeterieWorldGuard.LOGGER.error("Lecture impossible de {}", file, e);
            return null;
        }
    }

    public static void write(Path file, Object value) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(value, w);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            LaPapeterieWorldGuard.LOGGER.error("Écriture impossible de {}", file, e);
        }
    }
}
