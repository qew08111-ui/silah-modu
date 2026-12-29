package com.precisionsidearms.registry;

import com.precisionsidearms.PrecisionSidearmsMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
    public static final SoundEvent GLOCK17_FIRE = registerSound("glock17_fire");
    public static final SoundEvent DEAGLE_FIRE = registerSound("deagle_fire");
    public static final SoundEvent SLIDE_RACK = registerSound("slide_rack");
    public static final SoundEvent SLIDE_LOCK = registerSound("slide_lock");
    public static final SoundEvent MAG_OUT = registerSound("mag_out");
    public static final SoundEvent MAG_IN = registerSound("mag_in");
    public static final SoundEvent DRY_FIRE = registerSound("dry_fire");
    public static final SoundEvent SHELL_DROP = registerSound("shell_drop");

    private static SoundEvent registerSound(String name) {
        Identifier id = PrecisionSidearmsMod.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {
        // Class-load triggers static sound event registration.
    }
}
