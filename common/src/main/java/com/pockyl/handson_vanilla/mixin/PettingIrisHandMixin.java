package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.petting.PetHand;

/** {@link PettingHandPassMixin} for Iris and Oculus, which draw the hands themselves while a shader pack is on. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
abstract class PettingIrisHandMixin {
    @Inject(method = "canRender", at = @At("RETURN"), cancellable = true, remap = false)
    private void handson_vanilla$withoutGui(Camera camera, GameRenderer renderer, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && PetHand.isAlone() && !camera.isDetached()
                && camera.entity() == Minecraft.getInstance().player) {
            result.setReturnValue(true);
        }
    }

    /** Iris squeezes the hands' depth to an eighth, in front of the world; the petting hand keeps its true one. */
    @ModifyConstant(method = "setupGlState", constant = @Constant(floatValue = 0.125F), remap = false)
    private float handson_vanilla$amongTheWorld(float squeeze) {
        return PetHand.isAmongTheWorld() ? 1.0F : squeeze;
    }

    @ModifyConstant(method = "setupGlState", constant = @Constant(floatValue = 0.4375F), remap = false)
    private float handson_vanilla$notInFront(float shift) {
        return PetHand.isAmongTheWorld() ? 0.0F : shift;
    }
}
