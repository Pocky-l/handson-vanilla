package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetPose;

/** Each piece of a petting player's armour is a model of its own and poses itself: it takes the player's stance. */
@Mixin(value = HumanoidModel.class, priority = 1500)
abstract class PettingArmorModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void handson_vanilla$pet(HumanoidRenderState state, CallbackInfo info) {
        if (!((Object) this instanceof PlayerModel)) {
            PetPose.apply((HumanoidModel<?>) (Object) this, state);
        }
    }
}
