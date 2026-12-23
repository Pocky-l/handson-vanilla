package com.pockyl.handson_vanilla.client;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.lang.reflect.Method;

/**
 * Reroll - Enchants and Trades: a button for new offers on the game's enchanting screen, a packet of its own to the server, which
 * takes a lapis from the table and checks the rest. Reached by reflection, with no dependency at compile time.
 */
final class RerollMod {
    private static final String PACKAGE = "mc.gmricker.reroll.";
    private static boolean looked;
    private static Method send;
    private static Class<?> enchants;

    private RerollMod() {
    }

    static boolean isPresent() {
        if (!looked) {
            looked = true;
            try {
                Method found = Class.forName(PACKAGE + "PacketHandler").getMethod("sendToServer", Object.class);
                enchants = Class.forName(PACKAGE + "packet.RerollEnchantPacket");
                send = found;
            } catch (ClassNotFoundException e) {
                // Not installed.
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                HandsOnVanilla.LOGGER.warn("Reroll - Enchants and Trades is here but its packets were not found", e);
            }
        }
        return send != null;
    }

    /** Asks the server for new offers as the button does. */
    static void enchants() {
        if (!isPresent()) {
            return;
        }
        try {
            send.invoke(null, enchants.getConstructor().newInstance());
        } catch (ReflectiveOperationException | RuntimeException e) {
            HandsOnVanilla.LOGGER.warn("Reroll - Enchants and Trades' new offers could not be asked for", e);
        }
    }
}
