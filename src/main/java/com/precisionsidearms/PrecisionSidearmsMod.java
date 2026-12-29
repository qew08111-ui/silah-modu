package com.precisionsidearms;

import com.precisionsidearms.network.ModNetworking;
import com.precisionsidearms.registry.ModDataComponents;
import com.precisionsidearms.registry.ModItems;
import com.precisionsidearms.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PrecisionSidearmsMod implements ModInitializer {
    public static final String MOD_ID = "precision_sidearms";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModDataComponents.register();
        ModSounds.register();
        ModItems.register();
        ModNetworking.registerCommon();
        LOGGER.info("Precision Sidearms initialized for Minecraft 26.3 (Glock 17 & Desert Eagle).");
    }
}
