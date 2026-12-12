package com.angelrespawn;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Config file: .minecraft/config/angelrespawn.json (created on first launch). */
public class AngelConfig {
    // ---- gameplay (server) ----
    public boolean enabled = true;
    /** Keep inventory on "death". If false, items drop where you fell. */
    public boolean keepInventory = true;
    /** Hardcore worlds use normal death. */
    public boolean disableInHardcore = true;
    /** Holy shockwave on landing: knocks back and highlights nearby hostile mobs. */
    public boolean landingShockwave = true;
    /** Broadcast the vanilla death message in chat. */
    public boolean broadcastDeathMessage = true;
    /** Ticks of fade-to-black before the sky drop (20 ticks = 1 second). */
    public int fadeTicks = 25;
    /** How many blocks above the ground you drop from. */
    public int skyHeight = 64;
    /** Ticks of invulnerability after landing. */
    public int landingHoldTicks = 80;

    // ---- visuals (client) ----
    public boolean cinematicCamera = true;
    public boolean wings = true;
    public boolean hideHud = true;
    public boolean godRays = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static AngelConfig instance = new AngelConfig();

    public static AngelConfig get() {
        return instance;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("angelrespawn.json");
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path)) {
                    AngelConfig loaded = GSON.fromJson(r, AngelConfig.class);
                    if (loaded != null) instance = loaded;
                }
            }
            try (Writer w = Files.newBufferedWriter(path)) { // rewrite so new options appear in old files
                GSON.toJson(instance, w);
            }
        } catch (Exception e) {
            AngelRespawn.LOGGER.warn("Could not read/write angelrespawn.json, using defaults", e);
        }
        instance.fadeTicks = Math.max(10, instance.fadeTicks);
        instance.skyHeight = Math.max(20, Math.min(200, instance.skyHeight));
        instance.landingHoldTicks = Math.max(40, instance.landingHoldTicks);
    }
}
