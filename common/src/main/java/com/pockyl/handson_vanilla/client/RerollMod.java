package com.pockyl.handson_vanilla.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.lang.reflect.Constructor;

/**
 * Reroll - Enchants and Trades: a button for new offers on the game's enchanting screen, a payload of its own to the server, which
 * takes a lapis from the table and checks the rest. Reached by reflection, with no dependency at compile time.
 */
final class RerollMod {
    private static final String PAYLOAD = "mc.gmricker.reroll.packet.RerollEnchantPayload";
    private static boolean looked;
    private static Constructor<?> enchants;

    private RerollMod() {
    }

    static boolean isPresent() {
        if (!looked) {
            looked = true;
            try {
                enchants = Class.forName(PAYLOAD).asSubclass(CustomPacketPayload.class).getConstructor();
            } catch (ClassNotFoundException e) {
                // Not installed.
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                HandsOnVanilla.LOGGER.warn("Reroll - Enchants and Trades is here but its payload was not found", e);
            }
        }
        return enchants != null;
    }

    /** Asks the server for new offers as the button does. */
    static void enchants() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (!isPresent() || connection == null) {
            return;
        }
        try {
            connection.send(new ServerboundCustomPayloadPacket((CustomPacketPayload) enchants.newInstance()));
        } catch (ReflectiveOperationException | RuntimeException e) {
            HandsOnVanilla.LOGGER.warn("Reroll - Enchants and Trades' new offers could not be asked for", e);
        }
    }
}
