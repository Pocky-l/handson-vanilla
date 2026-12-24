package com.pockyl.handson_vanilla;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;

/**
 * The result the server named for a crafting menu, kept where the station reads it even when the menu's result slot does not take
 * it. FastWorkbench's slot ignores every plain set and waits for a message of its own, but a recipe laid by the recipe book's packet
 * is worked out by vanilla's code on the server, which names the result in a plain slot update only: the table then showed nothing,
 * and the result could still be taken.
 */
public final class RefusedResult {
    private RefusedResult() {
    }

    /** Puts {@code stack}, the server's word for the result of {@code menu}, into its result container if the slot refused it. */
    public static void keep(AbstractContainerMenu menu, ItemStack stack) {
        if (menu instanceof CraftingMenu && menu.getSlot(0).container instanceof ResultContainer container
                && !ItemStack.matches(container.getItem(0), stack)) {
            container.setItem(0, stack.copy());
        }
    }
}
