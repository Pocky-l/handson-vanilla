package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetPose;

/** Seen from outside, a petting player bends to the animal and its arm reaches it: laid over what walking animations pose. */
@Mixin(value = PlayerModel.class, priority = 2400)
abstract class PettingPlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void handson_vanilla$pet(AvatarRenderState state, CallbackInfo info) {
        PetPose.apply((PlayerModel) (Object) this, state);
    }
}
