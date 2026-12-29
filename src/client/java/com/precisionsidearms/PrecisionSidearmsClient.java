package com.precisionsidearms;

import com.mojang.blaze3d.platform.InputConstants;
import com.precisionsidearms.network.ModNetworking.AimStatePayload;
import com.precisionsidearms.network.ModNetworking.FireWeaponPayload;
import com.precisionsidearms.network.ModNetworking.ReloadWeaponPayload;
import com.precisionsidearms.network.ModNetworking.ShotEffectPayload;
import com.precisionsidearms.registry.ModDataComponents.FirearmState;
import com.precisionsidearms.registry.ModSounds;
import com.precisionsidearms.render.AmmoHudRenderer;
import com.precisionsidearms.render.PistolSpecialRenderer;
import com.precisionsidearms.render.WeaponAnimationController;
import com.precisionsidearms.weapon.FirearmSpec;
import com.precisionsidearms.weapon.PistolItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class PrecisionSidearmsClient implements ClientModInitializer {
    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(PrecisionSidearmsMod.id("controls"));
    private static KeyMapping reloadKey;
    private static boolean wasFireDown = false;
    private static boolean lastSentAim = false;

    @Override
    public void onInitializeClient() {
        // 1. Register Reload Key (R)
        reloadKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.precision_sidearms.reload",
                InputConstants.KEY_R,
                KEY_CATEGORY
        ));

        // 2. Register Custom Articulated 3D Pistol SpecialModelRenderer
        SpecialModelRenderers.ID_MAPPER.put(
                PrecisionSidearmsMod.id("pistol"),
                PistolSpecialRenderer.Unbaked.MAP_CODEC
        );

        // 3. Register Minimal Bottom-Right Tactical Ammo HUD
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                AmmoHudRenderer.HUD_ID,
                AmmoHudRenderer::extract
        );

        // 4. Register S2C Ballistic Visual Effects Receiver (tracers, sparks, smoke, shell casings)
        ClientPlayNetworking.registerGlobalReceiver(ShotEffectPayload.TYPE, (payload, context) ->
                context.client().execute(() -> spawnShotEffects(context.client(), payload)));

        // 5. Client Tick: Semi-Auto Trigger Input, ADS State, Reload Key & Animation Tick
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private static boolean isScreenOpen(Minecraft mc) {
        try {
            Method m = Minecraft.class.getMethod("getScreen");
            return m.invoke(mc) != null;
        } catch (Exception ignored) {
        }
        try {
            Field f = Minecraft.class.getDeclaredField("screen");
            f.setAccessible(true);
            return f.get(mc) != null;
        } catch (Exception ignored) {
        }
        return false;
    }

    private void onClientTick(Minecraft mc) {
        WeaponAnimationController.INSTANCE.tick(mc);

        if (mc.player == null || isScreenOpen(mc)) {
            wasFireDown = false;
            return;
        }

        ItemStack main = mc.player.getMainHandItem();
        if (!(main.getItem() instanceof PistolItem pistol)) {
            if (lastSentAim) {
                lastSentAim = false;
                WeaponAnimationController.INSTANCE.setAiming(false);
                ClientPlayNetworking.send(new AimStatePayload(false));
            }
            wasFireDown = false;
            return;
        }

        // Right-click ADS toggle/hold
        boolean aimingNow = mc.options.keyUse.isDown();
        WeaponAnimationController.INSTANCE.setAiming(aimingNow);
        if (aimingNow != lastSentAim) {
            lastSentAim = aimingNow;
            ClientPlayNetworking.send(new AimStatePayload(aimingNow));
        }

        // Semi-auto Left-click trigger (rising-edge detection so each shot requires crisp pull)
        boolean fireDown = mc.options.keyAttack.isDown();
        if (fireDown && !wasFireDown) {
            FirearmSpec spec = pistol.getSpec();
            FirearmState state = PistolItem.getState(main, spec);
            if (!state.isReloading() && state.ammo() > 0 && !state.slideLocked()) {
                WeaponAnimationController.INSTANCE.onLocalShotFired(spec);
            }
            ClientPlayNetworking.send(new FireWeaponPayload(aimingNow));
        }
        wasFireDown = fireDown;

        // R Key Reload
        while (reloadKey.consumeClick()) {
            ClientPlayNetworking.send(new ReloadWeaponPayload());
        }
    }

    private static void spawnShotEffects(Minecraft mc, ShotEffectPayload payload) {
        ClientLevel level = mc.level;
        if (level == null) return;
        RandomSource rng = level.getRandom();

        Vec3 start = payload.muzzlePos();
        Vec3 end = payload.impactPos();
        Vec3 delta = end.subtract(start);
        double dist = delta.length();
        Vec3 dir = dist > 1e-4 ? delta.scale(1.0 / dist) : new Vec3(0, 0, -1);

        // 1. High-velocity luminous bullet tracer streak
        int steps = Math.min(48, Math.max(4, (int) (dist * 1.4)));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 p = start.add(delta.scale(t));
            level.addParticle(
                    payload.isDeagle() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT,
                    p.x, p.y, p.z,
                    dir.x * 0.05, dir.y * 0.05, dir.z * 0.05
            );
        }

        // 2. Subtle barrel smoke wisps at muzzle
        for (int i = 0; i < (payload.isDeagle() ? 6 : 3); i++) {
            level.addParticle(
                    ParticleTypes.SMOKE,
                    start.x, start.y, start.z,
                    dir.x * 0.04 + (rng.nextDouble() - 0.5) * 0.03,
                    0.02 + rng.nextDouble() * 0.02,
                    dir.z * 0.04 + (rng.nextDouble() - 0.5) * 0.03
            );
        }

        // 3. Ejecting spinning brass shell casing arc to the right of the ejection port
        Vec3 right = dir.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 ejectPos = start.subtract(dir.scale(0.28)).add(right.scale(0.08));
        level.addParticle(
                ParticleTypes.WAX_ON,
                ejectPos.x, ejectPos.y, ejectPos.z,
                right.x * 0.22 + (rng.nextDouble() - 0.5) * 0.04,
                0.15 + rng.nextDouble() * 0.05,
                right.z * 0.22 + (rng.nextDouble() - 0.5) * 0.04
        );

        // Subtle delayed brass shell drop clink for local shooter
        Entity shooter = level.getEntity(payload.shooterId());
        if (shooter != null) {
            level.playLocalSound(
                    shooter.getX(), shooter.getY(), shooter.getZ(),
                    ModSounds.SHELL_DROP, SoundSource.PLAYERS, 0.35f,
                    payload.isDeagle() ? 0.85f : 1.12f, false
            );
        }

        // 4. Block-hit impact sparks / headshot burst
        if (payload.hitBlock()) {
            Vec3 n = payload.impactNormal();
            for (int i = 0; i < (payload.isDeagle() ? 10 : 5); i++) {
                level.addParticle(
                        ParticleTypes.LAVA,
                        end.x + n.x * 0.03, end.y + n.y * 0.03, end.z + n.z * 0.03,
                        n.x * 0.14 + (rng.nextDouble() - 0.5) * 0.12,
                        n.y * 0.14 + 0.06,
                        n.z * 0.14 + (rng.nextDouble() - 0.5) * 0.12
                );
            }
        } else if (payload.headshot()) {
            for (int i = 0; i < 8; i++) {
                level.addParticle(
                        ParticleTypes.ENCHANTED_HIT,
                        end.x, end.y, end.z,
                        (rng.nextDouble() - 0.5) * 0.2,
                        0.12,
                        (rng.nextDouble() - 0.5) * 0.2
                );
            }
        }
    }
}
