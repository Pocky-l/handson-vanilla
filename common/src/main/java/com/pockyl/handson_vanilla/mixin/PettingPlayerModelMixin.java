package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.PetPose;

/** Seen from outside, a petting player bends to the animal and its arm reaches it: laid over what walking animations pose. */
@Mixin(value = PlayerModel.class, priority = 2400)
abstract class PettingPlayerModelMixin {
    private static final String SETUP = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V";

    @Inject(method = SETUP, at = @At("HEAD"))
    private void handson_vanilla$reset(LivingEntity entity, float swing, float swingAmount, float age, float headYaw, float headPitch,
            CallbackInfo info) {
        PetPose.reset((PlayerModel<?>) (Object) this);
    }

    @Inject(method = SETUP, at = @At("TAIL"))
    private void handson_vanilla$pet(LivingEntity entity, float swing, float swingAmount, float age, float headYaw, float headPitch,
            CallbackInfo info) {
        PetPose.apply((PlayerModel<?>) (Object) this, entity, age);
    }
}
