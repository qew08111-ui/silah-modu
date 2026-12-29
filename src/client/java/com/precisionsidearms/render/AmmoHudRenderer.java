package com.precisionsidearms.render;

import com.precisionsidearms.PrecisionSidearmsMod;
import com.precisionsidearms.registry.ModDataComponents.FirearmState;
import com.precisionsidearms.weapon.FirearmSpec;
import com.precisionsidearms.weapon.PistolItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Minimal bottom-right tactical ammo HUD using Minecraft 26.3 GuiGraphicsExtractor.
 * Visible ONLY while holding Glock 17 or Desert Eagle; hidden when F1 HUD is hidden.
 */
public final class AmmoHudRenderer {
    public static final Identifier HUD_ID = PrecisionSidearmsMod.id("ammo_hud");

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof PistolItem pistol)) {
            return;
        }

        FirearmSpec spec = pistol.getSpec();
        FirearmState state = PistolItem.getState(stack, spec);
        int reserve = PistolItem.countReserveAmmo(mc.player, spec);
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);

        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        Font font = mc.font;

        int boxW = 114;
        int boxH = 38;
        int x = w - boxW - 14;
        int y = h - boxH - 14;

        // Sleek dark translucent tactical plate + left accent bar
        graphics.fill(x, y, x + boxW, y + boxH, 0xA8101318);
        int accent = state.slideLocked() ? 0xFFE54B4B : (spec.isDesertEagle() ? 0xFFD9A441 : 0xFF4CC38A);
        graphics.fill(x, y, x + 3, y + boxH, accent);

        // Weapon name & caliber header
        graphics.text(font, spec.displayName, x + 9, y + 6, 0xFFE8ECF2, false);

        // Loaded / Reserve readout or Reloading progress bar
        if (state.isReloading()) {
            float prog = state.reloadProgress(partialTick);
            String label = state.tacticalReload() ? "RELOAD" : "EMPTY RELOAD";
            graphics.text(font, label, x + 9, y + 18, 0xFFF2C94C, false);
            int barX = x + 9;
            int barY = y + 30;
            int barW = boxW - 18;
            graphics.fill(barX, barY, barX + barW, barY + 3, 0xFF2B303A);
            graphics.fill(barX, barY, barX + (int) (barW * prog), barY + 3, 0xFFF2C94C);
        } else {
            int ammoColor = state.ammo() == 0 ? 0xFFFF5A5A : (state.ammo() <= 2 ? 0xFFF2C94C : 0xFFFFFFFF);
            String loadedStr = String.valueOf(state.ammo());
            String reserveStr = " / " + (mc.player.getAbilities().instabuild ? "∞" : reserve);

            graphics.text(font, loadedStr, x + 9, y + 20, ammoColor, true);
            int offset = font.width(loadedStr);
            graphics.text(font, reserveStr, x + 9 + offset, y + 20, 0xFF9AA4B2, false);

            if (state.slideLocked()) {
                graphics.text(font, "LOCK", x + boxW - font.width("LOCK") - 8, y + 20, 0xFFFF5A5A, false);
            }
        }
    }
}
