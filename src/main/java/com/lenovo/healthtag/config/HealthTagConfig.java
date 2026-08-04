package com.lenovo.healthtag.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Health Tag configuration. Stored as JSON in config/healthtag.json.
 * Loaded lazily via {@link #get()}.
 */
public class HealthTagConfig {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Maximum distance (in blocks) at which health tags are shown. */
    public int maxDistance = 32;

    private static HealthTagConfig INSTANCE;

    public static HealthTagConfig get() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    private static HealthTagConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("healthtag.json");
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                HealthTagConfig cfg = GSON.fromJson(reader, HealthTagConfig.class);
                if (cfg != null) {
                    INSTANCE = cfg;
                    return cfg;
                }
            } catch (IOException | JsonSyntaxException e) {
                // fall through to default below
            }
        }
        INSTANCE = new HealthTagConfig();
        INSTANCE.save();
        return INSTANCE;
    }

    public void save() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("healthtag.json");
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            // ignore — config is best-effort
        }
    }
}
