package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.hands.EntityAnswers;

/** What the server says of an item frame or armour stand a hand is on its way to waits for the hand ({@link EntityAnswers}). */
@Mixin(ClientPacketListener.class)
abstract class EntityAnswersMixin {
    private static final String ON_GAME_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V";

    @Inject(method = "handleSetEntityData", at = @At(value = "INVOKE", target = ON_GAME_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void handson_vanilla$data(ClientboundSetEntityDataPacket packet, CallbackInfo info) {
        if (EntityAnswers.waits(packet.id(), () -> packet.handle((ClientPacketListener) (Object) this))) {
            info.cancel();
        }
    }

    @Inject(method = "handleSetEquipment", at = @At(value = "INVOKE", target = ON_GAME_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void handson_vanilla$equipment(ClientboundSetEquipmentPacket packet, CallbackInfo info) {
        if (EntityAnswers.waits(packet.getEntity(), () -> packet.handle((ClientPacketListener) (Object) this))) {
            info.cancel();
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void handson_vanilla$tick(CallbackInfo info) {
        EntityAnswers.tick();
    }

    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void handson_vanilla$login(ClientboundLoginPacket packet, CallbackInfo info) {
        EntityAnswers.forget();
    }

    @Inject(method = "handleRespawn", at = @At("TAIL"))
    private void handson_vanilla$respawn(ClientboundRespawnPacket packet, CallbackInfo info) {
        EntityAnswers.forget();
    }
}
