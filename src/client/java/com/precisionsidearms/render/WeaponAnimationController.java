package com.precisionsidearms.render;

import com.precisionsidearms.registry.ModDataComponents.FirearmState;
import com.precisionsidearms.weapon.FirearmSpec;
import com.precisionsidearms.weapon.PistolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * High-framerate procedural + keyframed animation controller driving:
 * - Breathing sway, walk bob, sprint tilt
 * - Holster draw/equip weight (fast Glock 17 vs heavy Desert Eagle)
 * - Smooth ADS sight alignment & FOV zoom
 * - Firing recoil kick, slide blowback, slide lock on empty, Deagle hammer cycle, muzzle flash
 * - Multi-phase tactical vs empty reload keyframes
 */
public final class WeaponAnimationController {
    public static final WeaponAnimationController INSTANCE = new WeaponAnimationController();

    private boolean aiming = false;
    private float adsProgress = 0.0f;
    private float prevAdsProgress = 0.0f;

    private float sprintProgress = 0.0f;
    private float prevSprintProgress = 0.0f;

    private float recoilKick = 0.0f;
    private float prevRecoilKick = 0.0f;

    private float slideTravel = 0.0f;
    private float prevSlideTravel = 0.0f;

    private float triggerPull = 0.0f;
    private float prevTriggerPull = 0.0f;

    private float hammerCock = 1.0f; // 1.0 = cocked back, 0.0 = struck forward
    private float prevHammerCock = 1.0f;

    private float muzzleFlashAlpha = 0.0f;
    private float drawProgress = 1.0f;
    private float prevDrawProgress = 1.0f;
    private int lastHeldSlot = -1;

    private float walkCycle = 0.0f;
    private float prevWalkCycle = 0.0f;

    public void setAiming(boolean aiming) {
        this.aiming = aiming;
    }

    public boolean isAiming() {
        return aiming;
    }

