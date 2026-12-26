package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetHand;
import com.pockyl.handson_vanilla.client.petting.Petting;

/** How the game draws the hands, changed while an animal is petted. */
@Mixin(GameRenderer.class)
abstract class PettingHandPassMixin {
    @Shadow
    @Final
    private GameRenderState gameRenderState;
    @Shadow
    @Final
    private RenderTarget mainRenderTarget;
    @Unique
    private boolean handson_vanilla$uncovered;

    /** Before anything of the frame is read for drawing. */
    @Inject(method = "extract", at = @At("HEAD"))
    private void handson_vanilla$frame(DeltaTracker delta, boolean advance, CallbackInfo info) {
        Petting.frame(delta.getGameTimeDeltaPartialTick(true));
    }

    /**
     * The game forgets the world's depth before the hands, so they lie over everything. The petting hand is drawn at its true depth:
     * with the world's depth kept, the animal covers what of the hand is behind it.
     */
    @Redirect(method = "render3dHud", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;clearDepthTexture(Lcom/mojang/renderpearl/api/textures/GpuTexture;D)V", remap = false))
    private void handson_vanilla$amongTheWorld(CommandEncoder encoder, GpuTexture depth, double value) {
        // With a post effect on, the hands have a depth of their own, and nothing of the world is in it.
        if (!PetHand.isAmongTheWorld() || depth != mainRenderTarget.getDepthTexture()) {
            encoder.clearDepthTexture(depth, value);
        }
    }

    /** With the interface hidden (F1) the game draws no hands; the petting one is drawn all the same. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void handson_vanilla$withoutGui(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo info) {
        if (PetHand.isAlone()) {
            handson_vanilla$uncovered = true;
            gameRenderState.guiRenderState.isHudHidden = false;
            PetHand.alone(true);
        }
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void handson_vanilla$guiHiddenAgain(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo info) {
        if (handson_vanilla$uncovered) {
            handson_vanilla$uncovered = false;
            gameRenderState.guiRenderState.isHudHidden = true;
            PetHand.alone(false);
        }
    }
}
