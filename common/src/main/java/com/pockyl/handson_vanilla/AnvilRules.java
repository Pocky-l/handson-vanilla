package com.pockyl.handson_vanilla;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;

/** When the anvil's result is there for the taking, as far as the client can tell. */
public final class AnvilRules {
    private static final int RESULT = 2;

    private AnvilRules() {
    }

    /**
     * Whether a click may take the result. Vanilla shows a result only at a price, so one that costs nothing is a mod's own forging
     * (Better End's hammers): its recipe may be known to the server alone, and the slot here, which refuses whatever is free, does
     * not have the say. The click is sent, as from vanilla's screen, and the server decides.
     */
    public static boolean mayTake(AnvilMenu menu, Player player) {
        Slot result = menu.getSlot(RESULT);
        return result.hasItem() && (result.mayPickup(player) || menu.getCost() <= 0);
    }
}
