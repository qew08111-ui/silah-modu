package com.precisionsidearms.mixin;

import com.precisionsidearms.weapon.PistolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies a realistic two-handed tactical pistol stance in third-person whenever
 * a player holds or aims the Glock 17 or Desert Eagle.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends HumanoidRenderState> {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart head;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void precisionSidearms$twoHandedPistolPose(T state, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        // Match player holding either pistol in main hand
        Player matched = null;
        for (Player p : mc.level.players()) {
            ItemStack main = p.getMainHandItem();
            if (main.getItem() instanceof PistolItem) {
                matched = p;
                break;
            }
        }
        if (matched == null) return;

        // Raise right firing arm directly along head pitch/yaw and bring left support arm to grip
        float pitch = this.head.xRot;
        float yaw = this.head.yRot;

        this.rightArm.xRot = -1.52f + pitch;
        this.rightArm.yRot = -0.10f + yaw;
        this.rightArm.zRot = 0.0f;

        this.leftArm.xRot = -1.46f + pitch;
        this.leftArm.yRot = 0.42f + yaw;
        this.leftArm.zRot = 0.06f;
    }
}
