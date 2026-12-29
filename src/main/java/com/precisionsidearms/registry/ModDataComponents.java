package com.precisionsidearms.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.precisionsidearms.PrecisionSidearmsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class ModDataComponents {

    public record FirearmState(
            int ammo,
            boolean chambered,
            boolean slideLocked,
            int reloadTicksRemaining,
            int reloadTotalTicks,
            boolean tacticalReload,
            long lastFireTick
    ) {
        public static final FirearmState EMPTY = new FirearmState(0, false, true, 0, 0, false, 0L);

        public static FirearmState full(int capacity) {
            return new FirearmState(capacity, true, false, 0, 0, false, 0L);
        }

        public boolean isReloading() {
            return reloadTicksRemaining > 0;
        }

        public float reloadProgress(float partialTick) {
            if (reloadTotalTicks <= 0 || reloadTicksRemaining <= 0) {
                return 0.0f;
            }
            float elapsed = (reloadTotalTicks - reloadTicksRemaining) + partialTick;
            return Math.clamp(elapsed / (float) reloadTotalTicks, 0.0f, 1.0f);
        }

        public static final Codec<FirearmState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("ammo").forGetter(FirearmState::ammo),
                Codec.BOOL.fieldOf("chambered").forGetter(FirearmState::chambered),
                Codec.BOOL.fieldOf("slide_locked").forGetter(FirearmState::slideLocked),
                Codec.INT.fieldOf("reload_ticks_remaining").forGetter(FirearmState::reloadTicksRemaining),
                Codec.INT.fieldOf("reload_total_ticks").forGetter(FirearmState::reloadTotalTicks),
                Codec.BOOL.fieldOf("tactical_reload").forGetter(FirearmState::tacticalReload),
                Codec.LONG.fieldOf("last_fire_tick").forGetter(FirearmState::lastFireTick)
        ).apply(instance, FirearmState::new));

        public static final StreamCodec<ByteBuf, FirearmState> STREAM_CODEC = StreamCodec.of(
                (buf, state) -> {
                    ByteBufCodecs.VAR_INT.encode(buf, state.ammo);
                    ByteBufCodecs.BOOL.encode(buf, state.chambered);
                    ByteBufCodecs.BOOL.encode(buf, state.slideLocked);
                    ByteBufCodecs.VAR_INT.encode(buf, state.reloadTicksRemaining);
                    ByteBufCodecs.VAR_INT.encode(buf, state.reloadTotalTicks);
                    ByteBufCodecs.BOOL.encode(buf, state.tacticalReload);
                    ByteBufCodecs.VAR_LONG.encode(buf, state.lastFireTick);
                },
                buf -> new FirearmState(
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.BOOL.decode(buf),
                        ByteBufCodecs.BOOL.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.BOOL.decode(buf),
                        ByteBufCodecs.VAR_LONG.decode(buf)
                )
        );
    }

    public static final DataComponentType<FirearmState> FIREARM_STATE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            PrecisionSidearmsMod.id("firearm_state"),
            DataComponentType.<FirearmState>builder()
                    .persistent(FirearmState.CODEC)
                    .networkSynchronized(FirearmState.STREAM_CODEC)
                    .build()
    );

    public static void register() {
        // Class-load triggers static registry initialization.
    }
}
