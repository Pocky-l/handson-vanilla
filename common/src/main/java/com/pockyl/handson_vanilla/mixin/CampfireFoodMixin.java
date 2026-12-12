package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.blockentity.CampfireRenderer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.pockyl.handson_vanilla.client.hands.CampfireHands;

/** Food a hand is still carrying to a campfire is not drawn on its grill yet, though the server has put it there. */
@Mixin(CampfireRenderer.class)
abstract class CampfireFoodMixin {
    @Redirect(method = "render(Lnet/minecraft/world/level/block/entity/CampfireBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/CampfireBlockEntity;getItems()Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> handson_vanilla$carried(CampfireBlockEntity campfire) {
        return CampfireHands.drawn(campfire, campfire.getItems());
    }
}
