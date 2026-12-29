package com.precisionsidearms.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.precisionsidearms.PrecisionSidearmsMod;
import com.precisionsidearms.registry.ModDataComponents.FirearmState;
import com.precisionsidearms.render.ObjMeshLoader.ArticulatedMesh;
import com.precisionsidearms.render.ObjMeshLoader.Triangle;
import com.precisionsidearms.render.ObjMeshLoader.Vertex;
import com.precisionsidearms.weapon.FirearmSpec;
import com.precisionsidearms.weapon.PistolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;

/**
 * Custom AAA SpecialModelRenderer for Minecraft 26.3 that renders the articulated high-poly
 * .obj meshes for Glock 17 and Desert Eagle with per-bone procedural + keyframed animations.
 */
public final class PistolSpecialRenderer implements SpecialModelRenderer<PistolSpecialRenderer.RenderData> {

    public record RenderData(FirearmSpec spec, FirearmState state) {}

    private final FirearmSpec spec;
    private final Identifier meshId;
    private final Identifier textureId;
    private RenderType cachedSolidMetal;

    public PistolSpecialRenderer(FirearmSpec spec) {
        this.spec = spec;
        this.meshId = PrecisionSidearmsMod.id("models/mesh/" + (spec.isDesertEagle() ? "desert_eagle.obj" : "glock17.obj"));
        this.textureId = PrecisionSidearmsMod.id("textures/weapon/" + (spec.isDesertEagle() ? "desert_eagle.png" : "glock17.png"));
    }

    private RenderType getSolidMetalRenderType() {
        if (cachedSolidMetal != null) {
            return cachedSolidMetal;
        }
        String[] singleArg = {
                "entityCutout",
                "entitySolid",
                "entityTranslucent",
                "entitySmoothCutout",
                "itemEntityTranslucentCull"
        };
        for (String name : singleArg) {
            try {
                Method m = RenderTypes.class.getMethod(name, Identifier.class);
                Object res = m.invoke(null, textureId);
                if (res instanceof RenderType rt) {
                    cachedSolidMetal = rt;
                    return rt;
                }
            } catch (Exception ignored) {
            }
        }
        String[] twoArg = {
                "entityCutoutNoCull",
                "entityCutout",
                "entityTranslucent"
        };
        for (String name : twoArg) {
            try {
                Method m = RenderTypes.class.getMethod(name, Identifier.class, boolean.class);
                Object res = m.invoke(null, textureId, true);
                if (res instanceof RenderType rt) {
                    cachedSolidMetal = rt;
                    return rt;
                }
            } catch (Exception ignored) {
            }
        }
        cachedSolidMetal = RenderTypes.eyes(textureId);
        return cachedSolidMetal;
    }

    @Override
    public RenderData extractArgument(ItemStack stack) {
        if (stack.getItem() instanceof PistolItem pistol) {
            return new RenderData(pistol.getSpec(), PistolItem.getState(stack, pistol.getSpec()));
        }
        return new RenderData(spec, FirearmState.full(spec.capacity));
    }

