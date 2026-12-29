package com.precisionsidearms.registry;

import com.precisionsidearms.PrecisionSidearmsMod;
import com.precisionsidearms.weapon.AmmoItem;
import com.precisionsidearms.weapon.FirearmSpec;
import com.precisionsidearms.weapon.PistolItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

public final class ModItems {
    // STRICT SCOPE: ONLY these 4 items + 1 dedicated Creative Tab.
    public static final PistolItem GLOCK_17 = register(
            "glock_17",
            props -> new PistolItem(FirearmSpec.GLOCK_17, props)
    );

    public static final PistolItem DESERT_EAGLE = register(
            "desert_eagle",
            props -> new PistolItem(FirearmSpec.DESERT_EAGLE, props)
    );

    public static final AmmoItem AMMO_9X19 = register(
            "ammo_9x19",
            props -> new AmmoItem("9x19mm", props.stacksTo(64))
    );

    public static final AmmoItem AMMO_50AE = register(
            "ammo_50ae",
            props -> new AmmoItem(".50 AE", props.stacksTo(64))
    );

    public static final CreativeModeTab SIDEARMS_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            PrecisionSidearmsMod.id("sidearms_tab"),
            FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.precision_sidearms.sidearms_tab"))
                    .icon(() -> new ItemStack(GLOCK_17))
                    .displayItems((params, output) -> {
                        output.accept(GLOCK_17);
                        output.accept(DESERT_EAGLE);
                        output.accept(AMMO_9X19);
                        output.accept(AMMO_50AE);
                    })
                    .build()
    );

    private static <T extends Item> T register(String name, Function<Item.Properties, T> factory) {
        Identifier id = PrecisionSidearmsMod.id(name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        T item = factory.apply(new Item.Properties().setId(key));
        return Registry.register(BuiltInRegistries.ITEM, id, item);
    }

    public static void register() {
        // Class-load triggers item and CreativeModeTab registration.
    }
}
