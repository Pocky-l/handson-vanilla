package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetHand;

/**
 * The empty main hand reaches out to a petted animal; the other hand stays as the game has it, or hidden with the interface (F1).
 * A later priority than usual: a mod that draws no hand here (First-person Model, 1000) and Diegesis' own motions (1400) come first.
 */
@Mixin(value = FirstPersonHandsAndItemsRenderer.class, priority = 1500)
abstract class PettingHandMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void handson_vanilla$pet(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partialTick, float pitch,
            InteractionHand hand, float swing, ItemStack stack, float equipped, PoseStack poseStack, SubmitNodeCollector nodes, int light,
            CallbackInfo info) {
        LocalPlayer own = Minecraft.getInstance().player;
        if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && own != null
                && PetHand.render(own, partialTick, swing, equipped, poseStack, nodes, light) || PetHand.isAlone()) {
            info.cancel();
        }
    }
}
