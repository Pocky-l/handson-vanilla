package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetLook;
import com.pockyl.handson_vanilla.client.petting.PetReaction;

/** A petted animal turns to the player and gives under the hand, in the picture only; its head is read off the posed model. */
@Mixin(LivingEntityRenderer.class)
abstract class PettingRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Shadow
    protected EntityModel<?> model;

    @Inject(method = RENDER, at = @At("HEAD"))
    private void handson_vanilla$look(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int light, CallbackInfo info) {
        if (entity instanceof Animal animal) {
            PetLook.putOn(animal, partialTick);
        }
    }

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER, ordinal = 0))
    private void handson_vanilla$give(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int light, CallbackInfo info) {
        PetReaction.apply(entity, partialTick, poseStack);
    }

    @Inject(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void handson_vanilla$posed(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int light, CallbackInfo info) {
        PetReaction.posed(entity, model, partialTick, poseStack);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void handson_vanilla$lookBack(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int light, CallbackInfo info) {
        if (entity instanceof Animal animal) {
            PetLook.takeOff(animal);
        }
    }
}