    @Override
    public void submit(
            @Nullable RenderData data,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            int packedOverlay,
            boolean hasFoil,
            int outlineColor
    ) {
        FirearmState state = data != null ? data.state() : FirearmState.full(spec.capacity);
        ArticulatedMesh mesh = ObjMeshLoader.getOrLoad(meshId);
        if (mesh.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        WeaponAnimationController anim = WeaponAnimationController.INSTANCE;

        poseStack.pushPose();

        // Center pistol in item coordinate frame
        poseStack.translate(0.5f, 0.48f, 0.5f);

        // Apply first-person procedural & keyframed transforms when held by local player
        boolean isLocalHolding = mc.player != null
                && mc.player.getMainHandItem().getItem() instanceof PistolItem p
                && p.getSpec() == spec;

        float slideOffsetZ = 0.0f;
        float magDropY = 0.0f;
        float triggerAngle = 0.0f;
        float hammerAngle = -45.0f;
        float flashAlpha = 0.0f;

        if (isLocalHolding) {
            float ads = anim.getAdsProgress(partialTick);
            float sprint = anim.getSprintProgress(partialTick);
            float recoil = anim.getRecoilKick(partialTick);
            float draw = anim.getDrawProgress(partialTick);
            float walk = anim.getWalkCycle(partialTick);
            float[] reloadPose = anim.getReloadPose(state, partialTick);

            // Subtle idle breathing sway (Lissajous curve, dampened in ADS)
            double timeSec = Util.getMillis() / 1000.0;
            float swayAmp = Mth.lerp(ads, 1.0f, 0.18f);
            float swayX = (float) Math.sin(timeSec * 1.45) * 0.006f * swayAmp;
            float swayY = (float) Math.cos(timeSec * 2.90) * 0.004f * swayAmp;

            // Natural walking bob
            float bobX = (float) Math.cos(walk) * 0.014f * swayAmp;
            float bobY = (float) Math.abs(Math.sin(walk)) * 0.012f * swayAmp;

            // Holster draw rise & pitch
            float drawOffsetY = (1.0f - draw) * -0.45f;
            float drawPitch = (1.0f - draw) * -38.0f;

            // ADS iron-sight alignment to exact screen center
            float adsX = Mth.lerp(ads, 0.0f, -0.245f);
            float adsY = Mth.lerp(ads, 0.0f, spec.isDesertEagle() ? 0.088f : 0.105f);
            float adsZ = Mth.lerp(ads, 0.0f, 0.12f);

            // Recoil kick translation & upward muzzle flip
            float recoilZ = recoil * (spec.isDesertEagle() ? 0.125f : 0.055f);
            float recoilPitch = recoil * (spec.isDesertEagle() ? 22.0f : 8.5f);

            // Sprint tactical low-ready tilt
            float sprintPitch = sprint * -18.0f;
            float sprintYaw = sprint * 28.0f;
            float sprintRoll = sprint * -16.0f;

            poseStack.translate(
                    adsX + swayX + bobX,
                    adsY + swayY + bobY + drawOffsetY,
                    adsZ + recoilZ
            );
            poseStack.rotateDegrees(Axis.XP, recoilPitch + drawPitch + sprintPitch + reloadPose[3]);
            poseStack.rotateDegrees(Axis.YP, sprintYaw);
            poseStack.rotateDegrees(Axis.ZP, sprintRoll + reloadPose[2]);

            float slideNorm = Math.max(anim.getSlideTravel(partialTick, state), reloadPose[4]);
            slideOffsetZ = slideNorm * (spec.isDesertEagle() ? 0.145f : 0.115f);
            magDropY = reloadPose[0];
            triggerAngle = anim.getTriggerPull(partialTick) * 24.0f;
            hammerAngle = anim.getHammerAngle(partialTick);
            flashAlpha = anim.getMuzzleFlashAlpha();
        } else if (state.slideLocked()) {
            slideOffsetZ = spec.isDesertEagle() ? 0.145f : 0.115f;
        }

        // Scale to realistic Minecraft hand proportion
        float scale = spec.isDesertEagle() ? 1.05f : 0.96f;
        poseStack.scale(scale, scale, scale);

        RenderType solidMetal = getSolidMetalRenderType();
        RenderType emissive = RenderTypes.eyes(textureId);

        // 1. Stationary Frame, Grip, Barrel, Recoil Rod, Slide Stop
        submitPart(poseStack, collector, solidMetal, mesh.getPart("frame"), packedLight, packedOverlay, 0xFFFFFFFF);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("grip"), packedLight, packedOverlay, 0xFFFFFFFF);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("barrel"), packedLight, packedOverlay, 0xFFFFFFFF);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("barrel_shroud"), packedLight, packedOverlay, 0xFFFFFFFF);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("recoil_rod"), packedLight, packedOverlay, 0xFFFFFFFF);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("slide_stop"), packedLight, packedOverlay, 0xFFFFFFFF);

        // 2. Articulated Trigger (pivots around upper trigger pin)
        poseStack.pushPose();
        poseStack.translate(0.0f, -0.015f, -0.025f);
        poseStack.rotateDegrees(Axis.XP, triggerAngle);
        poseStack.translate(0.0f, 0.015f, 0.025f);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("trigger"), packedLight, packedOverlay, 0xFFFFFFFF);
        poseStack.popPose();

        // 3. Desert Eagle Exposed External Hammer (pivots at rear frame)
        if (spec.isDesertEagle()) {
            poseStack.pushPose();
            poseStack.translate(0.0f, 0.065f, 0.170f);
            poseStack.rotateDegrees(Axis.XP, hammerAngle);
            poseStack.translate(0.0f, -0.065f, -0.170f);
            submitPart(poseStack, collector, solidMetal, mesh.getPart("hammer"), packedLight, packedOverlay, 0xFFFFFFFF);
            poseStack.popPose();
        }

        // 4. Reciprocating Slide + Mounted Safety & Tritium Sights
        poseStack.pushPose();
        poseStack.translate(0.0f, 0.0f, slideOffsetZ);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("slide"), packedLight, packedOverlay, 0xFFFFFFFF);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("safety"), packedLight, packedOverlay, 0xFFFFFFFF);
        // Emissive 3-dot tritium sights glow crisply in low light
        submitPart(poseStack, collector, emissive, mesh.getPart("sights"), 0x00F000F0, packedOverlay, 0xFFFFFFFF);
        poseStack.popPose();

        // 5. Removable Magazine + Visible Brass Top Round (hidden if magazine is empty)
        poseStack.pushPose();
        poseStack.translate(0.0f, magDropY, magDropY * -0.30f);
        submitPart(poseStack, collector, solidMetal, mesh.getPart("magazine"), packedLight, packedOverlay, 0xFFFFFFFF);
        if (state.ammo() > 0 || state.isReloading()) {
            submitPart(poseStack, collector, solidMetal, mesh.getPart("magazine_round"), packedLight, packedOverlay, 0xFFFFFFFF);
        }
        poseStack.popPose();

        // 6. Emissive 3D Muzzle Flash Burst
        if (flashAlpha > 0.05f) {
            poseStack.pushPose();
            float flashScale = 0.75f + flashAlpha * 0.55f;
            float roll = (Util.getMillis() % 360L);
            float zMuzzle = spec.isDesertEagle() ? -0.74f : -0.54f;
            poseStack.translate(0.0f, 0.082f, zMuzzle);
            poseStack.rotateDegrees(Axis.ZP, roll);
            poseStack.scale(flashScale, flashScale, flashScale);
            poseStack.translate(0.0f, -0.082f, -zMuzzle);
            int alphaByte = Mth.clamp((int) (flashAlpha * 255.0f), 0, 255);
            int color = (alphaByte << 24) | 0x00FFFFFF;
            submitPart(poseStack, collector, emissive, mesh.getPart("muzzle_flash"), 0x00F000F0, packedOverlay, color);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void submitPart(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            RenderType renderType,
            List<Triangle> tris,
            int packedLight,
            int packedOverlay,
            int argbColor
    ) {
        if (tris.isEmpty()) return;
        collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            Matrix4f mat = pose.pose();
            for (Triangle tri : tris) {
                emitVertex(consumer, mat, pose, tri.a(), packedLight, packedOverlay, argbColor);
                emitVertex(consumer, mat, pose, tri.b(), packedLight, packedOverlay, argbColor);
                emitVertex(consumer, mat, pose, tri.c(), packedLight, packedOverlay, argbColor);
                // Emit 4th degenerate vertex for Minecraft QUADS vertex format compatibility
                emitVertex(consumer, mat, pose, tri.c(), packedLight, packedOverlay, argbColor);
            }
        });
    }

    private static void emitVertex(
            VertexConsumer consumer,
            Matrix4f mat,
            PoseStack.Pose pose,
            Vertex v,
            int packedLight,
            int packedOverlay,
            int argbColor
    ) {
        consumer.addVertex(mat, v.x(), v.y(), v.z())
                .setColor(argbColor)
                .setUv(v.u(), v.v())
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, v.nx(), v.ny(), v.nz());
    }

    @Override
    public void getExtents(Consumer<Vector3fc> extents) {
        extents.accept(new Vector3f(-0.5f, -0.5f, -0.8f));
        extents.accept(new Vector3f(0.5f, 0.5f, 0.5f));
    }

    public record Unbaked(String weaponId) implements SpecialModelRenderer.Unbaked<RenderData> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        com.mojang.serialization.Codec.STRING.fieldOf("weapon").forGetter(Unbaked::weaponId)
                ).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<RenderData> bake(BakingContext context) {
            FirearmSpec spec = "desert_eagle".equals(weaponId) ? FirearmSpec.DESERT_EAGLE : FirearmSpec.GLOCK_17;
            return new PistolSpecialRenderer(spec);
        }
    }
}
