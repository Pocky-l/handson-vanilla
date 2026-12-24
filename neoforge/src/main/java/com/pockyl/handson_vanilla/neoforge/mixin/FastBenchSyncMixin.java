package com.pockyl.handson_vanilla.neoforge.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.RefusedResult;

/**
 * The server's plain update of a crafting table's result, kept at a station when FastWorkbench's result slot ignores it
 * ({@link RefusedResult}). Without FastWorkbench the slot has taken it already and nothing is left to do.
 */
@Mixin(ClientPacketListener.class)
abstract class FastBenchSyncMixin {
    @Inject(method = "handleContainerSetSlot", at = @At("RETURN"))
    private void handson_vanilla$keepResult(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        if (packet.getSlot() == 0) {
            handson_vanilla$keep(packet.getContainerId(), packet.getItem());
        }
    }

    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void handson_vanilla$keepResult(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        if (!packet.getItems().isEmpty()) {
            handson_vanilla$keep(packet.getContainerId(), packet.getItems().get(0));
        }
    }

    @Unique
    private static void handson_vanilla$keep(int containerId, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.containerMenu.containerId == containerId
                && !(minecraft.screen instanceof AbstractContainerScreen<?>)) {
            RefusedResult.keep(minecraft.player.containerMenu, stack);
        }
    }
}
