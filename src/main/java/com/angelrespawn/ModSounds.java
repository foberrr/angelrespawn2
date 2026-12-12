package com.angelrespawn;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
    public static final SoundEvent DEATH_ASCEND = register("death_ascend");
    public static final SoundEvent CHOIR_DESCENT = register("choir_descent");
    public static final SoundEvent HARP_GLISS = register("harp_gliss");
    public static final SoundEvent WING_FLAP = register("wing_flap");
    public static final SoundEvent HOLY_IMPACT = register("holy_impact");

    private ModSounds() {
    }

    private static SoundEvent register(String name) {
        Identifier id = Identifier.of(AngelRespawn.MOD_ID, name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    /** Touching this class registers the sounds. */
    public static void init() {
    }
}
