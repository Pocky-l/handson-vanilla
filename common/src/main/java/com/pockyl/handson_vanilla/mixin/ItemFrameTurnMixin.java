package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.hands.FrameHands;

/** A thing turned in its item frame turns with the hand instead of jumping. */
@Mixin(ItemFrameRenderer.class)
abstract class ItemFrameTurnMixin {
    private static final String RENDER = "render(Lnet/minecraft/world/entity/decoration/ItemFrame;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V"))
    private void handson_vanilla$turnItem(ItemFrame frame, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
            CallbackInfo info) {
        float left = FrameHands.turnLeft(frame, false);
        if (left != 0.0F) {
            pose.mulPose(Axis.ZP.rotationDegrees(left));
        }
    }

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/MapRenderer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/saveddata/maps/MapId;Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;ZI)V"))
    private void handson_vanilla$turnMap(ItemFrame frame, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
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
