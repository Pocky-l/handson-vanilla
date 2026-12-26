package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetHand;
import com.pockyl.handson_vanilla.client.petting.Petting;

/** How the game draws the hands, changed while an animal is petted. */
@Mixin(GameRenderer.class)
abstract class PettingHandPassMixin {
    @Shadow
    @Final
    Minecraft minecraft;
    @Unique
    private boolean handson_vanilla$uncovered;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void handson_vanilla$frame(DeltaTracker delta, CallbackInfo info) {
        Petting.frame(delta.getGameTimeDeltaPartialTick(true));
    }

    /**
     * The game forgets the world's depth before the hands, so they lie over everything. The petting hand is drawn at its true depth:
     * with the world's depth kept, the animal covers what of the hand is behind it.
     */
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;clear(IZ)V", remap = false))
    private int handson_vanilla$amongTheWorld(int mask) {
        return PetHand.isAmongTheWorld() ? 0 : mask;
    }

    /** With the interface hidden (F1) the game draws no hands; the petting one is drawn all the same. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void handson_vanilla$withoutGui(Camera camera, float partialTick, Matrix4f view, CallbackInfo info) {
        if (PetHand.isAlone()) {
            handson_vanilla$uncovered = true;
            minecraft.options.hideGui = false;
            PetHand.alone(true);
        }
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void handson_vanilla$guiHiddenAgain(Camera camera, float partialTick, Matrix4f view, CallbackInfo info) {
        if (handson_vanilla$uncovered) {
            handson_vanilla$uncovered = false;
            minecraft.options.hideGui = true;
            PetHand.alone(false);
        }
    }
}
