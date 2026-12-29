package com.precisionsidearms.mixin;

import com.precisionsidearms.render.WeaponAnimationController;
import com.precisionsidearms.weapon.PistolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smoothly interpolates camera FOV zoom when aiming down the 3D iron sights.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    private void precisionSidearms$applyAdsZoom(boolean firstPerson, float fovEffectScale, CallbackInfoReturnable<Float> cir) {
        if (!firstPerson) return;
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        ItemStack stack = self.getMainHandItem();
        if (stack.getItem() instanceof PistolItem pistol) {
            float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            float mult = WeaponAnimationController.INSTANCE.getFovMultiplier(partialTick, pistol.getSpec());
            cir.setReturnValue(cir.getReturnValue() * mult);
        }
    }
}
