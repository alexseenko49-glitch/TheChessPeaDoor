package com.thechesspeadoor.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * {@code config/thechesspeadoor.json}. Loaded once at start-up; missing keys fall back to defaults
 * and the file is rewritten with all keys.
 */
public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig instance = new ModConfig();

    /** Chess engine thinking time per move (milliseconds). */
    public int engineMoveTimeMs = 2500;
    /** Position of the music drop in the night-3 track (seconds after the track starts). */
    public double kocmocDropSeconds = 46.0;
    /** Duration of the night-3 FRENZY chase (seconds). */
    public int kocmocChaseSeconds = 90;
    /** Minimum delay between dusk and the night event (seconds). */
    public int eventDelayMinSeconds = 10;
    /** Maximum delay between dusk and the night event (seconds). */
    public int eventDelayMaxSeconds = 40;
    /** Master switch for automatic night events (commands still work). */
    public boolean nightEventsEnabled = true;
    /** v3: the chess crystal cores spread the infection (the lethal zone stays). */
    public boolean infectionSpreadEnabled = true;
    /** v3: miners appear in the infected mines around chess crystals. */
    public boolean minerSpawningEnabled = true;
    /** Config format version (2: shorter default event delay). */
    public int configVersion = 0;

    public static ModConfig get() {
        return instance;
    }

    public static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(TheChessPeaDoor.MOD_ID + ".json");
    }

    public static void load() {
        Path p = path();
        ModConfig cfg = null;
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                cfg = GSON.fromJson(r, ModConfig.class);
            } catch (IOException | JsonParseException e) {
                TheChessPeaDoor.LOGGER.warn("Could not read {}, using defaults: {}", p, e.toString());
            }
        }
        if (cfg == null) cfg = new ModConfig();
        cfg.sanitize();
        instance = cfg;
        save();
    }

    public static void save() {
        Path p = path();
        try {
            Files.createDirectories(p.getParent());
            try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, w);
            }
        } catch (IOException e) {
            TheChessPeaDoor.LOGGER.warn("Could not write {}: {}", p, e.toString());
        }
    }

    private void sanitize() {
        if (configVersion < 2) {
            // 1.0.0 defaults (30..90 s) made the events feel like they never happen: migrate to 10..40 s
            if (eventDelayMinSeconds == 30) eventDelayMinSeconds = 10;
            if (eventDelayMaxSeconds == 90) eventDelayMaxSeconds = 40;
            configVersion = 2;
        }
        engineMoveTimeMs = Math.max(50, Math.min(60_000, engineMoveTimeMs));
        if (!(kocmocDropSeconds >= 0.0) || kocmocDropSeconds > 3600.0) kocmocDropSeconds = 46.0;
        kocmocChaseSeconds = Math.max(5, Math.min(3600, kocmocChaseSeconds));
        eventDelayMinSeconds = Math.max(0, Math.min(3600, eventDelayMinSeconds));
        eventDelayMaxSeconds = Math.max(eventDelayMinSeconds, Math.min(3600, eventDelayMaxSeconds));
    }

    /** Ticks between the music start and the FRENZY drop. */
    public int kocmocDropTicks() {
        return (int) Math.round(kocmocDropSeconds * 20.0);
    }
}
