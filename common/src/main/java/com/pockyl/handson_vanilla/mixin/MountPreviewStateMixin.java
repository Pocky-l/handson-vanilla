package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.MountPreview;

/** Once the animal at the mount station is read for drawing: what the hand carries to it goes into its render state. */
@Mixin(EntityRenderDispatcher.class)
abstract class MountPreviewStateMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void handson_vanilla$preview(E entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
        MountPreview.extracted(entity, cir.getReturnValue());
    }
}
