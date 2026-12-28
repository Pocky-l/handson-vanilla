package com.pockyl.handson_vanilla.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import com.pockyl.handson_vanilla.AnvilRules;

/**
 * The anvil station's clicks on a server: the held piece shift-clicked onto the anvil, the name the station sends when a piece
 * is laid (the piece's own name, which renames nothing and keeps a custom name), a typed name, and the hammer's blow (a plain
 * click on the result slot) that pays the levels and puts the renamed piece onto the cursor.
 */
public final class AnvilTests {
    private static final int LEFT = 0;
    private static final int RESULT = 2;
    private static final int HOTBAR = 30;

    private AnvilTests() {
    }

    public static void anvilRenamesAndKeepsNames(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        helper.getLevel().setBlockAndUpdate(pos, Blocks.ANVIL.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        AnvilMenu menu = new AnvilMenu(9, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = menu;
        Inventory inventory = player.getInventory();
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Old Friend"));
        inventory.setItem(0, named);
        menu.clicked(HOTBAR, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(menu.getSlot(LEFT).getItem().is(Items.IRON_SWORD), "the sword is on the anvil");
        // What the station sends when a piece is laid, as the vanilla screen: a custom name is sent as it is, so nothing changes.
        menu.setItemName("Old Friend");
        helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty() && menu.getCost() == 0, "laying a named sword costs nothing");
        // A typed name.
        menu.setItemName("New Friend");
        ItemStack renamed = menu.getSlot(RESULT).getItem();
        helper.assertTrue(renamed.is(Items.IRON_SWORD) && renamed.getHoverName().getString().equals("New Friend"),
                "the result bears the typed name");
        helper.assertTrue(menu.getCost() > 0, "renaming costs levels");
        helper.assertTrue(!menu.getSlot(RESULT).mayPickup(player), "without levels it cannot be taken");
        player.giveExperienceLevels(5);
        menu.clicked(RESULT, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().getHoverName().getString().equals("New Friend"), "the renamed sword is on the cursor");
        helper.assertTrue(player.experienceLevel < 5, "the levels are paid");
        helper.assertTrue(menu.getSlot(LEFT).getItem().isEmpty(), "the anvil is empty");
        helper.succeed();
    }

    /**
     * A mod's own forging (Better End's hammers): a result that costs no levels. The client, which may not know the recipe, sees
     * vanilla's slot refuse it; the station sends the click all the same, and the server's menu gives it. A priced one still needs
     * the levels.
     */
    public static void anvilGivesFreeForging(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        AnvilMenu client = new AnvilMenu(9, player.getInventory());
        helper.assertTrue(!AnvilRules.mayTake(client, player), "nothing there, nothing to take");
        client.getSlot(RESULT).set(new ItemStack(Items.BLAZE_POWDER));
        helper.assertTrue(client.getCost() == 0 && !client.getSlot(RESULT).mayPickup(player), "vanilla's slot refuses what is free");
        helper.assertTrue(AnvilRules.mayTake(client, player), "the station leaves a free result to the server");
        client.setData(0, 3);
        helper.assertTrue(!AnvilRules.mayTake(client, player), "a priced result needs its levels");
        player.giveExperienceLevels(3);
        helper.assertTrue(AnvilRules.mayTake(client, player), "and is taken with them");
        AnvilMenu server = new AnvilMenu(9, player.getInventory(), ContainerLevelAccess.NULL) {
            @Override
            protected boolean mayPickup(Player who, boolean hasStack) {
                return true;
            }
        };
        player.containerMenu = server;
        server.getSlot(RESULT).set(new ItemStack(Items.BLAZE_POWDER));
        server.clicked(RESULT, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(server.getCarried().is(Items.BLAZE_POWDER), "the station's click takes it from the mod's menu");
        helper.succeed();
    }
}
