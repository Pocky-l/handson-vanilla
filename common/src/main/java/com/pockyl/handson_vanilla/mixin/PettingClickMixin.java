package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.petting.Petting;

/**
 * What the game made of the use click, on an entity, on a block or with an item: a used click never pets. A click that pets the
 * player's own pet ends here, before anything is sent: "consume", so the other hand is not tried and the arm does not swing.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class PettingClickMixin {
    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void handson_vanilla$pet(Player player, Entity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        if (Petting.takes(entity)) {
            result.setReturnValue(InteractionResult.CONSUME);
        }
    }

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void handson_vanilla$petAt(Player player, Entity entity, EntityHitResult hit, InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> result) {
        if (Petting.takes(entity)) {
            result.setReturnValue(InteractionResult.CONSUME);
        }
    }

    @Inject(method = {"interact", "interactAt", "useItemOn", "useItem"}, at = @At("RETURN"))
    private void handson_vanilla$answered(CallbackInfoReturnable<InteractionResult> result) {
        Petting.answered(result.getReturnValue());
    }
}
