package com.precisionsidearms.weapon;

import com.precisionsidearms.network.ModNetworking;
import com.precisionsidearms.network.ModNetworking.ShotEffectPayload;
import com.precisionsidearms.registry.ModDataComponents.FirearmState;
import com.precisionsidearms.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public final class BallisticsHandler {
    private static final double STEP_LENGTH = 8.0;

    public static void handleFireRequest(ServerPlayer player, boolean aiming) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof PistolItem pistol)) {
            return;
        }
        FirearmSpec spec = pistol.getSpec();
        FirearmState state = PistolItem.getState(stack, spec);
        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();

        if (state.isReloading()) {
            return;
        }
        if (gameTime - state.lastFireTick() < spec.fireIntervalTicks) {
            return;
        }
        if (state.ammo() <= 0 || state.slideLocked()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.DRY_FIRE, SoundSource.PLAYERS, 0.75f, 1.0f);
            return;
        }

        // Consume 1 round; lock slide back if last round fired
        int nextAmmo = state.ammo() - 1;
        boolean nowSlideLocked = (nextAmmo == 0);
        PistolItem.setState(stack, new FirearmState(
                nextAmmo,
                nextAmmo > 0,
                nowSlideLocked,
                0,
                0,
                false,
                gameTime
        ));

        // Layered audio: gunshot report + slide lock click on final round
        float pitchJitter = 0.96f + level.getRandom().nextFloat() * 0.08f;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                spec.fireSound(), SoundSource.PLAYERS, spec.isDesertEagle() ? 2.4f : 1.75f, pitchJitter);

        if (nowSlideLocked) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.SLIDE_LOCK, SoundSource.PLAYERS, 0.85f, 1.0f);
        }

        // Compute muzzle origin & spread-adjusted trajectory
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = applySpread(player.getLookAngle(), aiming ? spec.adsSpreadDeg : spec.hipSpreadDeg, level.getRandom());
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 muzzlePos = eyePos
                .add(look.scale(0.55))
                .add(right.scale(aiming ? 0.0 : 0.14))
                .add(0.0, aiming ? -0.04 : -0.09, 0.0);

        // Stepped high-velocity ballistic simulation with gravity drop & glass penetration
        Vec3 cursor = eyePos;
        Vec3 velocityDir = look;
        double traveled = 0.0;
        Vec3 impactPos = eyePos.add(look.scale(spec.maxRange));
        Vec3 impactNormal = look.scale(-1.0);
        boolean hitBlock = false;
        boolean headshot = false;

        while (traveled < spec.maxRange) {
            double seg = Math.min(STEP_LENGTH, spec.maxRange - traveled);
            Vec3 next = cursor.add(velocityDir.scale(seg));

            // 1. Check block intersection along segment
            BlockHitResult blockHit = level.clip(new ClipContext(
                    cursor, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 segmentEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : next;

            // 2. Check entity intersection along [cursor, segmentEnd]
            EntityHitResultInfo entityHit = traceEntities(level, player, cursor, segmentEnd);
            if (entityHit != null) {
                impactPos = entityHit.hitPos;
                impactNormal = velocityDir.scale(-1.0);
                headshot = entityHit.headshot;
                applyBallisticDamage(level, player, entityHit.entity, spec, velocityDir, headshot);
                break;
            }

            // 3. Process block impact (glass shatters & bullet continues with slight energy loss)
            if (blockHit.getType() != HitResult.Type.MISS) {
                BlockPos pos = blockHit.getBlockPos();
                BlockState bs = level.getBlockState(pos);
                if (isBreakableGlass(bs)) {
                    level.destroyBlock(pos, false, player);
                    cursor = segmentEnd.add(velocityDir.scale(0.08));
                    traveled += cursor.distanceTo(segmentEnd) + seg * 0.5;
                    continue;
                }
                impactPos = blockHit.getLocation();
                impactNormal = Vec3.atLowerCornerOf(blockHit.getDirection().getUnitVec3i());
                hitBlock = true;
                break;
            }

            cursor = next;
            velocityDir = velocityDir.add(0.0, -spec.gravityPerStep, 0.0).normalize();
            traveled += seg;
        }

        // Broadcast shot tracer, muzzle flash, sparks, shell casing & smoke to nearby clients
        ShotEffectPayload payload = new ShotEffectPayload(
                player.getId(),
                muzzlePos,
                impactPos,
                spec.isDesertEagle(),
                headshot,
                hitBlock,
                impactNormal
        );
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            ServerPlayNetworking.send(watcher, payload);
        }
        ServerPlayNetworking.send(player, payload);
    }

    private static Vec3 applySpread(Vec3 dir, float spreadDeg, RandomSource rng) {
        if (spreadDeg <= 0.001f) {
            return dir.normalize();
        }
        double rad = Math.toRadians(spreadDeg);
        double dx = (rng.nextGaussian() * 0.45) * rad;
        double dy = (rng.nextGaussian() * 0.45) * rad;
        double dz = (rng.nextGaussian() * 0.45) * rad;
        return dir.add(dx, dy, dz).normalize();
    }

    private static boolean isBreakableGlass(BlockState state) {
        return state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.TINTED_GLASS)
                || state.is(BlockTags.IMPERMEABLE);
    }

    private record EntityHitResultInfo(LivingEntity entity, Vec3 hitPos, boolean headshot) {}

    private static EntityHitResultInfo traceEntities(ServerLevel level, ServerPlayer shooter, Vec3 start, Vec3 end) {
        AABB searchBox = new AABB(start, end).inflate(0.5);
        List<Entity> candidates = level.getEntities(shooter, searchBox,
                e -> e instanceof LivingEntity le && le.isAlive() && !le.isSpectator() && le.isPickable());

        LivingEntity bestEntity = null;
        Vec3 bestHit = null;
        double bestDistSq = start.distanceToSqr(end);

        for (Entity candidate : candidates) {
            AABB bb = candidate.getBoundingBox().inflate(0.06);
            Optional<Vec3> clip = bb.clip(start, end);
            if (clip.isPresent()) {
                double dSq = start.distanceToSqr(clip.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestEntity = (LivingEntity) candidate;
                    bestHit = clip.get();
                }
            }
        }

        if (bestEntity == null || bestHit == null) {
            return null;
        }

        // Accurate headshot hitbox: top 28% of entity height centered on eye height
        AABB bb = bestEntity.getBoundingBox();
        double height = bb.maxY - bb.minY;
        double headFloorY = bb.maxY - Math.max(0.28, height * 0.28);
        boolean isHeadshot = bestHit.y >= headFloorY;
        return new EntityHitResultInfo(bestEntity, bestHit, isHeadshot);
    }

    private static void applyBallisticDamage(
            ServerLevel level, ServerPlayer shooter, LivingEntity target,
            FirearmSpec spec, Vec3 shotDir, boolean headshot
    ) {
        float totalDamage = spec.bodyDamage * (headshot ? spec.headshotMultiplier : 1.0f);
        float piercingPortion = totalDamage * spec.armorPenetration;
        float standardPortion = totalDamage - piercingPortion;

        // Reset brief i-frames so rapid semi-auto follow-up shots register reliably
        target.invulnerableTime = 0;

        DamageSource standardSrc = level.damageSources().playerAttack(shooter);
        target.hurtServer(level, standardSrc, standardPortion);

        if (piercingPortion > 0.1f && target.isAlive()) {
            target.invulnerableTime = 0;
            DamageSource pierceSrc = level.damageSources().indirectMagic(shooter, shooter);
            target.hurtServer(level, pierceSrc, piercingPortion);
        }

        // Ballistic knockback impulse
        if (spec.knockback > 0.0f) {
            Vec3 horiz = new Vec3(shotDir.x, 0.0, shotDir.z).normalize();
            target.push(horiz.x * spec.knockback * 0.45, spec.knockback * 0.16, horiz.z * spec.knockback * 0.45);
            target.hurtMarked = true;
        }
    }
}
