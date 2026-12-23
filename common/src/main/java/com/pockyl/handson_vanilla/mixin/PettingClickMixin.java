package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.petting.Petting;

/** What the game made of the use click, on an entity, on a block or with an item: a used click never pets. Only looks on. */
@Mixin(MultiPlayerGameMode.class)
abstract class PettingClickMixin {
    @Inject(method = {"interact", "interactAt", "useItemOn", "useItem"}, at = @At("RETURN"))
    private void handson_vanilla$answered(CallbackInfoReturnable<InteractionResult> result) {
        Petting.answered(result.getReturnValue());
    }
}
