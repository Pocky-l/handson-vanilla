package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pockyl.handson_vanilla.client.IcyHorses;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Icy's Better Horses' horse renderer: the pose at the feet of the horse worked at the mount station, from which the station
 * measures where the horse's body and its chest are drawn. Its typed {@code render} keeps its name on every loader; the two
 * selectors are as in {@link IcyTackLayerMixin}. Without the mod nothing happens.
 */
@Pseudo
@Mixin(targets = "icy.betterhorses.net.client.render.BhHorseRenderer", remap = false)
abstract class IcyHorseRendererMixin {
    private static final String RENDER_MOJANG = "render(Licy/betterhorses/net/entity/BhBreedHorse;FF"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    private static final String RENDER_INTERMEDIARY = "render(Licy/betterhorses/net/entity/BhBreedHorse;FF"
            + "Lnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V";

    @Inject(method = {RENDER_MOJANG, RENDER_INTERMEDIARY}, at = @At("HEAD"), remap = false, require = 0)
    private void handson_vanilla$feet(@Coerce Entity horse, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        IcyHorses.drawing(pose, horse);
    }
}
