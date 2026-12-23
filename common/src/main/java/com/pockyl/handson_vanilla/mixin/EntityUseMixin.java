package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.hands.FrameHands;

/** The own clicks on item frames and armour stands the game has taken: the hand does them ({@link FrameHands}). */
@Mixin(MultiPlayerGameMode.class)
abstract class EntityUseMixin {
    @Inject(method = "interact", at = @At("RETURN"))
    private void handson_vanilla$frame(Player player, Entity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        if (result.getReturnValue().consumesAction() && player instanceof AbstractClientPlayer own) {
            FrameHands.used(own, entity, hand);
        }
    }

    @Inject(method = "interactAt", at = @At("RETURN"))
    private void handson_vanilla$stand(Player player, Entity entity, EntityHitResult hit, InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> result) {
        if (entity instanceof ArmorStand stand && result.getReturnValue().consumesAction() && !player.isSpectator()
                && player instanceof AbstractClientPlayer own) {
            FrameHands.used(own, stand, hit.getLocation().subtract(stand.position()), hand);
        }
    }
}
