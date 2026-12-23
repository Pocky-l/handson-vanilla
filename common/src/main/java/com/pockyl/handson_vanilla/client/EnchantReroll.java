package com.pockyl.handson_vanilla.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;

import com.pockyl.diegesis.api.client.MenuAccess;

/**
 * New offers for the item on the enchanting table, the right page's corner: Easy Magic's at its own menu, else those of Reroll -
 * Enchants and Trades at the game's, for a lapis out of the table.
 */
final class EnchantReroll {
    private static final int LAPIS_SLOT = 1;

    private EnchantReroll() {
    }

    private static boolean isMod(EnchantmentMenu menu) {
        return menu != null && menu.getClass() == EnchantmentMenu.class && RerollMod.isPresent();
    }

    static boolean offered(EnchantmentMenu menu) {
        return isMod(menu) ? menu.getSlot(0).getItem().isEnchantable() : EasyMagicReroll.offered(menu);
    }

    static int lapisCost(EnchantmentMenu menu) {
        return isMod(menu) ? 1 : EasyMagicReroll.lapisCost(menu);
    }

    static int lapisHeld(EnchantmentMenu menu) {
        return isMod(menu) ? menu.getSlot(LAPIS_SLOT).getItem().getCount() : EasyMagicReroll.lapisHeld(menu);
    }

    static int pointsCost(EnchantmentMenu menu) {
        return isMod(menu) ? 0 : EasyMagicReroll.pointsCost(menu);
    }

    /** Whether the price is asked of the player: Easy Magic's is not in creative, the other mod's always is. */
    static boolean isFree(EnchantmentMenu menu, Player player) {
        return !isMod(menu) && player.getAbilities().instabuild;
    }

    static boolean canPay(EnchantmentMenu menu, Player player) {
        return isMod(menu) ? lapisHeld(menu) >= 1 : EasyMagicReroll.canPay(menu, player);
    }

    /** The button's words, as its mod has them. */
    static Component words(EnchantmentMenu menu) {
        return Component.translatable(isMod(menu) ? "reroll_enchants" : "container.enchant.reroll");
    }

    static void ask(EnchantmentMenu menu, MenuAccess access) {
        if (isMod(menu)) {
            RerollMod.enchants();
        } else {
            access.pressButton(EasyMagicReroll.BUTTON);
        }
    }
}
