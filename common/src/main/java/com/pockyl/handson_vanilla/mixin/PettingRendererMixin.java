package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetReaction;

/** A petted animal gives under the hand, in the picture only; its head is read off the posed model. */
@Mixin(LivingEntityRenderer.class)
abstract class PettingRendererMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Shadow
    protected EntityModel<?> model;

    @Inject(method = SUBMIT, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER, ordinal = 0))
    private void handson_vanilla$give(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector nodes, CameraRenderState camera,
            CallbackInfo info) {
        PetReaction.apply(state, poseStack);
    }

    /** The pose is the model's own by now. */
    @Inject(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private void handson_vanilla$posed(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector nodes, CameraRenderState camera,
            CallbackInfo info) {
        PetReaction.posed(state, model, poseStack);
    }
}
