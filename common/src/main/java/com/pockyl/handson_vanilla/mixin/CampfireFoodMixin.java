package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.blockentity.CampfireRenderer;
import net.minecraft.client.renderer.blockentity.state.CampfireRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.hands.CampfireHands;

/** Food a hand is still carrying to a campfire is not drawn on its grill yet, though the server has put it there. */
@Mixin(CampfireRenderer.class)
abstract class CampfireFoodMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/CampfireBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/CampfireRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("TAIL"))
    private void handson_vanilla$carried(CampfireBlockEntity campfire, CampfireRenderState state, float partialTick, Vec3 camera,
                                         ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling, CallbackInfo info) {
        for (int slot = 0; slot < state.items.size(); slot++) {
            if (CampfireHands.carried(campfire, slot)) {
                state.items.set(slot, new ItemStackRenderState());
            }
        }
    }
}
