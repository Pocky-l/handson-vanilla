package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.hands.FrameHands;

/** Which render state is whose: an entity is drawn from its state alone, and a turned item frame has to be known there. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityDrawnMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void handson_vanilla$drawn(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> result) {
        FrameHands.extracted(entity, result.getReturnValue());
    }
}