    public void onLocalShotFired(FirearmSpec spec) {
        recoilKick = 1.0f;
        slideTravel = 1.0f;
        triggerPull = 1.0f;
        hammerCock = 0.0f;
        muzzleFlashAlpha = 1.0f;

        // Apply crisp camera recoil kick to local player view
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            float adsFactor = Mth.lerp(adsProgress, 1.0f, 0.65f);
            float yawJitter = (player.getRandom().nextFloat() - 0.5f) * 2.0f * spec.recoilYaw * adsFactor;
            player.setXRot(player.getXRot() - spec.recoilPitch * adsFactor);
            player.setYRot(player.getYRot() + yawJitter);
        }
    }

    public void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) return;

        prevAdsProgress = adsProgress;
        prevSprintProgress = sprintProgress;
        prevRecoilKick = recoilKick;
        prevSlideTravel = slideTravel;
        prevTriggerPull = triggerPull;
        prevHammerCock = hammerCock;
        prevDrawProgress = drawProgress;
        prevWalkCycle = walkCycle;

        ItemStack main = player.getMainHandItem();
        if (!(main.getItem() instanceof PistolItem pistol)) {
            aiming = false;
            adsProgress = 0.0f;
            lastHeldSlot = player.getInventory().getSelectedSlot();
            return;
        }

        FirearmSpec spec = pistol.getSpec();
        FirearmState state = PistolItem.getState(main, spec);

        // Detect hotbar switch -> trigger realistic holster draw animation
        int slot = player.getInventory().getSelectedSlot();
        if (slot != lastHeldSlot) {
            lastHeldSlot = slot;
            drawProgress = 0.0f;
            prevDrawProgress = 0.0f;
            aiming = false;
        }
        drawProgress = Math.min(1.0f, drawProgress + (1.0f / spec.drawTicks));

        // ADS interpolation (disabled while sprinting or reloading)
        boolean canAim = aiming && !state.isReloading() && !player.isSprinting();
        float adsSpeed = spec.isDesertEagle() ? 0.20f : 0.30f;
        adsProgress = Mth.clamp(adsProgress + (canAim ? adsSpeed : -adsSpeed), 0.0f, 1.0f);

        // Sprint tilt interpolation
        boolean sprinting = player.isSprinting() && !canAim && !state.isReloading();
        sprintProgress = Mth.clamp(sprintProgress + (sprinting ? 0.18f : -0.18f), 0.0f, 1.0f);

        // Walking bob accumulator
        double horizSpeed = player.getDeltaMovement().horizontalDistance();
        if (player.onGround() && horizSpeed > 0.01) {
            walkCycle += (float) (horizSpeed * 2.6);
        }

        // Spring recovery for recoil, slide blowback, trigger, hammer, muzzle flash
        float recoilRecovery = spec.isDesertEagle() ? 0.72f : 0.62f;
        recoilKick *= recoilRecovery;
        if (recoilKick < 0.005f) recoilKick = 0.0f;

        if (state.slideLocked()) {
            slideTravel = Mth.lerp(0.45f, slideTravel, 1.0f);
        } else {
            slideTravel *= 0.45f;
            if (slideTravel < 0.005f) slideTravel = 0.0f;
        }

        triggerPull *= 0.55f;
        hammerCock = Mth.lerp(0.35f, hammerCock, 1.0f);
        muzzleFlashAlpha *= 0.28f;
        if (muzzleFlashAlpha < 0.04f) muzzleFlashAlpha = 0.0f;
    }

    public float getAdsProgress(float partialTick) {
        return Mth.lerp(partialTick, prevAdsProgress, adsProgress);
    }

    public float getSprintProgress(float partialTick) {
        return Mth.lerp(partialTick, prevSprintProgress, sprintProgress);
    }

    public float getRecoilKick(float partialTick) {
        return Mth.lerp(partialTick, prevRecoilKick, recoilKick);
    }

    public float getSlideTravel(float partialTick, FirearmState state) {
        if (state.slideLocked()) {
            return 1.0f;
        }
        return Mth.lerp(partialTick, prevSlideTravel, slideTravel);
    }

    public float getTriggerPull(float partialTick) {
        return Mth.lerp(partialTick, prevTriggerPull, triggerPull);
    }

    public float getHammerAngle(float partialTick) {
        float cock = Mth.lerp(partialTick, prevHammerCock, hammerCock);
        return Mth.lerp(cock, 0.0f, -48.0f);
    }

    public float getDrawProgress(float partialTick) {
        float t = Mth.lerp(partialTick, prevDrawProgress, drawProgress);
        return 1.0f - (float) Math.pow(1.0f - t, 3.0); // Smooth cubic ease-out
    }

    public float getWalkCycle(float partialTick) {
        return Mth.lerp(partialTick, prevWalkCycle, walkCycle);
    }

    public float getMuzzleFlashAlpha() {
        return muzzleFlashAlpha;
    }

    public float getFovMultiplier(float partialTick, FirearmSpec spec) {
        float ads = getAdsProgress(partialTick);
        return Mth.lerp(ads, 1.0f, spec.adsFovMultiplier);
    }

    /**
     * Computes multi-phase keyframed magazine drop/insert offset during reload.
     * Returns [dropY, forwardZ, gunTiltRollDeg, gunPitchDeg, slideRackOffset].
     */
    public float[] getReloadPose(FirearmState state, float partialTick) {
        if (!state.isReloading()) {
            return new float[]{0f, 0f, 0f, 0f, 0f};
        }
        float p = state.reloadProgress(partialTick);
        float gunRoll;
        float gunPitch;
        float magDropY = 0f;
        float slideRack = 0f;

        if (p < 0.18f) {
            // Phase 1: Tilt pistol inward to expose magwell
            float k = smoothstep(p / 0.18f);
            gunRoll = k * -28.0f;
            gunPitch = k * 14.0f;
        } else if (p < 0.42f) {
            // Phase 2: Eject/pull magazine downward
            float k = smoothstep((p - 0.18f) / 0.24f);
            gunRoll = -28.0f;
            gunPitch = 14.0f;
            magDropY = -k * 0.55f;
        } else if (p < 0.72f) {
            // Phase 3: Insert fresh magazine upward
            float k = smoothstep((p - 0.42f) / 0.30f);
            gunRoll = -28.0f + k * 8.0f;
            gunPitch = 14.0f - k * 4.0f;
            magDropY = -(1.0f - k) * 0.55f;
        } else if (!state.tacticalReload() && p < 0.90f) {
            // Phase 4 (Empty Reload only): Slide release / rack forward
            float k = smoothstep((p - 0.72f) / 0.18f);
            gunRoll = -20.0f * (1.0f - k);
            gunPitch = 10.0f + (float) Math.sin(k * Math.PI) * 7.0f;
            slideRack = 1.0f - k;
        } else {
            // Phase 5: Return to ready stance
            float start = state.tacticalReload() ? 0.72f : 0.90f;
            float k = smoothstep((p - start) / (1.0f - start));
            gunRoll = (state.tacticalReload() ? -20.0f : 0.0f) * (1.0f - k);
            gunPitch = 10.0f * (1.0f - k);
        }

        return new float[]{magDropY, 0f, gunRoll, gunPitch, slideRack};
    }

    private static float smoothstep(float x) {
        float t = Mth.clamp(x, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
