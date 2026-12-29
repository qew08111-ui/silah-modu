package com.precisionsidearms.network;

import com.precisionsidearms.PrecisionSidearmsMod;
import com.precisionsidearms.weapon.BallisticsHandler;
import com.precisionsidearms.weapon.PistolItem;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ModNetworking {
    private static final Map<UUID, Boolean> AIMING_PLAYERS = new ConcurrentHashMap<>();

    public static boolean isPlayerAiming(UUID uuid) {
        return AIMING_PLAYERS.getOrDefault(uuid, false);
    }

    public static void setPlayerAiming(UUID uuid, boolean aiming) {
        if (aiming) {
            AIMING_PLAYERS.put(uuid, true);
        } else {
            AIMING_PLAYERS.remove(uuid);
        }
    }

    // --- C2S: Fire Weapon ---
    public record FireWeaponPayload(boolean aiming) implements CustomPacketPayload {
        public static final Type<FireWeaponPayload> TYPE = new Type<>(PrecisionSidearmsMod.id("fire_weapon"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FireWeaponPayload> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeBoolean(p.aiming),
                buf -> new FireWeaponPayload(buf.readBoolean())
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- C2S: Reload Weapon ---
    public record ReloadWeaponPayload() implements CustomPacketPayload {
        public static final Type<ReloadWeaponPayload> TYPE = new Type<>(PrecisionSidearmsMod.id("reload_weapon"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ReloadWeaponPayload> CODEC = StreamCodec.of(
                (buf, p) -> {},
                buf -> new ReloadWeaponPayload()
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- C2S: Sync Aim State ---
    public record AimStatePayload(boolean aiming) implements CustomPacketPayload {
        public static final Type<AimStatePayload> TYPE = new Type<>(PrecisionSidearmsMod.id("aim_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AimStatePayload> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeBoolean(p.aiming),
                buf -> new AimStatePayload(buf.readBoolean())
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- S2C: Shot Visual/Audio/Particle Sync ---
    public record ShotEffectPayload(
            int shooterId,
            Vec3 muzzlePos,
            Vec3 impactPos,
            boolean isDeagle,
            boolean headshot,
            boolean hitBlock,
            Vec3 impactNormal
    ) implements CustomPacketPayload {
        public static final Type<ShotEffectPayload> TYPE = new Type<>(PrecisionSidearmsMod.id("shot_effect"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ShotEffectPayload> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.shooterId);
                    writeVec3(buf, p.muzzlePos);
                    writeVec3(buf, p.impactPos);
                    buf.writeBoolean(p.isDeagle);
                    buf.writeBoolean(p.headshot);
                    buf.writeBoolean(p.hitBlock);
                    writeVec3(buf, p.impactNormal);
                },
                buf -> new ShotEffectPayload(
                        buf.readVarInt(),
                        readVec3(buf),
                        readVec3(buf),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        readVec3(buf)
                )
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static void writeVec3(RegistryFriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x);
        buf.writeDouble(v.y);
        buf.writeDouble(v.z);
    }

    private static Vec3 readVec3(RegistryFriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void registerCommon() {
        PayloadTypeRegistry.serverboundPlay().register(FireWeaponPayload.TYPE, FireWeaponPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ReloadWeaponPayload.TYPE, ReloadWeaponPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AimStatePayload.TYPE, AimStatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShotEffectPayload.TYPE, ShotEffectPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(FireWeaponPayload.TYPE, (payload, context) ->
                context.server().execute(() ->
                        BallisticsHandler.handleFireRequest(context.player(), payload.aiming())));

        ServerPlayNetworking.registerGlobalReceiver(ReloadWeaponPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    ItemStack stack = context.player().getMainHandItem();
                    if (stack.getItem() instanceof PistolItem pistol) {
                        pistol.tryStartReload(context.player(), stack);
                    }
                }));

        ServerPlayNetworking.registerGlobalReceiver(AimStatePayload.TYPE, (payload, context) ->
                context.server().execute(() ->
                        setPlayerAiming(context.player().getUUID(), payload.aiming())));
    }
}
