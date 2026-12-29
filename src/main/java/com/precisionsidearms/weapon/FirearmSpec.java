package com.precisionsidearms.weapon;

import com.precisionsidearms.registry.ModItems;
import com.precisionsidearms.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

public enum FirearmSpec {
    GLOCK_17(
            "glock_17",
            "Glock 17",
            "9x19mm Parabellum",
            17,
            3,          // ~400 RPM (3 ticks = 150ms)
            6.5f,       // Body damage (HP)
            1.5f,       // Headshot multiplier (9.75 HP)
            0.15f,      // Armor penetration fraction
            0.18f,      // Knockback strength
            1.8f,       // Camera recoil pitch (degrees)
            0.45f,      // Camera recoil yaw jitter
            0.35f,      // ADS spread (degrees)
            1.40f,      // Hipfire spread (degrees)
            32,         // Tactical reload (1.6s)
            42,         // Empty reload (2.1s)
            8,          // Draw/equip ticks (0.4s, snappy)
            0.84f,      // ADS FOV multiplier
            120.0,      // Max ballistic range (blocks)
            0.008,      // Bullet gravity drop per sub-step
            () -> ModItems.AMMO_9X19,
            () -> ModSounds.GLOCK17_FIRE
    ),
    DESERT_EAGLE(
            "desert_eagle",
            "Desert Eagle",
            ".50 Action Express",
            7,
            7,          // ~171-180 RPM heavy semi-auto cadence
            17.0f,      // Body damage (HP)
            2.0f,       // Headshot multiplier (34.0 HP)
            0.55f,      // Heavy armor penetration
            0.85f,      // Heavy knockback
            6.2f,       // Dramatic vertical recoil kick
            1.35f,      // Yaw kick
            0.45f,      // ADS spread
            2.20f,      // Hipfire spread
            44,         // Tactical reload (2.2s)
            56,         // Empty reload (2.8s)
            14,         // Draw/equip ticks (0.7s, noticeably heavier)
            0.80f,      // ADS FOV multiplier
            150.0,      // Max ballistic range
            0.011,      // Heavy magnum drop per sub-step
            () -> ModItems.AMMO_50AE,
            () -> ModSounds.DEAGLE_FIRE
    );

    public final String id;
    public final String displayName;
    public final String caliberName;
    public final int capacity;
    public final int fireIntervalTicks;
    public final float bodyDamage;
    public final float headshotMultiplier;
    public final float armorPenetration;
    public final float knockback;
    public final float recoilPitch;
    public final float recoilYaw;
    public final float adsSpreadDeg;
    public final float hipSpreadDeg;
    public final int tacticalReloadTicks;
    public final int emptyReloadTicks;
    public final int drawTicks;
    public final float adsFovMultiplier;
    public final double maxRange;
    public final double gravityPerStep;
    private final Supplier<Item> ammoSupplier;
    private final Supplier<SoundEvent> fireSoundSupplier;

    FirearmSpec(
            String id, String displayName, String caliberName,
            int capacity, int fireIntervalTicks,
            float bodyDamage, float headshotMultiplier, float armorPenetration, float knockback,
            float recoilPitch, float recoilYaw, float adsSpreadDeg, float hipSpreadDeg,
            int tacticalReloadTicks, int emptyReloadTicks, int drawTicks,
            float adsFovMultiplier, double maxRange, double gravityPerStep,
            Supplier<Item> ammoSupplier, Supplier<SoundEvent> fireSoundSupplier
    ) {
        this.id = id;
        this.displayName = displayName;
        this.caliberName = caliberName;
        this.capacity = capacity;
        this.fireIntervalTicks = fireIntervalTicks;
        this.bodyDamage = bodyDamage;
        this.headshotMultiplier = headshotMultiplier;
        this.armorPenetration = armorPenetration;
        this.knockback = knockback;
        this.recoilPitch = recoilPitch;
        this.recoilYaw = recoilYaw;
        this.adsSpreadDeg = adsSpreadDeg;
        this.hipSpreadDeg = hipSpreadDeg;
        this.tacticalReloadTicks = tacticalReloadTicks;
        this.emptyReloadTicks = emptyReloadTicks;
        this.drawTicks = drawTicks;
        this.adsFovMultiplier = adsFovMultiplier;
        this.maxRange = maxRange;
        this.gravityPerStep = gravityPerStep;
        this.ammoSupplier = ammoSupplier;
        this.fireSoundSupplier = fireSoundSupplier;
    }

    public Item ammoItem() {
        return ammoSupplier.get();
    }

    public SoundEvent fireSound() {
        return fireSoundSupplier.get();
    }

    public boolean isDesertEagle() {
        return this == DESERT_EAGLE;
    }
}
