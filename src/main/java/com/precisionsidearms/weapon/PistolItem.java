package com.precisionsidearms.weapon;

import com.precisionsidearms.registry.ModDataComponents;
import com.precisionsidearms.registry.ModDataComponents.FirearmState;
import com.precisionsidearms.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class PistolItem extends Item {
    private final FirearmSpec spec;

    public PistolItem(FirearmSpec spec, Properties properties) {
        super(properties
                .stacksTo(1)
                .component(ModDataComponents.FIREARM_STATE, FirearmState.full(spec.capacity)));
        this.spec = spec;
    }

    public FirearmSpec getSpec() {
        return spec;
    }

    public static FirearmState getState(ItemStack stack, FirearmSpec spec) {
        FirearmState state = stack.get(ModDataComponents.FIREARM_STATE);
        return state != null ? state : FirearmState.full(spec.capacity);
    }

    public static void setState(ItemStack stack, FirearmState state) {
        stack.set(ModDataComponents.FIREARM_STATE, state);
    }

    public static int countReserveAmmo(Player player, FirearmSpec spec) {
        if (player.getAbilities().instabuild) {
            return 999;
        }
        Item ammoType = spec.ammoItem();
        int total = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ammoType)) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static int consumeReserveAmmo(Player player, FirearmSpec spec, int needed) {
        if (player.getAbilities().instabuild) {
            return needed;
        }
        Item ammoType = spec.ammoItem();
        int taken = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && taken < needed; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ammoType)) {
                int toTake = Math.min(needed - taken, s.getCount());
                s.shrink(toTake);
                taken += toTake;
            }
        }
        return taken;
    }

    public boolean tryStartReload(ServerPlayer player, ItemStack stack) {
        FirearmState state = getState(stack, spec);
        if (state.isReloading()) {
            return false;
        }
        int maxAllowed = state.chambered() ? spec.capacity + 1 : spec.capacity;
        if (state.ammo() >= maxAllowed) {
            return false;
        }
        if (countReserveAmmo(player, spec) <= 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.DRY_FIRE, SoundSource.PLAYERS, 0.7f, 1.0f);
            return false;
        }

        boolean tactical = state.ammo() > 0 && !state.slideLocked();
        int totalTicks = tactical ? spec.tacticalReloadTicks : spec.emptyReloadTicks;

        FirearmState next = new FirearmState(
                state.ammo(),
                state.chambered(),
                state.slideLocked(),
                totalTicks,
                totalTicks,
                tactical,
                state.lastFireTick()
        );
        setState(stack, next);

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.MAG_OUT, SoundSource.PLAYERS, 0.85f, spec.isDesertEagle() ? 0.88f : 1.05f);
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }
        FirearmState state = getState(stack, spec);
        if (!state.isReloading()) {
            return;
        }

        // Cancel reload if player switches away from main hand
        if (slot != EquipmentSlot.MAINHAND) {
            setState(stack, new FirearmState(
                    state.ammo(), state.chambered(), state.slideLocked(),
                    0, 0, false, state.lastFireTick()));
            return;
        }

        int remaining = state.reloadTicksRemaining() - 1;
        int elapsed = state.reloadTotalTicks() - remaining;

        // Mid-reload mechanical sound cues
        int magInTick = (int) (state.reloadTotalTicks() * 0.58f);
        int slideRackTick = (int) (state.reloadTotalTicks() * 0.84f);

        if (elapsed == magInTick) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.MAG_IN, SoundSource.PLAYERS, 0.9f, spec.isDesertEagle() ? 0.85f : 1.05f);
        }
        if (!state.tacticalReload() && elapsed == slideRackTick) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.SLIDE_RACK, SoundSource.PLAYERS, 0.95f, spec.isDesertEagle() ? 0.82f : 1.08f);
        }

        if (remaining <= 0) {
            // Complete reload: tactical allows +1 in chamber; empty chambers first round from fresh mag
            int targetCapacity = state.tacticalReload() ? spec.capacity + 1 : spec.capacity;
            int needed = Math.max(0, targetCapacity - state.ammo());
            int loaded = consumeReserveAmmo(player, spec, needed);
            int finalAmmo = state.ammo() + loaded;

            setState(stack, new FirearmState(
                    finalAmmo,
                    finalAmmo > 0,
                    false,
                    0,
                    0,
                    false,
                    state.lastFireTick()
            ));
        } else {
            setState(stack, new FirearmState(
                    state.ammo(),
                    state.chambered(),
                    state.slideLocked(),
                    remaining,
                    state.reloadTotalTicks(),
                    state.tacticalReload(),
                    state.lastFireTick()
            ));
        }
    }
}
