package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.CampfireRenderer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.hands.CampfireHands;

/**
 * Food a hand is still carrying to a campfire is not drawn on its grill yet, though the server has put it there. No
 * {@code @Redirect}: Loom writes its {@code at} as an array when it remaps the jar, and MixinExtras on Fabric then fails the
 * whole renderer class (resource reload error, packs dropped).
 */
@Mixin(CampfireRenderer.class)
abstract class CampfireFoodMixin {
    private static final String RENDER = "render(Lnet/minecraft/world/level/block/entity/CampfireBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void handson_vanilla$drawing(CampfireBlockEntity campfire, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                         int light, int overlay, CallbackInfo info) {
        CampfireHands.drawing(campfire);
    }

    @ModifyVariable(method = RENDER, at = @At("STORE"), ordinal = 0)
    private NonNullList<ItemStack> handson_vanilla$carried(NonNullList<ItemStack> items) {
        return CampfireHands.drawn(items);
    }
}
