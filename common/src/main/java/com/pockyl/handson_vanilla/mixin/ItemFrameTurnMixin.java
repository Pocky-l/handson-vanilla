package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.hands.FrameHands;

/** A thing turned in its item frame turns with the hand instead of jumping. */
@Mixin(ItemFrameRenderer.class)
abstract class ItemFrameTurnMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Inject(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void handson_vanilla$turnItem(ItemFrameRenderState frame, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera,
            CallbackInfo info) {
        float left = FrameHands.turnLeft(frame, false);
        if (left != 0.0F) {
            pose.mulPose(Axis.ZP.rotationDegrees(left));
        }
    }

    @Inject(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MapRenderer;render(Lnet/minecraft/client/renderer/state/MapRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ZI)V"))
    private void handson_vanilla$turnMap(ItemFrameRenderState frame, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera,
            CallbackInfo info) {
        float left = FrameHands.turnLeft(frame, true);
        if (left != 0.0F) {
            // About the middle of the map's 128 pixels.
            pose.translate(64.0F, 64.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(left));
            pose.translate(-64.0F, -64.0F, 0.0F);
        }
    }
}
